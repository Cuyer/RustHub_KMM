@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package pl.cuyer.rusthub.ui.feature.auth

import androidx.compose.ui.backhandler.BackHandler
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
import pl.cuyer.rusthub.ui.designsystem.AppAdaptiveTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import pl.cuyer.rusthub.ui.util.painterResource
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.confirm_your_email
import pl.cuyer.rusthub.confirmation_sent_message
import pl.cuyer.rusthub.confirmed
import pl.cuyer.rusthub.ic_mail
import pl.cuyer.rusthub.mail_icon
import pl.cuyer.rusthub.navigate_up
import pl.cuyer.rusthub.resend_email
import pl.cuyer.rusthub.resend_email_in_seconds
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.designsystem.shimmer
import pl.cuyer.rusthub.ui.util.rememberPlatformActivity
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.presentation.features.auth.confirm.ConfirmEmailAction
import pl.cuyer.rusthub.presentation.features.auth.confirm.ConfirmEmailState
import pl.cuyer.rusthub.ui.util.rememberWindowSizeClass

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
    val activity = rememberPlatformActivity()
    val windowSizeClass = rememberWindowSizeClass()
    // Expanded (840dp), not Medium (600dp): a 411x891dp phone in landscape is
    // ~891dp wide, so `>= Medium` sent every landscape phone down the two-pane
    // branch, where the static pane has no scroll and clipped the headline with
    // no way to reach it. Onboarding, Settings and Subscription already gate on
    // Expanded; these four were the odd ones out.
    val isTabletMode = windowSizeClass.widthSizeClass >= WindowWidthSizeClass.Expanded
    BackHandler {
        onAction(ConfirmEmailAction.OnBack)
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            AppAdaptiveTopAppBar(
                title = {
                    Text(
                        text = stringResource(SharedRes.strings.confirm_your_email),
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
                            contentDescription = stringResource(SharedRes.strings.navigate_up)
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
            ) { Text(stringResource(SharedRes.strings.confirmed)) }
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
        ConfirmEmailStaticContent(
            email,
            // Scrolls like the panel beside it; see CredentialsScreen.
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        )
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
            ) { Text(stringResource(SharedRes.strings.confirmed)) }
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
        stringResource(SharedRes.strings.resend_email_in_seconds, seconds)
    } else {
        stringResource(SharedRes.strings.resend_email)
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
            painter = painterResource(SharedRes.images.ic_mail),
            contentDescription = stringResource(SharedRes.strings.mail_icon),
            // `ic_mail` is a multicolor illustration; tinting would flatten it
            // into an unreadable silhouette, so keep its original colours.
            tinted = false,
        )

        val template = stringResource(SharedRes.strings.confirmation_sent_message)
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
