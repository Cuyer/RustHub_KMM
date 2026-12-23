package pl.cuyer.rusthub.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.test.Test

/** The semantic colours no Material role covers, each on the surfaces it is drawn on. */
class ExtendedColorsContrastTest {

    private fun cases(
        theme: String,
        scheme: ColorScheme,
        status: Pair<Color, Color>,
        persona: PersonaColors,
        gold: Color,
        accent: Color,
        richText: Color,
    ): List<ContrastCase> {
        val row = scheme.surfaceContainerHigh
        fun onRow(name: String, color: Color) =
            ContrastCase("$theme $name on surfaceContainerHigh", color, row, TEXT_FLOOR)
        return listOf(
            onRow("online", status.first),
            onRow("offline", status.second),
            onRow("persona online", persona.online),
            onRow("persona busy", persona.busy),
            onRow("persona away", persona.away),
            onRow("persona snooze", persona.snooze),
            onRow("persona looking to trade", persona.lookingToTrade),
            onRow("persona looking to play", persona.lookingToPlay),
            onRow("persona offline", persona.offline),
            ContrastCase("$theme gold on a plan", gold, scheme.surfaceContainer, TEXT_FLOOR),
            ContrastCase("$theme gold on a picked plan", gold, scheme.primaryContainer, TEXT_FLOOR),
            ContrastCase("$theme rich text", richText, scheme.surfaceContainer, TEXT_FLOOR),
            ContrastCase("$theme label accent", accent, row, GRAPHIC_FLOOR),
        )
    }

    @Test
    fun `semantic colours read where they are drawn in the light theme`() {
        assertContrast(
            cases(
                theme = "light",
                scheme = lightScheme,
                status = StatusOnlineLight to StatusOfflineLight,
                persona = PersonaColorsLight,
                gold = SubscriptionGoldLight,
                accent = LabelAccentLight,
                richText = RichTextHighlightLight,
            ),
        )
    }

    @Test
    fun `semantic colours read where they are drawn in the dark theme`() {
        assertContrast(
            cases(
                theme = "dark",
                scheme = darkScheme,
                status = StatusOnlineDark to StatusOfflineDark,
                persona = PersonaColorsDark,
                gold = SubscriptionGoldDark,
                accent = LabelAccentDark,
                richText = RichTextHighlightDark,
            ),
        )
    }

    @Test
    fun `an hour without data shows on its card and is not taken for offline`() {
        assertContrast(
            listOf(
                Triple("light", lightScheme, PersonaColorsLight),
                Triple("dark", darkScheme, PersonaColorsDark),
            ).flatMap { (theme, scheme, persona) ->
                val unknown = scheme.noPresenceData
                listOf(
                    ContrastCase("$theme on its card", unknown, scheme.surfaceContainerHigh, 1.5f),
                    ContrastCase("$theme beside offline", unknown, persona.offline, 2.5f),
                )
            },
        )
    }

    @Test
    fun `white artwork reads on the dark surface of either theme`() {
        assertContrast(
            listOf("light" to lightScheme, "dark" to darkScheme).map { (theme, scheme) ->
                ContrastCase("$theme legend", Color.White, scheme.darkSurface, TEXT_FLOOR)
            },
        )
    }

    @Test
    fun `a lost gene's letter reads on its card`() {
        assertContrast(
            listOf(
                Triple("light good", GeneBeneficialLineLight, lightScheme),
                Triple("light bad", GeneHarmfulLineLight, lightScheme),
                Triple("dark good", GeneBeneficialLineDark, darkScheme),
                Triple("dark bad", GeneHarmfulLineDark, darkScheme),
            ).map { (name, line, scheme) ->
                ContrastCase(name, line, scheme.surfaceContainerHigh, TEXT_FLOOR)
            },
        )
    }

    @Test
    fun `a gene's letter reads on its chip`() {
        assertContrast(
            listOf(
                "good" to GeneBeneficialContainer,
                "good, selected" to GeneBeneficialContainerSelected,
                "bad" to GeneHarmfulContainer,
                "bad, selected" to GeneHarmfulContainerSelected,
            ).map { (name, chip) -> ContrastCase(name, GeneOnContainer, chip, TEXT_FLOOR) },
        )
    }
}
