package dev.slne.surf.lobby.core.client.cosmetic.color

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor
import net.kyori.adventure.text.format.TextColor
import net.kyori.adventure.util.RGBLike
import java.util.*
import java.util.concurrent.ConcurrentHashMap

/** Colour helpers for the colour dialog and the renderers. */
object CosmeticColors {
    /** The 12 swatches of the colour dialog. */
    val SWATCHES: List<CosmeticColor> = listOf(
        "#FFFFFF", "#9D9D97", "#1D1D21", "#B02E26",
        "#F9801D", "#FED83D", "#80C71F", "#5E7C16",
        "#3AB3DA", "#3C44AA", "#8932B8", "#F38BAA",
    ).map(CosmeticColor::fromHex)

    /** How many recently used colours are kept per player. */
    const val RECENT_LIMIT = 6

    /**
     * Parses user input (`#ff8800`, `FF8800`, surrounding spaces); `null` for anything else.
     * Same as [CosmeticColor.parse].
     */
    fun parse(input: String): CosmeticColor? = CosmeticColor.parse(input)

    fun toTextColor(color: CosmeticColor): TextColor = TextColor.color(color.rgb)

    fun fromRgb(color: RGBLike): CosmeticColor = CosmeticColor.of(color.red(), color.green(), color.blue())

    /** [recent] with [color] moved to the front, without duplicates, at most [limit] entries. */
    fun remember(recent: List<CosmeticColor>, color: CosmeticColor, limit: Int = RECENT_LIMIT): List<CosmeticColor> =
        (listOf(color) + recent.filter { it != color }).take(limit)
}

/** Converts to an Adventure colour (e.g. for `dyed_color`). */
fun CosmeticColor.toTextColor(): TextColor = CosmeticColors.toTextColor(this)

/**
 * The colours a player used recently, kept in memory on this server only (spec 7.8) and dropped
 * when they quit.
 */
object RecentColors {
    private val byPlayer = ConcurrentHashMap<UUID, List<CosmeticColor>>()

    fun recent(playerUuid: UUID): List<CosmeticColor> = byPlayer[playerUuid].orEmpty()

    fun remember(playerUuid: UUID, color: CosmeticColor) {
        byPlayer.compute(playerUuid) { _, recent -> CosmeticColors.remember(recent.orEmpty(), color) }
    }

    fun forget(playerUuid: UUID) {
        byPlayer.remove(playerUuid)
    }
}
