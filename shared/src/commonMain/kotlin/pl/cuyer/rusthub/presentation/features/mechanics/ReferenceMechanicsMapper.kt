package pl.cuyer.rusthub.presentation.features.mechanics

import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.MechanicValue
import pl.cuyer.rusthub.domain.model.ReferenceMechanics
import pl.cuyer.rusthub.domain.model.entries
import pl.cuyer.rusthub.domain.model.fields
import pl.cuyer.rusthub.domain.model.flag
import pl.cuyer.rusthub.domain.model.get
import pl.cuyer.rusthub.domain.model.link
import pl.cuyer.rusthub.domain.model.number
import pl.cuyer.rusthub.domain.model.text
import pl.cuyer.rusthub.util.StringProvider
import kotlin.math.round

fun ReferenceMechanics.toMechanicsPages(
    stringProvider: StringProvider,
): ImmutableList<MechanicsPageUi> = toMechanicsPages { stringProvider.get(it) }

/** Explicit projections only: new source keys never leak untranslated implementation data. */
internal fun ReferenceMechanics.toMechanicsPages(
    label: (StringResource) -> String,
): ImmutableList<MechanicsPageUi> = MechanicsProjection(this, label).pages()

private typealias Value = MechanicValue?
private typealias Metric = MechanicMetricUi
private val strings get() = SharedRes.strings

private class MechanicsProjection(
    private val data: ReferenceMechanics,
    private val label: (StringResource) -> String,
) {
    fun pages(): ImmutableList<MechanicsPageUi> = listOfNotNull(
        livestock(), harvesting(), trading(), biofuel(), processing(), powergrid(), helipad(),
    ).toImmutableList()

    private fun page(
        id: String,
        title: StringResource,
        summary: StringResource,
        metrics: List<Metric?> = emptyList(),
        groups: List<MechanicGroupUi?> = emptyList(),
    ): MechanicsPageUi? {
        val facts = metrics.filterNotNull().toImmutableList()
        val content = groups.filterNotNull().toImmutableList()
        if (facts.isEmpty() && content.isEmpty()) return null
        return MechanicsPageUi(id, title, summary, facts, content)
    }

    private fun group(
        id: String,
        title: StringResource,
        metrics: List<Metric?> = emptyList(),
        rows: List<MechanicRowUi?> = emptyList(),
        summary: StringResource? = null,
        expanded: Boolean = true,
    ): MechanicGroupUi? {
        val facts = metrics.filterNotNull().toImmutableList()
        val content = rows.filterNotNull().toImmutableList()
        if (facts.isEmpty() && content.isEmpty()) return null
        return MechanicGroupUi(
            id, label(title), summary?.let(label), facts, content, expanded,
        )
    }

    private fun metric(title: StringResource, value: String?): Metric? =
        value?.takeIf { it.isNotBlank() }?.let { Metric(title, it) }

    private fun number(title: StringResource, value: Value, unit: String? = null): Metric? =
        metric(title, value.number?.let { formatMechanicNumber(it) + unit.orEmpty() })

    private fun fraction(title: StringResource, value: Value): Metric? =
        metric(title, value.number?.let(::formatMechanicFraction))

    private fun duration(title: StringResource, value: Value): Metric? =
        metric(title, value.number?.let { formatMechanicDuration(it, label) })

    private fun flag(title: StringResource, value: Value): Metric? = metric(
        title, value.flag?.let { label(if (it) strings.yes else strings.no) },
    )

    private fun row(
        id: String,
        value: Value,
        metrics: List<Metric?> = emptyList(),
        subtitle: String? = null,
        amount: Value = value["amount"],
    ): MechanicRowUi? {
        val link = value.link ?: return null
        val title = link.name?.takeIf(String::isNotBlank) ?: return null
        return MechanicRowUi(
            id = id,
            title = title,
            image = link.image,
            subtitle = subtitle,
            value = amount.number?.let { "×${formatMechanicNumber(it)}" },
            metrics = metrics.filterNotNull().toImmutableList(),
        )
    }

    private fun links(prefix: String, value: Value, subtitle: StringResource? = null) =
        value.entries.mapIndexed { index, entry ->
            row("$prefix-$index", entry, subtitle = subtitle?.let(label))
        }

    private fun geneName(value: Value): String? = when (value.text) {
        "Bad" -> label(strings.mechanics_gene_bad)
        "Ok" -> label(strings.mechanics_gene_ok)
        "Good" -> label(strings.mechanics_gene_good)
        else -> null
    }

    private fun known(value: Value, mapping: Map<String, StringResource>): String? =
        mapping[value.text]?.let(label)

    private fun livestock(): MechanicsPageUi? {
        val animal = data["animal"]
        val stock = data["livestock"]
        val isStock = stock.fields.isNotEmpty()
        val adult = stock["ageStage"].text == "Adult"
        val needs = stock["needs"]
        val familiarity = stock["familiarity"]
        val breeding = stock["breeding"]
        val condition = stock["condition"]
        val genetics = stock["genetics"]
        val groups = buildList {
            add(group("growth", strings.mechanics_growth, metrics = listOf(
                duration(if (adult) strings.mechanics_lifespan else strings.mechanics_maturity,
                    stock["timeToGrowSeconds"]),
                fraction(strings.mechanics_variation, stock["growTimeVariance"]),
                duration(strings.mechanics_pregnancy, stock["pregnantDurationSeconds"]),
            ), rows = links("grows-into", stock["growsInto"], strings.mechanics_grows_into) +
                links("grows-from", stock["growsFrom"], strings.mechanics_grows_from),
                summary = strings.mechanics_growth_note))
            add(group("production", strings.mechanics_production, rows =
                stock["productionByYield"].entries.flatMapIndexed { index, quality ->
                    quality["items"].entries.mapIndexed { itemIndex, item ->
                        val hourly = quality["itemsPerHour"].entries
                            .firstOrNull { it.link?.id == item.link?.id }
                        row("production-$index-$itemIndex", item,
                            subtitle = geneName(quality["allele"]),
                            metrics = listOf(
                                duration(strings.mechanics_cooldown, quality["cooldownSeconds"]),
                                number(strings.mechanics_per_hour, hourly["amount"]),
                                flag(strings.mechanics_requires_tame,
                                    stock["production"]["requiresTame"]),
                            ))
                    }
                }))
            add(group("dung", strings.mechanics_dung, rows =
                stock["dungByGene"].entries.mapIndexedNotNull { index, quality ->
                    geneName(quality["allele"])?.let { name ->
                        MechanicRowUi("dung-$index", name, metrics = listOfNotNull(
                            duration(strings.mechanics_interval, quality["intervalSeconds"]),
                            number(strings.mechanics_per_hour, quality["perHour"]),
                        ).toImmutableList())
                    }
                }, summary = strings.mechanics_dung_note, expanded = false))
            add(group("care", strings.mechanics_care, metrics = listOf(
                number(strings.mechanics_herd_comfort, needs["comfortableHerdSize"]),
                number(strings.mechanics_herd_crowded, needs["crowdedHerdSize"]),
                number(strings.mechanics_herd_radius, needs["socialSearchRadius"], " m"),
                number(strings.mechanics_food_radius, needs["consumeSearchRadius"], " m"),
                fraction(strings.mechanics_trough_ceiling, needs["troughFullnessCeiling"]),
                number(strings.mechanics_water_per_drink, needs["barrelWaterPerDrink"], " ml"),
                number(strings.mechanics_water_min_depth, needs["minStandingWaterDepth"], " m"),
                number(strings.mechanics_water_max_depth, needs["maxStandingWaterDepth"], " m"),
                fraction(strings.mechanics_wild_condition, condition["wildConditionFloor"]),
                number(strings.mechanics_overgrazing, condition["overgrazedAreaCooldownMinutes"],
                    " ${label(strings.minutes_short)}"),
            ), summary = strings.mechanics_care_note))
            add(group("feed", strings.mechanics_feed, rows =
                stock["troughFoods"].entries.mapIndexed { index, food ->
                    row("feed-$index", food, metrics = listOf(
                        number(strings.mechanics_calories, food["calories"]),
                        fraction(strings.mechanics_fullness, food["fullness"]),
                    ))
                }, expanded = false))
            add(group("water", strings.mechanics_water_sources,
                rows = links("water", stock["drinkSources"]["containerItems"]), expanded = false))
            add(group("shearing", strings.mechanics_shearing,
                rows = links("shearing", stock["shearTools"]), expanded = false))
            add(group("taming", strings.mechanics_taming, metrics = listOf(
                number(strings.mechanics_trust_radius, familiarity["radius"], " m"),
                number(strings.mechanics_lead_distance, familiarity["leadBreakDistance"], " m"),
                duration(strings.mechanics_hurt_penalty, familiarity["hurtPenaltySeconds"]),
            ), rows = stock["trustTiers"].entries.mapIndexedNotNull { index, tier ->
                known(tier["tier"], trustNames)?.let { name ->
                    MechanicRowUi("trust-$index", name,
                        subtitle = tier["unlocks"].entries.mapNotNull { known(it, unlockNames) }
                            .joinToString(" · ").takeIf(String::isNotBlank),
                        value = tier["seconds"].number?.let { formatMechanicDuration(it, label) })
                }
            }, summary = strings.mechanics_taming_note))
            add(group("breeding", strings.mechanics_breeding, metrics = listOf(
                number(strings.mechanics_partner_radius, breeding["searchRadius"], " m"),
                fraction(strings.mechanics_breeding_pause, breeding["pauseBelowCondition"]),
                fraction(strings.mechanics_breeding_resume, breeding["resumeAboveCondition"]),
            ), rows = stock["breedingByFertility"].entries.mapIndexedNotNull { index, quality ->
                geneName(quality["allele"])?.let { name ->
                    MechanicRowUi("breeding-$index", name, metrics = listOfNotNull(
                        duration(strings.mechanics_female_cooldown,
                            quality["femaleCooldownSeconds"]),
                        duration(strings.mechanics_male_cooldown, quality["maleCooldownSeconds"]),
                        metric(strings.mechanics_litter,
                            numberRange(quality["minLitterSize"], quality["maxLitterSize"])),
                        fraction(strings.mechanics_extra_offspring,
                            quality["extraOffspringChance"]),
                    ).toImmutableList())
                }
            }, expanded = false))
            add(group("genetics", strings.mechanics_genetics, metrics = listOf(
                fraction(strings.mechanics_gene_good, genetics["goodChance"]),
                fraction(strings.mechanics_gene_ok, genetics["okChance"]),
                fraction(strings.mechanics_gene_bad, genetics["badChance"]),
            ), rows = genetics["genes"].entries.mapIndexedNotNull { index, gene ->
                known(gene["name"], geneNames)?.let { name ->
                    MechanicRowUi("gene-$index", name,
                        value = gene["letter"].text,
                        metrics = listOfNotNull(
                            number(strings.mechanics_gene_bad, gene["badScale"], "×"),
                            number(strings.mechanics_gene_ok, gene["okScale"], "×"),
                            number(strings.mechanics_gene_good, gene["goodScale"], "×"),
                            number(strings.mechanics_inbred_ok, gene["inbredOkScale"], "×"),
                        ).toImmutableList())
                }
            }, summary = strings.mechanics_genetics_note, expanded = false))
            add(group("longevity", strings.mechanics_lifespan,
                rows = stock["lifespanByLongevity"].entries.mapIndexedNotNull { index, gene ->
                    geneName(gene["allele"])?.let { name ->
                        MechanicRowUi("lifespan-$index", name,
                            value = gene["lifespanSeconds"].number
                                ?.let { formatMechanicDuration(it, label) })
                    }
                }, expanded = false))
            add(group("hardiness", strings.mechanics_hardiness,
                rows = stock["conditionByHardiness"].entries.mapIndexedNotNull { index, gene ->
                    geneName(gene["allele"])?.let { name ->
                        MechanicRowUi("hardiness-$index", name, metrics = listOfNotNull(
                            fraction(strings.mechanics_full_condition,
                                gene["fullConditionContentment"]),
                        ).toImmutableList())
                    }
                }, expanded = false))
            if (!isStock) add(group("animal-production", strings.mechanics_production,
                rows = animal["produces"].entries.mapIndexed { index, product ->
                    row("animal-product-$index", product, metrics = listOf(
                        duration(strings.mechanics_interval, product["intervalSeconds"]),
                        fraction(strings.chance, product["chance"]),
                        flag(strings.mechanics_requires_tame, product["requiresTame"]),
                    ))
                }))
        }
        return page("livestock",
            if (isStock) strings.mechanics_livestock else strings.mechanics_animal,
            if (isStock) strings.mechanics_livestock_summary else strings.mechanics_animal_summary,
            metrics = listOf(
                number(strings.health, animal["hp"]),
                metric(strings.mechanics_stage, known(stock["ageStage"], ageNames)),
                // Infant female is an upstream prefab default, not the calf's actual sex.
                metric(strings.mechanics_sex,
                    if (adult) known(stock["sexForm"], sexNames) else null),
                number(strings.mechanics_density, animal["populationDensity"], " / km²"),
                metric(strings.mechanics_group_size,
                    numberRange(animal["clusterSizeMin"], animal["clusterSizeMax"])),
            ), groups = groups)
    }

    private fun harvesting(): MechanicsPageUi? = page(
        "harvesting", strings.mechanics_harvesting, strings.mechanics_harvesting_summary,
        groups = data["farming"].entries.mapIndexedNotNull { index, entry ->
            val tool = entry["tool"].link ?: return@mapIndexedNotNull null
            val name = tool.name ?: return@mapIndexedNotNull null
            val rows = links("harvest-$index", entry["itemsToReceive"]).filterNotNull()
            if (rows.isEmpty()) return@mapIndexedNotNull null
            MechanicGroupUi("harvest-$index", name,
                metrics = listOfNotNull(
                    duration(strings.mechanics_duration, entry["secondsTaken"]),
                ).toImmutableList(), rows = rows.toImmutableList(), initiallyExpanded = index == 0)
        },
    )

    private fun trading(): MechanicsPageUi? {
        val vendor = data["livestockVendor"]
        val sale = data["livestockSale"]
        val groups = buildList {
            add(group("locations", strings.mechanics_locations,
                rows = links("locations", vendor["locations"])))
            add(group("buy", strings.mechanics_buy, rows =
                vendor["animalsForSale"].entries.mapIndexed { index, offer ->
                    row("buy-$index", offer["animal"], subtitle = sex(offer["isMale"]),
                        metrics = listOf(number(strings.mechanics_scrap_price,
                            offer["scrapPrice"])))
                } + data["livestockBuyOrders"].entries.mapIndexed { index, offer ->
                    row("buy-vendor-$index", offer["vendor"], subtitle = sex(offer["isMale"]),
                        metrics = listOf(number(strings.mechanics_scrap_price,
                            offer["scrapPrice"])))
                }, summary = strings.mechanics_buy_note))
            add(group("sale", strings.mechanics_sell, rows =
                sale["references"].entries.mapIndexedNotNull { index, reference ->
                    known(reference["key"], saleNames)?.let { name ->
                        MechanicRowUi("sale-$index", name, metrics = listOfNotNull(
                            number(strings.mechanics_reference_scrap, reference["referenceScrap"]),
                        ).toImmutableList())
                    }
                }, summary = strings.mechanics_sale_note))
            vendor["species"].entries.forEachIndexed { index, species ->
                val title = species["adults"].entries.mapNotNull { it.link?.name }
                    .joinToString(" / ")
                val rows = species["references"].entries.mapIndexedNotNull { rowIndex, reference ->
                    known(reference["key"], saleNames)?.let { name ->
                        MechanicRowUi("species-$index-$rowIndex", name, metrics = listOfNotNull(
                            number(strings.mechanics_reference_scrap, reference["referenceScrap"]),
                        ).toImmutableList())
                    }
                }
                if (title.isNotBlank() && rows.isNotEmpty()) add(MechanicGroupUi(
                    "species-$index", title, label(strings.mechanics_sale_note),
                    rows = rows.toImmutableList(), initiallyExpanded = false,
                ))
            }
            add(group("wool", strings.mechanics_wool_trade, metrics = listOf(
                number(strings.mechanics_minimum_amount, vendor["woolSale"]["minimumAmount"]),
                number(strings.mechanics_full_lot, vendor["woolSale"]["lotSize"]),
            ), rows = vendor["woolSale"]["references"].entries.mapIndexed { index, reference ->
                row("wool-$index", vendor["woolSale"], amount = reference["lotAmount"],
                    metrics = listOf(number(strings.mechanics_reference_scrap,
                        reference["referenceScrap"])))
            }, summary = strings.mechanics_sale_note))
            add(group("sold-to", strings.mechanics_sell, rows =
                data["soldTo"].entries.mapIndexed { index, offer ->
                    row("sold-$index", offer["vendor"], metrics = listOf(
                        number(strings.mechanics_minimum_amount, offer["minAmount"]),
                        number(strings.mechanics_full_lot, offer["maxAmount"]),
                        number(strings.mechanics_reference_scrap, offer["referenceScrap"]),
                    ))
                }, summary = strings.mechanics_sale_note))
            for ((key, title) in listOf(
                "animalSaleTable" to strings.mechanics_animal_rewards,
                "woolSaleTable" to strings.mechanics_wool_rewards,
            )) add(group(key, title, rows =
                vendor[key]["entries"].entries.mapIndexed { index, reward ->
                row("$key-$index", reward, amount = null, metrics = listOf(
                    metric(strings.amount, numberRange(reward["minAmount"], reward["maxAmount"])),
                ))
            }, summary = strings.mechanics_reward_note, expanded = false))
        }
        return page("trading", strings.mechanics_trading, strings.mechanics_trading_summary,
            metrics = listOf(
                number(strings.mechanics_offer_count, vendor["settings"]["offerCount"]),
                duration(strings.mechanics_vendor_cooldown, vendor["settings"]["annoyedSeconds"]),
            ), groups = groups)
    }

    private fun sex(value: Value): String? = value.flag?.let {
        label(if (it) strings.mechanics_male else strings.mechanics_female)
    }

    private fun biofuel(): MechanicsPageUi? {
        val generator = data["biofuelGenerator"]
        val food = data["consumableEffect"]
        return page("biofuel", strings.mechanics_biofuel, strings.mechanics_biofuel_summary,
            metrics = listOf(
                number(strings.mechanics_power, generator["powerConsumptionRustWatt"], " rW"),
                number(strings.mechanics_input_slots, generator["inputSlots"]),
                number(strings.mechanics_fuel_minute, generator["maxFuelPerMinute"]),
                number(strings.mechanics_fuel_stir, generator["fuelPerStir"]),
                duration(strings.mechanics_stir_time, generator["stirTimeSeconds"]),
                number(strings.mechanics_stir_interval, generator["minutesPerStirAtFullLoad"],
                    " ${label(strings.minutes_short)}"),
            ), groups = listOf(
                group("conversions", strings.mechanics_conversions, rows =
                    generator["conversions"].entries.mapIndexed { index, conversion ->
                        row("conversion-$index", conversion, metrics = listOf(
                            number(strings.mechanics_fuel_yield, conversion["fuelYield"]),
                            duration(strings.mechanics_duration, conversion["processSeconds"]),
                            number(strings.mechanics_fuel_minute,
                                conversion["fuelPerMinuteFullLoad"]),
                            number(strings.mechanics_stir_interval,
                                conversion["minutesPerStirFullLoad"],
                                " ${label(strings.minutes_short)}"),
                        ))
                    }, summary = strings.mechanics_conversion_note),
                group("yield", strings.mechanics_fuel_yield, rows =
                    data["biofuelYield"].entries.mapIndexed { index, yield ->
                        row("yield-$index", yield["output"],
                            subtitle = yield.link?.name, metrics = listOf(
                                duration(strings.mechanics_duration, yield["processSeconds"]),
                            ))
                    }),
                if (food["isLivestockFeed"].flag == true) group(
                    "feed-value", strings.mechanics_feed,
                    metrics = listOf(fraction(strings.mechanics_fullness,
                        food["livestockTroughFullness"]))) else null,
            ))
    }

    private fun processing(): MechanicsPageUi? = page(
        "processing", strings.mechanics_processing, strings.mechanics_processing_summary,
        groups = data["itemActions"].entries.mapIndexedNotNull { index, action ->
            // Only game-authored display text, never command or translation key identifiers.
            val name = action["name"].text?.takeIf(String::isNotBlank)
                ?: return@mapIndexedNotNull null
            val rows = action["outputs"].entries.mapIndexed { outputIndex, output ->
                row("action-$index-output-$outputIndex", output, metrics = listOf(
                    metric(strings.chance, output["chance"].number
                        ?.let { "${formatMechanicNumber(it)}%" }),
                ))
            } + links("action-$index-fridge", action["refrigeratedContainers"],
                subtitle = strings.mechanics_refrigeration_container)
            if (rows.filterNotNull().isEmpty()) return@mapIndexedNotNull null
            MechanicGroupUi("action-$index", name, action["description"].text,
                metrics = listOfNotNull(
                    number(strings.mechanics_input_amount, action["inputAmount"]),
                    flag(strings.mechanics_refrigeration, action["requiresRefrigeration"]),
                    number(strings.mechanics_refrigerated_time, action["requiredRefrigeratedHours"],
                        " ${label(strings.hours_short)}"),
                ).toImmutableList(), rows = rows.filterNotNull().toImmutableList())
        },
    )

    private fun powergrid(): MechanicsPageUi? {
        val grid = data["powergridInfo"]
        val groups = buildList {
            data["powergridLootRooms"].entries.forEachIndexed { index, room ->
                val rows = room["containerSpawns"].entries.flatMapIndexed { spawnIndex, spawn ->
                    val commonMetrics = listOf(
                        number(strings.mechanics_spawn_slots, spawn["amount"]),
                        metric(strings.mechanics_respawn, numberRange(
                            spawn["minRespawnDelayMinutes"], spawn["maxRespawnDelayMinutes"],
                        )?.let { "$it ${label(strings.minutes_short)}" }),
                    )
                    val options = spawn["spawnOptions"].entries
                    if (options.isEmpty()) listOf(row("room-$index-$spawnIndex", spawn["entity"],
                        metrics = commonMetrics))
                    else options.mapIndexed { optionIndex, option ->
                        row("room-$index-$spawnIndex-$optionIndex", option["entity"],
                            metrics = commonMetrics + fraction(strings.chance, option["chance"]))
                    }
                }
                add(group("room-$index", strings.mechanics_loot_room, metrics = listOf(
                    number(strings.mechanics_grid_stage, room["requiredPowergridStage"]),
                    number(strings.mechanics_heavy_fuses, room["requiredHeavyFuses"]),
                    number(strings.mechanics_reset, room["resetTimeMinutes"],
                        " ${label(strings.minutes_short)}"),
                    number(strings.mechanics_max_crates, room["maxContainers"]),
                ), rows = rows, summary = strings.mechanics_powergrid_note))
            }
            add(group("features", strings.mechanics_powered_features, rows =
                data["powergridFeatures"].entries.flatMapIndexed { index, feature ->
                    feature["keys"].entries.mapIndexedNotNull { keyIndex, key ->
                        known(key, featureNames)?.let { name ->
                            MechanicRowUi("feature-$index-$keyIndex", name,
                                metrics = requirements(feature).toImmutableList())
                        }
                    }
                }))
            add(group("grid-stages", strings.mechanics_grid_stages, rows =
                grid["stages"].entries.mapIndexed { index, stage ->
                    MechanicRowUi("stage-$index", label(strings.mechanics_grid_stage),
                        value = stage["stage"].number?.let(::formatMechanicNumber),
                        metrics = listOfNotNull(number(strings.mechanics_heavy_fuses,
                            stage["requiredFuses"])).toImmutableList())
                }))
            add(group("grid-output", strings.mechanics_grid_output, rows =
                grid["fuseCounts"].entries.mapIndexed { index, count ->
                    MechanicRowUi("grid-output-$index", label(strings.mechanics_heavy_fuses),
                        value = count["fuses"].number?.let(::formatMechanicNumber),
                        metrics = listOfNotNull(
                            number(strings.mechanics_grid_stage, count["stage"]),
                            number(strings.output, count["powerlinePowerOutput"], " rW"),
                        ).toImmutableList())
                }, expanded = false))
            add(group("grid-unlocks", strings.mechanics_grid_unlocks, rows =
                grid["unlocks"].entries.mapIndexed { index, unlock ->
                    row("unlock-$index", unlock, metrics = requirements(unlock) + listOf(
                        number(strings.mechanics_loot_rooms, unlock["numLootRooms"]),
                        number(strings.mechanics_max_crates, unlock["numCrates"]),
                    ), subtitle = unlock["featureKeys"].entries
                        .mapNotNull { known(it, featureNames) }
                        .joinToString(" · ").takeIf(String::isNotBlank))
                }, expanded = false))
            add(group("fuse-lifetimes", strings.mechanics_fuse_lifetime, rows =
                grid["fuseLifetimes"].entries.mapIndexed { index, lifetime ->
                    MechanicRowUi("lifetime-$index", label(strings.mechanics_player_count),
                        value = lifetime["playerCount"].number?.let(::formatMechanicNumber),
                        metrics = listOfNotNull(
                            duration(strings.mechanics_full_decay, lifetime["fullRateSeconds"]),
                            duration(strings.mechanics_slow_decay_min,
                                lifetime["slowRateShortestSeconds"]),
                            duration(strings.mechanics_slow_decay_max,
                                lifetime["slowRateLongestSeconds"]),
                        ).toImmutableList())
                }, expanded = false))
        }
        return page("powergrid", strings.mechanics_powergrid, strings.mechanics_powergrid_summary,
            metrics = listOf(
                number(strings.mechanics_fuse_sockets, grid["fuseSocketsTotal"]),
                duration(strings.mechanics_base_fuse_life, grid["fuseLifespanSeconds"]),
            ), groups = groups)
    }

    private fun requirements(value: Value) = listOfNotNull(
        number(strings.mechanics_grid_stage, value["requiredPowergridStage"]),
        number(strings.mechanics_heavy_fuses, value["requiredHeavyFuses"]),
    )

    private fun helipad(): MechanicsPageUi? {
        val repair = data["vehiclePadRepair"]
        return page("helipad", strings.mechanics_helipad, strings.mechanics_helipad_summary,
            metrics = listOf(
                number(strings.mechanics_repair_hits, repair["hitsToComplete"]),
                number(strings.health, repair["maxHealth"]),
                flag(strings.mechanics_repair_required, repair["repairsRequired"]),
            ), groups = listOf(
                group("repair-cost", strings.mechanics_repair_cost,
                    rows = links("repair", repair["ingredients"])),
                group("repair-tools", strings.mechanics_repair_tools,
                    rows = repair["repairInfo"]["waysToRepair"].entries.mapIndexed { index, way ->
                        row("repair-tool-$index", way["repairItemLink"], metrics = listOf(
                            duration(strings.mechanics_duration, way["timeToRepairSeconds"]),
                            number(strings.mechanics_repair_hits, way["hammerSwings"]),
                        ))
                    }),
            ))
    }
}

private fun numberRange(minimum: Value, maximum: Value): String? {
    val min = minimum.number?.takeIf { it >= 0 }
    val max = maximum.number?.takeIf { it >= 0 }
    return when {
        min != null && max != null && min != max ->
            "${formatMechanicNumber(min)}–${formatMechanicNumber(max)}"
        min != null -> formatMechanicNumber(min)
        max != null -> formatMechanicNumber(max)
        else -> null
    }
}

internal fun formatMechanicNumber(value: Double): String {
    if (!value.isFinite()) return ""
    val rounded = round(value * 100) / 100
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
}

/** Only fields documented as fractions pass here; action-output chances are already percent. */
internal fun formatMechanicFraction(value: Double): String =
    "${formatMechanicNumber(value * 100)}%"

internal fun formatMechanicDuration(
    seconds: Double,
    label: (StringResource) -> String,
): String? {
    if (!seconds.isFinite() || seconds < 0) return null
    val roundedSeconds = round(seconds * 10) / 10
    val hours = (roundedSeconds / 3600).toLong()
    val minutes = ((roundedSeconds % 3600) / 60).toLong()
    val remaining = round((roundedSeconds % 60) * 10) / 10
    return buildList {
        if (hours > 0) add("$hours ${label(strings.hours_short)}")
        if (minutes > 0) add("$minutes ${label(strings.minutes_short)}")
        if (remaining > 0 || isEmpty()) {
            add("${formatMechanicNumber(remaining)} ${label(strings.mechanics_seconds_short)}")
        }
    }.joinToString(" ")
}

private val ageNames get() = mapOf(
    "Adult" to strings.mechanics_adult, "Infant" to strings.mechanics_infant,
)
private val sexNames get() = mapOf(
    "Male" to strings.mechanics_male, "Female" to strings.mechanics_female,
    "Either" to strings.mechanics_either_sex,
)
private val geneNames get() = mapOf(
    "Dung" to strings.mechanics_dung, "Longevity" to strings.mechanics_longevity,
    "Yield" to strings.mechanics_yield, "Fertility" to strings.mechanics_fertility,
    "Hardiness" to strings.mechanics_hardiness,
)
private val trustNames get() = mapOf(
    "Known" to strings.mechanics_trust_known, "Tolerated" to strings.mechanics_trust_tolerated,
    "Bonded" to strings.mechanics_trust_bonded, "Herd" to strings.mechanics_trust_herd,
)
private val unlockNames get() = mapOf(
    "CuriousFollow" to strings.mechanics_unlock_follow,
    "NotThreatened" to strings.mechanics_unlock_peaceful,
    "Tame" to strings.mechanics_requires_tame, "Lead" to strings.mechanics_unlock_lead,
    "Milk" to strings.mechanics_unlock_milk, "SetHomeTc" to strings.mechanics_unlock_home,
    "Aging" to strings.mechanics_growth, "Breeding" to strings.mechanics_breeding,
    "Dung" to strings.mechanics_dung, "DefendedByBull" to strings.mechanics_unlock_defended,
)
private val saleNames get() = mapOf(
    "wildAllOk" to strings.mechanics_sale_wild,
    "wildAllGood" to strings.mechanics_sale_wild_good,
    "bredAllBad" to strings.mechanics_sale_bad,
    "bredAllOk" to strings.mechanics_sale_ok,
    "bredAllGood" to strings.mechanics_sale_good,
)
private val featureNames get() = mapOf(
    "airfield-airdrop-terminal" to strings.mechanics_airdrop_terminal,
    "airfield-call-chinook-terminal" to strings.mechanics_chinook_terminal,
    "gas-station-car-garage" to strings.mechanics_car_garage,
    "respawnable-loot-fridge" to strings.mechanics_loot_fridge,
    "water-treatment-water-tank" to strings.mechanics_water_tank,
    "oil-switch-broadcast" to strings.mechanics_oil_broadcast,
)
