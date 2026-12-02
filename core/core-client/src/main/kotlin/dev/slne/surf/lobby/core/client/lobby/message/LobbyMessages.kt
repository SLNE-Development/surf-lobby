package dev.slne.surf.lobby.core.client.lobby.message

import dev.slne.surf.api.core.messages.Colors
import dev.slne.surf.api.core.messages.adventure.buildText
import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.lobby.api.visibility.PlayerVisibilityState
import dev.slne.surf.lobby.core.client.i18n.sendTranslated
import dev.slne.surf.lobby.core.client.i18n.translate
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.event.ClickEvent

/**
 * The chat messages of the lobby feature, in the language of the receiving audience.
 */
object LobbyMessages {

    fun Audience.sendSpawnTeleported() = sendTranslated("lobby.spawn.teleported")

    fun Audience.sendNavigatorSpawnTeleported() = sendTranslated("lobby.navigator.spawn-teleported")

    fun Audience.sendEventServerClosed() = sendTranslated("lobby.event.closed")

    /** The social media channels, one clickable line each (social media NPC). */
    fun Audience.sendNpcSocialMedia() {
        sendTranslated("lobby.npc.social-media")
        sendSocialMediaLink("YouTube", "https://www.youtube.com/@castcraftersmp")
        sendSocialMediaLink("Instagram", "https://www.instagram.com/castcrafter.de/")
        sendSocialMediaLink("TikTok", "https://www.tiktok.com/@castcrafter.de")
    }

    private fun Audience.sendSocialMediaLink(name: String, url: String) = sendText {
        spacer("  » ")
        variableValue(name)
        clickOpensUrl(url)
    }

    fun Audience.sendNpcRules() = sendMessage(
        translate("lobby.npc.rules", "link" to "server.castcrafter.de/rules")
            .clickEvent(ClickEvent.openUrl("https://server.castcrafter.de/rules"))
    )

    fun Audience.sendNavigatorRules() = sendTranslated(
        "lobby.navigator.rules-message",
        "link" to buildText {
            variableValue("docs.castcrafter.de/rules")
            clickOpensUrl("https://docs.castcrafter.de/rules")
        }
    )

    fun Audience.sendPushbackChanged(enabled: Boolean) =
        sendTranslated(if (enabled) "lobby.pushback.enabled" else "lobby.pushback.disabled")

    fun Audience.sendVisibilityChanged(state: PlayerVisibilityState) = when (state) {
        PlayerVisibilityState.ALL -> sendTranslated("lobby.visibility.all")
        PlayerVisibilityState.TEAM -> sendTranslated(
            "lobby.visibility.team",
            "team" to translate("lobby.visibility.team-members").colorIfAbsent(Colors.YELLOW)
        )

        PlayerVisibilityState.FRIENDS -> sendTranslated("lobby.visibility.friends")
        PlayerVisibilityState.NONE -> sendTranslated("lobby.visibility.none")
    }

    fun Audience.sendAlreadyConnecting() = sendTranslated("lobby.connect.already-connecting")

    fun Audience.sendServerUnreachable() = sendTranslated("lobby.connect.unreachable")

    fun Audience.sendParkourUnavailable() = sendTranslated("lobby.unavailable.parkour")

    fun Audience.sendWardrobeUnavailable() = sendTranslated("lobby.unavailable.wardrobe")

    fun Audience.sendProfileUnavailable() = sendTranslated("lobby.unavailable.profile")
}
