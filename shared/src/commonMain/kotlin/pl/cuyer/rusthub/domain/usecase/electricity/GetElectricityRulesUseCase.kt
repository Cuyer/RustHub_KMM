package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.parseRuleOverrides
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys

/**
 * The engine's rules with Remote Config's corrections applied. Read when a run starts, so an
 * override fetched mid-session applies to the next run.
 */
class GetElectricityRulesUseCase(private val remoteConfig: RemoteConfig) {
    operator fun invoke(): ElectricityRules =
        ElectricityRules.Default.withOverrides(
            parseRuleOverrides(remoteConfig.getString(RemoteConfigKeys.ELECTRICITY_RULES)),
        )
}
