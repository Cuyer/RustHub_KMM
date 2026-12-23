package pl.cuyer.rusthub.ui.testing



/**
 * Stable, locale-independent identifiers used by UIAutomator (baseline-profile
 * generation, macrobenchmarks) and Robo scripts.
 *
 * These are exposed to the resource-id surface by the topmost
 * `Modifier.semantics { testTagsAsResourceId = true }` applied in
 * [pl.cuyer.rusthub.android.MainActivity]. UIAutomator can then query them
 * with `By.res(<tag>)` and Firebase Test Lab Robo scripts with
 * `"resource_id": "<tag>"`.
 *
 * Mirror of `pl.cuyer.rusthub.baselineprofile.Journeys`'s `Tag.*` constants —
 * the `:baselineprofile` Gradle module cannot depend on the app's runtime
 * classes, so the values must be kept in sync manually.
 */
object TestTags {
    // Onboarding ---------------------------------------------------------------
    const val ONBOARDING_ROOT = "onboarding_root"
    const val ONBOARDING_EMAIL_FIELD = "onboarding_email_field"
    const val ONBOARDING_CONTINUE_EMAIL = "onboarding_continue_email"
    const val ONBOARDING_CONTINUE_GUEST = "onboarding_continue_guest"

    /** Opens the sheet that holds the providers and [ONBOARDING_EMAIL_FIELD]. */
    const val ONBOARDING_HAVE_ACCOUNT = "onboarding_have_account"

    // The first-follow "Get the wipe alert" sheet; the drivers dismiss it
    // when it appears, and a screenshot pass never wants it in a frame.
    const val WIPE_ALERT_PROMPT = "wipe_alert_prompt"
    const val WIPE_ALERT_PROMPT_ALLOW = "wipe_alert_prompt_allow"
    const val WIPE_ALERT_PROMPT_NOT_NOW = "wipe_alert_prompt_not_now"

    // Tagged only while a list refreshes: a screenshot waits for it to go.
    const val PULL_REFRESH_INDICATOR = "pull_refresh_indicator"

    // Bottom navigation --------------------------------------------------------
    const val NAV_SERVERS = "nav_servers"
    const val NAV_ITEMS = "nav_items"
    const val NAV_MONUMENTS = "nav_monuments"
    const val NAV_RAIDS = "nav_raids"

    /** Electricity | Farming behind one bar item. */
    const val NAV_BASE = "nav_base"

    /**
     * Settings is no longer a bar item — this only identifies the nav key.
     * Automation reaches Settings through [SETTINGS_GEAR] instead.
     */
    const val NAV_SETTINGS = "nav_settings"

    // Server -------------------------------------------------------------------
    const val SERVER_LIST = "server_list"
    const val SERVER_LIST_ITEM = "server_list_item"
    const val CONSOLE_SERVER_LIST = "console_server_list"
    const val SERVER_DETAILS_ROOT = "server_details_root"
    const val SERVER_FILTER_FAB = "server_filter_fab"
    const val SERVER_FILTER_APPLY = "server_filter_apply"

    // Item ---------------------------------------------------------------------
    const val ITEM_LIST = "item_list"
    const val ITEM_LIST_ITEM = "item_list_item"
    const val ITEM_DETAILS_ROOT = "item_details_root"

    // Monument -----------------------------------------------------------------
    const val MONUMENT_LIST = "monument_list"
    const val MONUMENT_LIST_ITEM = "monument_list_item"
    const val MONUMENT_DETAILS_ROOT = "monument_details_root"
    const val MONUMENT_TAB_MAP = "monument_tab_map"

    // Raid ---------------------------------------------------------------------
    const val RAID_LIST = "raid_list"
    const val RAID_LIST_ITEM = "raid_list_item"
    const val RAID_FAB = "raid_fab"

    // Farming ------------------------------------------------------------------
    const val FARMING_ROOT = "farming_root"
    const val FARMING_CLONE_LIST = "farming_clone_list"
    const val FARMING_PLAN = "farming_plan"

    // Base / Electricity ---------------------------------------------------------
    const val BASE_SEGMENT_ELECTRICITY = "base_segment_electricity"
    const val BASE_SEGMENT_FARMING = "base_segment_farming"
    const val ELECTRICITY_PLANS_ROOT = "electricity_plans_root"
    const val ELECTRICITY_PLAN_LIST = "electricity_plan_list"
    const val ELECTRICITY_PLAN_ROW = "electricity_plan_row"
    const val ELECTRICITY_NEW_PLAN = "electricity_new_plan"
    const val ELECTRICITY_EDITOR_ROOT = "electricity_editor_root"
    const val ELECTRICITY_UNDO = "electricity_undo"
    const val ELECTRICITY_REDO = "electricity_redo"
    const val ELECTRICITY_MORE = "electricity_more"
    const val ELECTRICITY_SIMULATE = "electricity_simulate"
    const val ELECTRICITY_END_SIMULATION = "electricity_end_simulation"
    const val ELECTRICITY_CLOCK = "electricity_clock"
    const val ELECTRICITY_PROBLEMS = "electricity_problems"
    const val ELECTRICITY_MESSAGE = "electricity_message"
    const val ELECTRICITY_ADD_ELEMENT = "electricity_add_element"
    const val ELECTRICITY_WIRE_MODE = "electricity_wire_mode"
    const val ELECTRICITY_SHEET = "electricity_sheet"
    const val ELECTRICITY_PALETTE_SEARCH = "electricity_palette_search"
    const val ELECTRICITY_PALETTE_TILE = "electricity_palette_tile"

    /**
     * The banner slot, present only once a creative has actually been handed
     * over by the preloader. Journeys wait on this to prove the ad stack ran,
     * rather than assuming it did.
     */
    const val BANNER_AD = "banner_ad"

    // Settings / Subscription / About -----------------------------------------
    const val SETTINGS_GEAR = "settings_gear"
    const val SETTINGS_ROOT = "settings_root"
    const val SETTINGS_THEME = "settings_theme"
    const val SETTINGS_UPGRADE = "settings_upgrade"
    const val SUBSCRIPTION_PLAN_LIST = "subscription_plan_list"
    const val ABOUT_ROOT = "about_root"
}
