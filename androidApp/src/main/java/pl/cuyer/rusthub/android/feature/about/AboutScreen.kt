package pl.cuyer.rusthub.android.feature.about

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.android.gms.oss.licenses.v2.OssLicensesMenuActivity
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppListItem
import pl.cuyer.rusthub.android.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.android.testing.TestTags
import pl.cuyer.rusthub.android.theme.appTopAppBarColors
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.AppInfo
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.EmailSender
import pl.cuyer.rusthub.util.UrlOpener

private const val OSS_LICENSES_TITLE_EXTRA = "title"
private val AboutContentMaxWidth = 720.dp

@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AboutScreen(onNavigateUp: () -> Unit) {
    val urlOpener = koinInject<UrlOpener>()
    val emailSender = koinInject<EmailSender>()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val versionName = remember { AppInfo.versionName }
    val versionCode = remember {
        try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pInfo.versionCode.toLong()
            }
        } catch (e: PackageManager.NameNotFoundException) {
            0L
        }
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier
            .testTag(TestTags.ABOUT_ROOT)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            MediumFlexibleTopAppBar(
                scrollBehavior = scrollBehavior,
                colors = appTopAppBarColors(),
                title = {
                    Text(text = stringResource(SharedRes.strings.about.resourceId))
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateUp,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(
                                SharedRes.strings.navigate_up.resourceId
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
                            painter = painterResource(
                                id = getImageByFileName("rusthub_logo").drawableResId
                            ),
                            contentDescription = stringResource(
                                SharedRes.strings.application_logo.resourceId
                            ),
                            modifier = Modifier.size(72.dp),
                        )
                    },
                    supportingContent = {
                        Text(
                            text = stringResource(
                                SharedRes.strings.app_version_build.resourceId,
                                versionName,
                                versionCode,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                ) {
                    Text(
                        text = stringResource(SharedRes.strings.app_name.resourceId),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
                ) {
                    AboutAction(
                        label = stringResource(SharedRes.strings.website.resourceId),
                        icon = Icons.Default.Public,
                        onClick = { urlOpener.openUrl("https://rusthub.me") },
                    )
                    AboutAction(
                        label = stringResource(SharedRes.strings.report_bug.resourceId),
                        icon = Icons.Default.BugReport,
                        onClick = {
                            emailSender.sendEmail(
                                "rusthubapp@gmail.com",
                                "RustHub - bug report",
                            )
                        },
                    )
                    AboutAction(
                        label = stringResource(SharedRes.strings.suggest_feature.resourceId),
                        icon = Icons.Default.Lightbulb,
                        onClick = {
                            emailSender.sendEmail(
                                "rusthubapp@gmail.com",
                                "RustHub - feature suggestion",
                            )
                        },
                    )
                    val licensesTitle = stringResource(SharedRes.strings.licenses.resourceId)
                    AboutAction(
                        label = stringResource(SharedRes.strings.open_source_licenses.resourceId),
                        icon = Icons.Default.Code,
                        onClick = {
                            if (!openOssLicensesScreen(context, licensesTitle)) {
                                scope.launch {
                                    SnackbarController.sendEvent(
                                        SnackbarEvent(
                                            message = SharedRes.strings.error_oops
                                                .getString(context)
                                        )
                                    )
                                }
                            }
                        },
                    )
                }

                val facepunch = stringResource(SharedRes.strings.facepunch.resourceId)
                Text(
                    text = stringResource(
                        SharedRes.strings.disclaimer_facepunch.resourceId,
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

private fun openOssLicensesScreen(
    context: Context,
    licensesTitle: String
): Boolean {
    startOssLicensesActivity(context, "v2") {
        Intent(context, OssLicensesMenuActivity::class.java)
            .putExtra(OSS_LICENSES_TITLE_EXTRA, licensesTitle)
    }
    return true
}


private inline fun startOssLicensesActivity(
    context: Context,
    activityVariant: String,
    createIntent: () -> Intent
): Boolean {
    return runCatching {
        val intent = createIntent()
        if (intent.resolveActivity(context.packageManager) == null) {
            return false
        }
        context.startActivity(intent)
        true
    }.getOrElse { throwable ->
        CrashReporter.log(
            "Failed to open OSS licenses $activityVariant screen " +
                "(fingerprint=${Build.FINGERPRINT})."
        )
        CrashReporter.recordException(throwable)
        false
    }
}
