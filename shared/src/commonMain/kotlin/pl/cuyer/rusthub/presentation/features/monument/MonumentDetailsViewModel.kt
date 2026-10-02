package pl.cuyer.rusthub.presentation.features.monument

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.data.sync.monument.MonumentForegroundRefreshCoordinator
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource
import pl.cuyer.rusthub.domain.usecase.GetMonumentDetailsUseCase
import pl.cuyer.rusthub.presentation.model.toDetailUi
import pl.cuyer.rusthub.presentation.features.mechanics.toMechanicsPages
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
    private val foregroundRefreshCoordinator: MonumentForegroundRefreshCoordinator,
    private val reviewPromptCoordinator: ReviewPromptCoordinator,
    private val analytics: AppAnalytics,
) : BaseViewModel() {

    // Seeded with the launch-time language so the first ON_RESUME from the screen is a
    // no-op; without it every entry into the screen would restart the in-flight load.
    private val _state = MutableStateFlow(
        MonumentDetailsState(language = getCurrentAppLanguage())
    )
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
            MonumentDetailsAction.OnRetry -> slug?.let { observeMonument(it) }
            MonumentDetailsAction.OnForeground -> {
                coroutineScope.launch {
                    foregroundRefreshCoordinator.refreshIfStale(getCurrentAppLanguage())
                }
            }
            is MonumentDetailsAction.OnLanguageChange -> refreshIfLanguageChanged(action.language)
        }
    }

    /**
     * Re-reads the monument in [language] after a locale switch.
     *
     * The Activity is recreated but this ViewModel is not, so neither the monument copy
     * nor the [pl.cuyer.rusthub.presentation.model.DetailUi] attribute labels — resolved
     * through `StringProvider` when the details landed — refresh on their own.
     */
    private fun refreshIfLanguageChanged(language: Language) {
        val current = _state.value
        if (current.language == language) return
        (current.slug ?: slug)?.let { observeMonument(it, language) }
    }

    private fun observeMonument(slug: String) {
        observeMonument(slug, getCurrentAppLanguage())
    }

    /**
     * The rating goodwill for a browse is credited when the screen is LEFT,
     * not when the monument landed — see ServerDetailsViewModel.onCleared for
     * the reasoning; same rule, same gate on content having actually showed.
     */
    override fun onCleared() {
        if (browseReported) {
            reviewPromptCoordinator.noteInteraction(ReviewTrigger.CONTENT_BROWSED)
        }
        super.onCleared()
    }

    private fun observeMonument(slug: String, language: Language) {
        monumentJob?.cancel()

        updateLoading(true)
        monumentJob = getMonumentDetailsUseCase(slug, language)
            .catch { e ->
                if (e is CancellationException) throw e
                updateLoading(false)
            }
            .onEach { monument ->
                if (monument != null && !browseReported) {
                    browseReported = true
                    monument.slug?.let { analytics.log(AnalyticsEvent.MonumentViewed(it)) }
                }
                _state.update {
                    val attributeDetails = monument?.attributes
                        ?.toDetailUi(stringProvider)
                        ?: persistentListOf()
                    it.copy(
                        monument = monument,
                        isLoading = false,
                        slug = slug,
                        language = language,
                        attributeDetails = attributeDetails,
                        pages = monument?.toMonumentDetailsPages(
                            attributeDetails = attributeDetails,
                            mechanicsPages = monument.mechanics
                                ?.toMechanicsPages(stringProvider) ?: persistentListOf(),
                        )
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
