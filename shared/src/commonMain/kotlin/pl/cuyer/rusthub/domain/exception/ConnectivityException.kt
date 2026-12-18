package pl.cuyer.rusthub.domain.exception

open class ConnectivityException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

class NetworkUnavailableException(message: String) : ConnectivityException(message)
class TimeoutException(message: String) : ConnectivityException(message)
