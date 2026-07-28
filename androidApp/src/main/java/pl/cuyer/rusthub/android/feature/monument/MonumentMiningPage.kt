package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppListItem
import pl.cuyer.rusthub.android.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.android.designsystem.ItemTooltipImage
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.appDetailsContentPadding
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.Mining
import pl.cuyer.rusthub.domain.model.MiningItem
import pl.cuyer.rusthub.domain.model.MiningProduction

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentMiningPage(
    mining: Mining,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = appDetailsContentPadding(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        item(key = "mining", contentType = "mining") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = MaterialTheme.shapes.extraSmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    mining.item?.let { item ->
                        AppListItem(
                            modifier = Modifier.fillMaxWidth(),
                            leadingContent = {
                                ItemTooltipImage(
                                    imageUrl = item.image.orEmpty(),
                                    tooltipText = item.name,
                                )
                            },
                            trailingContent = item.amount?.let { amount ->
                                {
                                    Text(
                                        text = stringResource(
                                            SharedRes.strings.multiplier_format.resourceId,
                                            amount,
                                        ),
                                        style = MaterialTheme.typography.titleMediumEmphasized,
                                    )
                                }
                            },
                            supportingContent = mining.timePerFuelSeconds?.let { seconds ->
                                {
                                    Text(
                                        text = stringResource(
                                            SharedRes.strings.time_per_fuel.resourceId,
                                            seconds,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            colors = AppListItemDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                        ) {
                            Text(
                                text = item.name.orEmpty(),
                                style = MaterialTheme.typography.titleMediumEmphasized,
                            )
                        }
                    }
                    mining.productionItems?.takeIf { it.isNotEmpty() }?.let { outputs ->
                        if (mining.item != null) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                        Column(
                            modifier = Modifier.padding(spacing.xmedium),
                            verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
                        ) {
                            Text(
                                modifier = Modifier.semantics { heading() },
                                text = stringResource(SharedRes.strings.output.resourceId),
                                style = MaterialTheme.typography.titleLargeEmphasized,
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.medium),
                                verticalArrangement = Arrangement.spacedBy(spacing.small),
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                outputs.forEach { output ->
                                    ItemTooltipImage(
                                        imageUrl = output.image.orEmpty(),
                                        text = output.amount?.let { amount ->
                                            stringResource(
                                                SharedRes.strings.multiplier_format.resourceId,
                                                amount,
                                            )
                                        },
                                        tooltipText = output.name,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun MonumentMiningPagePreview() {
    RustHubTheme {
        MonumentMiningPage(
            mining = Mining(
                item = MiningItem(name = "Diesel Fuel", amount = 1),
                productionItems = listOf(
                    MiningProduction(name = "Stone", amount = 1000),
                    MiningProduction(name = "Metal Fragments", amount = 100),
                    MiningProduction(name = "High Quality Metal", amount = 6)
                ),
                timePerFuelSeconds = 130
            )
        )
    }
}
