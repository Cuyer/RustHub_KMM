package pl.cuyer.rusthub.android.feature.about

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowRight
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
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.android.gms.oss.licenses.v2.OssLicensesMenuActivity
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppTextButton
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
                            contentDescription = stringResource(SharedRes.strings.navigate_up.resourceId),
                            tint = contentColorFor(TopAppBarDefaults.topAppBarColors().containerColor)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(spacing.medium),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.medium)
        ) {
            Image(
                painter = painterResource(id = getImageByFileName("rusthub_logo").drawableResId),
                contentDescription = stringResource(SharedRes.strings.application_logo.resourceId),
                modifier = Modifier.size(96.dp)
            )
            Text(
                stringResource(SharedRes.strings.app_name.resourceId),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(
                    SharedRes.strings.app_version_build.resourceId,
                    versionName,
                    versionCode
                ),
                style = MaterialTheme.typography.bodyMedium
            )
            AppTextButton(onClick = { urlOpener.openUrl("https://rusthub.me") }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(SharedRes.strings.website.resourceId))
                    Icon(
                        imageVector = Icons.AutoMirrored.Default.ArrowRight,
                        contentDescription = stringResource(SharedRes.strings.website.resourceId)
                    )
                }
            }
            AppTextButton(onClick = {
                emailSender.sendEmail("rusthubapp@gmail.com", "RustHub - bug report")
            }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(SharedRes.strings.report_bug.resourceId))
                    Icon(
                        imageVector = Icons.AutoMirrored.Default.ArrowRight,
                        contentDescription = stringResource(SharedRes.strings.report_bug_button.resourceId)
                    )
                }
            }
            AppTextButton(onClick = {
                emailSender.sendEmail("rusthubapp@gmail.com", "RustHub - feature suggestion")
            }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(SharedRes.strings.suggest_feature.resourceId))
                    Icon(
                        imageVector = Icons.AutoMirrored.Default.ArrowRight,
                        contentDescription = stringResource(SharedRes.strings.suggest_feature_button.resourceId)
                    )
                }
            }
            val licensesTitle = stringResource(SharedRes.strings.licenses.resourceId)
            AppTextButton(onClick = {
                if (!openOssLicensesScreen(context, licensesTitle)) {
                    scope.launch {
                        SnackbarController.sendEvent(
                            SnackbarEvent(
                                message = SharedRes.strings.error_oops.getString(context)
                            )
                        )
                    }
                }
            }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(SharedRes.strings.open_source_licenses.resourceId))
                    Icon(
                        imageVector = Icons.AutoMirrored.Default.ArrowRight,
                        contentDescription = stringResource(SharedRes.strings.open_source_licenses_button.resourceId)
                    )
                }
            }

            val facepunch = stringResource(SharedRes.strings.facepunch.resourceId)
            Text(
                text = stringResource(SharedRes.strings.disclaimer_facepunch.resourceId, facepunch),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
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
            "Failed to open OSS licenses $activityVariant screen (fingerprint=${Build.FINGERPRINT})."
        )
        CrashReporter.recordException(throwable)
        false
    }
}
