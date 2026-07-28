package pl.cuyer.rusthub.android.designsystem

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.theme.RustHubTheme

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.elevatedButtonColors(
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ),
    isLoading: Boolean = false,
    loadingIndicator: @Composable () -> Unit = {
        AppButtonLoadingIndicator()
    },
    content: @Composable () -> Unit
) {
    ElevatedButton(
        onClick = onClick,
        shapes = appButtonShapes(),
        modifier = modifier
            .heightIn(min = 48.dp),
        enabled = enabled && !isLoading,
        colors = colors.forLoading(isLoading),
    ) {
        LoadingButtonContent(
            isLoading = isLoading,
            loadingIndicator = loadingIndicator,
            content = content,
        )
    }
}

/** Filled treatment for primary calls to action. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppFilledButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    isLoading: Boolean = false,
    content: @Composable () -> Unit,
) {
    Button(
        onClick = onClick,
        shapes = appButtonShapes(),
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled && !isLoading,
        colors = colors.forLoading(isLoading),
    ) {
        LoadingButtonContent(
            isLoading = isLoading,
            loadingIndicator = {
                AppButtonLoadingIndicator()
            },
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppOutlinedButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    isLoading: Boolean = false,
    content: @Composable () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        shapes = appButtonShapes(),
        modifier = modifier
            .heightIn(min = 48.dp),
        enabled = enabled && !isLoading,
        colors = colors.forLoading(isLoading),
    ) {
        LoadingButtonContent(
            isLoading = isLoading,
            loadingIndicator = {
                AppButtonLoadingIndicator()
            },
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppTextButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    isLoading: Boolean = false,
    content: @Composable () -> Unit
) {
    TextButton(
        onClick = onClick,
        shapes = appButtonShapes(),
        modifier = modifier
            .heightIn(min = 48.dp),
        enabled = enabled && !isLoading,
        colors = colors.forLoading(isLoading),
    ) {
        Crossfade(
            targetState = isLoading,
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "text-button-loading"
        ) { loading ->
            if (loading) {
                AppButtonLoadingIndicator()
            } else {
                content()
            }
        }
    }
}

/** Sharp at rest, visibly more expressive while pressed. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun appButtonShapes() = ButtonDefaults.shapes(
    shape = MaterialTheme.shapes.extraSmall,
    pressedShape = MaterialTheme.shapes.extraLarge,
)

/**
 * Keep a busy button's normal color pair while interaction is disabled. Otherwise Material's
 * disabled alpha is applied to an already small animated glyph, making short auth waits difficult
 * to see against the disabled container.
 */
private fun ButtonColors.forLoading(isLoading: Boolean): ButtonColors = if (isLoading) {
    copy(
        disabledContainerColor = containerColor,
        disabledContentColor = contentColor,
    )
} else {
    this
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppButtonLoadingIndicator(
    color: Color = LocalContentColor.current,
) {
    LoadingIndicator(
        modifier = Modifier.size(24.dp),
        color = color,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LoadingButtonContent(
    isLoading: Boolean,
    loadingIndicator: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 24.dp),
            targetState = isLoading,
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "button-loading",
        ) { loading ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 24.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (loading) {
                    loadingIndicator()
                } else {
                    content()
                }
            }
        }
    }
}


@Preview(name = "AppButton — Idle & Loading", showBackground = true, widthDp = 200)
@Composable
fun PreviewAppButton() {
    RustHubTheme() {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .wrapContentSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppButton(
                onClick = { /* noop */ },
                isLoading = false
            ) {
                Text(stringResource(SharedRes.strings.submit.resourceId))
            }
            AppButton(
                onClick = { /* noop */ },
                isLoading = true
            ) {
                Text(stringResource(SharedRes.strings.submit.resourceId))
            }
        }
    }
}

@Preview(name = "AppOutlinedButton — Idle & Loading", showBackground = true, widthDp = 200)
@Composable
fun PreviewAppOutlinedButton() {
    RustHubTheme() {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .wrapContentSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppOutlinedButton(
                onClick = { /* noop */ },
                isLoading = false
            ) {
                Text(stringResource(SharedRes.strings.delete.resourceId))
            }
            AppOutlinedButton(
                onClick = { /* noop */ },
                isLoading = true
            ) {
                Text(stringResource(SharedRes.strings.delete.resourceId))
            }
        }
    }
}
