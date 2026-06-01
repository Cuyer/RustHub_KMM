package pl.cuyer.rusthub.domain.exception

open class RaidsException(message: String) : RuntimeException(message)

class RaidLimitException(message: String) : RaidsException(message)
