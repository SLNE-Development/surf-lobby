package dev.slne.surf.lobby.core.client.lobby.npc

import dev.slne.surf.api.core.font.toSmallCaps
import dev.slne.surf.api.core.messages.adventure.buildText
import dev.slne.surf.lobby.core.client.i18n.translate
import net.kyori.adventure.text.format.TextDecoration

/**
 * The display names of the lobby NPCs, shared between the platforms.
 */
object LobbyNpcContents {

    val survivalNpcName = buildText {
        note("CastSMP".toSmallCaps()).decorate(TextDecoration.BOLD)
        appendNewline()
        spacer("26.3")
    }

    fun eventNpcName(eventServerDisplayName: String) = buildText {
        primary(eventServerDisplayName.toSmallCaps(), TextDecoration.BOLD)
        appendNewline()
        spacer("26.3")
    }

    val spawnSurvivalNpcName = buildText {
        note("CastSMP".toSmallCaps(), TextDecoration.BOLD)
    }

    val spawnEventNpcName = buildText {
        note("Event".toSmallCaps(), TextDecoration.BOLD)
    }

    val socialMediaNpcName = buildText {
        note("Social Media".toSmallCaps(), TextDecoration.BOLD)
    }

    /**
     * Every player sees the same NPC name and the NPCs cannot show one per viewer, so it is
     * rendered in German.
     */
    fun rulesNpcName() = translate("de", "lobby.npc.rules-name")
}
