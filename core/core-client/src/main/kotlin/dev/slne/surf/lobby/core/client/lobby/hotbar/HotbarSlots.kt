package dev.slne.surf.lobby.core.client.lobby.hotbar

/**
 * The hotbar layout of the lobby. Slots 3 and 7 stay empty.
 */
object HotbarSlots {
    const val VISIBILITY = 0
    const val PARKOUR = 1
    const val PUSHBACK = 2
    const val NAVIGATOR = 4
    const val WARDROBE = 5

    /** Filled by the cosmetic feature with the equipped gadget. */
    const val GADGET = 6
    const val PROFILE = 8

    /** The slot a joining player holds. */
    const val HELD_ON_JOIN = NAVIGATOR
}
