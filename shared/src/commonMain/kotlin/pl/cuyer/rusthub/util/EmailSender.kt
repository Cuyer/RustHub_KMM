package pl.cuyer.rusthub.util

expect class EmailSender {
    /**
     * Hands the mail composer off to the platform.
     *
     * [body] defaults to empty because most call sites want the user to start from a
     * blank message. The ad report (App Store guideline 2.5.18) is the exception: it
     * prefills a prompt plus the build the report came from, so the support inbox can
     * act on it without a round trip.
     *
     * Suspends because iOS only says whether a mail client took the link through the
     * completion handler of `UIApplication.open(_:options:completionHandler:)`; the
     * synchronous `openURL:` that used to answer has opened nothing since iOS 18.
     *
     * @return `false` when no mail client could be launched, so the caller can surface it.
     */
    suspend fun sendEmail(recipient: String, subject: String, body: String = ""): Boolean
}
