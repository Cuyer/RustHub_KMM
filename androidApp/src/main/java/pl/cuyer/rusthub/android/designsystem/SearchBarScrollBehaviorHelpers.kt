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
    if (scrollOffset == 0f) {
        contentOffset = 0f
        return
    }

    AnimationState(initialValue = scrollOffset).animateTo(
        targetValue = 0f,
        animationSpec = animationSpec,
    ) {
        scrollOffset = value
    }
    scrollOffset = 0f
    contentOffset = 0f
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
