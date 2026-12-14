package pl.cuyer.rusthub.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.presentation.navigation.ConsoleServerDetails
import pl.cuyer.rusthub.presentation.navigation.ElectricityEditor
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every back stack is saved polymorphically as NavKey. A destination missing from
 * [appDestinationSavedStateConfiguration] throws in onSaveInstanceState the moment the
 * user leaves the app with it on a stack.
 */
class AppDestinationSavedStateTest {
    private val module = appDestinationSavedStateConfiguration.serializersModule

    @Test
    fun everyDeclaredDestinationIsRegisteredForBackStackSaving() {
        val source = File("src/commonMain/kotlin/pl/cuyer/rusthub/presentation/navigation/Destination.kt").readText()
        val names = Regex("""@SerialName\("([^"]+)"\)""").findAll(source).map { it.groupValues[1] }.toList()
        assertTrue(names.size >= 25, "parsed ${names.size} destinations")
        val missing = names.filter { module.getPolymorphic(NavKey::class, it) == null }
        assertEquals(emptyList(), missing)
    }

    @Test
    fun consoleDetailsSurvivesABackStackRoundTrip() {
        val json = Json { serializersModule = module }
        val key: NavKey = ConsoleServerDetails("9984f27", "Rustic Age")
        val encoded = json.encodeToString(PolymorphicSerializer(NavKey::class), key)
        assertEquals(key, json.decodeFromString(PolymorphicSerializer(NavKey::class), encoded))
    }

    @Test
    fun electricityEditorSurvivesABackStackRoundTrip() {
        val json = Json { serializersModule = module }
        val key: NavKey = ElectricityEditor("p1")
        val encoded = json.encodeToString(PolymorphicSerializer(NavKey::class), key)
        assertEquals(key, json.decodeFromString(PolymorphicSerializer(NavKey::class), encoded))
    }
}
