package pl.cuyer.rusthub.domain.usecase.electricity

import io.mockk.every
import io.mockk.mockk
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.util.RemoteConfig
import kotlin.test.Test
import kotlin.test.assertEquals

// A mock, so RemoteConfig's constructor (which starts Firebase) never runs.
class GetElectricityRulesUseCaseTest {

    @Test
    fun appliesTheRemoteOverrides() {
        val remoteConfig = mockk<RemoteConfig> {
            every { getString("ELECTRICITY_RULES") } returns """{"Engine.framesPerSecond": 30}"""
        }

        val rules = GetElectricityRulesUseCase(remoteConfig)()

        assertEquals(30.0, rules.param(RuleKeys.FRAMES_PER_SECOND))
    }

    @Test
    fun unsetMeansTheGameValues() {
        val remoteConfig = mockk<RemoteConfig> { every { getString(any()) } returns "" }

        assertEquals(ElectricityRules.Default, GetElectricityRulesUseCase(remoteConfig)())
    }
}
