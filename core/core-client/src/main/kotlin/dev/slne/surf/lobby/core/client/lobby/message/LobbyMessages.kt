package dev.slne.surf.lobby.core.client.lobby.message

import dev.slne.surf.api.core.messages.adventure.sendText
import dev.slne.surf.lobby.api.visibility.PlayerVisibilityState
import net.kyori.adventure.audience.Audience

/**
 * The chat messages of the lobby feature.
 */
object LobbyMessages {

    fun Audience.sendSpawnTeleported() = sendText {
        appendSuccessPrefix()
        success("Du wurdest zum Spawn teleportiert.")
    }

    fun Audience.sendNavigatorSpawnTeleported() = sendText {
        appendInfoPrefix()
        info("Du wurdest zum Spawn teleportiert.")
    }

    fun Audience.sendEventServerClosed() = sendText {
        appendErrorPrefix()
        error("Der Event Server ist aktuell geschlossen!")
    }

    /** The social media channels, one clickable line each (social media NPC). */
    fun Audience.sendNpcSocialMedia() {
        sendText {
            appendInfoPrefix()
            primary("Unsere Social Media Kanäle findest du hier:")
        }
        sendSocialMediaLink("YouTube", "https://www.youtube.com/@castcraftersmp")
        sendSocialMediaLink("Instagram", "https://www.instagram.com/castcrafter.de/")
        sendSocialMediaLink("TikTok", "https://www.tiktok.com/@castcrafter.de")
    }

    private fun Audience.sendSocialMediaLink(name: String, url: String) = sendText {
        spacer("  » ")
        variableValue(name)
        clickOpensUrl(url)
    }

    fun Audience.sendNpcRules() = sendText {
        appendInfoPrefix()
        primary("Das Regelwerk findest du hier: ")
        variableValue("server.castcrafter.de/rules")
        clickOpensUrl("https://server.castcrafter.de/rules")
    }

    fun Audience.sendNavigatorRules() = sendText {
        appendInfoPrefix()
        info("Das Regelwerk findest du hier: ")
        append {
            variableValue("docs.castcrafter.de/rules")
            clickOpensUrl("https://docs.castcrafter.de/rules")
        }
    }

    fun Audience.sendPushbackChanged(enabled: Boolean) = sendText {
        appendInfoPrefix()
        info("Du hast den Pushback ")
        if (enabled) success("aktiviert.") else error("deaktiviert.")
    }

    fun Audience.sendVisibilityChanged(state: PlayerVisibilityState) = sendText {
        appendInfoPrefix()
        when (state) {
            PlayerVisibilityState.ALL -> {
                info("Du siehst jetzt ")
                success("alle Spieler")
            }

            PlayerVisibilityState.TEAM -> {
                info("Du siehst jetzt nur noch ")
                yellow("Teammitglieder")
            }

            PlayerVisibilityState.FRIENDS -> {
                info("Du siehst jetzt ")
                success("nur noch Freunde")
            }

            PlayerVisibilityState.NONE -> {
                info("Du siehst jetzt ")
                error("keine Spieler")
            }
        }
        info(".")
    }

    fun Audience.sendAlreadyConnecting() = sendText {
        appendErrorPrefix()
        error("Du verbindest dich bereits mit einem Server...")
    }

    fun Audience.sendServerUnreachable() = sendText {
        appendErrorPrefix()
        error("Dieser Server ist derzeit nicht erreichbar!")
    }

    fun Audience.sendParkourUnavailable() = sendText {
        appendErrorPrefix()
        error("Der Parkour ist gerade nicht verfügbar.")
    }

    fun Audience.sendWardrobeUnavailable() = sendText {
        appendErrorPrefix()
        error("Die Garderobe ist gerade nicht verfügbar.")
    }

    fun Audience.sendProfileUnavailable() = sendText {
        appendErrorPrefix()
        error("Das Profil ist auf diesem Server gerade nicht verfügbar.")
    }
}
