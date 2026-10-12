package pl.cuyer.rusthub.ui.feature.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Public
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import pl.cuyer.rusthub.ui.designsystem.appExitUntilCollapsedScrollBehavior
import pl.cuyer.rusthub.ui.util.painterResource
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.about
import pl.cuyer.rusthub.app_name
import pl.cuyer.rusthub.app_version_build
import pl.cuyer.rusthub.application_logo
import pl.cuyer.rusthub.disclaimer_facepunch
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.facepunch
import pl.cuyer.rusthub.licenses
import pl.cuyer.rusthub.navigate_up
import pl.cuyer.rusthub.no_email_app
import pl.cuyer.rusthub.open_source_licenses
import pl.cuyer.rusthub.report_bug
import pl.cuyer.rusthub.rusthub_logo
import pl.cuyer.rusthub.suggest_feature
import pl.cuyer.rusthub.website
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.AppInfo
import pl.cuyer.rusthub.util.EmailSender
import pl.cuyer.rusthub.ui.util.rememberOssLicensesOpener
import pl.cuyer.rusthub.ui.util.ossLicensesAvailable
import pl.cuyer.rusthub.ui.util.platformVersionCode
import pl.cuyer.rusthub.util.UrlOpener

private const val OSS_LICENSES_TITLE_EXTRA = "title"
private val AboutContentMaxWidth = 720.dp

@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AboutScreen(onNavigateUp: () -> Unit) {
    val urlOpener = koinInject<UrlOpener>()
    val emailSender = koinInject<EmailSender>()
    val scope = rememberCoroutineScope()
    val noEmailAppMessage = stringResource(SharedRes.strings.no_email_app)
    val versionName = remember { AppInfo.versionName }
    val versionCode = platformVersionCode()
    val scrollBehavior = appExitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier
            .testTag(TestTags.ABOUT_ROOT)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            AppAdaptiveTopAppBar(
                scrollBehavior = scrollBehavior,
                colors = appTopAppBarColors(),
                title = {
                    Text(text = stringResource(SharedRes.strings.about))
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateUp,
                        // The one back button in the app that was not holding a
                        // 48dp target; every other screen's already does.
                        modifier = Modifier.minimumInteractiveComponentSize(),
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(
                                SharedRes.strings.navigate_up
                            ),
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
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = AboutContentMaxWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(spacing.medium),
                verticalArrangement = Arrangement.spacedBy(spacing.medium),
            ) {
                AppListItem(
                    modifier = Modifier.fillMaxWidth(),
                    colors = AppListItemDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    leadingContent = {
                        Image(
                            painter = painterResource(SharedRes.images.rusthub_logo),
                            contentDescription = stringResource(
                                SharedRes.strings.application_logo
                            ),
                            modifier = Modifier.size(72.dp),
                        )
                    },
                    supportingContent = {
                        Text(
                            text = stringResource(
                                SharedRes.strings.app_version_build,
                                versionName,
                                versionCode,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                ) {
                    Text(
                        text = stringResource(SharedRes.strings.app_name),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                    )
                }

                val errorOops = stringResource(SharedRes.strings.error_oops)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
                ) {
                    AboutAction(
                        label = stringResource(SharedRes.strings.website),
                        icon = Icons.Default.Public,
                        onClick = { urlOpener.openUrl("https://rusthub.me") },
                    )
                    AboutAction(
                        label = stringResource(SharedRes.strings.report_bug),
                        icon = Icons.Default.BugReport,
                        onClick = {
                            scope.launch {
                                val sent = emailSender.sendEmail(
                                    "rusthubapp@gmail.com",
                                    "RustHub - bug report",
                                )
                                if (!sent) {
                                    SnackbarController.sendEvent(
                                        SnackbarEvent(message = errorOops)
                                    )
                                }
                            }
                        },
                    )
                    AboutAction(
                        label = stringResource(SharedRes.strings.suggest_feature),
                        icon = Icons.Default.Lightbulb,
                        onClick = {
                            scope.launch {
                                val sent = emailSender.sendEmail(
                                    "rusthubapp@gmail.com",
                                    "RustHub - feature suggestion",
                                )
                                if (!sent) {
                                    SnackbarController.sendEvent(
                                        SnackbarEvent(message = errorOops)
                                    )
                                }
                            }
                        },
                    )
                    if (ossLicensesAvailable) {
                        val licensesTitle = stringResource(SharedRes.strings.licenses)
                        val openOss = rememberOssLicensesOpener()
                        AboutAction(
                            label = stringResource(SharedRes.strings.open_source_licenses),
                            icon = Icons.Default.Code,
                            onClick = {
                                if (!openOss(licensesTitle)) {
                                    scope.launch {
                                        SnackbarController.sendEvent(
                                            SnackbarEvent(message = errorOops)
                                        )
                                    }
                                }
                            },
                        )
                    }
                }

                val facepunch = stringResource(SharedRes.strings.facepunch)
                Text(
                    text = stringResource(
                        SharedRes.strings.disclaimer_facepunch,
                        facepunch,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xmedium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun AboutAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    AppListItem(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
            )
        },
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Default.ArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        Text(text = label)
    }
}

