package pl.cuyer.rusthub.common.user

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.receiveAsFlow
import pl.cuyer.rusthub.util.AuthLogoutLogger

object UserEventController {
    private val _events = Channel<UserEvent>(UNLIMITED)
    val events = _events.receiveAsFlow()

    suspend fun sendEvent(event: UserEvent) {
        if (event is UserEvent.LoggedOut) {
            AuthLogoutLogger.debug("userEvent.logged_out_send")
        }
        _events.send(event)
        if (event is UserEvent.LoggedOut) {
            AuthLogoutLogger.debug("userEvent.logged_out_sent")
        }
    }
}
