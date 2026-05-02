package pl.cuyer.rusthub.util

expect class ReviewRequester {
    suspend fun requestReview(): Boolean
    suspend fun requestTestReview(): Boolean
}
