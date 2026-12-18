package pl.cuyer.rusthub.presentation.features.electricity.plans

import kotlinx.coroutines.flow.combine
import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityPlanSyncUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.PlanSyncStatus
import pl.cuyer.rusthub.domain.usecase.electricity.RequestElectricityPlanSyncUseCase
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlanSummary
import pl.cuyer.rusthub.domain.model.electricity.PlanWriteResult
import pl.cuyer.rusthub.domain.usecase.electricity.CreateElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityPlansUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.RefreshElectricityCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.SaveElectricityPlanUseCase
import pl.cuyer.rusthub.electricity_create_failed
import pl.cuyer.rusthub.electricity_new_plan_name
import pl.cuyer.rusthub.electricity_new_plan_name_numbered
import pl.cuyer.rusthub.electricity_showcase_plan_name
import pl.cuyer.rusthub.presentation.navigation.ElectricityEditor
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.BuildType
import pl.cuyer.rusthub.util.StringProvider

/** Base's Electricity segment: the saved plans (docs/electricity-planner.md §10). */
class ElectricityPlansViewModel(
    private val observePlans: ObserveElectricityPlansUseCase,
    private val observeCatalog: ObserveElectricityCatalogUseCase,
    private val refreshCatalog: RefreshElectricityCatalogUseCase,
    private val createPlan: CreateElectricityPlanUseCase,
    private val savePlan: SaveElectricityPlanUseCase,
    private val analytics: AppAnalytics,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    private val currentLanguage: () -> Language,
    private val isDebug: Boolean = BuildType.isDebug,
    private val requestSync: RequestElectricityPlanSyncUseCase,
    private val observeSync: ObserveElectricityPlanSyncUseCase,
) : BaseViewModel() {

    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(ElectricityPlansState(stressPlanAvailable = isDebug))
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value,
    )

    /** The cached parts list; empty until it first arrives or while nothing is cached. */
    private var catalog: List<ElectricityComponent> = emptyList()
    private var refreshFailed = false

    init {
        coroutineScope.launch { requestSync() }
        coroutineScope.launch {
            observeCatalog().collect {
                catalog = it
                showCatalogStatus()
            }
        }
        coroutineScope.launch {
            combine(observePlans(), observeSync(), ::Pair).collect { (summaries, sync) ->
                _state.update { state ->
                    state.copy(
                        plans = summaries.map { it.toRow(sync) }.toImmutableList(),
                        plansLoaded = true,
                        planLimit = sync.checkpoint.planLimit,
                    )
                }
            }
        }
        refresh()
    }

    fun onAction(action: ElectricityPlansAction) {
        when (action) {
            ElectricityPlansAction.Retry -> refresh()
            ElectricityPlansAction.NewPlan -> newPlan()
            is ElectricityPlansAction.OpenPlan ->
                _uiEvent.trySend(UiEvent.Navigate(ElectricityEditor(action.id)))
            ElectricityPlansAction.AddStressPlan -> addStressPlan()
            ElectricityPlansAction.SeedDemoPlan -> seedDemoPlan()
        }
    }

    /**
     * Store screenshots: one showcase circuit into an empty list. Only the screen sends
     * this, and only under the automation flag; the guards here keep a repeated send
     * from making a second plan.
     */
    private fun seedDemoPlan() {
        val current = _state.value
        val parts = catalog.associateBy(ElectricityComponent::shortName)
        if (!current.plansLoaded || current.plans.isNotEmpty() || parts.isEmpty()) return
        if (!startCreating()) return
        coroutineScope.launch {
            // Translated: each store locale's frames show the plan in that language.
            val name = stringProvider.get(SharedRes.strings.electricity_showcase_plan_name)
            val created = createPlan(name)
            created?.let {
                savePlan(DemoPlans.showcasePlan(parts, it.id, it.createdAtMs, it.name))
            }
            _state.update { it.copy(creating = false) }
        }
    }

    /** Downloads the parts list unless a download is already running. */
    private fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        showCatalogStatus()
        coroutineScope.launch {
            var failed = true
            try {
                failed = refreshCatalog(currentLanguage()) is Result.Error
            } finally {
                refreshFailed = failed
                _state.update { it.copy(refreshing = false) }
                showCatalogStatus()
            }
        }
    }

    /** A cached list is usable whatever the download does; without one, the download decides. */
    private fun showCatalogStatus() {
        _state.update {
            val status = when {
                catalog.isNotEmpty() -> CatalogStatus.READY
                !it.refreshing && refreshFailed -> CatalogStatus.OFFLINE
                else -> CatalogStatus.LOADING
            }
            it.copy(catalog = status)
        }
    }

    private fun newPlan() {
        if (!startCreating()) return
        coroutineScope.launch {
            val plan = createPlan(nextName())
            _state.update { it.copy(creating = false) }
            if (plan == null) {
                showCreateFailed()
            } else {
                analytics.log(
                    AnalyticsEvent.ElectricityPlanCreated(
                        AnalyticsEvent.ElectricityPlanCreated.SOURCE_NEW,
                    ),
                )
                _uiEvent.send(UiEvent.Navigate(ElectricityEditor(plan.id)))
            }
        }
    }

    /** "New plan", or the first of "New plan 2", "New plan 3", … that no plan uses. */
    private fun nextName(): String {
        val taken = _state.value.plans.mapTo(HashSet()) { it.name }
        val plain = stringProvider.get(SharedRes.strings.electricity_new_plan_name)
        if (plain !in taken) return plain
        return generateSequence(2) { it + 1 }
            .map { stringProvider.get(SharedRes.strings.electricity_new_plan_name_numbered, it) }
            .first { it !in taken }
    }

    private fun addStressPlan() {
        if (!isDebug) return
        val parts = catalog.associateBy(ElectricityComponent::shortName)
        if (parts.isEmpty() || !startCreating()) return
        coroutineScope.launch {
            val created = createPlan(DemoPlans.STRESS_PLAN_NAME)
            val saved = created?.let {
                savePlan(DemoPlans.stressPlan(parts, it.id, it.createdAtMs).copy(name = it.name))
            }
            _state.update { it.copy(creating = false) }
            if (created != null && saved == PlanWriteResult.SAVED) {
                _uiEvent.send(UiEvent.Navigate(ElectricityEditor(created.id)))
            } else {
                showCreateFailed()
            }
        }
    }

    /** False while a plan is already being made, so a double tap makes one plan. */
    private fun startCreating(): Boolean {
        if (_state.value.creating) return false
        _state.update { it.copy(creating = true) }
        return true
    }

    private suspend fun showCreateFailed() {
        snackbarController.sendEvent(
            SnackbarEvent(
                message = stringProvider.get(SharedRes.strings.electricity_create_failed),
                duration = Duration.SHORT,
            ),
        )
    }

    private fun ElectricityPlanSummary.toRow(sync: PlanSyncStatus) =
        PlanRowUi(id, name, elementCount, updatedAtMs, imported, cloudBadge(syncState, sync))

    // A pending plan uploads within seconds; it is marked only when that is not happening.
    private fun cloudBadge(state: PlanSyncState, sync: PlanSyncStatus) = when (state) {
        PlanSyncState.SYNCED -> PlanCloudBadge.NONE
        PlanSyncState.OVER_LIMIT -> PlanCloudBadge.OVER_LIMIT
        PlanSyncState.INVALID -> PlanCloudBadge.NOT_SYNCED
        PlanSyncState.PENDING ->
            if (!sync.online || sync.checkpoint.lastAttemptFailed) {
                PlanCloudBadge.NOT_SYNCED
            } else {
                PlanCloudBadge.NONE
            }
    }
}
