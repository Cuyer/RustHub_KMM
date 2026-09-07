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
     * @return `false` when no mail client could be launched, so the caller can surface it.
     */
    fun sendEmail(recipient: String, subject: String, body: String = ""): Boolean
}
