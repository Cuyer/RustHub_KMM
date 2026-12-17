@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package pl.cuyer.rusthub.ui.feature.farming

import pl.cuyer.rusthub.ui.designsystem.AppFigure
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import pl.cuyer.rusthub.ui.designsystem.AppAdaptiveTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.about_minutes
import pl.cuyer.rusthub.add_all
import pl.cuyer.rusthub.add_clone
import pl.cuyer.rusthub.already_best_clone
import pl.cuyer.rusthub.breeding_plan
import pl.cuyer.rusthub.calculate
import pl.cuyer.rusthub.calculating
import pl.cuyer.rusthub.cancel
import pl.cuyer.rusthub.chance_certain
import pl.cuyer.rusthub.chance_retry
import pl.cuyer.rusthub.clear_all
import pl.cuyer.rusthub.decrease_target_amount
import pl.cuyer.rusthub.delete
import pl.cuyer.rusthub.delete_last_gene
import pl.cuyer.rusthub.donors
import pl.cuyer.rusthub.expected_rounds
import pl.cuyer.rusthub.expected_rounds_note
import pl.cuyer.rusthub.farming_calculator
import pl.cuyer.rusthub.gene_legend
import pl.cuyer.rusthub.gene_string_hint
import pl.cuyer.rusthub.gene_string_multi_hint
import pl.cuyer.rusthub.gene_strings_recognised
import pl.cuyer.rusthub.gene_strings_recognised_with_rejects
import pl.cuyer.rusthub.generation_number
import pl.cuyer.rusthub.increase_target_amount
import pl.cuyer.rusthub.invalid_gene_string
import pl.cuyer.rusthub.multiplier_format
import pl.cuyer.rusthub.my_clones
import pl.cuyer.rusthub.no_clones_yet
import pl.cuyer.rusthub.percentage_format
import pl.cuyer.rusthub.planter_centre_any_note
import pl.cuyer.rusthub.planter_centre_note
import pl.cuyer.rusthub.planter_corners_note
import pl.cuyer.rusthub.planter_edges_note
import pl.cuyer.rusthub.planter_hint
import pl.cuyer.rusthub.planter_stagger_note
import pl.cuyer.rusthub.planting_order_note
import pl.cuyer.rusthub.quantity
import pl.cuyer.rusthub.result
import pl.cuyer.rusthub.save
import pl.cuyer.rusthub.success_chance
import pl.cuyer.rusthub.target
import pl.cuyer.rusthub.target_any_good_genes
import pl.cuyer.rusthub.target_cold_biome
import pl.cuyer.rusthub.target_max_growth
import pl.cuyer.rusthub.target_max_yield
import pl.cuyer.rusthub.target_missed_all_good
import pl.cuyer.rusthub.target_missed_composition
import pl.cuyer.rusthub.target_short_by
import pl.cuyer.rusthub.target_temperate
import pl.cuyer.rusthub.target_unreachable_missing_genes
import pl.cuyer.rusthub.ui.designsystem.AppExpandableContent
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.AppSegment
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.designsystem.AppTextField
import pl.cuyer.rusthub.ui.designsystem.FarmingSectionCard
import pl.cuyer.rusthub.ui.designsystem.FarmingSectionCardDefaults
import pl.cuyer.rusthub.ui.designsystem.GeneChip
import pl.cuyer.rusthub.ui.designsystem.GeneStringRow
import pl.cuyer.rusthub.ui.designsystem.PlanterGrid
import pl.cuyer.rusthub.ui.designsystem.PredictedGenomeRow
import pl.cuyer.rusthub.ui.designsystem.SegmentGap
import pl.cuyer.rusthub.ui.designsystem.appExitUntilCollapsedScrollBehavior
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.designsystem.segmentPosition
import pl.cuyer.rusthub.ui.designsystem.shimmer
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.labelAccentColor
import pl.cuyer.rusthub.ui.theme.SettingsIconButton
import pl.cuyer.rusthub.ui.theme.appDetailsContentPadding
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.data.farming.SolverProgress
import pl.cuyer.rusthub.domain.model.farming.BreedingPlan
import pl.cuyer.rusthub.domain.model.farming.BreedingStep
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneTarget
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.model.farming.ParsedGeneStrings
import pl.cuyer.rusthub.presentation.features.farming.FarmingAction
import pl.cuyer.rusthub.presentation.features.farming.FarmingState
import kotlin.math.roundToInt
import pl.cuyer.rusthub.ui.util.format1
import pl.cuyer.rusthub.ui.util.prefersReducedMotion
import pl.cuyer.rusthub.ui.navigation.AutomationScreen
import pl.cuyer.rusthub.ui.util.automationScreen

private val SectionAccentWidth = 3.dp

/** Height of one gene row, so the solving panel does not jump when the first result lands. */
private val GeneRowHeight = 40.dp

private const val CloneShimmerRows = 3

/**
 * Punctuation for the shortfall line, e.g. `1×G, 2×H`.
 *
 * Not localized on purpose: gene letters are game identifiers, and `×` between a
 * count and a letter reads the same in every language this ships in. A format
 * string per locale would only invite one of them to translate the `G`.
 */
private const val MULTIPLY_SIGN = "×"
private const val SHORTFALL_SEPARATOR = ", "

/** Matches the cap the server and item lists use, so the app widens as one thing. */
private val SinglePaneContentMaxWidth = 720.dp

/**
 * How wide a row of this screen is allowed to get.
 *
 * Everything here is one column of form controls, and a gene row is six letters
 * wide no matter the display. Left to fill a tablet each of those letters sits
 * alone in a 330dp button and every label ends up a screen away from the control
 * it names, so the column stops widening and centres instead.
 */
@Composable
private fun Modifier.farmingContentWidth(): Modifier = this
    .widthIn(max = SinglePaneContentMaxWidth)
    .fillMaxWidth()
    .padding(horizontal = spacing.medium)

@Composable
fun FarmingScreen(
    state: State<FarmingState>,
    onAction: (FarmingAction) -> Unit,
    modifier: Modifier = Modifier,
    // Inside Base the bar says "Base" and Base's switch leads the column; alone, neither.
    title: String = stringResource(SharedRes.strings.farming_calculator),
    header: (@Composable () -> Unit)? = null,
) {
    val scrollBehavior = appExitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier
            .testTag(TestTags.FARMING_ROOT)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        // Transparent like every other top-level screen: the default `background`
        // colour painted an opaque slab here, so RustHubBackground's gradient
        // visibly stopped at this tab.
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            AppAdaptiveTopAppBar(
                scrollBehavior = scrollBehavior,
                colors = appTopAppBarColors(),
                title = { Text(text = title) },
                actions = { SettingsIconButton() },
            )
        }
    ) { innerPadding ->
        val current = state.value
        // A store-screenshot run of farming (AutomationScreen) opens on a clone library
        // and its plan, written by the view model (SeedDemoClones), and frames the plan:
        // its card, the list's last item, is followed to the top while it grows in.
        // Never in normal use.
        val screenshot = automationScreen() == AutomationScreen.FARMING
        val seedDemo = screenshot && !current.isLoading && current.plan == null
        LaunchedEffect(seedDemo) { if (seedDemo) onAction(FarmingAction.SeedDemoClones) }
        val listState = rememberLazyListState()
        val framePlan = screenshot && current.plan != null
        LaunchedEffect(framePlan) {
            if (!framePlan) return@LaunchedEffect
            // Not before the list's first measure: until then it has no items.
            snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > 0 }
            // Frame by frame, so the plan is in place before the driver sees it.
            var settled = 0
            while (true) {
                listState.scrollToItem(listState.layoutInfo.totalItemsCount - 1)
                withFrameNanos { }
                val size = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.size ?: 0
                if (size > 0 && size == settled) break
                settled = size
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize()
                .testTag(TestTags.FARMING_CLONE_LIST),
            contentPadding = appDetailsContentPadding(),
            verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (header != null) {
                item(key = "base-header", contentType = "base-header") {
                    Box(modifier = Modifier.farmingContentWidth()) { header() }
                }
            }
            item(key = "gene-entry", contentType = "gene-entry") {
                GeneEntrySection(
                    draft = current.draft,
                    canEnterGene = current.canEnterGene,
                    canBackspace = current.canBackspace,
                    rawInput = current.rawInput,
                    input = current.input,
                    canAddInput = current.canAddInput,
                    inputHoldsList = current.inputHoldsList,
                    inputError = current.inputError,
                    onAction = onAction,
                    modifier = Modifier.farmingContentWidth(),
                )
            }

            item(key = "clones-header", contentType = "header") {
                FarmingSectionHeader(
                    title = stringResource(SharedRes.strings.my_clones),
                    modifier = Modifier.farmingContentWidth(),
                    action = {
                        if (current.clones.isNotEmpty()) {
                            AppTextButton(
                                onClick = { onAction(FarmingAction.OnClearAllClones) },
                            ) {
                                Text(stringResource(SharedRes.strings.clear_all))
                            }
                        }
                    },
                )
            }
            when {
                current.isLoading -> items(
                    count = CloneShimmerRows,
                    key = { index -> "clone-shimmer-$index" },
                    contentType = { "shimmer" },
                ) {
                    CloneRowShimmer(
                        modifier = Modifier
                            .animateItem()
                            .farmingContentWidth(),
                    )
                }

                current.clones.isEmpty() -> item(key = "clones-empty", contentType = "empty") {
                    Text(
                        text = stringResource(SharedRes.strings.no_clones_yet),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .animateItem()
                            .farmingContentWidth(),
                    )
                }

                else -> items(
                    items = current.clones,
                    key = { clone -> clone.id },
                    contentType = { "clone" },
                ) { clone ->
                    CloneRow(
                        clone = clone,
                        onQuantityChange = { quantity ->
                            onAction(FarmingAction.OnQuantityChange(clone.id, quantity))
                        },
                        onGeneCycle = { slot ->
                            onAction(FarmingAction.OnCloneGeneCycle(clone.id, slot))
                        },
                        onDismiss = { onAction(FarmingAction.OnDeleteClone(clone.id)) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }

            item(key = "target", contentType = "target") {
                TargetSection(
                    target = current.target,
                    onAction = onAction,
                    modifier = Modifier.farmingContentWidth(),
                )
            }

            // Said before the solve, not after it. The library and the target
            // are both known the moment either changes, so whether a gene is
            // missing is answerable without searching — and the answer is not
            // "try harder" but "go find that plant", which is worth knowing
            // before waiting on a calculation that cannot succeed.
            item(key = "missing-genes", contentType = "missing-genes") {
                AnimatedVisibility(
                    visible = current.showsMissingGenes,
                    modifier = Modifier.farmingContentWidth(),
                ) {
                    MissingGenesNotice(missingGenes = current.missingGenes)
                }
            }

            item(key = "calculate", contentType = "calculate") {
                val solveTransition = defaultFadeTransition()
                AnimatedContent(
                    targetState = current.isSolving,
                    modifier = Modifier.farmingContentWidth(),
                    transitionSpec = { solveTransition },
                    label = "FarmingSolveTransition",
                ) { solving ->
                    if (solving) {
                        SolvingPanel(
                            progress = state.value.progress,
                            onCancel = { onAction(FarmingAction.OnCancelCalculation) },
                        )
                    } else {
                        AppFilledButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onAction(FarmingAction.OnCalculate) },
                            enabled = current.canCalculate,
                        ) {
                            Text(stringResource(SharedRes.strings.calculate))
                        }
                    }
                }
            }

            item(key = "plan", contentType = "plan") {
                val plan = current.plan
                // Hold on to the last plan so the collapse animation has something to
                // draw after the view model clears it on the next solve.
                var revealed by remember { mutableStateOf<BreedingPlan?>(null) }
                LaunchedEffect(plan) { if (plan != null) revealed = plan }
                AppExpandableContent(
                    expanded = plan != null,
                    modifier = Modifier.farmingContentWidth(),
                ) {
                    revealed?.let {
                        BreedingPlanCard(
                            plan = it,
                            missingGenes = current.missingGenes,
                            onAction = onAction,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneEntrySection(
    draft: ImmutableList<Gene?>,
    canEnterGene: Boolean,
    canBackspace: Boolean,
    rawInput: String,
    input: ParsedGeneStrings,
    canAddInput: Boolean,
    inputHoldsList: Boolean,
    inputError: Boolean,
    onAction: (FarmingAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    FarmingSectionCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(SharedRes.strings.add_clone),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
        // Scrolled rather than shared out, exactly like GeneStringRow: six
        // 48dp chips and their gaps want 308dp and a 360dp phone leaves 296dp
        // here, and `weight(1f)` could not shrink them to fit — a clickable
        // Surface carries minimumInteractiveComponentSize, which reports
        // max(width, 48.dp) without coercing back into the incoming
        // constraints, so the chips took their 48dp and overflowed the row
        // instead. A draft is one genome, so it stays on one line.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
        ) {
            draft.forEachIndexed { slot, gene ->
                GeneChip(
                    gene = gene,
                    selected = gene != null,
                    // Clearing a slot, not cycling it: the pad below is how a
                    // gene is chosen, so a tap here only takes one back.
                    onClick = { onAction(FarmingAction.OnDraftSlotChange(slot, null)) },
                )
            }
        }
        GeneKeypad(
            enabled = canEnterGene,
            canBackspace = canBackspace,
            onAction = onAction,
        )
        Text(
            text = stringResource(SharedRes.strings.gene_legend),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // No Clear and no Add here: the sixth key press adds the clone, and
        // backspace takes one back. A button pair would only ever repeat what
        // the pad above it already does.
        RawGeneInput(
            rawInput = rawInput,
            input = input,
            canAdd = canAddInput,
            holdsList = inputHoldsList,
            inputError = inputError,
            onAction = onAction,
        )
    }
}

@Composable
private fun RawGeneInput(
    rawInput: String,
    input: ParsedGeneStrings,
    canAdd: Boolean,
    holdsList: Boolean,
    inputError: Boolean,
    onAction: (FarmingAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val inputState = rememberSyncedTextFieldState(rawInput)
    val currentOnAction by rememberUpdatedState(onAction)
    LaunchedEffect(inputState) {
        snapshotFlow { inputState.text.toString() }
            .collect { currentOnAction(FarmingAction.OnRawInputChange(it)) }
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
    ) {
        AppTextField(
            modifier = Modifier.fillMaxWidth(),
            textFieldState = inputState,
            labelText = stringResource(SharedRes.strings.gene_string_hint),
            placeholderText = "",
            keyboardType = KeyboardType.Text,
            // Gene letters are upper-case everywhere else in the app, so the
            // keyboard opens in caps. The parser lower-cases anyway; this is so
            // what is typed matches what the chips and the plan show.
            capitalization = KeyboardCapitalization.Characters,
            imeAction = ImeAction.Send,
            // The same action the button below runs, so the keyboard's send key
            // is a shortcut for it rather than a second way in: it commits every
            // gene string in the field, and on a malformed one reports why
            // nothing was added.
            onSubmit = { onAction(FarmingAction.OnAddRawInput) },
            isError = inputError,
            errorText = stringResource(SharedRes.strings.invalid_gene_string),
            supportingText = input.supportingText(),
        )
        // The field never adds on its own — a list is only finished when the
        // player says so, and adding at six letters made one impossible to type.
        // No Clear beside it: the field's own icon already empties it.
        AnimatedVisibility(visible = rawInput.isNotBlank()) {
            AppFilledButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onAction(FarmingAction.OnAddRawInput) },
                enabled = canAdd,
            ) {
                Text(
                    stringResource(
                        if (holdsList) {
                            SharedRes.strings.add_all
                        } else {
                            SharedRes.strings.add_clone
                        }
                    )
                )
            }
        }
    }
}

/**
 * How many gene strings the field found, once there is a count worth showing.
 *
 * One recognised string and nothing rejected is just a gene string being typed,
 * and "1 gene strings recognised" is worse than the hint it would replace.
 */
@Composable
private fun ParsedGeneStrings.supportingText(): String? = when {
    genomes.size <= 1 && rejected.isEmpty() ->
        stringResource(SharedRes.strings.gene_string_multi_hint)

    rejected.isNotEmpty() -> stringResource(
        SharedRes.strings.gene_strings_recognised_with_rejects,
        genomes.size,
        rejected.size,
    )

    else -> stringResource(
        SharedRes.strings.gene_strings_recognised,
        genomes.size,
    )
}

@Composable
private fun CloneRow(
    clone: CloneEntry,
    onQuantityChange: (Int) -> Unit,
    onGeneCycle: (slot: Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dismissState = rememberSwipeToDismissBoxState()
    // A row that comes back — undo after a delete — returns under the same list
    // key, so the lazy list hands it the dismiss state saved before it left:
    // fully swiped. The entry really is restored, but it renders as an empty
    // strip over the red delete background, which reads as "undo did nothing".
    LaunchedEffect(clone.id) {
        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }
    val deleteLabel = stringResource(SharedRes.strings.delete)
    SwipeToDismissBox(
        modifier = modifier
            .farmingContentWidth()
            .clip(FarmingSectionCardDefaults.shape)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(deleteLabel) {
                        onDismiss()
                        true
                    }
                )
            },
        state = dismissState,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.error),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = deleteLabel,
                    tint = MaterialTheme.colorScheme.onError,
                    modifier = Modifier.padding(end = spacing.medium),
                )
            }
        },
        onDismiss = {
            if (it == SwipeToDismissBoxValue.EndToStart) {
                onDismiss()
            }
        },
        enableDismissFromStartToEnd = false,
        content = {
            AppListItem(
                // Opaque backing so the swipe layer underneath never shows through
                // the list item's own corners.
                //
                // Painted in the list item's *own* container tone rather than the
                // step below it the backing used to use. The row is clipped to the
                // 10dp section radius while `AppListItemDefaults.shapes()` still
                // rounds the item itself at 2dp, so the crescent between the two is
                // now 8dp of backing where it used to be a hairline — wide enough
                // for a second tone to read as a corner artefact.
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                supportingContent = {
                    Row(
                        // ListItem puts nothing between its headline and its
                        // supporting slot — the gap you normally see there is
                        // line spacing, which two 48dp controls do not have. So
                        // the stepper starts exactly where the gene chips end
                        // unless the row asks for the gap itself.
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = spacing.xxmedium),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(SharedRes.strings.quantity),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        CountStepper(
                            count = clone.quantity,
                            onCountChange = onQuantityChange,
                            min = 1,
                            max = CloneEntry.MAX_QUANTITY,
                        )
                    }
                },
            ) {
                GeneStringRow(
                    genome = clone.genome,
                    modifier = Modifier.fillMaxWidth(),
                    // Same tap-to-cycle gesture as the draft row, so a mistyped
                    // gene is corrected in place instead of delete-and-retype.
                    onGeneClick = { slot, _ -> onGeneCycle(slot) },
                )
            }
        }
    )
}

@Composable
private fun CloneRowShimmer(modifier: Modifier = Modifier) {
    AppListItem(
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        // Clipped and backed exactly as [CloneRow] is, so the skeleton wears the
        // silhouette of the row that replaces it instead of a squarer stand-in
        // that visibly changes shape the moment the library loads.
        modifier = modifier
            .fillMaxWidth()
            .clip(FarmingSectionCardDefaults.shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(GeneRowHeight)
                .clip(MaterialTheme.shapes.extraSmall)
                .shimmer()
                .clearAndSetSemantics { },
        )
    }
}

@Composable
private fun TargetSection(
    target: GeneTarget,
    onAction: (FarmingAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
    ) {
        FarmingSectionHeader(title = stringResource(SharedRes.strings.target))
        // The presets and the per-gene counters are one control between them — a
        // preset writes the counters, and editing a counter is how a preset stops
        // applying — so they share a container. Left loose on the page this was
        // the only one of the screen's three input blocks without one, which read
        // as the target being page furniture rather than something to set.
        FarmingSectionCard(modifier = Modifier.fillMaxWidth()) {
            // Connected button group, scrolled rather than squeezed: preset names are
            // full words and truncating them would hide which biome a preset is for.
            Row(
                // The group is what makes each preset "2 of 4" rather than a lone radio
                // button of unknown provenance; `selected` below is what makes it say
                // "selected" instead of the checkbox "checked" the ToggleButton implies.
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(SegmentGap),
            ) {
                GeneTarget.presets.forEachIndexed { index, preset ->
                    val isSelected = target == preset
                    // Through [AppSegment] rather than a hand-rolled ToggleButton.
                    // These four were the app's last connected group still on
                    // Material's own `connected*ButtonShapes()`, which fully round
                    // the outer ends and morph the checked segment to a pill — the
                    // one thing Theme.kt asks the app not to do, and which made
                    // these the only pill-shaped control in RustHub. The shared
                    // helper also carries the SegmentTick haptic the presets had
                    // no way to get, so the group is now felt as well as seen.
                    AppSegment(
                        checked = isSelected,
                        onClick = { onAction(FarmingAction.OnTargetPreset(preset)) },
                        position = segmentPosition(index, GeneTarget.presets.size),
                        // [AppSegment] supplies the radio role; `selected` stays a
                        // call-site concern because the helper cannot know whether
                        // a given row is a radio group or a multi-select.
                        modifier = Modifier.semantics { selected = isSelected },
                    ) {
                        Text(text = targetPresetLabel(preset))
                    }
                }
            }
            Gene.beneficial.forEach { gene ->
                val count = target.countOf(gene)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GeneChip(gene = gene)
                    Spacer(modifier = Modifier.weight(1f))
                    CountStepper(
                        count = count,
                        onCountChange = {
                            onAction(FarmingAction.OnTargetCountChange(gene, it))
                        },
                        // The other two counts are what this gene has left to grow into.
                        max = Gene.SLOTS - (target.total - count),
                    )
                }
            }
        }
    }
}

@Composable
private fun SolvingPanel(
    progress: SolverProgress?,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FarmingSectionCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The bar below is the only sign a solve is running, and it is silent.
            // Polite so the generation counter is spoken between other output
            // rather than cutting across it every time it ticks.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Text(
                    text = stringResource(SharedRes.strings.calculating),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                progress?.let {
                    // Tabular. This is the one number on the screen that changes
                    // while nobody is touching it, and in proportional digits the
                    // line shifted sideways on every generation.
                    AppFigure(
                        text = stringResource(
                            SharedRes.strings.generation_number,
                            it.generation,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            AppTextButton(onClick = onCancel) {
                Text(stringResource(SharedRes.strings.cancel))
            }
        }
        SolveProgressBar()
        val bestTransition = bestSoFarTransition()
        AnimatedContent(
            targetState = progress?.bestSoFar,
            modifier = Modifier.fillMaxWidth(),
            transitionSpec = { bestTransition },
            label = "FarmingBestSoFar",
        ) { best ->
            if (best == null) {
                Spacer(modifier = Modifier.height(GeneRowHeight))
            } else {
                PredictedGenomeRow(predicted = best, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * The bar that says a solve is long.
 *
 * Replaces the 24dp `LoadingIndicator` glyph this panel used to show. The app's
 * loading language (see [pl.cuyer.rusthub.ui.designsystem.AppBlockingLoadingOverlay])
 * reserves that glyph for "brief waits such as details, append, and button
 * work", and a hard solve is the opposite of brief: three generations of branch
 * and bound over tens of millions of nodes. A full-width indicator is what tells
 * "this will take a moment" apart from "this is about to blink".
 *
 * Indeterminate on purpose, even though the search is bounded — the solver caps
 * at `CrossbreedSolver.DEFAULT_MAX_GENERATIONS`, so `generation / 3` would draw.
 * But the generations are nothing like equal: generation 1 is one branch and
 * roughly 4% of a hard solve, generations 2 and 3 are eight searches apiece. A
 * determinate bar would therefore sit a third full with almost all the work
 * still ahead, and a progress bar that lies is worse than one that only reports
 * that something is running.
 *
 * The wave flattens for a reader who asked the OS for less motion — the same
 * amplitude channel `ForceWipeCycleRail` uses on the server screen.
 */
@Composable
private fun SolveProgressBar(modifier: Modifier = Modifier) {
    val reduceMotion = prefersReducedMotion()
    LinearWavyProgressIndicator(
        modifier = modifier
            .fillMaxWidth()
            // The live region above already announces "Calculating" and which
            // generation is running, so a progress node here would only say the
            // same thing a second time.
            .clearAndSetSemantics { },
        amplitude = if (reduceMotion) 0f else 1f,
    )
}

@Composable
private fun BreedingPlanCard(
    plan: BreedingPlan,
    missingGenes: ImmutableList<Gene>,
    onAction: (FarmingAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().testTag(TestTags.FARMING_PLAN),
        verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
    ) {
        FarmingSectionHeader(title = stringResource(SharedRes.strings.breeding_plan))
        if (!plan.reachesTarget) {
            TargetMissedBanner(
                target = plan.target,
                achieved = plan.finalGenome,
                missingGenes = missingGenes,
            )
        }
        // A plan with no steps means the library already holds the best genome
        // reachable, so there is nothing to breed — say that rather than leaving
        // an empty space where the generations would be.
        if (plan.steps.isEmpty()) {
            Text(
                text = stringResource(SharedRes.strings.already_best_clone),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PlanSummary(plan = plan, onSave = { onAction(FarmingAction.OnSavePlanResult) })
        plan.steps.forEach { step ->
            key(step.index) { PlanStepCard(step = step) }
        }
    }
}

/**
 * The solver always returns its closest reachable genome, so a plan can be complete and
 * still miss the requested composition. Showing both side by side keeps that difference
 * from being read as "the target is done".
 */
/**
 * The target asks for a gene no clone carries, said before anything is solved.
 *
 * Crossbreeding redistributes the genes the donors already hold and never mints
 * a new one, so this is decidable from the library alone — no search needed, and
 * no search can change the answer. What it asks of the player is to go and find
 * that plant, which is the one thing a calculation cannot help with.
 */
@Composable
private fun MissingGenesNotice(
    missingGenes: ImmutableList<Gene>,
    modifier: Modifier = Modifier,
) {
    FarmingSectionCard(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = Icons.Default.Warning, contentDescription = null)
            Text(
                text = stringResource(
                    SharedRes.strings.target_unreachable_missing_genes,
                    missingGenes.joinToString(", ") { it.symbol.toString() },
                ),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun TargetMissedBanner(
    target: GeneTarget,
    achieved: Genome?,
    missingGenes: ImmutableList<Gene>,
    modifier: Modifier = Modifier,
) {
    FarmingSectionCard(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = Icons.Default.Warning, contentDescription = null)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
            ) {
                LabelledValue(
                    label = stringResource(SharedRes.strings.target),
                    // A target of no genes at all is still a target — "anything,
                    // as long as none of it is W or X" — but its composition
                    // spells out to nothing, so the row would print a label and
                    // a blank and read as the app having lost the target.
                    value = if (target.isUnconstrained) {
                        stringResource(SharedRes.strings.target_any_good_genes)
                    } else {
                        target.symbols
                    },
                )
                // Sorted, not as it came out of the planter. The target is a
                // composition and the comparison is on counts, so printing the
                // result in slot order puts `YYGYGG` under `GGGGYY` and asks the
                // player to spot a one-gene difference through a shuffle. They
                // read it as the app caring about order, which it does not.
                achieved?.let {
                    LabelledValue(
                        label = stringResource(SharedRes.strings.result),
                        value = it.sortedSymbols,
                    )
                }
                // And say outright which gene is short, because two gene strings
                // and a warning triangle otherwise report that something went
                // wrong without saying what.
                val shortfall = achieved?.let { target.shortfallFrom(it) }.orEmpty()
                if (shortfall.isNotEmpty()) {
                    LabelledValue(
                        label = stringResource(SharedRes.strings.target_short_by),
                        value = shortfall.joinToString(SHORTFALL_SEPARATOR) { (gene, count) ->
                            "$count${MULTIPLY_SIGN}${gene.symbol}"
                        },
                    )
                }
                // Only the composition case is explained here: when a gene is
                // missing outright, [MissingGenesNotice] is already on screen
                // above the Calculate button saying so, and it stays there for
                // exactly as long as this banner does.
                if (missingGenes.isEmpty()) {
                    Text(
                        // A target asking for no gene in particular cannot be
                        // missed on its composition — it is missed on the W/X
                        // that every reachable genome still carries, and telling
                        // the player "only how many of each gene" when they
                        // asked for none of each explains the wrong thing.
                        text = stringResource(
                            if (target.isUnconstrained) {
                                SharedRes.strings.target_missed_all_good
                            } else {
                                SharedRes.strings.target_missed_composition
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = spacing.xxsmall),
                    )
                }
            }
        }
    }
}

/**
 * What the plan gets you, and how long it takes — the one thing on the result
 * that should be read first.
 *
 * Kept a deliberate step above the [PlanStepCard]s below it, in tone and in
 * radius. The two used to share `surfaceContainer`, the same radius and the same
 * padding, so the answer sat in a box indistinguishable from step three of the
 * instructions — and because the steps head themselves with an emphasized title
 * while this card led with a `bodySmall` label, the instructions were actually
 * the louder half of the result.
 */
@Composable
private fun PlanSummary(
    plan: BreedingPlan,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FarmingSectionCard(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = FarmingSectionCardDefaults.headlineShape,
    ) {
        Text(
            text = stringResource(SharedRes.strings.result),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val finalGenome = plan.finalGenome
        if (finalGenome != null) {
            GeneStringRow(genome = finalGenome, modifier = Modifier.fillMaxWidth())
        } else {
            PredictedGenomeRow(
                predicted = plan.finalOutcome,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (plan.expectedRounds.isFinite()) {
            PlanCostFigure(
                rounds = plan.expectedRounds.format1(),
                minutes = plan.expectedMinutes,
            )
            // "1.4 rounds" is not a thing you can plant. Saying it is an
            // average over retries is what makes the fraction make sense.
            PlanNote(stringResource(SharedRes.strings.expected_rounds_note))
        }
        if (finalGenome != null) {
            AppTextButton(
                modifier = Modifier.align(Alignment.End),
                onClick = onSave,
            ) {
                Text(stringResource(SharedRes.strings.save))
            }
        }
    }
}

/**
 * Minimum width of the stepper's value plate, so single and double digits do
 * not change the control's width as the count crosses ten.
 */
private val StepperValueMinWidth = 40.dp

/**
 * Drawn height of every segment of the stepper — both icon buttons and the
 * value plate between them.
 *
 * 48dp because that is the minimum touch target an icon button reserves for
 * itself anyway: anything smaller is a height the buttons refuse to shrink to,
 * so they overflow whatever box is pinned around them. Matches
 * `StepperSegmentHeight` on the item-details stepper and [GeneChipMinSize] on
 * the chips this sits under.
 */
private val StepperSegmentHeight = 48.dp

/**
 * The cost of the whole plan, as a metric tile rather than a row.
 *
 * [LabelledValue] gave this exactly the weight of "Donors ×4" three cards
 * further down, so "how long does this take" read as one detail among a dozen
 * — while being the second half of the question the screen exists to answer.
 * Label above, figure below is the shape
 * [pl.cuyer.rusthub.ui.designsystem.AppMetricCell] already uses everywhere else
 * in the app, including the label-before-value reading order a screen reader
 * needs; merging the descendants keeps the number and the stat it belongs to as
 * one TalkBack stop rather than three.
 *
 * Both numbers are tabular. They sit one line apart, and a fraction and an
 * integer in proportional digits read as a misalignment rather than two facts.
 */
@Composable
private fun PlanCostFigure(rounds: String, minutes: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
    ) {
        Text(
            text = stringResource(SharedRes.strings.expected_rounds),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AppFigure(text = rounds)
        AppFigure(
            text = stringResource(SharedRes.strings.about_minutes, minutes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlanStepCard(step: BreedingStep, modifier: Modifier = Modifier) {
    // Left on the plain section tone and radius while [PlanSummary] steps above
    // both: the steps are the detail behind the outcome, and reading as its
    // equal is what made the result flat.
    FarmingSectionCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(
                SharedRes.strings.generation_number,
                step.index + 1,
            ),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
        PlanNote(stringResource(SharedRes.strings.planter_hint))
        // Centred rather than stretched: the grid holds itself to a readable
        // width, and left-aligning it in a wide card reads as a broken row.
        PlanterGrid(step = step, modifier = Modifier.align(Alignment.CenterHorizontally))
        // Two opposite things to say, and saying the wrong one is worse than
        // saying nothing. Where the middle plant is a choice it keeps every
        // slot the donors cannot outweigh, so a different one there is a
        // different result. Where it is not, the donors outweigh anything it
        // could hold and insisting on a named clone would cost the player
        // their best one for nothing.
        PlanNote(
            stringResource(
                if (step.centre != null) {
                    SharedRes.strings.planter_centre_note
                } else {
                    SharedRes.strings.planter_centre_any_note
                }
            )
        )
        // Every plant crossbreeds when *it* reaches the stage, reading its
        // neighbours' genes as they are at that moment. A donor that got
        // there first passes on what it turned into, not what was planted —
        // which is a silently wrong round, so the fix is said up front.
        PlanNote(stringResource(SharedRes.strings.planter_stagger_note))
        // Ties are settled by which gene reaches the winning weight first,
        // not by a roll, so the order is a lever. Shown only when it settles
        // every tie — a partial order is a different certainty rather than a
        // better gamble, and can land further from the target than the odds
        // below. See PlantingOrder.
        if (step.plantingOrder?.isWorthShowing == true) {
            PlanNote(stringResource(SharedRes.strings.planting_order_note))
        }
        // The layout is load-bearing, not decoration: the plan costs each
        // step assuming its donors survive to be used again, which only
        // holds while they sit in the corners and touch nothing but the
        // middle. Past four donors that is impossible, so say it.
        PlanNote(
            stringResource(
                if (step.crowdedDonors > 0) {
                    SharedRes.strings.planter_edges_note
                } else {
                    SharedRes.strings.planter_corners_note
                }
            )
        )
        LabelledValue(
            label = stringResource(SharedRes.strings.donors),
            value = stringResource(
                SharedRes.strings.multiplier_format,
                step.donorCount,
            ),
        )
        LabelledValue(
            label = stringResource(SharedRes.strings.success_chance),
            value = stringResource(
                SharedRes.strings.percentage_format,
                (step.successProbability * 100).roundToInt(),
            ),
        )
        // A bare percentage does not say what happens when it misses, and
        // "replant the middle one" is the whole answer.
        // Keyed off the probability rather than `isDeterministic`, which is
        // false for a step holding an unchanged `?` slot even when nothing
        // about it is a gamble — that would show 100% and offer a retry.
        PlanNote(
            stringResource(
                if (step.isCertain) {
                    SharedRes.strings.chance_certain
                } else {
                    SharedRes.strings.chance_retry
                }
            )
        )
        Text(
            text = stringResource(SharedRes.strings.result),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val result = step.result
        if (result != null) {
            GeneStringRow(genome = result, modifier = Modifier.fillMaxWidth())
        } else {
            PredictedGenomeRow(predicted = step.outcome, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun CountStepper(
    count: Int,
    onCountChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    min: Int = 0,
    max: Int = Gene.SLOTS,
) {
    // One connected control, matching the raid and recycling steppers. Two
    // loose icon buttons with the number floating between them read as three
    // unrelated things; the group's shapes say they belong together.
    val leadingShapes = ButtonGroupDefaults.connectedLeadingButtonShapes()
    val middleShapes = ButtonGroupDefaults.connectedMiddleButtonShapes()
    val trailingShapes = ButtonGroupDefaults.connectedTrailingButtonShapes()
    // Every segment is sized to [StepperSegmentHeight] individually rather than
    // the row being pinned and the plate told to fill it. An icon button
    // reserves a 48dp touch target whatever height the row offers, so a row
    // measured any shorter is a row its buttons paint outside of — and a row
    // measured at IntrinsicSize.Min is 48dp of reserved target while the
    // buttons still *draw* their 40dp container inside it, leaving the plate
    // 8dp taller than the buttons it is connected to and 4dp of that spilling
    // upwards into the gene chips on the clone row.
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalIconButton(
            modifier = Modifier.size(StepperSegmentHeight),
            enabled = count > min,
            // The group's shapes describe a toggle button; an icon button only
            // morphs between resting and pressed, so the checked shape drops.
            shapes = IconButtonDefaults.shapes(
                shape = leadingShapes.shape,
                pressedShape = leadingShapes.pressedShape,
            ),
            onClick = { onCountChange(count - 1) },
        ) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = stringResource(
                    SharedRes.strings.decrease_target_amount
                ),
            )
        }
        Surface(
            modifier = Modifier.height(StepperSegmentHeight),
            shape = middleShapes.shape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = StepperValueMinWidth)
                    .padding(horizontal = spacing.small),
                contentAlignment = Alignment.Center,
            ) {
                // Not animated. Tweening an integer that only ever steps by one
                // bought a frame or two of a wrong number, and reading the
                // animation here put this stepper - one per clone row plus one
                // per beneficial gene - into recomposition at the display's
                // refresh rate for the length of every tap.
                AppFigure(
                    text = count.toString(),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
            }
        }
        FilledTonalIconButton(
            modifier = Modifier.size(StepperSegmentHeight),
            enabled = count < max,
            shapes = IconButtonDefaults.shapes(
                shape = trailingShapes.shape,
                pressedShape = trailingShapes.pressedShape,
            ),
            onClick = { onCountChange(count + 1) },
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(
                    SharedRes.strings.increase_target_amount
                ),
            )
        }
    }
}

/** A line of explanation under whatever it explains. */
@Composable
private fun PlanNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun LabelledValue(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AppFigure(text = value, style = MaterialTheme.typography.titleMediumEmphasized)
    }
}

@Composable
private fun FarmingSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: @Composable (RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(SectionAccentWidth)
                .background(labelAccentColor())
        )
        Text(
            text = title,
            modifier = Modifier
                .padding(start = spacing.xmedium)
                .weight(1f)
                .semantics { heading() },
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
        action?.invoke(this)
    }
}

/**
 * Each improvement the solver finds replaces the previous one, so the new prediction
 * rises into place while the beaten one leaves upwards — the search visibly climbing
 * rather than a value flickering between numbers.
 *
 * A long solve can climb dozens of times, which is a lot of travel for anyone who
 * asked the OS for less of it, so that preference gets the plain cross-fade.
 */
@Composable
private fun bestSoFarTransition(): ContentTransform {
    if (prefersReducedMotion()) return defaultFadeTransition()
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    return (slideInVertically(spatial) { height -> height / 2 } + fadeIn(effects)) togetherWith
        (slideOutVertically(spatial) { height -> -height / 2 } + fadeOut(effects))
}

@Composable
private fun targetPresetLabel(target: GeneTarget): String = when (target) {
    GeneTarget.Temperate -> stringResource(SharedRes.strings.target_temperate)
    GeneTarget.Cold -> stringResource(SharedRes.strings.target_cold_biome)
    GeneTarget.MaxYield -> stringResource(SharedRes.strings.target_max_yield)
    GeneTarget.MaxGrowth -> stringResource(SharedRes.strings.target_max_growth)
    else -> target.symbols
}

@Composable
private fun rememberSyncedTextFieldState(value: String): TextFieldState {
    val state = rememberTextFieldState(value)
    LaunchedEffect(value) {
        if (state.text.toString() != value) {
            state.setTextAndPlaceCursorAtEnd(value)
        }
    }
    return state
}

/**
 * Names a gene for the next empty slot.
 *
 * One tap per slot, against up to five for cycling a chip through the alphabet
 * — a genome like WGYXGX cost eighteen taps that way and costs six here, which
 * is quicker than lining up a camera and always right.
 */
@Composable
private fun GeneKeypad(
    enabled: Boolean,
    canBackspace: Boolean,
    onAction: (FarmingAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Wraps where the draft row above scrolls. Both overflow for the same reason
    // — six 48dp targets and their gaps want 308dp of the 296dp a 360dp phone
    // has here — but these are five independent keys plus backspace rather than
    // one genome, so a second line reads fine, and unlike a genome a key pushed
    // off the edge is a key nobody finds. Backspace is the one that would go.
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
        verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
    ) {
        Gene.entries.forEach { gene ->
            GeneChip(
                gene = gene,
                // Tonal rather than filled: a key is never "selected", and the
                // softer container keeps the pad from reading as a second row of
                // slots next to the draft above it.
                selected = false,
                onClick = if (enabled) {
                    { onAction(FarmingAction.OnDraftGeneEntered(gene)) }
                } else {
                    null
                },
            )
        }
        FilledTonalIconButton(
            onClick = { onAction(FarmingAction.OnDraftBackspace) },
            enabled = canBackspace,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Backspace,
                contentDescription = stringResource(
                    SharedRes.strings.delete_last_gene,
                ),
            )
        }
    }
}
