package pl.cuyer.rusthub.presentation.features.mechanics

import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.amount
import pl.cuyer.rusthub.chance
import pl.cuyer.rusthub.health
import pl.cuyer.rusthub.hours_short
import pl.cuyer.rusthub.mechanics_adult
import pl.cuyer.rusthub.mechanics_airdrop_terminal
import pl.cuyer.rusthub.mechanics_animal
import pl.cuyer.rusthub.mechanics_animal_kind
import pl.cuyer.rusthub.mechanics_animal_rewards
import pl.cuyer.rusthub.mechanics_animal_summary
import pl.cuyer.rusthub.mechanics_attack
import pl.cuyer.rusthub.mechanics_attack_damage
import pl.cuyer.rusthub.mechanics_attack_range
import pl.cuyer.rusthub.mechanics_attacker_stance
import pl.cuyer.rusthub.mechanics_attacks
import pl.cuyer.rusthub.mechanics_base_fuse_life
import pl.cuyer.rusthub.mechanics_behaviour
import pl.cuyer.rusthub.mechanics_beneficial
import pl.cuyer.rusthub.mechanics_biofuel
import pl.cuyer.rusthub.mechanics_biofuel_summary
import pl.cuyer.rusthub.mechanics_biomes
import pl.cuyer.rusthub.mechanics_bite
import pl.cuyer.rusthub.mechanics_blueprint_required
import pl.cuyer.rusthub.mechanics_blunt
import pl.cuyer.rusthub.mechanics_breeding
import pl.cuyer.rusthub.mechanics_breeding_base
import pl.cuyer.rusthub.mechanics_breeding_enabled
import pl.cuyer.rusthub.mechanics_breeding_pause
import pl.cuyer.rusthub.mechanics_breeding_resume
import pl.cuyer.rusthub.mechanics_budget_max
import pl.cuyer.rusthub.mechanics_budget_min
import pl.cuyer.rusthub.mechanics_buy
import pl.cuyer.rusthub.mechanics_buy_note
import pl.cuyer.rusthub.mechanics_calories
import pl.cuyer.rusthub.mechanics_calories_per_fuel
import pl.cuyer.rusthub.mechanics_car_garage
import pl.cuyer.rusthub.mechanics_care
import pl.cuyer.rusthub.mechanics_care_note
import pl.cuyer.rusthub.mechanics_chinook_terminal
import pl.cuyer.rusthub.mechanics_comfortable_packing
import pl.cuyer.rusthub.mechanics_condition_fall
import pl.cuyer.rusthub.mechanics_condition_loss
import pl.cuyer.rusthub.mechanics_condition_rise
import pl.cuyer.rusthub.mechanics_consume_threshold
import pl.cuyer.rusthub.mechanics_consumed_amount
import pl.cuyer.rusthub.mechanics_conversion_note
import pl.cuyer.rusthub.mechanics_conversions
import pl.cuyer.rusthub.mechanics_cooldown
import pl.cuyer.rusthub.mechanics_corpse
import pl.cuyer.rusthub.mechanics_critter
import pl.cuyer.rusthub.mechanics_crowded_packing
import pl.cuyer.rusthub.mechanics_curious_chance
import pl.cuyer.rusthub.mechanics_curious_distance
import pl.cuyer.rusthub.mechanics_curious_scale
import pl.cuyer.rusthub.mechanics_defend_reaction
import pl.cuyer.rusthub.mechanics_density
import pl.cuyer.rusthub.mechanics_distress_penalty
import pl.cuyer.rusthub.mechanics_drop
import pl.cuyer.rusthub.mechanics_dung
import pl.cuyer.rusthub.mechanics_dung_note
import pl.cuyer.rusthub.mechanics_duration
import pl.cuyer.rusthub.mechanics_effect_bleeding
import pl.cuyer.rusthub.mechanics_effect_calories
import pl.cuyer.rusthub.mechanics_effect_clotting
import pl.cuyer.rusthub.mechanics_effect_comfort
import pl.cuyer.rusthub.mechanics_effect_cooling
import pl.cuyer.rusthub.mechanics_effect_coretemperaturemaxadjustment
import pl.cuyer.rusthub.mechanics_effect_coretemperatureminadjustment
import pl.cuyer.rusthub.mechanics_effect_crafting_quality
import pl.cuyer.rusthub.mechanics_effect_digestionboost
import pl.cuyer.rusthub.mechanics_effect_farming_bettergenes
import pl.cuyer.rusthub.mechanics_effect_harvesting
import pl.cuyer.rusthub.mechanics_effect_health
import pl.cuyer.rusthub.mechanics_effect_healthovertime
import pl.cuyer.rusthub.mechanics_effect_horsedungproductionboost
import pl.cuyer.rusthub.mechanics_effect_horsegallopspeed
import pl.cuyer.rusthub.mechanics_effect_hunger_capacity
import pl.cuyer.rusthub.mechanics_effect_huntervision
import pl.cuyer.rusthub.mechanics_effect_hydration
import pl.cuyer.rusthub.mechanics_effect_livestockhandling
import pl.cuyer.rusthub.mechanics_effect_max_health
import pl.cuyer.rusthub.mechanics_effect_metabolismbooster
import pl.cuyer.rusthub.mechanics_effect_ore_yield
import pl.cuyer.rusthub.mechanics_effect_poison
import pl.cuyer.rusthub.mechanics_effect_radiation
import pl.cuyer.rusthub.mechanics_effect_radiation_resistance
import pl.cuyer.rusthub.mechanics_effect_scrap_yield
import pl.cuyer.rusthub.mechanics_effect_visioncare
import pl.cuyer.rusthub.mechanics_effect_warming
import pl.cuyer.rusthub.mechanics_effect_wood_yield
import pl.cuyer.rusthub.mechanics_effects
import pl.cuyer.rusthub.mechanics_either_sex
import pl.cuyer.rusthub.mechanics_extra_corpse
import pl.cuyer.rusthub.mechanics_extra_offspring
import pl.cuyer.rusthub.mechanics_fallback_reward
import pl.cuyer.rusthub.mechanics_fears
import pl.cuyer.rusthub.mechanics_feed
import pl.cuyer.rusthub.mechanics_female
import pl.cuyer.rusthub.mechanics_female_cooldown
import pl.cuyer.rusthub.mechanics_fertility
import pl.cuyer.rusthub.mechanics_flee_health
import pl.cuyer.rusthub.mechanics_food
import pl.cuyer.rusthub.mechanics_food_radius
import pl.cuyer.rusthub.mechanics_food_summary
import pl.cuyer.rusthub.mechanics_forget_time
import pl.cuyer.rusthub.mechanics_fresh_water
import pl.cuyer.rusthub.mechanics_frisky
import pl.cuyer.rusthub.mechanics_fuel_minute
import pl.cuyer.rusthub.mechanics_fuel_stir
import pl.cuyer.rusthub.mechanics_fuel_yield
import pl.cuyer.rusthub.mechanics_full_condition
import pl.cuyer.rusthub.mechanics_full_contentment
import pl.cuyer.rusthub.mechanics_full_decay
import pl.cuyer.rusthub.mechanics_full_lot
import pl.cuyer.rusthub.mechanics_fullness
import pl.cuyer.rusthub.mechanics_fuse_lifetime
import pl.cuyer.rusthub.mechanics_fuse_sockets
import pl.cuyer.rusthub.mechanics_gene_bad
import pl.cuyer.rusthub.mechanics_gene_good
import pl.cuyer.rusthub.mechanics_gene_ok
import pl.cuyer.rusthub.mechanics_generous_chance
import pl.cuyer.rusthub.mechanics_generous_max
import pl.cuyer.rusthub.mechanics_generous_min
import pl.cuyer.rusthub.mechanics_genes_enabled
import pl.cuyer.rusthub.mechanics_genetics
import pl.cuyer.rusthub.mechanics_genetics_note
import pl.cuyer.rusthub.mechanics_grass
import pl.cuyer.rusthub.mechanics_grazes_limit
import pl.cuyer.rusthub.mechanics_grazing
import pl.cuyer.rusthub.mechanics_grid_output
import pl.cuyer.rusthub.mechanics_grid_stage
import pl.cuyer.rusthub.mechanics_grid_stages
import pl.cuyer.rusthub.mechanics_grid_unlocks
import pl.cuyer.rusthub.mechanics_ground
import pl.cuyer.rusthub.mechanics_group_size
import pl.cuyer.rusthub.mechanics_grows_from
import pl.cuyer.rusthub.mechanics_grows_into
import pl.cuyer.rusthub.mechanics_growth
import pl.cuyer.rusthub.mechanics_growth_note
import pl.cuyer.rusthub.mechanics_grudge_range
import pl.cuyer.rusthub.mechanics_grudge_time
import pl.cuyer.rusthub.mechanics_hardiness
import pl.cuyer.rusthub.mechanics_harvesting
import pl.cuyer.rusthub.mechanics_harvesting_summary
import pl.cuyer.rusthub.mechanics_heavy_fuses
import pl.cuyer.rusthub.mechanics_helipad
import pl.cuyer.rusthub.mechanics_helipad_summary
import pl.cuyer.rusthub.mechanics_herd_comfort
import pl.cuyer.rusthub.mechanics_herd_crowded
import pl.cuyer.rusthub.mechanics_herd_radius
import pl.cuyer.rusthub.mechanics_hotspot_time
import pl.cuyer.rusthub.mechanics_hp_threshold
import pl.cuyer.rusthub.mechanics_hunts
import pl.cuyer.rusthub.mechanics_hurt_penalty
import pl.cuyer.rusthub.mechanics_inbred_ok
import pl.cuyer.rusthub.mechanics_inbred_scale
import pl.cuyer.rusthub.mechanics_infant
import pl.cuyer.rusthub.mechanics_input_amount
import pl.cuyer.rusthub.mechanics_input_slots
import pl.cuyer.rusthub.mechanics_interval
import pl.cuyer.rusthub.mechanics_interval_variation
import pl.cuyer.rusthub.mechanics_lead_distance
import pl.cuyer.rusthub.mechanics_lifespan
import pl.cuyer.rusthub.mechanics_litter
import pl.cuyer.rusthub.mechanics_livestock
import pl.cuyer.rusthub.mechanics_livestock_summary
import pl.cuyer.rusthub.mechanics_location_unknown
import pl.cuyer.rusthub.mechanics_locations
import pl.cuyer.rusthub.mechanics_longevity
import pl.cuyer.rusthub.mechanics_loot_fridge
import pl.cuyer.rusthub.mechanics_loot_room
import pl.cuyer.rusthub.mechanics_loot_rooms
import pl.cuyer.rusthub.mechanics_male
import pl.cuyer.rusthub.mechanics_male_cooldown
import pl.cuyer.rusthub.mechanics_maturity
import pl.cuyer.rusthub.mechanics_max_condition_loss
import pl.cuyer.rusthub.mechanics_max_crates
import pl.cuyer.rusthub.mechanics_max_listings
import pl.cuyer.rusthub.mechanics_max_litter
import pl.cuyer.rusthub.mechanics_max_offer_items
import pl.cuyer.rusthub.mechanics_maximum_cost
import pl.cuyer.rusthub.mechanics_minimum_amount
import pl.cuyer.rusthub.mechanics_motherly_time
import pl.cuyer.rusthub.mechanics_mutation_chance
import pl.cuyer.rusthub.mechanics_needs_rules
import pl.cuyer.rusthub.mechanics_offer_count
import pl.cuyer.rusthub.mechanics_offer_items
import pl.cuyer.rusthub.mechanics_offer_variance
import pl.cuyer.rusthub.mechanics_oil_broadcast
import pl.cuyer.rusthub.mechanics_other
import pl.cuyer.rusthub.mechanics_overgrazing
import pl.cuyer.rusthub.mechanics_overgrazing_enabled
import pl.cuyer.rusthub.mechanics_overgrazing_radius
import pl.cuyer.rusthub.mechanics_packing_radius
import pl.cuyer.rusthub.mechanics_partner_radius
import pl.cuyer.rusthub.mechanics_per_hit
import pl.cuyer.rusthub.mechanics_per_hour
import pl.cuyer.rusthub.mechanics_place_arctic
import pl.cuyer.rusthub.mechanics_place_arid
import pl.cuyer.rusthub.mechanics_place_beach
import pl.cuyer.rusthub.mechanics_place_beachside
import pl.cuyer.rusthub.mechanics_place_clutter
import pl.cuyer.rusthub.mechanics_place_decor
import pl.cuyer.rusthub.mechanics_place_field
import pl.cuyer.rusthub.mechanics_place_forest
import pl.cuyer.rusthub.mechanics_place_forestside
import pl.cuyer.rusthub.mechanics_place_hilltop
import pl.cuyer.rusthub.mechanics_place_jungle
import pl.cuyer.rusthub.mechanics_place_lake
import pl.cuyer.rusthub.mechanics_place_lakeside
import pl.cuyer.rusthub.mechanics_place_ocean
import pl.cuyer.rusthub.mechanics_place_oceanside
import pl.cuyer.rusthub.mechanics_place_rail
import pl.cuyer.rusthub.mechanics_place_railside
import pl.cuyer.rusthub.mechanics_place_river
import pl.cuyer.rusthub.mechanics_place_riverside
import pl.cuyer.rusthub.mechanics_place_roadside
import pl.cuyer.rusthub.mechanics_place_swamp
import pl.cuyer.rusthub.mechanics_place_temperate
import pl.cuyer.rusthub.mechanics_place_tundra
import pl.cuyer.rusthub.mechanics_player_count
import pl.cuyer.rusthub.mechanics_player_distance
import pl.cuyer.rusthub.mechanics_player_stance
import pl.cuyer.rusthub.mechanics_power
import pl.cuyer.rusthub.mechanics_powered_features
import pl.cuyer.rusthub.mechanics_powergrid
import pl.cuyer.rusthub.mechanics_powergrid_note
import pl.cuyer.rusthub.mechanics_powergrid_summary
import pl.cuyer.rusthub.mechanics_predator
import pl.cuyer.rusthub.mechanics_pregnancy
import pl.cuyer.rusthub.mechanics_prey
import pl.cuyer.rusthub.mechanics_price_age_prime
import pl.cuyer.rusthub.mechanics_price_condition_floor
import pl.cuyer.rusthub.mechanics_price_condition_full
import pl.cuyer.rusthub.mechanics_price_full_quality
import pl.cuyer.rusthub.mechanics_price_gene_weight
import pl.cuyer.rusthub.mechanics_price_oldest
import pl.cuyer.rusthub.mechanics_price_rules
import pl.cuyer.rusthub.mechanics_price_summary
import pl.cuyer.rusthub.mechanics_price_wild
import pl.cuyer.rusthub.mechanics_price_worst
import pl.cuyer.rusthub.mechanics_process_interval
import pl.cuyer.rusthub.mechanics_processing
import pl.cuyer.rusthub.mechanics_processing_summary
import pl.cuyer.rusthub.mechanics_production
import pl.cuyer.rusthub.mechanics_production_method
import pl.cuyer.rusthub.mechanics_random_output
import pl.cuyer.rusthub.mechanics_reference_scrap
import pl.cuyer.rusthub.mechanics_refrigerated_time
import pl.cuyer.rusthub.mechanics_refrigeration
import pl.cuyer.rusthub.mechanics_refrigeration_container
import pl.cuyer.rusthub.mechanics_repair_cost
import pl.cuyer.rusthub.mechanics_repair_hits
import pl.cuyer.rusthub.mechanics_repair_required
import pl.cuyer.rusthub.mechanics_repair_tools
import pl.cuyer.rusthub.mechanics_requires_tame
import pl.cuyer.rusthub.mechanics_reset
import pl.cuyer.rusthub.mechanics_respawn
import pl.cuyer.rusthub.mechanics_reward_note
import pl.cuyer.rusthub.mechanics_rounding
import pl.cuyer.rusthub.mechanics_sale_bad
import pl.cuyer.rusthub.mechanics_sale_good
import pl.cuyer.rusthub.mechanics_sale_note
import pl.cuyer.rusthub.mechanics_sale_ok
import pl.cuyer.rusthub.mechanics_sale_wild
import pl.cuyer.rusthub.mechanics_sale_wild_good
import pl.cuyer.rusthub.mechanics_scrap_price
import pl.cuyer.rusthub.mechanics_seconds_short
import pl.cuyer.rusthub.mechanics_sell
import pl.cuyer.rusthub.mechanics_severe_packing
import pl.cuyer.rusthub.mechanics_sex
import pl.cuyer.rusthub.mechanics_shearing
import pl.cuyer.rusthub.mechanics_slow_decay_max
import pl.cuyer.rusthub.mechanics_slow_decay_min
import pl.cuyer.rusthub.mechanics_space_rules
import pl.cuyer.rusthub.mechanics_spawn_slots
import pl.cuyer.rusthub.mechanics_spawns_with
import pl.cuyer.rusthub.mechanics_spoil_time
import pl.cuyer.rusthub.mechanics_spoilage
import pl.cuyer.rusthub.mechanics_stack_share
import pl.cuyer.rusthub.mechanics_stage
import pl.cuyer.rusthub.mechanics_stance_attack
import pl.cuyer.rusthub.mechanics_stance_fear
import pl.cuyer.rusthub.mechanics_stance_ignore
import pl.cuyer.rusthub.mechanics_starting_fullness
import pl.cuyer.rusthub.mechanics_starving
import pl.cuyer.rusthub.mechanics_stir_interval
import pl.cuyer.rusthub.mechanics_stir_time
import pl.cuyer.rusthub.mechanics_stock_behaviour
import pl.cuyer.rusthub.mechanics_swimmer
import pl.cuyer.rusthub.mechanics_taming
import pl.cuyer.rusthub.mechanics_taming_note
import pl.cuyer.rusthub.mechanics_tea_bonus
import pl.cuyer.rusthub.mechanics_terrain
import pl.cuyer.rusthub.mechanics_trading
import pl.cuyer.rusthub.mechanics_trading_summary
import pl.cuyer.rusthub.mechanics_trough_ceiling
import pl.cuyer.rusthub.mechanics_trust_bonded
import pl.cuyer.rusthub.mechanics_trust_cap
import pl.cuyer.rusthub.mechanics_trust_herd
import pl.cuyer.rusthub.mechanics_trust_known
import pl.cuyer.rusthub.mechanics_trust_radius
import pl.cuyer.rusthub.mechanics_trust_tolerated
import pl.cuyer.rusthub.mechanics_unlock_defended
import pl.cuyer.rusthub.mechanics_unlock_follow
import pl.cuyer.rusthub.mechanics_unlock_home
import pl.cuyer.rusthub.mechanics_unlock_lead
import pl.cuyer.rusthub.mechanics_unlock_milk
import pl.cuyer.rusthub.mechanics_unlock_peaceful
import pl.cuyer.rusthub.mechanics_variation
import pl.cuyer.rusthub.mechanics_vendor_cooldown
import pl.cuyer.rusthub.mechanics_vendor_rules
import pl.cuyer.rusthub.mechanics_waste
import pl.cuyer.rusthub.mechanics_water_distance
import pl.cuyer.rusthub.mechanics_water_max_depth
import pl.cuyer.rusthub.mechanics_water_min_depth
import pl.cuyer.rusthub.mechanics_water_per_drink
import pl.cuyer.rusthub.mechanics_water_sources
import pl.cuyer.rusthub.mechanics_water_tank
import pl.cuyer.rusthub.mechanics_wild_condition
import pl.cuyer.rusthub.mechanics_wool_rewards
import pl.cuyer.rusthub.mechanics_wool_trade
import pl.cuyer.rusthub.mechanics_yield
import pl.cuyer.rusthub.minutes_short
import pl.cuyer.rusthub.no
import pl.cuyer.rusthub.output
import pl.cuyer.rusthub.where_to_find
import pl.cuyer.rusthub.yes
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
        livestock(), harvesting(), consumable(), trading(), biofuel(), processing(), powergrid(), helipad(),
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

    private fun animalGroups(animal: Value): List<MechanicGroupUi?> {
        if (animal.fields.isEmpty()) return emptyList()
        val stances = mapOf("Attack" to strings.mechanics_stance_attack,
            "Fear" to strings.mechanics_stance_fear, "Ignore" to strings.mechanics_stance_ignore)
        val kinds = mapOf("Predator" to strings.mechanics_predator, "Prey" to strings.mechanics_prey,
            "Critter" to strings.mechanics_critter, "Swimmer" to strings.mechanics_swimmer,
            "Other" to strings.mechanics_other, "Livestock" to strings.mechanics_livestock)

        fun locations(key: String, title: StringResource): MechanicRowUi? {
            val names = animal[key].entries.mapNotNull { known(it, placeNames) }.distinct()
            return names.takeIf { it.isNotEmpty() }?.let {
                MechanicRowUi(key, label(title), subtitle = it.joinToString(", "))
            }
        }
        val locations = listOfNotNull(locations("foundInBiomes", strings.mechanics_biomes),
            locations("foundInTopologies", strings.mechanics_terrain))
        return listOf(
            group("animal-behaviour", strings.mechanics_behaviour, metrics = listOf(
                metric(strings.mechanics_animal_kind, known(animal["kind"], kinds)),
                metric(strings.mechanics_player_stance, known(animal["playerStance"], stances)),
                metric(strings.mechanics_attacker_stance, known(animal["attackerStance"], stances)),
                fraction(strings.mechanics_flee_health, animal["fleesBelowHealthFraction"]),
                flag(strings.mechanics_corpse, animal["hasCorpse"]),
            )),
            group("animal-location", strings.where_to_find, metrics = listOf(
                number(strings.mechanics_water_distance, animal["maxDistanceFromWater"], " m"),
            ), rows = locations.ifEmpty {
                listOf(MechanicRowUi("location-unavailable", label(strings.mechanics_location_unknown)))
            } + links("spawns-with", animal["spawnsWith"], strings.mechanics_spawns_with)),
            group("animal-attacks", strings.mechanics_attacks, rows =
                animal["attacks"].entries.mapIndexedNotNull { index, attack ->
                    val facts = listOfNotNull(
                        number(strings.mechanics_attack_damage, attack["damage"]),
                        number(strings.mechanics_attack_range, attack["range"], " m"),
                        duration(strings.mechanics_interval, attack["intervalSeconds"]),
                    )
                    if (facts.isEmpty()) null else MechanicRowUi("attack-$index",
                        known(attack["damageType"], mapOf("Bite" to strings.mechanics_bite,
                            "Blunt" to strings.mechanics_blunt)) ?: label(strings.mechanics_attack),
                        metrics = facts.toImmutableList())
                }),
            group("animal-hunts", strings.mechanics_hunts,
                rows = links("hunts", animal["hunts"]), expanded = false),
            group("animal-fears", strings.mechanics_fears,
                rows = links("fears", animal["fears"]), expanded = false),
        )
    }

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
            addAll(animalGroups(animal))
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
            add(group("dung", strings.mechanics_dung,
                metrics = listOf(fraction(strings.mechanics_interval_variation, stock["dung"]["intervalVariance"])), rows =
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
                duration(strings.mechanics_distress_penalty, familiarity["distressPenaltySeconds"]),
                duration(strings.mechanics_forget_time, familiarity["forgetTimeSeconds"]),
                duration(strings.mechanics_trust_cap, familiarity["trustCapSeconds"]),
                fraction(strings.mechanics_curious_chance, familiarity["curiousChance"]),
                number(strings.mechanics_curious_scale, familiarity["curiousFamiliarityScale"], "×"),
                number(strings.mechanics_curious_distance, familiarity["curiousBreakDistance"], " m"),
            ), rows = stock["trustTiers"].entries.mapIndexedNotNull { index, tier ->
                known(tier["tier"], trustNames)?.let { name ->
                    MechanicRowUi("trust-$index", name,
                        subtitle = tier["unlocks"].entries.mapNotNull { known(it, unlockNames) }
                            .joinToString(" · ").takeIf(String::isNotBlank),
                        value = tier["seconds"].number?.let { formatMechanicDuration(it, label) })
                }
            }, summary = strings.mechanics_taming_note))
            add(group("breeding", strings.mechanics_breeding, metrics = listOf(
                flag(strings.mechanics_breeding_enabled, breeding["enabled"]),
                duration(strings.mechanics_breeding_base, breeding["cooldownSeconds"]),
                number(strings.mechanics_max_litter, breeding["maxLitterSize"]),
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
                flag(strings.mechanics_genes_enabled, genetics["genesEnabled"]),
                fraction(strings.mechanics_mutation_chance, genetics["mutationChance"]),
                number(strings.mechanics_inbred_scale, genetics["inbredScale"], "×"),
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
            addAll(livestockDetails(stock))
            if (!isStock) add(group("animal-production", strings.mechanics_production,
                rows = animal["produces"].entries.mapIndexed { index, product ->
                    row("animal-product-$index", product, metrics = listOf(
                        duration(strings.mechanics_interval, product["intervalSeconds"]),
                        duration(strings.mechanics_interval_variation, product["intervalVarianceSeconds"]),
                        number(strings.mechanics_player_distance, product["requiresPlayerWithin"], " m"),
                        metric(strings.mechanics_production_method,
                            known(product["method"], mapOf("Drop" to strings.mechanics_drop))),
                        fraction(strings.chance, product["chance"]),
                        flag(strings.mechanics_requires_tame, product["requiresTame"]),
                    ))
                }))
        }
        return page(if (isStock) "livestock" else "animal",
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

    private fun consumable(): MechanicsPageUi? {
        val food = data["consumableEffect"]
        val effectNames = mapOf(
            "bleeding" to strings.mechanics_effect_bleeding,
            "calories" to strings.mechanics_effect_calories,
            "clotting" to strings.mechanics_effect_clotting,
            "comfort" to strings.mechanics_effect_comfort,
            "cooling" to strings.mechanics_effect_cooling,
            "coretemperaturemaxadjustment" to strings.mechanics_effect_coretemperaturemaxadjustment,
            "coretemperatureminadjustment" to strings.mechanics_effect_coretemperatureminadjustment,
            "crafting_quality" to strings.mechanics_effect_crafting_quality,
            "digestionboost" to strings.mechanics_effect_digestionboost,
            "farming_bettergenes" to strings.mechanics_effect_farming_bettergenes,
            "harvesting" to strings.mechanics_effect_harvesting,
            "health" to strings.mechanics_effect_health,
            "healthovertime" to strings.mechanics_effect_healthovertime,
            "horsedungproductionboost" to strings.mechanics_effect_horsedungproductionboost,
            "horsegallopspeed" to strings.mechanics_effect_horsegallopspeed,
            "hunger_capacity" to strings.mechanics_effect_hunger_capacity,
            "huntervision" to strings.mechanics_effect_huntervision,
            "hydration" to strings.mechanics_effect_hydration,
            "livestockhandling" to strings.mechanics_effect_livestockhandling,
            "max_health" to strings.mechanics_effect_max_health,
            "metabolismbooster" to strings.mechanics_effect_metabolismbooster,
            "ore_yield" to strings.mechanics_effect_ore_yield,
            "poison" to strings.mechanics_effect_poison,
            "radiation" to strings.mechanics_effect_radiation,
            "radiation_resistance" to strings.mechanics_effect_radiation_resistance,
            "scrap_yield" to strings.mechanics_effect_scrap_yield,
            "visioncare" to strings.mechanics_effect_visioncare,
            "warming" to strings.mechanics_effect_warming,
            "wood_yield" to strings.mechanics_effect_wood_yield
        )
        return page("food", strings.mechanics_food, strings.mechanics_food_summary,
            metrics = listOf(number(strings.mechanics_consumed_amount, food["amountToConsume"]),
                fraction(strings.mechanics_condition_loss, food["conditionFractionToLose"])),
            groups = listOf(
                group("food-effects", strings.mechanics_effects, rows =
                    food["effects"].entries.mapIndexedNotNull { index, effect ->
                        val title = known(effect["name"], effectNames) ?: return@mapIndexedNotNull null
                        val amount = effect["value"].number ?: return@mapIndexedNotNull null
                        MechanicRowUi("effect-$index", title,
                            value = formatMechanicNumber(amount) + if (effect["isPercentage"].flag == true) "%" else "",
                            metrics = listOfNotNull(
                                duration(strings.mechanics_duration, effect["duration"]),
                                flag(strings.mechanics_beneficial, effect["isPositiveEffect"]),
                                effect["onlyWorksIfHpLessThan"].number?.takeIf { it > 0 && it < 1 }
                                    ?.let { Metric(strings.mechanics_hp_threshold, formatMechanicFraction(it)) },
                            ).toImmutableList())
                    }),
                group("food-spoilage", strings.mechanics_spoilage,
                    metrics = listOf(food["spoilTimeHours"].number?.takeIf { it > 0 }?.let {
                        Metric(strings.mechanics_spoil_time, formatMechanicNumber(it) + " " + label(strings.hours_short))
                    }), rows = listOf(row("spoils-into", food["spoilsInto"]))),
            ))
    }

    private fun placeRow(id: String, values: Value, title: StringResource): MechanicRowUi? {
        val names = values.entries.mapNotNull { known(it, placeNames) }.distinct()
        return names.takeIf { it.isNotEmpty() }?.let {
            MechanicRowUi(id, label(title), subtitle = it.joinToString(", "))
        }
    }

    private fun livestockDetails(stock: Value): List<MechanicGroupUi?> {
        val grazing = stock["grazing"]
        val needs = stock["needs"]
        val condition = stock["condition"]
        val water = stock["drinkSources"]
        val behaviour = stock["behaviour"]
        return listOf(
            group("grazing", strings.mechanics_grazing, metrics = listOf(
                number(strings.mechanics_food_radius, grazing["searchRadius"], " m"),
                flag(strings.mechanics_overgrazing_enabled, condition["overgrazingEnabled"]),
                number(strings.mechanics_grazes_limit, condition["grazesUntilOvergrazed"]),
                number(strings.mechanics_overgrazing_radius, condition["overgrazedAreaRadius"], " m"),
            ), rows = listOf(
                placeRow("grazing-biomes", grazing["biomes"], strings.mechanics_biomes),
                placeRow("grazing-topologies", grazing["topologies"], strings.mechanics_terrain),
                grazing["splats"].entries.mapNotNull {
                    known(it, mapOf("grass" to strings.mechanics_grass, "forest" to strings.mechanics_place_forest))
                }.takeIf { it.isNotEmpty() }?.let { MechanicRowUi("grazing-ground",
                    label(strings.mechanics_ground), subtitle = it.joinToString(", ")) },
            ), expanded = false),
            group("drinking-rules", strings.mechanics_water_sources, metrics = listOf(
                flag(strings.mechanics_fresh_water, water["freshWaterOnly"]),
                number(strings.mechanics_water_min_depth, water["minDepth"], " m"),
                number(strings.mechanics_water_max_depth, water["maxDepth"], " m"),
                number(strings.mechanics_food_radius, water["searchRadius"], " m"),
            ), rows = listOf(placeRow("drink-places", water["topologies"], strings.mechanics_terrain),
                row("drink-water", water["waterItem"])), expanded = false),
            group("space-rules", strings.mechanics_space_rules, metrics = listOf(
                number(strings.mechanics_packing_radius, needs["packingRadius"], " m"),
                number(strings.mechanics_comfortable_packing, needs["comfortablePacking"]),
                number(strings.mechanics_crowded_packing, needs["crowdedPacking"]),
                number(strings.mechanics_severe_packing, needs["severePacking"]),
            ), expanded = false),
            group("needs-rules", strings.mechanics_needs_rules, metrics = listOf(
                fraction(strings.mechanics_starting_fullness, needs["startingFullness"]),
                fraction(strings.mechanics_starving, needs["starvingThreshold"]),
                fraction(strings.mechanics_consume_threshold, needs["consumeThreshold"]),
                fraction(strings.mechanics_full_contentment, condition["fullContentment"]),
                duration(strings.mechanics_condition_rise, condition["riseSeconds"]),
                duration(strings.mechanics_condition_fall, condition["fallSeconds"]),
            ), expanded = false),
            group("stock-behaviour", strings.mechanics_stock_behaviour, metrics = listOf(
                duration(strings.mechanics_grudge_time, behaviour["grudgeDurationSeconds"]),
                number(strings.mechanics_grudge_range, behaviour["grudgeRange"], " m"),
                duration(strings.mechanics_motherly_time, behaviour["motherlyDurationSeconds"]),
                duration(strings.mechanics_defend_reaction, behaviour["defendReactionTimeSeconds"]),
                fraction(strings.mechanics_frisky, behaviour["friskyThreshold"]),
            ), expanded = false),
            group("corpse-extras", strings.mechanics_extra_corpse,
                rows = links("corpse-extra", stock["corpseExtraItems"]), expanded = false),
            priceFactors(stock["priceFactors"]),
            group("taming-aids", strings.mechanics_taming,
                rows = data["livestockLinks"].fields.values.mapIndexed { index, link ->
                    row("taming-aid-$index", link)
                }, expanded = false),
        )
    }

    private fun priceFactors(prices: Value): MechanicGroupUi? =
        group("price-rules", strings.mechanics_price_rules, metrics = listOf(
            fraction(strings.mechanics_price_condition_floor, prices["conditionFloor"]),
            fraction(strings.mechanics_price_condition_full, prices["conditionFull"]),
            number(strings.mechanics_price_worst, prices["worstScale"], "×"),
            fraction(strings.mechanics_price_age_prime, prices["agePrime"]),
            number(strings.mechanics_price_oldest, prices["oldestScale"], "×"),
            fraction(strings.mechanics_price_wild, prices["wildPenalty"]),
            number(strings.mechanics_price_gene_weight, prices["geneWeight"]),
            number(strings.mechanics_price_full_quality, prices["fullQualityScale"], "×"),
        ), summary = strings.mechanics_price_summary, expanded = false)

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
                    duration(strings.mechanics_hotspot_time, entry["secondsTakenHotspot"]
                        .takeIf { (it.number ?: 0.0) > 0 }),
                ).toImmutableList(), rows = rows.toImmutableList(), initiallyExpanded = index == 0, image = tool.image)
        },
    )

    private fun trading(): MechanicsPageUi? {
        val vendor = data["livestockVendor"]
        val sale = data["livestockSale"]
        val settings = vendor["settings"]
        val groups = buildList {
            add(group("vendor-rules", strings.mechanics_vendor_rules, metrics = listOf(
                number(strings.mechanics_offer_items, settings["offerItems"]),
                number(strings.mechanics_max_offer_items, settings["maxOfferItems"]),
                fraction(strings.mechanics_offer_variance, settings["offerVariance"]),
                fraction(strings.mechanics_generous_chance, settings["generousChance"]),
                fraction(strings.mechanics_generous_min, settings["generousMin"]),
                fraction(strings.mechanics_generous_max, settings["generousMax"]),
                number(strings.mechanics_max_listings, settings["maxAnimalListings"]),
            ), expanded = false))
            add(priceFactors(MechanicValue.Fields(settings.fields.filterKeys { it.startsWith("price") }
                .mapKeys { (key, _) -> key.removePrefix("price").replaceFirstChar { it.lowercase() } })))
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
            )) add(group(key, title,
                metrics = listOf(fraction(strings.mechanics_stack_share, vendor[key]["maxStackShare"])), rows =
                vendor[key]["entries"].entries.mapIndexed { index, reward ->
                row("$key-$index", reward, amount = null, metrics = listOf(
                    metric(strings.amount, numberRange(reward["minAmount"], reward["maxAmount"])),
                    fraction(strings.chance, reward["chance"]),
                    fraction(strings.mechanics_budget_min, reward["minBudget"]),
                    fraction(strings.mechanics_budget_max, reward["maxBudget"]),
                    number(strings.mechanics_rounding, reward["roundTo"]),
                ))
            } + listOf(row("$key-fallback", vendor[key]["fallback"],
                subtitle = label(strings.mechanics_fallback_reward), amount = null,
                metrics = listOf(metric(strings.amount, numberRange(
                    vendor[key]["fallback"]["minAmount"], vendor[key]["fallback"]["maxAmount"]))))),
                summary = strings.mechanics_reward_note, expanded = false))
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
                number(strings.mechanics_calories_per_fuel, generator["caloriesPerFuel"]),
                duration(strings.mechanics_process_interval, generator["processIntervalSeconds"]),
                number(strings.mechanics_input_slots, generator["inputSlots"]),
                number(strings.mechanics_fuel_minute, generator["maxFuelPerMinute"]),
                number(strings.mechanics_fuel_stir, generator["fuelPerStir"]),
                duration(strings.mechanics_stir_time, generator["stirTimeSeconds"]),
                number(strings.mechanics_stir_interval, generator["minutesPerStirAtFullLoad"],
                    " ${label(strings.minutes_short)}"),
            ), groups = listOf(
                group("fuel-output", strings.mechanics_fuel_yield,
                    rows = listOf(row("fuel-output", generator["outputItem"]))),
                group("conversions", strings.mechanics_conversions, rows =
                    generator["conversions"].entries.mapIndexed { index, conversion ->
                        row("conversion-$index", conversion, metrics = listOf(
                            number(strings.mechanics_fuel_yield, conversion["fuelYield"]),
                            flag(strings.mechanics_waste, conversion["isWaste"]),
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
            } + action["randomOutputs"].entries.mapIndexed { outputIndex, output ->
                row("action-$index-random-$outputIndex", output,
                    subtitle = label(strings.mechanics_random_output), metrics = listOf(
                        number(strings.chance, output["chance"], "%"),
                    ))
            } + links("action-$index-fridge", action["refrigeratedContainers"],
                subtitle = strings.mechanics_refrigeration_container)
            if (rows.filterNotNull().isEmpty()) return@mapIndexedNotNull null
            MechanicGroupUi("action-$index", name, action["description"].text,
                metrics = listOfNotNull(
                    number(strings.mechanics_input_amount, action["inputAmount"]),
                    flag(strings.mechanics_tea_bonus, action["harvestingTeaBonus"]),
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
                    rows = repair["ingredients"].entries.mapIndexed { index, ingredient ->
                        row("repair-$index", ingredient, metrics = listOf(
                            number(strings.mechanics_per_hit, ingredient["amountPerHit"]),
                        ))
                    }),
                group("repair-tools", strings.mechanics_repair_tools,
                    rows = repair["repairInfo"]["waysToRepair"].entries.mapIndexed { index, way ->
                        row("repair-tool-$index", way["repairItemLink"], metrics = listOf(
                            duration(strings.mechanics_duration, way["timeToRepairSeconds"]),
                            flag(strings.mechanics_blueprint_required, way["needBlueprint"]),
                            number(strings.mechanics_max_condition_loss, way["maxConditionLostPercent"], "%"),
                            number(strings.mechanics_repair_hits, way["hammerSwings"]),
                        ))
                    }),
                *repair["repairInfo"]["waysToRepair"].entries.mapIndexed { index, way ->
                    group("repair-max-cost-$index", strings.mechanics_maximum_cost,
                        rows = links("repair-max-$index", way["maxRepairCost"]), expanded = false)
                }.toTypedArray(),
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

private val placeNames get() = mapOf(
    "arctic" to strings.mechanics_place_arctic,
    "arid" to strings.mechanics_place_arid,
    "jungle" to strings.mechanics_place_jungle,
    "temperate" to strings.mechanics_place_temperate,
    "tundra" to strings.mechanics_place_tundra,
    "beach" to strings.mechanics_place_beach,
    "beachside" to strings.mechanics_place_beachside,
    "clutter" to strings.mechanics_place_clutter,
    "decor" to strings.mechanics_place_decor,
    "field" to strings.mechanics_place_field,
    "forest" to strings.mechanics_place_forest,
    "forestside" to strings.mechanics_place_forestside,
    "hilltop" to strings.mechanics_place_hilltop,
    "lake" to strings.mechanics_place_lake,
    "lakeside" to strings.mechanics_place_lakeside,
    "ocean" to strings.mechanics_place_ocean,
    "oceanside" to strings.mechanics_place_oceanside,
    "rail" to strings.mechanics_place_rail,
    "railside" to strings.mechanics_place_railside,
    "river" to strings.mechanics_place_river,
    "riverside" to strings.mechanics_place_riverside,
    "roadside" to strings.mechanics_place_roadside,
    "swamp" to strings.mechanics_place_swamp
)
