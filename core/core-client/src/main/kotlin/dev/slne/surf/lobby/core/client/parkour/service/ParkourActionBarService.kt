package dev.slne.surf.lobby.core.client.parkour.service

import dev.slne.surf.lobby.core.client.parkour.message.ParkourMessages
import dev.slne.surf.lobby.core.client.parkour.platform.ParkourPlatform

/**
 * Shows everyone currently running a parkour how far they have come.
 *
 * The platform decides how often [sendUpdates] runs; [UPDATE_INTERVAL_MILLIS] is the interval the
 * action bar is written for.
 */
object ParkourActionBarService {

    /**
     * How long an action bar stays up before it is written again.
     */
    const val UPDATE_INTERVAL_MILLIS = 500L

    /**
     * Writes one action bar per player currently running a parkour.
     */
    fun sendUpdates() {
        val now = System.currentTimeMillis()

        ParkourService.parkours.forEach { parkour ->
            parkour.generators.values.forEach { generator ->
                val audience = ParkourPlatform.audience(generator.associatedPlayer)
                    ?: return@forEach

                audience.sendActionBar(ParkourMessages.actionBar(audience, generator.currentIndex, now - generator.startTime))
            }
        }
    }
}
