package pl.cuyer.rusthub.data.network.model

import kotlinx.serialization.Serializable

@Serializable
data class ErrorResponse(
    val message: String? = null,
    val cause: String? = null,
    /**
     * Narrows [cause] for a family of failures that share one HTTP status and
     * one exception name but need different handling. Backends predating it
     * send nothing here, and builds predating it ignore it — either way the
     * mapping on [cause] alone still holds.
     */
    val reason: String? = null,
)
