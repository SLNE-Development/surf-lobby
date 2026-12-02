package dev.slne.surf.lobby.core.client.cosmetic.message

import dev.slne.surf.api.core.messages.adventure.playSound
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.key.Key
import net.kyori.adventure.sound.Sound

/** The sounds of the cosmetic feature. */
object CosmeticSounds {
    private val unlock = Key.key("entity.player.levelup")
    private val purchase = Key.key("entity.experience_orb.pickup")
    private val failure = Key.key("entity.villager.no")

    /** A cosmetic was unlocked (playtime, grant). */
    fun playUnlock(audience: Audience) = play(audience, unlock, 1.2f)

    /** A purchase went through. */
    fun playPurchase(audience: Audience) = play(audience, purchase, 1.0f)

    /** An action was rejected. */
    fun playFailure(audience: Audience) = play(audience, failure, 1.0f)

    private fun play(audience: Audience, key: Key, pitch: Float) {
        audience.playSound(true) {
            type(key)
            source(Sound.Source.MASTER)
            volume(0.8f)
            pitch(pitch)
        }
    }
}
