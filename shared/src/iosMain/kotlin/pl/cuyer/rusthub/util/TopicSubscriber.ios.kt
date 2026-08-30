package pl.cuyer.rusthub.util

actual class TopicSubscriber {
    actual fun subscribe(topic: String) {
        IosMessagingBridge.subscribeTopic?.invoke(topic)
    }

    actual fun unsubscribe(topic: String) {
        IosMessagingBridge.unsubscribeTopic?.invoke(topic)
    }
}
