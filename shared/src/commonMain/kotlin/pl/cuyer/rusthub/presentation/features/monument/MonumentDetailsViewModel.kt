package pl.cuyer.rusthub.presentation.features.monument

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource
import pl.cuyer.rusthub.domain.usecase.GetMonumentDetailsUseCase
import pl.cuyer.rusthub.presentation.model.toDetailUi
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.ReviewPromptCoordinator
import pl.cuyer.rusthub.util.ReviewTrigger
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.getCurrentAppLanguage

class MonumentDetailsViewModel(
    private val getMonumentDetailsUseCase: GetMonumentDetailsUseCase,
    private val stringProvider: StringProvider,
    private val slug: String?,
    private val monumentSyncDataSource: MonumentSyncDataSource,
    private val reviewPromptCoordinator: ReviewPromptCoordinator,
    private val analytics: AppAnalytics,
) : BaseViewModel() {

    private val _state = MutableStateFlow(MonumentDetailsState())
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value,
    )

    private var monumentJob: Job? = null
    private var browseReported = false

    init {
        slug?.let { s ->
            monumentSyncDataSource.observeState()
                .distinctUntilChanged()
                .onEach {
                    observeMonument(s)
                }
                .launchIn(coroutineScope)
        }
    }

    fun onAction(action: MonumentDetailsAction) {
        when (action) {
            MonumentDetailsAction.OnRetry -> slug?.let(::observeMonument)
        }
    }

    private fun observeMonument(slug: String) {
        monumentJob?.cancel()

        updateLoading(true)
        monumentJob = getMonumentDetailsUseCase(slug, getCurrentAppLanguage())
            .catch { e ->
                if (e is CancellationException) throw e
                updateLoading(false)
            }
            .onEach { monument ->
                if (monument != null && !browseReported) {
                    browseReported = true
                    monument.slug?.let { analytics.log(AnalyticsEvent.MonumentViewed(it)) }
                    reviewPromptCoordinator.onPositiveInteraction(ReviewTrigger.CONTENT_BROWSED)
                }
                _state.update {
                    val attributeDetails = monument?.attributes
                        ?.toDetailUi(stringProvider)
                        ?: persistentListOf()
                    it.copy(
                        monument = monument,
                        isLoading = false,
                        slug = slug,
                        attributeDetails = attributeDetails,
                        pages = monument?.toMonumentDetailsPages(attributeDetails)
                            ?: persistentListOf()
                    )
                }
            }
            .launchIn(coroutineScope)
    }

    private fun updateLoading(loading: Boolean) {
        _state.update { it.copy(isLoading = loading) }
    }
}
