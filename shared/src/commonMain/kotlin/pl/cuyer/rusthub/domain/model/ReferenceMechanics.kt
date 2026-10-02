package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Optional reference-data sections. Values retain their source units and keys; presentation
 * selects the facts relevant to each mechanic and owns their labels and formatting.
 *
 * Keeping the tree lossless allows old app versions to cache newer sections without depending
 * on the website's evolving schema. No network JSON type crosses into domain or presentation.
 */
@Serializable
@Immutable
data class ReferenceMechanics(
    val sections: Map<String, MechanicValue> = emptyMap(),
) {
    operator fun get(key: String): MechanicValue? = sections[key]
}

@Serializable
@Immutable
sealed interface MechanicValue {
    @Serializable
    @SerialName("text")
    data class Text(val value: String) : MechanicValue

    /** The original spelling is retained, including decimal precision and exponent notation. */
    @Serializable
    @SerialName("number")
    data class Number(val value: String) : MechanicValue

    @Serializable
    @SerialName("flag")
    data class Flag(val value: Boolean) : MechanicValue

    @Serializable
    @SerialName("fields")
    data class Fields(val values: Map<String, MechanicValue>) : MechanicValue

    @Serializable
    @SerialName("entries")
    data class Entries(val values: List<MechanicValue>) : MechanicValue

    @Serializable
    @SerialName("null")
    data object Absent : MechanicValue
}

/** A named item, animal, or monument reference, independent of its upstream wrapper. */
@Serializable
@Immutable
data class MechanicLink(
    val id: String? = null,
    val name: String? = null,
    val url: String? = null,
    val image: String? = null,
)

operator fun MechanicValue?.get(key: String): MechanicValue? =
    (this as? MechanicValue.Fields)?.values?.get(key)

val MechanicValue?.text: String?
    get() = (this as? MechanicValue.Text)?.value

val MechanicValue?.number: Double?
    get() = (this as? MechanicValue.Number)?.value?.toDoubleOrNull()
        ?.takeIf { it.isFinite() }

val MechanicValue?.flag: Boolean?
    get() = (this as? MechanicValue.Flag)?.value

val MechanicValue?.entries: List<MechanicValue>
    get() = (this as? MechanicValue.Entries)?.values.orEmpty()

val MechanicValue?.fields: Map<String, MechanicValue>
    get() = (this as? MechanicValue.Fields)?.values.orEmpty()

/** Resolves both direct links and the itemLink/entityLink wrappers used by the source. */
val MechanicValue?.link: MechanicLink?
    get() {
        val source = this["itemLink"] ?: this["entityLink"] ?: this
        val name = source["displayName"].text ?: source["name"].text
        val url = source["url"].text ?: source["slug"].text
        if (name.isNullOrBlank() && url.isNullOrBlank()) return null
        return MechanicLink(
            id = source["id"].text,
            name = name,
            url = url,
            image = source["image"].text,
        )
    }
