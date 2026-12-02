package dev.slne.surf.lobby.core.client.lobby.hotbar

import dev.slne.surf.api.core.font.toSmallCaps
import dev.slne.surf.api.core.messages.adventure.buildText
import dev.slne.surf.lobby.api.visibility.PlayerVisibilityState
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextColor
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.`object`.ObjectContents
import java.util.*

/**
 * The names and lore lines of the lobby hotbar items. Their slots are in [HotbarSlots].
 */
object LobbyItemContents {

    object Navigator {
        private val color = TextColor.color(0xf58442)

        val name = coloredName(color, "Navigator")

        val lore = description(
            color,
            listOf("Teleport zum Event-Schiff", "Teleport zum Survival-Schiff"),
            "» Klicke, um den Navigator zu öffnen"
        )
    }

    object Parkour {
        private val color = TextColor.color(0x03fcc6)

        val name = coloredName(color, "Parkour")

        val lore = description(
            color,
            listOf("Starte den Lobby Parkour", "Siehe Statistiken an", "Stelle neue Rekorde auf"),
            "» Klicke, um das Parkour Menu zu öffnen"
        )
    }

    object Wardrobe {
        private val color = TextColor.color(0xc77dff)

        val name = coloredName(color, "Garderobe")

        val lore = description(
            color,
            listOf("Rüste Kosmetik aus", "Stelle Outfits zusammen", "Siehe deine Trophäen an"),
            "» Klicke, um die Garderobe zu öffnen"
        )
    }

    object Profile {
        private val color = TextColor.color(0x42f590)

        fun name(playerUuid: UUID) = buildText {
            append(Component.`object`(ObjectContents.playerHead(playerUuid))).color(NamedTextColor.WHITE)
            appendSpace()
            text("Dein Profil", color)
        }

        val lore = description(
            color,
            listOf("Bearbeite dein Profil", "Siehe deine Freunde an", "Neuste Informationen zu deinem Clan"),
            "» Klicke, um dein Profil zu öffnen"
        )
    }

    object Pushback {
        private val color = TextColor.color(0xf5426c)

        val name = buildText { variableValue("Pushback") }

        /** The lore while the pushback is [enabled] or not. */
        fun lore(enabled: Boolean) = description(
            color,
            listOf("Pushback steuern", "Pushback aktivieren oder deaktivieren"),
            "» Klicke, um zu wechseln",
            status = listOf(statusLine("Aktiviert", enabled), statusLine("Deaktiviert", !enabled))
        )
    }

    object Visibility {
        private val color = TextColor.color(0x00d0fa)

        val name = coloredName(color, "Spieler-Sichtbarkeit")

        /** The label of each state in the item's status list. */
        fun label(state: PlayerVisibilityState) = when (state) {
            PlayerVisibilityState.ALL -> "Alle Spieler"
            PlayerVisibilityState.TEAM -> "Nur Teammitglieder"
            PlayerVisibilityState.FRIENDS -> "Nur Freunde"
            PlayerVisibilityState.NONE -> "Keine Spieler"
        }

        /** The lore while [current] is active. */
        fun lore(current: PlayerVisibilityState) = description(
            color,
            listOf(
                "Spielersichtbarkeit steuern",
                "Zwischen allen Spielern, Teammitgliedern und keinen Spielern wechseln"
            ),
            "» Klicke, um zu wechseln",
            status = PlayerVisibilityState.entries.map { statusLine(label(it), it == current) }
        )
    }

    object ElytraBoost {
        val name = buildText { variableValue("Elytra Boost") }
    }

    private fun coloredName(color: TextColor, text: String) = buildText { text(text, color) }

    /**
     * The lore every hotbar item shares: a description block with [lines], an optional status
     * block and the click [hint].
     */
    private fun description(
        color: TextColor,
        lines: List<String>,
        hint: String,
        status: List<Component> = emptyList(),
    ): Array<Component> = buildList {
        add(Component.empty())
        add(buildText { variableValue("Beschreibung:".toSmallCaps()) })
        lines.forEach { line ->
            add(buildText {
                spacer("-")
                appendSpace()
                text(line, color)
            })
        }

        if (status.isNotEmpty()) {
            add(Component.empty())
            add(buildText { variableValue("Status".toSmallCaps()) })
            addAll(status)
        }

        add(Component.empty())
        add(buildText { spacer(hint) })
    }.toTypedArray()

    /** One entry of a status list; the [selected] one is indented, green and bold. */
    private fun statusLine(text: String, selected: Boolean) = buildText {
        if (selected) {
            appendSpace()
            spacer("-")
            appendSpace()
            success(text, TextDecoration.BOLD)
        } else {
            spacer("-")
            appendSpace()
            error(text)
        }
    }
}
