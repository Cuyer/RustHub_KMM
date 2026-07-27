package pl.cuyer.rusthub.util

import com.google.firebase.messaging.FirebaseMessaging
import io.github.aakira.napier.Napier

actual class TopicSubscriber {

    /**
     * Firebase retries topic (un)subscription internally and persists the
     * intent across restarts, so a failure here is logged rather than
     * surfaced - there is nothing useful the caller can do about it.
     */
    actual fun subscribe(topic: String) {
        FirebaseMessaging.getInstance().subscribeToTopic(topic)
            .addOnFailureListener { Napier.w("Failed to subscribe to $topic", it) }
    }

    actual fun unsubscribe(topic: String) {
        FirebaseMessaging.getInstance().unsubscribeFromTopic(topic)
            .addOnFailureListener { Napier.w("Failed to unsubscribe from $topic", it) }
    }
}
