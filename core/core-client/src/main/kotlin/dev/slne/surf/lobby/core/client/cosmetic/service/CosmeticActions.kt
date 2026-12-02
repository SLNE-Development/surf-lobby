package dev.slne.surf.lobby.core.client.cosmetic.service

import dev.slne.surf.core.api.i18n.SurfTranslationsApi
import dev.slne.surf.lobby.core.client.i18n.language
import dev.slne.surf.lobby.core.client.cosmetic.catalog.displayName
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.result.EquipResult
import dev.slne.surf.lobby.core.client.cosmetic.access.CosmeticAccess
import dev.slne.surf.lobby.core.client.cosmetic.access.CosmeticUsability
import dev.slne.surf.lobby.core.client.cosmetic.access.Usability
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.cooldown.CooldownResult
import dev.slne.surf.lobby.core.client.cosmetic.cooldown.CosmeticCooldowns
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.lobby.hook.LobbyHooks
import dev.slne.surf.lobby.core.client.i18n.translate
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import java.util.*
import kotlin.time.Duration

/** Whether an emote or gadget may be used now, see [CosmeticActions]. */
sealed interface ActionCheck {
    /** Go ahead; the cooldown was started. Play [cosmetic]. */
    data class Ready(val cosmetic: Cosmetic) : ActionCheck

    /** No emote / no gadget equipped matches. */
    data class Unknown(val input: String) : ActionCheck

    /** The player may not use [cosmetic] ([usability]). */
    data class NotUsable(val cosmetic: Cosmetic, val usability: Usability) : ActionCheck

    /** Still cooling down. */
    data class CoolingDown(val cosmetic: Cosmetic, val remaining: Duration) : ActionCheck

    /** Gadgets are off while the player runs a parkour. */
    data object InParkour : ActionCheck

    /** The message for the player [receiver], `null` for [Ready]. */
    fun message(receiver: Audience): Component? = when (this) {
        is Ready -> null
        is Unknown -> CosmeticMessages.unknownEmote(receiver, input)
        is NotUsable -> CosmeticMessages.equipFailure(
            receiver,
            CosmeticUsability.toEquipRejection(cosmetic.id, usability) ?: EquipResult.Inactive(cosmetic.id),
            cosmetic.displayName(receiver.language()),
        )

        is CoolingDown -> CosmeticMessages.cooldown(receiver, remaining)
        InParkour -> receiver.translate(CosmeticMessages.DISABLED_IN_PARKOUR)
    }
}

/**
 * The checks before an emote is played or a gadget is used (ownership, permissions, parkour,
 * cooldowns). The renderer does the visible part once [ActionCheck.Ready] was returned.
 */
object CosmeticActions {

    /** The emote [input] means: an emote id, or an emote name in any language (case-insensitive). */
    fun findEmote(input: String): Cosmetic? {
        val emotes = CosmeticCatalog.bySlot(CosmeticSlot.EMOTE)
        return emotes.firstOrNull { it.id == input }
            ?: emotes.firstOrNull { emote -> SurfTranslationsApi.languages.any { emote.displayName(it).equals(input, ignoreCase = true) } }
    }

    /** The emotes the player may play now, in catalog order. */
    fun usableEmotes(playerUuid: UUID): List<Cosmetic> =
        CosmeticCatalog.bySlot(CosmeticSlot.EMOTE).filter { CosmeticAccess.canUse(playerUuid, it) }

    /** Checks the emote [input] and starts the shared emote cooldown when it may be played. */
    fun tryPlayEmote(playerUuid: UUID, input: String): ActionCheck {
        val emote = findEmote(input) ?: return ActionCheck.Unknown(input)
        val usability = CosmeticAccess.usability(playerUuid, emote)
        if (!usability.usable) return ActionCheck.NotUsable(emote, usability)
        return when (val cooldown = CosmeticCooldowns.tryUseEmote(playerUuid)) {
            CooldownResult.Ready -> ActionCheck.Ready(emote)
            is CooldownResult.CoolingDown -> ActionCheck.CoolingDown(emote, cooldown.remaining)
        }
    }

    /** Checks the equipped gadget and starts its cooldown when it may be used. */
    fun tryUseGadget(playerUuid: UUID): ActionCheck {
        val resolved = CosmeticAccess.resolveEquipped(playerUuid, CosmeticSlot.GADGET) ?: return ActionCheck.Unknown("")
        if (LobbyHooks.isInParkour(playerUuid)) return ActionCheck.InParkour
        return when (val cooldown = CosmeticCooldowns.tryUseGadget(playerUuid, resolved.cosmetic)) {
            CooldownResult.Ready -> ActionCheck.Ready(resolved.cosmetic)
            is CooldownResult.CoolingDown -> ActionCheck.CoolingDown(resolved.cosmetic, cooldown.remaining)
        }
    }
}
