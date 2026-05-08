package pl.cuyer.rusthub.android.designsystem

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SearchBarScrollBehavior
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private const val SEARCH_BAR_REVEAL_DURATION_MILLIS = 240

@OptIn(ExperimentalMaterial3Api::class)
internal suspend fun SearchBarScrollBehavior.animateReveal() {
    if (scrollOffset == 0f) {
        contentOffset = 0f
        return
    }

    AnimationState(initialValue = scrollOffset).animateTo(
        targetValue = 0f,
        animationSpec = tween(durationMillis = SEARCH_BAR_REVEAL_DURATION_MILLIS)
    ) {
        scrollOffset = value
    }
    scrollOffset = 0f
    contentOffset = 0f
}

@OptIn(ExperimentalMaterial3Api::class)
internal suspend fun LazyListState.animateScrollToTopWithSearchBar(
    scrollBehavior: SearchBarScrollBehavior
) {
    coroutineScope {
        launch { animateScrollToItem(0) }
        launch { scrollBehavior.animateReveal() }
    }
}
