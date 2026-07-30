package pl.cuyer.rusthub.domain.repository.monument

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.Monument

interface MonumentRepository {
    /**
     * Fetches all monuments for [language].
     *
     * The language is sent as a `language` query parameter (not only via the
     * Accept-Language header) so the request URL differs per language and
     * Cloudflare caches each language separately — its default cache key includes
     * the query string but ignores request headers.
     */
    fun getMonuments(language: Language): Flow<Result<List<Monument>>>
}
