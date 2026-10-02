package pl.cuyer.rusthub.data.local.backup

import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.*

/** Security regression: XML policies must never acquire default-all or broad directory includes. */
class BackupPolicyTest {
    private val root = listOf(File(".."), File(".")).first {
        File(it, "androidApp/src/main/AndroidManifest.xml").isFile
    }
    private val allowed = setOf(
        "file:backup/user_preferences.pb",
        "file:backup/clone_library.json",
        "file:androidx.appcompat.app.AppCompatDelegate.application_locales_record_file",
    )

    @Test
    fun autoBackupHasAnAgentAndBothVersionedPolicies() {
        val app = xml("AndroidManifest.xml").getElementsByTagName("application").item(0) as Element
        assertEquals("true", app.getAttribute("android:allowBackup"))
        assertEquals("true", app.getAttribute("android:fullBackupOnly"))
        assertEquals(".RustHubBackupAgent", app.getAttribute("android:backupAgent"))
        assertEquals("@xml/backup_rules", app.getAttribute("android:fullBackupContent"))
        assertEquals("@xml/data_extraction_rules", app.getAttribute("android:dataExtractionRules"))
    }

    @Test
    fun androidElevenAndBothModernTransportModesExcludeAllUnlistedData() {
        val legacy = xml("res/xml/backup_rules.xml").documentElement
        assertEquals("full-backup-content", legacy.tagName)
        assertEquals(allowed, includes(legacy))
        val modern = xml("res/xml/data_extraction_rules.xml")
        listOf("cloud-backup", "device-transfer").forEach { mode ->
            val nodes = modern.getElementsByTagName(mode)
            assertEquals(1, nodes.length, "$mode must be explicit or Android backs up everything")
            assertEquals(allowed, includes(nodes.item(0) as Element))
        }
        assertTrue(allowed.none {
            it.contains("secure_tokens") || it.contains("restore_credentials") ||
                it.startsWith("database:") || it.startsWith("sharedpref:") || it.endsWith(":.")
        })
    }

    private fun includes(element: Element): Set<String> {
        val nodes = element.getElementsByTagName("include")
        return (0 until nodes.length).map {
            val include = nodes.item(it) as Element
            include.getAttribute("domain") + ":" + include.getAttribute("path")
        }.toSet()
    }

    private fun xml(path: String) = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(File(root, "androidApp/src/main/$path"))
}
