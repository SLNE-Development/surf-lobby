package dev.slne.surf.lobby.api.cosmetic.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * An opaque RGB colour (no alpha) used for dye colours, title colours and player styles.
 *
 * The canonical text form is `#RRGGBB` with upper-case hex digits; that is exactly what the
 * database stores (`char(7)`, `CHECK (... ~ '^#[0-9A-F]{6}$')`) and what [toHex] and [toString]
 * return. It is serialized in that form as well.
 *
 * ```kotlin
 * CosmeticColor.parse("#ff8800")   // CosmeticColor(#FF8800)
 * CosmeticColor.parse("ff8800")    // CosmeticColor(#FF8800), the '#' is optional
 * CosmeticColor.parse("#f80")      // null, short forms are not accepted
 * ```
 */
@Serializable(with = CosmeticColorSerializer::class)
@JvmInline
value class CosmeticColor private constructor(
    /** The colour as `0xRRGGBB`. */
    val rgb: Int,
) {
    val red: Int get() = (rgb shr 16) and 0xFF
    val green: Int get() = (rgb shr 8) and 0xFF
    val blue: Int get() = rgb and 0xFF

    /** The canonical form `#RRGGBB` (upper case). */
    fun toHex(): String = "#" + rgb.toString(16).uppercase().padStart(6, '0')

    override fun toString(): String = toHex()

    companion object {
        /** The canonical text form as stored in the database. */
        val CANONICAL_PATTERN: Regex = Regex("^#[0-9A-F]{6}$")

        private val LENIENT_PATTERN = Regex("^#?[0-9A-Fa-f]{6}$")

        /** The colour `0xRRGGBB`; fails if [rgb] is outside `0x000000..0xFFFFFF`. */
        fun of(rgb: Int): CosmeticColor {
            require(rgb in 0..0xFFFFFF) { "RGB value out of range: $rgb" }
            return CosmeticColor(rgb)
        }

        /** The colour with the given channels; each must be in `0..255`. */
        fun of(red: Int, green: Int, blue: Int): CosmeticColor {
            require(red in 0..255 && green in 0..255 && blue in 0..255) {
                "Channel out of range: ($red, $green, $blue)"
            }
            return CosmeticColor((red shl 16) or (green shl 8) or blue)
        }

        /**
         * Parses user input: six hex digits in any case, optionally prefixed with `#`, surrounding
         * whitespace ignored. Returns `null` for anything else (short forms, alpha, names).
         */
        fun parse(text: String): CosmeticColor? {
            val trimmed = text.trim()
            if (!LENIENT_PATTERN.matches(trimmed)) return null
            return CosmeticColor(trimmed.removePrefix("#").toInt(16))
        }

        /** Like [parse] but fails with an [IllegalArgumentException] for invalid input. */
        fun fromHex(text: String): CosmeticColor =
            requireNotNull(parse(text)) { "Not a colour in the form #RRGGBB: '$text'" }

        /** Whether [text] is in the canonical form `#RRGGBB` (upper case), as the database requires. */
        fun isCanonical(text: String): Boolean = CANONICAL_PATTERN.matches(text)
    }
}

/** Serializes a [CosmeticColor] as its canonical text `#RRGGBB`. */
object CosmeticColorSerializer : KSerializer<CosmeticColor> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: CosmeticColor) = encoder.encodeString(value.toHex())

    override fun deserialize(decoder: Decoder): CosmeticColor = CosmeticColor.fromHex(decoder.decodeString())
}
