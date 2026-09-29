package pl.cuyer.rusthub.domain.serialization

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Serializes [ImmutableList] with the wire format of a plain list, so @Serializable domain
 * models can declare compiler-verified stable collection fields without changing any payload.
 * The serialization plugin supplies [elementSerializer] from the field's type argument.
 *
 * The descriptor is renamed rather than shared with [delegate]: androidx.savedstate matches
 * descriptors such as `List<String>` and decodes them straight to an `ArrayList`, skipping
 * [deserialize], so a navigation key holding an [ImmutableList] (`RaidDetail(raid)`) failed
 * its cast when the back stack was restored after process death.
 */
class ImmutableListSerializer<T>(
    elementSerializer: KSerializer<T>,
) : KSerializer<ImmutableList<T>> {
    private val delegate = ListSerializer(elementSerializer)

    override val descriptor: SerialDescriptor =
        SerialDescriptor("pl.cuyer.rusthub.ImmutableList", delegate.descriptor)

    override fun serialize(encoder: Encoder, value: ImmutableList<T>) {
        encoder.encodeSerializableValue(delegate, value)
    }

    override fun deserialize(decoder: Decoder): ImmutableList<T> =
        decoder.decodeSerializableValue(delegate).toImmutableList()
}
