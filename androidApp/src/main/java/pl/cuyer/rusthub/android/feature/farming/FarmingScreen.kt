@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package pl.cuyer.rusthub.android.feature.farming

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.animateIntAsState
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppExpandableContent
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.designsystem.AppListItem
import pl.cuyer.rusthub.android.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.android.designsystem.AppTextButton
import pl.cuyer.rusthub.android.designsystem.AppTextField
import pl.cuyer.rusthub.android.designsystem.GeneChip
import pl.cuyer.rusthub.android.designsystem.GeneStringRow
import pl.cuyer.rusthub.android.designsystem.PlanterGrid
import pl.cuyer.rusthub.android.designsystem.PredictedGenomeRow
import pl.cuyer.rusthub.android.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.android.testing.TestTags
import pl.cuyer.rusthub.android.theme.LabelAccent
import pl.cuyer.rusthub.android.theme.SettingsIconButton
import pl.cuyer.rusthub.android.theme.appDetailsContentPadding
import pl.cuyer.rusthub.android.theme.appTopAppBarColors
import pl.cuyer.rusthub.android.theme.spacing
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
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier
            .testTag(TestTags.FARMING_ROOT)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                scrollBehavior = scrollBehavior,
                colors = appTopAppBarColors(),
                title = {
                    Text(text = stringResource(SharedRes.strings.farming_calculator.resourceId))
                },
                actions = { SettingsIconButton() },
            )
        }
    ) { innerPadding ->
        val current = state.value
        LazyColumn(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize()
                .testTag(TestTags.FARMING_CLONE_LIST),
            contentPadding = appDetailsContentPadding(),
            verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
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
                    title = stringResource(SharedRes.strings.my_clones.resourceId),
                    modifier = Modifier.farmingContentWidth(),
                    action = {
                        if (current.clones.isNotEmpty()) {
                            AppTextButton(
                                onClick = { onAction(FarmingAction.OnClearAllClones) },
                            ) {
                                Text(stringResource(SharedRes.strings.clear_all.resourceId))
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
                        text = stringResource(SharedRes.strings.no_clones_yet.resourceId),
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
                            Text(stringResource(SharedRes.strings.calculate.resourceId))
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
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
        ) {
            Text(
                text = stringResource(SharedRes.strings.add_clone.resourceId),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
            ) {
                draft.forEachIndexed { slot, gene ->
                    GeneChip(
                        gene = gene,
                        modifier = Modifier.weight(1f),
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
                text = stringResource(SharedRes.strings.gene_legend.resourceId),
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
            labelText = stringResource(SharedRes.strings.gene_string_hint.resourceId),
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
            errorText = stringResource(SharedRes.strings.invalid_gene_string.resourceId),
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
                            SharedRes.strings.add_all.resourceId
                        } else {
                            SharedRes.strings.add_clone.resourceId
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
        stringResource(SharedRes.strings.gene_string_multi_hint.resourceId)

    rejected.isNotEmpty() -> stringResource(
        SharedRes.strings.gene_strings_recognised_with_rejects.resourceId,
        genomes.size,
        rejected.size,
    )

    else -> stringResource(
        SharedRes.strings.gene_strings_recognised.resourceId,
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
    val deleteLabel = stringResource(SharedRes.strings.delete.resourceId)
    SwipeToDismissBox(
        modifier = modifier
            .farmingContentWidth()
            .clip(MaterialTheme.shapes.extraSmall)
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
                // Opaque backing so the swipe layer underneath never shows through the
                // list item's animated pressed corners.
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer),
                supportingContent = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(SharedRes.strings.quantity.resourceId),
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
        modifier = modifier.fillMaxWidth(),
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
        FarmingSectionHeader(title = stringResource(SharedRes.strings.target.resourceId))
        // Connected button group, scrolled rather than squeezed: preset names are full
        // words and truncating them would hide which biome a preset is for.
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            GeneTarget.presets.forEachIndexed { index, preset ->
                ToggleButton(
                    checked = target == preset,
                    onCheckedChange = { onAction(FarmingAction.OnTargetPreset(preset)) },
                    modifier = Modifier.semantics { role = Role.RadioButton },
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        GeneTarget.presets.lastIndex ->
                            ButtonGroupDefaults.connectedTrailingButtonShapes()

                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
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
                    onCountChange = { onAction(FarmingAction.OnTargetCountChange(gene, it)) },
                    // The other two counts are what this gene has left to grow into.
                    max = Gene.SLOTS - (target.total - count),
                )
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
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LoadingIndicator()
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(SharedRes.strings.calculating.resourceId),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    progress?.let {
                        Text(
                            text = stringResource(
                                SharedRes.strings.generation_number.resourceId,
                                it.generation,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                AppTextButton(onClick = onCancel) {
                    Text(stringResource(SharedRes.strings.cancel.resourceId))
                }
            }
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
}

@Composable
private fun BreedingPlanCard(
    plan: BreedingPlan,
    missingGenes: ImmutableList<Gene>,
    onAction: (FarmingAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
    ) {
        FarmingSectionHeader(title = stringResource(SharedRes.strings.breeding_plan.resourceId))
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
                text = stringResource(SharedRes.strings.already_best_clone.resourceId),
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
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = Icons.Default.Warning, contentDescription = null)
            Text(
                text = stringResource(
                    SharedRes.strings.target_unreachable_missing_genes.resourceId,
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
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = Icons.Default.Warning, contentDescription = null)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
            ) {
                LabelledValue(
                    label = stringResource(SharedRes.strings.target.resourceId),
                    // A target of no genes at all is still a target — "anything,
                    // as long as none of it is W or X" — but its composition
                    // spells out to nothing, so the row would print a label and
                    // a blank and read as the app having lost the target.
                    value = if (target.isUnconstrained) {
                        stringResource(SharedRes.strings.target_any_good_genes.resourceId)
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
                        label = stringResource(SharedRes.strings.result.resourceId),
                        value = it.sortedSymbols,
                    )
                }
                // And say outright which gene is short, because two gene strings
                // and a warning triangle otherwise report that something went
                // wrong without saying what.
                val shortfall = achieved?.let { target.shortfallFrom(it) }.orEmpty()
                if (shortfall.isNotEmpty()) {
                    LabelledValue(
                        label = stringResource(SharedRes.strings.target_short_by.resourceId),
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
                                SharedRes.strings.target_missed_all_good.resourceId
                            } else {
                                SharedRes.strings.target_missed_composition.resourceId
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

@Composable
private fun PlanSummary(
    plan: BreedingPlan,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
        ) {
            Text(
                text = stringResource(SharedRes.strings.result.resourceId),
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
                LabelledValue(
                    label = stringResource(SharedRes.strings.expected_rounds.resourceId),
                    value = "%.1f".format(plan.expectedRounds),
                )
                Text(
                    text = stringResource(
                        SharedRes.strings.about_minutes.resourceId,
                        plan.expectedMinutes,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // "1.4 rounds" is not a thing you can plant. Saying it is an
                // average over retries is what makes the fraction make sense.
                PlanNote(stringResource(SharedRes.strings.expected_rounds_note.resourceId))
            }
            if (finalGenome != null) {
                AppTextButton(
                    modifier = Modifier.align(Alignment.End),
                    onClick = onSave,
                ) {
                    Text(stringResource(SharedRes.strings.save.resourceId))
                }
            }
        }
    }
}

@Composable
private fun PlanStepCard(step: BreedingStep, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
        ) {
            Text(
                text = stringResource(
                    SharedRes.strings.generation_number.resourceId,
                    step.index + 1,
                ),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            PlanNote(stringResource(SharedRes.strings.planter_hint.resourceId))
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
                        SharedRes.strings.planter_centre_note.resourceId
                    } else {
                        SharedRes.strings.planter_centre_any_note.resourceId
                    }
                )
            )
            // Every plant crossbreeds when *it* reaches the stage, reading its
            // neighbours' genes as they are at that moment. A donor that got
            // there first passes on what it turned into, not what was planted —
            // which is a silently wrong round, so the fix is said up front.
            PlanNote(stringResource(SharedRes.strings.planter_stagger_note.resourceId))
            // Ties are settled by which gene reaches the winning weight first,
            // not by a roll, so the order is a lever. Shown only when it settles
            // every tie — a partial order is a different certainty rather than a
            // better gamble, and can land further from the target than the odds
            // below. See PlantingOrder.
            if (step.plantingOrder?.isWorthShowing == true) {
                PlanNote(stringResource(SharedRes.strings.planting_order_note.resourceId))
            }
            // The layout is load-bearing, not decoration: the plan costs each
            // step assuming its donors survive to be used again, which only
            // holds while they sit in the corners and touch nothing but the
            // middle. Past four donors that is impossible, so say it.
            PlanNote(
                stringResource(
                    if (step.crowdedDonors > 0) {
                        SharedRes.strings.planter_edges_note.resourceId
                    } else {
                        SharedRes.strings.planter_corners_note.resourceId
                    }
                )
            )
            LabelledValue(
                label = stringResource(SharedRes.strings.donors.resourceId),
                value = stringResource(
                    SharedRes.strings.multiplier_format.resourceId,
                    step.donorCount,
                ),
            )
            LabelledValue(
                label = stringResource(SharedRes.strings.success_chance.resourceId),
                value = stringResource(
                    SharedRes.strings.percentage_format.resourceId,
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
                        SharedRes.strings.chance_certain.resourceId
                    } else {
                        SharedRes.strings.chance_retry.resourceId
                    }
                )
            )
            Text(
                text = stringResource(SharedRes.strings.result.resourceId),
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
}

@Composable
private fun CountStepper(
    count: Int,
    onCountChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    min: Int = 0,
    max: Int = Gene.SLOTS,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalIconButton(
            enabled = count > min,
            shapes = IconButtonDefaults.shapes(),
            onClick = { onCountChange(count - 1) },
        ) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = stringResource(
                    SharedRes.strings.decrease_target_amount.resourceId
                ),
            )
        }
        val animatedCount by animateIntAsState(
            targetValue = count,
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "count_stepper",
        )
        Text(
            text = animatedCount.toString(),
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
        FilledTonalIconButton(
            enabled = count < max,
            shapes = IconButtonDefaults.shapes(),
            onClick = { onCountChange(count + 1) },
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(
                    SharedRes.strings.increase_target_amount.resourceId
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
        Text(text = value, style = MaterialTheme.typography.titleSmallEmphasized)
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
                .background(LabelAccent)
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
 */
@Composable
private fun bestSoFarTransition(): ContentTransform {
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    return (slideInVertically(spatial) { height -> height / 2 } + fadeIn(effects)) togetherWith
        (slideOutVertically(spatial) { height -> -height / 2 } + fadeOut(effects))
}

@Composable
private fun targetPresetLabel(target: GeneTarget): String = when (target) {
    GeneTarget.Temperate -> stringResource(SharedRes.strings.target_temperate.resourceId)
    GeneTarget.Cold -> stringResource(SharedRes.strings.target_cold_biome.resourceId)
    GeneTarget.MaxYield -> stringResource(SharedRes.strings.target_max_yield.resourceId)
    GeneTarget.MaxGrowth -> stringResource(SharedRes.strings.target_max_growth.resourceId)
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
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
    ) {
        Gene.entries.forEach { gene ->
            GeneChip(
                gene = gene,
                modifier = Modifier.weight(1f),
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
                    SharedRes.strings.delete_last_gene.resourceId,
                ),
            )
        }
    }
}
