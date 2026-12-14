package pl.cuyer.rusthub.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import kotlinx.collections.immutable.ImmutableSet

/**
 * Create a navigation state that persists config changes and process death.
 */
@Composable
fun rememberNavigationState(
    startKey: NavKey,
    topLevelKeys: ImmutableSet<NavKey>,
): NavigationState {
    // runtime 1.2.0-beta01: first parameter is the SavedStateConfiguration.
    val topLevelStack = rememberNavBackStack(appDestinationSavedStateConfiguration, startKey)
    val subStacks = topLevelKeys.associateWith { key -> rememberNavBackStack(appDestinationSavedStateConfiguration, key) }
    // Saved with the stacks: a recreation that lost it would look like a new session to
    // rememberNavEntryDecorators and throw away every screen's ViewModel.
    val session = rememberSaveable { mutableStateOf(0) }
    // Saved as well, because the key passed in only describes this launch: StartupViewModel
    // works it out once and outlives a recreation, so after a sign-in mid-session it still
    // says Onboarding. Built from that, a recreated state took the signed-in user for a
    // signed-out one: NavigationRoot's sign-in gate dropped every notification tap, and
    // switching to the first tab stopped clearing the top-level stack. A one-key stack because
    // that is the saver NavKeys already have.
    val startKeyState = rememberNavBackStack(appDestinationSavedStateConfiguration, startKey)

    return remember(startKey, topLevelKeys) {
        NavigationState(
            startKeyState = startKeyState,
            topLevelStack = topLevelStack,
            subStacks = subStacks,
            sessionState = session,
        )
    }
}

/**
 * State holder for navigation state.
 *
 * @param startKeyState - holds the one key behind [startKey]; saved with the stacks too.
 * @param topLevelStack - the top level back stack. It holds only top level keys.
 * @param subStacks - the back stacks for each top level key
 * @param sessionState - backs [session]; [rememberNavigationState] saves it with the stacks.
 */
@Immutable
class NavigationState(
    private val startKeyState: NavBackStack<NavKey>,
    val topLevelStack: NavBackStack<NavKey>,
    val subStacks: Map<NavKey, NavBackStack<NavKey>>,
    private val sessionState: MutableState<Int> = mutableStateOf(0),
) {
    /**
     * The starting navigation key. The user will exit the app through this key. Onboarding
     * while signed out; [resetTo] makes it the first tab on sign-in and Onboarding again on
     * sign-out.
     */
    val startKey: NavKey
        get() = startKeyState.first()

    /**
     * Counts [resetTo] calls - signing in and signing out, its only callers. Every screen's
     * ViewModels and saved UI state are keyed on it (see [rememberNavEntryDecorators]), so a new
     * session starts every screen afresh instead of inheriting the previous one's.
     */
    val session: Int
        get() = sessionState.value

    val currentTopLevelKey: NavKey by derivedStateOf { topLevelStack.last() }

    val topLevelKeys
        get() = subStacks.keys

    val currentSubStack: NavBackStack<NavKey>
        get() = subStacks[currentTopLevelKey]
            ?: error("Sub stack for $currentTopLevelKey does not exist")

    val currentKey: NavKey by derivedStateOf { currentSubStack.last() }

    fun resetTo(topLevelKey: NavKey) {
        require(subStacks.containsKey(topLevelKey)) {
            "Sub stack for $topLevelKey does not exist"
        }
        startKeyState.apply {
            clear()
            add(topLevelKey)
        }
        topLevelStack.apply {
            clear()
            add(topLevelKey)
        }
        subStacks.forEach { (key, stack) ->
            stack.clear()
            stack.add(key)
        }
        sessionState.value += 1
    }
}

/**
 * The state each sub stack keeps beside its keys - every screen's saved UI state and its
 * ViewModels - for [NavigationState.toEntries].
 *
 * Remember it where it outlives the chrome the entries are drawn in, never inside that chrome.
 * `NavigationRoot` draws the sign-in stack in a different scaffold from the signed-in shell
 * (without the navigation suite), and iOS rebuilds `NavigationRoot` on a language switch. These
 * decorators used to be created inside the scaffold, so every swap threw them away, and the
 * ViewModel decorator clears the store of every entry once its provider leaves composition: one
 * trip to Settings, which had a scaffold of its own then, re-created every screen's ViewModel and
 * re-fired `item_viewed`, `server_viewed`, `monument_viewed` and `subscription_screen_view`.
 *
 * Sharing them comes with one rule: two NavDisplays drawn over the same decorators must never be
 * in composition in the same frame with an entry in common. Each entry registers its saved state
 * under its content key, Navigation 3 keeps entry content in `movableContentOf`, and Compose
 * disposes removed movable content only at the end of the frame, after the arriving display has
 * registered the same key, so that registration throws "Key ... was used multiple times". Change
 * the chrome around one display rather than swapping displays, and where the display itself has
 * to be rebuilt, leave a frame with neither, as `RustHubRoot` does for a language switch on iOS.
 */
@Stable
class NavEntryDecorators internal constructor(
    private val bySubStack: Map<NavKey, List<NavEntryDecorator<NavKey>>>,
) {
    internal fun forSubStack(topLevelKey: NavKey): List<NavEntryDecorator<NavKey>> =
        bySubStack[topLevelKey] ?: error("Decorators for $topLevelKey do not exist")
}

/**
 * Remembers the [NavEntryDecorators] for every sub stack of [state].
 *
 * Keyed on [NavigationState.session], so signing in or out still starts every screen afresh. The
 * decorators created inside the scaffold did that by accident - signing in from onboarding, or
 * out from a tab, swaps the scaffold too - and screens rely on it: kept, the onboarding
 * ViewModel of the previous sign-in would come back on sign-out with its e-mail address still
 * filled in. Entries still on screen when the key changes keep their stores until they leave
 * composition (the ViewModel provider reference-counts them), so an exit animation is safe.
 */
@Composable
fun rememberNavEntryDecorators(state: NavigationState): NavEntryDecorators =
    key(state.session) {
        val bySubStack = state.subStacks.mapValues {
            listOf<NavEntryDecorator<NavKey>>(
                rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
                rememberViewModelStoreNavEntryDecorator<NavKey>(),
            )
        }
        remember(bySubStack) { NavEntryDecorators(bySubStack) }
    }

/**
 * Convert NavigationState into NavEntries.
 *
 * @param entryDecorators - remembered above anything that can leave composition while the
 *   stacks live on; see [NavEntryDecorators].
 */
@Composable
fun NavigationState.toEntries(
    entryProvider: (NavKey) -> NavEntry<NavKey>,
    entryDecorators: NavEntryDecorators,
): SnapshotStateList<NavEntry<NavKey>> {
    val decoratedEntries = subStacks.mapValues { (topLevelKey, stack) ->
        rememberDecoratedNavEntries(
            backStack = stack,
            entryDecorators = entryDecorators.forSubStack(topLevelKey),
            entryProvider = entryProvider,
        )
    }

    return topLevelStack
        .flatMap { decoratedEntries[it] ?: emptyList() }
        .toMutableStateList()
}

/**
 * Handles navigation events (forward and back) by updating the navigation state.
 *
 * @param state - The navigation state that will be updated in response to navigation events.
 */
@Immutable
class Navigator(val state: NavigationState) {

    /**
     * Navigate to a navigation key
     *
     * @param key - the navigation key to navigate to.
     */
    fun navigate(key: NavKey) {
        when (key) {
            state.currentTopLevelKey -> clearSubStack()
            in state.topLevelKeys -> goToTopLevel(key)
            else -> goToKey(key)
        }
    }

    /**
     * Go back to the previous navigation key.
     */
    fun goBack(): Boolean {
        return when (state.currentKey) {
            state.startKey if state.topLevelStack.size == 1 &&
                    state.currentSubStack.size == 1 -> false

            state.currentTopLevelKey -> {
                state.topLevelStack.removeLastOrNull() != null
            }

            else -> state.currentSubStack.removeLastOrNull() != null
        }
    }

    fun resetTo(topLevelKey: NavKey) {
        state.resetTo(topLevelKey)
    }

    /**
     * Shows Base's other segment in place of the current one, so Back leaves Base rather
     * than stepping back through the segments. Does nothing when [to] is already shown.
     */
    fun switchSegment(to: NavKey) {
        if (to == state.currentTopLevelKey) return
        state.topLevelStack.apply {
            // A stack restored across a flag change can hold [to] deeper down, and a key
            // shown twice crashes the display.
            remove(to)
            set(lastIndex, to)
        }
    }

    /**
     * Go to a non top level key.
     */
    private fun goToKey(key: NavKey) {
        state.currentSubStack.apply {
            remove(key)
            add(key)
        }
    }

    /**
     * Go to a top level stack.
     */
    private fun goToTopLevel(key: NavKey) {
        state.topLevelStack.apply {
            if (key == state.startKey) {
                clear()
            } else {
                remove(key)
            }
            add(key)
        }
    }

    /**
     * Clearing all but the root key in the current sub stack.
     */
    private fun clearSubStack() {
        state.currentSubStack.run {
            if (size > 1) subList(1, size).clear()
        }
    }
}
