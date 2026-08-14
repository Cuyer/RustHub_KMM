package pl.cuyer.rusthub.android.designsystem

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SearchBarScrollBehavior
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
internal suspend fun SearchBarScrollBehavior.animateReveal(
    animationSpec: AnimationSpec<Float>,
) {
    if (scrollState.scrollOffset == 0f) {
        scrollState.contentOffset = 0f
        return
    }

    AnimationState(initialValue = scrollState.scrollOffset).animateTo(
        targetValue = 0f,
        animationSpec = animationSpec,
    ) {
        scrollState.scrollOffset = value
    }
    scrollState.scrollOffset = 0f
    scrollState.contentOffset = 0f
}

@OptIn(ExperimentalMaterial3Api::class)
internal suspend fun LazyListState.animateScrollToTopWithSearchBar(
    scrollBehavior: SearchBarScrollBehavior,
    revealAnimationSpec: AnimationSpec<Float>,
) {
    coroutineScope {
        launch { animateScrollToItem(0) }
        launch { scrollBehavior.animateReveal(revealAnimationSpec) }
    }
}
