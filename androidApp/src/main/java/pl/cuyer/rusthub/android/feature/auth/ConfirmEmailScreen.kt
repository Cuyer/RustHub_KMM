package pl.cuyer.rusthub.android.feature.auth

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.designsystem.AppTextButton
import pl.cuyer.rusthub.android.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.theme.appTopAppBarColors
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.presentation.features.auth.confirm.ConfirmEmailAction
import pl.cuyer.rusthub.presentation.features.auth.confirm.ConfirmEmailState

@OptIn(
    ExperimentalMaterial3WindowSizeClassApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun ConfirmEmailScreen(
    state: State<ConfirmEmailState>,
    onAction: (ConfirmEmailAction) -> Unit,
) {
    val activity = LocalActivity.current as Activity
    val windowSizeClass = calculateWindowSizeClass(activity)
    val isTabletMode = windowSizeClass.widthSizeClass >= WindowWidthSizeClass.Medium
    BackHandler {
        onAction(ConfirmEmailAction.OnBack)
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            MediumFlexibleTopAppBar(
                title = {
                    Text(
                        text = stringResource(SharedRes.strings.confirm_your_email.resourceId),
                        style = MaterialTheme.typography.titleLargeEmphasized
                    )
                },
                colors = appTopAppBarColors(),
                navigationIcon = {
                    IconButton(
                        onClick = { onAction(ConfirmEmailAction.OnBack) },
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(SharedRes.strings.navigate_up.resourceId)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val fadeTransition = defaultFadeTransition()
            AnimatedContent(
                targetState = state.value.resendLoading,
                transitionSpec = { fadeTransition }
            ) { loading ->
                if (loading) {
                    if (isTabletMode) {
                        ConfirmEmailShimmerExpanded()
                    } else {
                        ConfirmEmailShimmerCompact()
                    }
                } else {
                    if (isTabletMode) {
                        ConfirmEmailScreenExpanded(
                            email = { state.value.email },
                            isLoading = { state.value.isLoading },
                            canResend = { state.value.canResend },
                            resendCooldownSeconds = { state.value.resendCooldownSeconds },
                            onAction = onAction
                        )
                    } else {
                        ConfirmEmailScreenCompact(
                            email = { state.value.email },
                            isLoading = { state.value.isLoading },
                            canResend = { state.value.canResend },
                            resendCooldownSeconds = { state.value.resendCooldownSeconds },
                            onAction = onAction
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ConfirmEmailScreenCompact(
    email: () -> String,
    isLoading: () -> Boolean,
    canResend: () -> Boolean,
    resendCooldownSeconds: () -> Int,
    onAction: (ConfirmEmailAction) -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(max = AuthCompactMaxWidth)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(spacing.medium),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ConfirmEmailStaticContent(email)
        AuthPanel(
            verticalArrangement = Arrangement.spacedBy(spacing.small),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppFilledButton(
                onClick = { onAction(ConfirmEmailAction.OnConfirm) },
                isLoading = isLoading(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(SharedRes.strings.confirmed.resourceId)) }
            ResendEmailButton(
                canResend = canResend,
                resendCooldownSeconds = resendCooldownSeconds,
                onAction = onAction,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ConfirmEmailScreenExpanded(
    email: () -> String,
    isLoading: () -> Boolean,
    canResend: () -> Boolean,
    resendCooldownSeconds: () -> Int,
    onAction: (ConfirmEmailAction) -> Unit
) {
    Row(
        modifier = Modifier
            .widthIn(max = AuthExpandedMaxWidth)
            .fillMaxSize()
            .padding(spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(spacing.large),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ConfirmEmailStaticContent(email, Modifier.weight(1f))
        AuthPanel(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppFilledButton(
                onClick = { onAction(ConfirmEmailAction.OnConfirm) },
                isLoading = isLoading(),
                modifier = Modifier
                    .fillMaxWidth()
            ) { Text(stringResource(SharedRes.strings.confirmed.resourceId)) }
            ResendEmailButton(
                canResend = canResend,
                resendCooldownSeconds = resendCooldownSeconds,
                onAction = onAction,
            )
        }
    }
}

/**
 * Resend-email text button. While [resendCooldownSeconds] > 0 the button is
 * disabled and shows the remaining seconds; otherwise it shows the standard
 * "Resend email" label.
 *
 * The cooldown lives on the ViewModel, so a config change (rotation, dark-mode
 * toggle, language switch) preserves the countdown — the new composition simply
 * reads the latest `resendCooldownSeconds` value off the state flow.
 */
@Composable
private fun ResendEmailButton(
    canResend: () -> Boolean,
    resendCooldownSeconds: () -> Int,
    onAction: (ConfirmEmailAction) -> Unit,
) {
    val seconds = resendCooldownSeconds()
    val enabled = canResend()
    val label = if (seconds > 0) {
        stringResource(SharedRes.strings.resend_email_in_seconds.resourceId, seconds)
    } else {
        stringResource(SharedRes.strings.resend_email.resourceId)
    }
    AppTextButton(
        onClick = { onAction(ConfirmEmailAction.OnResend) },
        enabled = enabled,
    ) {
        Text(label)
    }
}

@Composable
private fun ConfirmEmailStaticContent(email: () -> String, modifier: Modifier = Modifier) {
    AuthPanel(
        modifier = modifier,
        accented = true,
        verticalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        AuthHeroImage(
            painter = painterResource(getImageByFileName("ic_mail").drawableResId),
            contentDescription = stringResource(SharedRes.strings.mail_icon.resourceId),
            // `ic_mail` is a multicolor illustration; tinting would flatten it
            // into an unreadable silhouette, so keep its original colours.
            tinted = false,
        )

        val template = stringResource(SharedRes.strings.confirmation_sent_message.resourceId)
        val parts = template.split("%s")

        val annotated = buildAnnotatedString {
            append(parts.first())
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(email()) }
            if (parts.size > 1) append(parts[1])
        }

        Text(
            text = annotated,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ConfirmEmailShimmerCompact() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(spacing.medium),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .shimmer()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .height(20.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .shimmer()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .shimmer()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.5f)
                .height(36.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .shimmer()
        )
    }
}

@Composable
private fun ConfirmEmailShimmerExpanded() {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(spacing.medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer()
            )
            Spacer(Modifier.size(spacing.small))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .height(20.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer()
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.size(spacing.medium))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer()
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .height(36.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer()
            )
        }
    }
}
