package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.electricity_cant_open
import pl.cuyer.rusthub.electricity_plan_removed
import pl.cuyer.rusthub.electricity_update_app_body
import pl.cuyer.rusthub.electricity_update_app_title
import pl.cuyer.rusthub.navigate_up
import pl.cuyer.rusthub.presentation.features.electricity.editor.EditorStatus
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorState
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing

/**
 * The board editor. A ready plan shows the board; every other status explains why the plan is
 * not on screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElectricityEditorScreen(
    state: State<ElectricityEditorState>,
    onAction: (ElectricityEditorAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = state.value
    // Where the board sits; only drawing reads it (gestures and fitting arrive in plan Task 10).
    val transform = remember { mutableStateOf(BoardTransform()) }
    Scaffold(
        modifier = modifier.testTag(TestTags.ELECTRICITY_EDITOR_ROOT),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                colors = appTopAppBarColors(),
                title = {
                    Text(
                        text = current.plan?.name.orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { onAction(ElectricityEditorAction.NavigateUp) },
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(SharedRes.strings.navigate_up),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            when (current.status) {
                EditorStatus.LOADING -> EditorLoading()
                EditorStatus.READY -> BoardCanvas(
                    state = current,
                    transform = { transform.value },
                    overlay = { BoardOverlay.None },
                    modifier = Modifier.fillMaxSize(),
                )
                EditorStatus.NEWER_SCHEMA -> EditorStatusMessage(
                    title = stringResource(SharedRes.strings.electricity_update_app_title),
                    body = stringResource(SharedRes.strings.electricity_update_app_body),
                )
                EditorStatus.UNREADABLE -> EditorStatusMessage(
                    title = stringResource(SharedRes.strings.electricity_cant_open),
                )
                EditorStatus.MISSING -> EditorStatusMessage(
                    title = stringResource(SharedRes.strings.electricity_plan_removed),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EditorLoading() {
    LoadingIndicator()
}

@Composable
private fun EditorStatusMessage(title: String, body: String? = null) {
    Column(
        modifier = Modifier.padding(horizontal = spacing.large),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        if (body != null) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
