package pl.cuyer.rusthub.ui.feature.electricity

import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.PhoneAndroid
import pl.cuyer.rusthub.electricity_plan_not_synced
import pl.cuyer.rusthub.electricity_plan_over_limit
import pl.cuyer.rusthub.presentation.features.electricity.plans.PlanCloudBadge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumExtendedFloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.pluralStringResource
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.ImmutableList
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.base_tab
import pl.cuyer.rusthub.days_ago
import pl.cuyer.rusthub.electricity_catalog_offline
import pl.cuyer.rusthub.electricity_element_count
import pl.cuyer.rusthub.electricity_empty_body
import pl.cuyer.rusthub.electricity_empty_title
import pl.cuyer.rusthub.electricity_from_link
import pl.cuyer.rusthub.electricity_just_now
import pl.cuyer.rusthub.electricity_new_plan
import pl.cuyer.rusthub.electricity_your_plans
import pl.cuyer.rusthub.hours_ago
import pl.cuyer.rusthub.minutes_ago
import pl.cuyer.rusthub.presentation.features.electricity.plans.CatalogStatus
import pl.cuyer.rusthub.presentation.features.electricity.plans.ElectricityPlansAction
import pl.cuyer.rusthub.presentation.features.electricity.plans.ElectricityPlansState
import pl.cuyer.rusthub.presentation.features.electricity.plans.PlanRowUi
import pl.cuyer.rusthub.retry_action
import pl.cuyer.rusthub.ui.designsystem.AppAdaptiveTopAppBar
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.ListStateMessage
import pl.cuyer.rusthub.ui.designsystem.appExitUntilCollapsedScrollBehavior
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.navigation.AutomationScreen
import pl.cuyer.rusthub.ui.util.automationScreen
import pl.cuyer.rusthub.ui.theme.SettingsIconButton
import pl.cuyer.rusthub.ui.theme.appDetailsContentPadding
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.rememberIsShortWindow
import pl.cuyer.rusthub.weeks_ago

/** Room under the last row for the "New plan" button to float over. */
private val NewPlanButtonClearance = 96.dp

/** Farming's content width, so [BaseHeader] sits in the same place on both segments. */
private val BaseContentMaxWidth = 720.dp

@Composable
private fun Modifier.baseContentWidth(): Modifier = this
    .widthIn(max = BaseContentMaxWidth)
    .fillMaxWidth()
    .padding(horizontal = spacing.medium)

/** Base's Electricity segment: the saved plans, newest change first (spec §5). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ElectricityPlansScreen(
    state: State<ElectricityPlansState>,
    onAction: (ElectricityPlansAction) -> Unit,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = appExitUntilCollapsedScrollBehavior()
    val current = state.value
    val catalogReady = current.catalog == CatalogStatus.READY
    // With no plans the empty state carries the button; without the parts list there is
    // nothing to place, so no button at all.
    val showNewPlanButton = catalogReady && current.plans.isNotEmpty()
    // A store-screenshot run (AutomationScreen) hides the debug menu. One of the editor
    // lands here: an empty list gets the showcase circuit, and the run goes on into it
    // once it is written. Never for a real user.
    val screen = automationScreen()
    val screenshot = screen == AutomationScreen.ELECTRICITY
    val seedDemo = screenshot && catalogReady && current.plansLoaded && current.plans.isEmpty()
    LaunchedEffect(seedDemo) {
        if (seedDemo) onAction(ElectricityPlansAction.SeedDemoPlan)
    }
    val showcase = current.plans.firstOrNull { it.elementCount > 0 }
        ?.takeIf { screenshot && !current.creating }
    LaunchedEffect(showcase?.id) {
        showcase?.let { onAction(ElectricityPlansAction.OpenPlan(it.id)) }
    }
    Scaffold(
        modifier = modifier
            .testTag(TestTags.ELECTRICITY_PLANS_ROOT)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        // Transparent like every other top-level screen, so RustHubBackground shows through.
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            AppAdaptiveTopAppBar(
                scrollBehavior = scrollBehavior,
                colors = appTopAppBarColors(),
                title = { Text(text = stringResource(SharedRes.strings.base_tab)) },
                actions = {
                    // Debug-only menu; kept out of store screenshots.
                    if (current.stressPlanAvailable && screen == null) {
                        StressPlanMenu(
                            enabled = catalogReady,
                            onAdd = { onAction(ElectricityPlansAction.AddStressPlan) },
                        )
                    }
                    SettingsIconButton()
                },
            )
        },
        floatingActionButton = {
            if (showNewPlanButton) {
                NewPlanButton(onClick = { onAction(ElectricityPlansAction.NewPlan) })
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize()
                .testTag(TestTags.ELECTRICITY_PLAN_LIST),
            contentPadding = appDetailsContentPadding(
                bottom = if (showNewPlanButton) NewPlanButtonClearance else spacing.medium,
            ),
            verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "base-header", contentType = "base-header") {
                Box(modifier = Modifier.baseContentWidth()) { header() }
            }
            when {
                // Never flash the empty state before the stored plans arrive.
                !current.plansLoaded -> item(key = "loading", contentType = "loading") {
                    LoadingRow()
                }
                current.plans.isEmpty() -> when (current.catalog) {
                    CatalogStatus.LOADING -> item(key = "loading", contentType = "loading") {
                        LoadingRow()
                    }
                    CatalogStatus.OFFLINE -> item(key = "offline", contentType = "message") {
                        ListStateMessage(
                            icon = "(×_×)",
                            message = stringResource(SharedRes.strings.electricity_catalog_offline),
                            actionLabel = stringResource(SharedRes.strings.retry_action),
                            onAction = { onAction(ElectricityPlansAction.Retry) },
                            modifier = Modifier.padding(top = spacing.large),
                        )
                    }
                    CatalogStatus.READY -> item(key = "empty", contentType = "message") {
                        EmptyPlans(
                            creating = current.creating,
                            onNewPlan = { onAction(ElectricityPlansAction.NewPlan) },
                            modifier = Modifier.baseContentWidth(),
                        )
                    }
                }
                else -> {
                    if (current.catalog == CatalogStatus.OFFLINE) {
                        item(key = "offline", contentType = "notice") {
                            OfflineNotice(
                                onRetry = { onAction(ElectricityPlansAction.Retry) },
                                modifier = Modifier.baseContentWidth(),
                            )
                        }
                    }
                    item(key = "your-plans", contentType = "title") {
                        Text(
                            text = stringResource(SharedRes.strings.electricity_your_plans),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier
                                .baseContentWidth()
                                .padding(top = spacing.small),
                        )
                    }
                    items(
                        items = current.plans,
                        key = { it.id },
                        contentType = { "plan" },
                    ) { plan ->
                        PlanRow(
                            plan = plan,
                            nowMs = rememberNow(current.plans),
                            planLimit = current.planLimit,
                            onClick = { onAction(ElectricityPlansAction.OpenPlan(plan.id)) },
                            modifier = Modifier
                                .animateItem()
                                .baseContentWidth(),
                        )
                    }
                }
            }
        }
    }
}

/** Read once per list change: "5 minutes ago" is as fresh as the list it sits in. */
@Composable
private fun rememberNow(plans: ImmutableList<PlanRowUi>): Long =
    remember(plans) { Clock.System.now().toEpochMilliseconds() }

@Composable
private fun PlanRow(
    plan: PlanRowUi,
    nowMs: Long,
    planLimit: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = pluralStringResource(
        SharedRes.plurals.electricity_element_count,
        plan.elementCount,
        plan.elementCount,
    )
    val parts = buildList {
        add(count)
        add(editedAgo(updatedAtMs = plan.updatedAtMs, nowMs = nowMs))
        if (plan.imported) add(stringResource(SharedRes.strings.electricity_from_link))
        if (plan.cloud == PlanCloudBadge.OVER_LIMIT) {
            add(stringResource(SharedRes.strings.electricity_plan_over_limit, planLimit))
        }
    }
    AppListItem(
        onClick = onClick,
        modifier = modifier.testTag(TestTags.ELECTRICITY_PLAN_ROW),
        leadingContent = {
            Icon(imageVector = Icons.Filled.ElectricBolt, contentDescription = null)
        },
        trailingContent = when (plan.cloud) {
            PlanCloudBadge.NONE -> null
            PlanCloudBadge.NOT_SYNCED -> {
                {
                    Icon(
                        imageVector = Icons.Filled.CloudOff,
                        contentDescription =
                            stringResource(SharedRes.strings.electricity_plan_not_synced),
                    )
                }
            }
            // The supporting line says it in words; the icon only marks the row.
            PlanCloudBadge.OVER_LIMIT -> {
                { Icon(imageVector = Icons.Filled.PhoneAndroid, contentDescription = null) }
            }
        },
        supportingContent = {
            Text(text = parts.joinToString(" · "), maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
    ) {
        Text(text = plan.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** "just now", then the app's "x minutes/hours/days/weeks ago". */
@Composable
private fun editedAgo(updatedAtMs: Long, nowMs: Long): String {
    val elapsed = (nowMs - updatedAtMs).coerceAtLeast(0).milliseconds
    fun count(value: Long) = value.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    return when {
        elapsed < 1.minutes -> stringResource(SharedRes.strings.electricity_just_now)
        elapsed < 1.hours -> count(elapsed.inWholeMinutes).let {
            pluralStringResource(SharedRes.plurals.minutes_ago, it, it)
        }
        elapsed < 1.days -> count(elapsed.inWholeHours).let {
            pluralStringResource(SharedRes.plurals.hours_ago, it, it)
        }
        elapsed < 7.days -> count(elapsed.inWholeDays).let {
            pluralStringResource(SharedRes.plurals.days_ago, it, it)
        }
        else -> count(elapsed.inWholeDays / 7).let {
            pluralStringResource(SharedRes.plurals.weeks_ago, it, it)
        }
    }
}

@Composable
private fun EmptyPlans(
    creating: Boolean,
    onNewPlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(top = spacing.large),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        Text(
            text = stringResource(SharedRes.strings.electricity_empty_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(SharedRes.strings.electricity_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        AppFilledButton(
            onClick = onNewPlan,
            isLoading = creating,
            modifier = Modifier
                .padding(top = spacing.small)
                .testTag(TestTags.ELECTRICITY_NEW_PLAN),
        ) {
            Text(stringResource(SharedRes.strings.electricity_new_plan))
        }
    }
}

/** Plans stay openable while the parts list is out of reach; this says why nothing is new. */
@Composable
private fun OfflineNotice(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        Text(
            text = stringResource(SharedRes.strings.electricity_catalog_offline),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRetry) {
            Text(stringResource(SharedRes.strings.retry_action))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LoadingRow() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(PaddingValues(top = spacing.large)),
        contentAlignment = Alignment.Center,
    ) {
        LoadingIndicator()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NewPlanButton(onClick: () -> Unit) {
    val label = stringResource(SharedRes.strings.electricity_new_plan)
    val icon: @Composable () -> Unit = {
        Icon(imageVector = Icons.Filled.Add, contentDescription = null)
    }
    val modifier = Modifier.testTag(TestTags.ELECTRICITY_NEW_PLAN)
    // The Raids tab's rule: a phone on its side gets the 56 dp button, not the 80 dp one.
    if (rememberIsShortWindow()) {
        ExtendedFloatingActionButton(
            onClick = onClick,
            expanded = true,
            icon = icon,
            text = { Text(label) },
            modifier = modifier,
        )
    } else {
        MediumExtendedFloatingActionButton(
            onClick = onClick,
            expanded = true,
            icon = icon,
            text = { Text(label) },
            modifier = modifier,
        )
    }
}

/** Debug builds only (Ruling 13), so its copy is English. */
@Composable
private fun StressPlanMenu(enabled: Boolean, onAdd: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(imageVector = Icons.Filled.MoreVert, contentDescription = "Debug tools")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Add a 100-element test plan") },
                enabled = enabled,
                onClick = {
                    expanded = false
                    onAdd()
                },
            )
        }
    }
}
