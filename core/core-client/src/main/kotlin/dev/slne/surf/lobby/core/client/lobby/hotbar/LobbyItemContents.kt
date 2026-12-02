package dev.slne.surf.lobby.core.client.lobby.hotbar

import dev.slne.surf.api.core.messages.Colors
import dev.slne.surf.api.core.messages.adventure.buildText
import dev.slne.surf.lobby.api.visibility.PlayerVisibilityState
import dev.slne.surf.lobby.core.client.i18n.translate
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextColor
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.`object`.ObjectContents
import java.util.*

/**
 * The names and lore lines of the lobby hotbar items, rendered in the language of the player
 * `uuid` who gets the item. Their slots are in [HotbarSlots].
 */
object LobbyItemContents {

    object Navigator {
        private val color = TextColor.color(0xf58442)

        fun name(uuid: UUID) = colored(uuid, color, "lobby.item.navigator-name")

        fun lore(uuid: UUID) = description(
            uuid,
            color,
            listOf("lobby.item.navigator-lore-1", "lobby.item.navigator-lore-2"),
            "lobby.item.navigator-hint"
        )
    }

    object Parkour {
        private val color = TextColor.color(0x03fcc6)

        fun name(uuid: UUID) = colored(uuid, color, "lobby.item.parkour-name")

        fun lore(uuid: UUID) = description(
            uuid,
            color,
            listOf("lobby.item.parkour-lore-1", "lobby.item.parkour-lore-2", "lobby.item.parkour-lore-3"),
            "lobby.item.parkour-hint"
        )
    }

    object Wardrobe {
        private val color = TextColor.color(0xc77dff)

        fun name(uuid: UUID) = colored(uuid, color, "lobby.item.wardrobe-name")

        fun lore(uuid: UUID) = description(
            uuid,
            color,
            listOf("lobby.item.wardrobe-lore-1", "lobby.item.wardrobe-lore-2", "lobby.item.wardrobe-lore-3"),
            "lobby.item.wardrobe-hint"
        )
    }

    object Profile {
        private val color = TextColor.color(0x42f590)

        fun name(playerUuid: UUID) = buildText {
            append(Component.`object`(ObjectContents.playerHead(playerUuid))).color(NamedTextColor.WHITE)
            appendSpace()
            append(colored(playerUuid, color, "lobby.item.profile-name"))
        }

        fun lore(uuid: UUID) = description(
            uuid,
            color,
            listOf("lobby.item.profile-lore-1", "lobby.item.profile-lore-2", "lobby.item.profile-lore-3"),
            "lobby.item.profile-hint"
        )
    }

    object Pushback {
        private val color = TextColor.color(0xf5426c)

        fun name(uuid: UUID) = translate(uuid, "lobby.item.pushback-name")

        /** The lore while the pushback is [enabled] or not. */
        fun lore(uuid: UUID, enabled: Boolean) = description(
            uuid,
            color,
            listOf("lobby.item.pushback-lore-1", "lobby.item.pushback-lore-2"),
            HINT_TOGGLE,
            status = listOf(
                statusLine(translate(uuid, "lobby.item.pushback-enabled"), enabled),
                statusLine(translate(uuid, "lobby.item.pushback-disabled"), !enabled)
            )
        )
    }

    object Visibility {
        private val color = TextColor.color(0x00d0fa)

        fun name(uuid: UUID) = colored(uuid, color, "lobby.item.visibility-name")

        /** The translation key of each state's label in the item's status list. */
        fun labelKey(state: PlayerVisibilityState) = when (state) {
            PlayerVisibilityState.ALL -> "lobby.item.visibility-all"
            PlayerVisibilityState.TEAM -> "lobby.item.visibility-team"
            PlayerVisibilityState.FRIENDS -> "lobby.item.visibility-friends"
            PlayerVisibilityState.NONE -> "lobby.item.visibility-none"
        }

        /** The lore while [current] is active. */
        fun lore(uuid: UUID, current: PlayerVisibilityState) = description(
            uuid,
            color,
            listOf("lobby.item.visibility-lore-1", "lobby.item.visibility-lore-2"),
            HINT_TOGGLE,
            status = PlayerVisibilityState.entries.map { statusLine(translate(uuid, labelKey(it)), it == current) }
        )
    }

    object ElytraBoost {
        fun name(uuid: UUID) = translate(uuid, "lobby.item.elytra-boost-name")
    }

    private const val HINT_TOGGLE = "lobby.item.hint-toggle"

    /** [key] in the item's [color] (the text itself has no colour). */
    private fun colored(uuid: UUID, color: TextColor, key: String) = translate(uuid, key).colorIfAbsent(color)

    /**
     * The lore every hotbar item shares: a description block with [lineKeys], an optional status
     * block and the click [hintKey].
     */
    private fun description(
        uuid: UUID,
        color: TextColor,
        lineKeys: List<String>,
        hintKey: String,
        status: List<Component> = emptyList(),
    ): Array<Component> = buildList {
        add(Component.empty())
        add(translate(uuid, "lobby.item.description-title"))
        lineKeys.forEach { key ->
            add(buildText {
                spacer("-")
                appendSpace()
                append(colored(uuid, color, key))
            })
        }

        if (status.isNotEmpty()) {
            add(Component.empty())
            add(translate(uuid, "lobby.item.status-title"))
            addAll(status)
        }

        add(Component.empty())
        add(translate(uuid, hintKey))
    }.toTypedArray()

    /** One entry of a status list; the [selected] one is indented, green and bold. */
    private fun statusLine(label: Component, selected: Boolean) = buildText {
        if (selected) {
            appendSpace()
            spacer("-")
            appendSpace()
            append(label.colorIfAbsent(Colors.SUCCESS).decorate(TextDecoration.BOLD))
        } else {
            spacer("-")
            appendSpace()
            append(label.colorIfAbsent(Colors.ERROR))
        }
    }
}
