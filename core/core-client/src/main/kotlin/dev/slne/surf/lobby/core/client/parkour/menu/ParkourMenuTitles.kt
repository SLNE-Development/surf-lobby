package dev.slne.surf.lobby.core.client.parkour.menu

import dev.slne.surf.lobby.core.client.i18n.translate
import dev.slne.surf.lobby.core.client.parkour.message.inParkourColor
import net.kyori.adventure.text.Component
import java.util.*

/**
 * The titles the parkour menus are shown under, in the parkour accent colour.
 */
object ParkourMenuTitles {
    const val OVERVIEW = "parkour.menu.title-overview"
    const val STATISTICS = "parkour.menu.title-statistics"

    /** The title [key] for [viewer]. */
    fun title(viewer: UUID, key: String): Component = translate(viewer, key).inParkourColor()
}

/**
 * The texts of the search dialog for player statistics, in the language of [viewer][UUID].
 */
object ParkourSearchTexts {
    fun title(viewer: UUID): Component = translate(viewer, "parkour.search.title").inParkourColor()
    fun body(viewer: UUID): Component = translate(viewer, "parkour.search.body").inParkourColor()
    fun inputLabel(viewer: UUID): Component = translate(viewer, "parkour.search.input")
    fun searchButton(viewer: UUID): Component = translate(viewer, "parkour.search.button")
    fun searchButtonHover(viewer: UUID): Component = translate(viewer, "parkour.search.button-hover")
    fun cancelButton(viewer: UUID): Component = translate(viewer, "parkour.search.cancel")
    fun cancelButtonHover(viewer: UUID): Component = translate(viewer, "parkour.search.cancel-hover")
}
