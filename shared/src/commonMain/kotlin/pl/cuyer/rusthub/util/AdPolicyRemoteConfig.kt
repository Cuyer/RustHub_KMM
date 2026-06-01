package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.ads.AdRemotePolicy
import pl.cuyer.rusthub.domain.model.ads.decodeAdRemotePolicy

fun RemoteConfig.getAdRemotePolicy(): AdRemotePolicy {
    return decodeAdRemotePolicy(getString(RemoteConfigKeys.ADS_POLICY_JSON))
}
