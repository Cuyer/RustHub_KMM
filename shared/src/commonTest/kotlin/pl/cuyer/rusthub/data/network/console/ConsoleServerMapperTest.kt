package pl.cuyer.rusthub.data.network.console

import pl.cuyer.rusthub.data.network.console.mapper.toDomain
import pl.cuyer.rusthub.data.network.console.model.ConsoleMonumentDto
import pl.cuyer.rusthub.data.network.console.model.ConsoleServerDto
import pl.cuyer.rusthub.data.network.console.model.PagedConsoleServersDto
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.domain.model.ConsoleDifficulty
import pl.cuyer.rusthub.domain.model.ConsoleMonument
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleRegion
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.WipeSchedule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class ConsoleServerMapperTest {
    private val dto = ConsoleServerDto(
        hashId = "8966b66",
        name = "Bloodforge 67 [Monthly]",
        region = "EUROPE",
        platform = "PSN",
        official = true,
        maxPlayers = 200,
        seed = 1234L,
        worldSize = 4500,
        teamLimit = 4,
        pve = true,
        difficulty = "HARDCORE",
        gatherRate = 2.0,
        lootRate = 1.5,
        stackRate = 3.0,
        wipeSchedule = "WEEKLY",
        blueprintWipeSchedule = "MONTHLY",
        monumentCount = 2,
        tags = listOf("Official", "d11_save_wipe_weekly"),
        isFavorite = true,
        lastWipeAt = Instant.parse("2026-12-06T10:00:00Z"),
        lastSeenAt = Instant.parse("2026-12-06T12:17:00Z"),
        monuments = listOf(ConsoleMonumentDto("lighthouse", 2)),
    )

    @Test
    fun mapsEveryField() {
        assertEquals(
            ConsoleServer(
                hashId = "8966b66",
                name = "Bloodforge 67 [Monthly]",
                region = ConsoleRegion.EUROPE,
                platform = ConsolePlatform.PSN,
                official = true,
                maxPlayers = 200,
                seed = 1234L,
                worldSize = 4500,
                teamLimit = 4,
                pve = true,
                difficulty = ConsoleDifficulty.HARDCORE,
                gatherRate = 2.0,
                lootRate = 1.5,
                stackRate = 3.0,
                wipeSchedule = WipeSchedule.WEEKLY,
                blueprintWipeSchedule = WipeSchedule.MONTHLY,
                monumentCount = 2,
                tags = listOf("Official", "d11_save_wipe_weekly"),
                isFavorite = true,
                lastWipeAt = Instant.parse("2026-12-06T10:00:00Z"),
                lastSeenAt = Instant.parse("2026-12-06T12:17:00Z"),
                monuments = listOf(ConsoleMonument("lighthouse", 2)),
            ),
            dto.toDomain(),
        )
    }

    @Test
    fun unknownPlatformIsCrossplayAndUnknownEnumsAreNull() {
        val server = dto.copy(
            platform = "SWITCH",
            region = "ANTARCTICA",
            difficulty = "NIGHTMARE",
            wipeSchedule = "FORTNIGHTLY",
            blueprintWipeSchedule = null,
        ).toDomain()
        assertEquals(ConsolePlatform.CROSSPLAY, server.platform)
        assertNull(server.region)
        assertNull(server.difficulty)
        assertNull(server.wipeSchedule)
        assertNull(server.blueprintWipeSchedule)
        assertEquals(ConsolePlatform.XBL, dto.copy(platform = "XBL").toDomain().platform)
        assertEquals(ConsolePlatform.CROSSPLAY, dto.copy(platform = "CROSSPLAY").toDomain().platform)
    }

    // Without the count the filter sheet cannot say how many servers a filter keeps.
    @Test
    fun totalItemsIsReadFromThePage() {
        val json = Json { ignoreUnknownKeys = true }

        val counted = json.decodeFromString<PagedConsoleServersDto>(
            """{"servers":[],"total_pages":3,"total_items":61}"""
        ).toDomain()
        val uncounted = json.decodeFromString<PagedConsoleServersDto>(
            """{"servers":[],"total_pages":3}"""
        ).toDomain()

        assertEquals(61, counted.totalItems)
        assertNull(uncounted.totalItems)
    }
}
