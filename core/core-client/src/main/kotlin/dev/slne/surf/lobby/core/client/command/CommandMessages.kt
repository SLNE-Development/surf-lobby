package dev.slne.surf.lobby.core.client.command

import dev.slne.surf.api.core.messages.adventure.buildText
import net.kyori.adventure.text.Component

/**
 * The texts every command uses for the same situation, so that "unknown player", "player not
 * online", missing permissions and so on read the same in every feature.
 */
object CommandMessages {
    const val PLAYER_NOT_FOUND = "Der Spieler wurde nicht gefunden."
    const val PLAYER_NOT_ONLINE = "Der Spieler ist nicht online."
    const val NO_PERMISSION = "Dazu hast du keine Berechtigung."
    const val PLAYERS_ONLY = "Diesen Befehl können nur Spieler ausführen."
    const val NOTHING_AVAILABLE = "Hier gibt es für dich nichts zu tun."
    const val SERVICE_UNAVAILABLE = "Der Dienst ist gerade nicht erreichbar. Bitte versuche es später erneut."

    /**
     * Reports that the configuration of [feature] was read from disk again, which took [millis].
     */
    fun configReloaded(feature: String, millis: Long): Component = buildText {
        appendSuccessPrefix()
        success("Die Konfiguration von ")
        variableValue(feature)
        success(" wurde neu geladen (")
        variableValue("${millis}ms")
        success(").")
    }

    /**
     * Reports that reading the configuration of [feature] failed, optionally with the [reason];
     * the old configuration stays active.
     */
    fun configReloadFailed(feature: String, reason: String? = null): Component = buildText {
        appendErrorPrefix()
        error("Die Konfiguration von ")
        variableValue(feature)
        error(" konnte nicht neu geladen werden. Die bisherige Konfiguration bleibt aktiv.")
        if (reason != null) {
            appendSpace()
            spacer("(")
            variableValue(reason)
            spacer(")")
        }
    }
}
