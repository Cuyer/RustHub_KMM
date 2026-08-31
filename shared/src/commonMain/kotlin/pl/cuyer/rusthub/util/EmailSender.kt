package pl.cuyer.rusthub.util

expect class EmailSender {
    /**
     * Hands the mail composer off to the platform.
     *
     * @return `false` when no mail client could be launched, so the caller can surface it.
     */
    fun sendEmail(recipient: String, subject: String): Boolean
}
