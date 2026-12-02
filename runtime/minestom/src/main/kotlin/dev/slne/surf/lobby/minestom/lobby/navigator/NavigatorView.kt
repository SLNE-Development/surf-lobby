package dev.slne.surf.lobby.minestom.lobby.navigator

import dev.slne.surf.api.core.messages.Colors
import dev.slne.surf.api.core.messages.adventure.playSound
import dev.slne.surf.api.minestom.inventory.framework.dsl.onItemClick
import dev.slne.surf.api.minestom.inventory.framework.dsl.openForPlayer
import dev.slne.surf.api.minestom.inventory.framework.dsl.slot
import dev.slne.surf.api.minestom.inventory.framework.dsl.withItem
import dev.slne.surf.api.minestom.inventory.framework.titleBuilder
import dev.slne.surf.api.minestom.inventory.framework.view.layoutTarget
import dev.slne.surf.api.minestom.inventory.framework.view.onFirstRender
import dev.slne.surf.api.minestom.inventory.framework.view.paginatedSurfView
import dev.slne.surf.api.minestom.inventory.framework.view.pagination.pagination
import dev.slne.surf.api.minestom.inventory.framework.view.settings
import dev.slne.surf.api.minestom.inventory.framework.view.settings.PaginationViewRows
import dev.slne.surf.api.minestom.permission.hasPermission
import dev.slne.surf.lobby.core.client.lobby.config.lobbyConfig
import dev.slne.surf.lobby.core.client.lobby.config.usesExternalEvent
import dev.slne.surf.lobby.core.client.lobby.event.EventJoinAction
import dev.slne.surf.lobby.core.client.lobby.event.decideEventJoin
import dev.slne.surf.lobby.core.client.lobby.location.LobbyLocations
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendEventServerClosed
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendNavigatorRules
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendNavigatorSpawnTeleported
import dev.slne.surf.lobby.core.client.lobby.navigator.LobbySelectorService
import dev.slne.surf.lobby.core.client.lobby.navigator.NavigatorContents
import dev.slne.surf.lobby.core.client.lobby.permission.LobbyPermissions
import dev.slne.surf.lobby.core.client.lobby.queue.LobbyQueue
import dev.slne.surf.lobby.minestom.lobby.hotbar.openWardrobe
import dev.slne.surf.lobby.minestom.lobby.spawn.teleportToSpawn
import dev.slne.surf.lobby.minestom.lobby.spawn.toPos
import dev.slne.surf.lobby.minestom.lobby.util.invisibleItem
import me.devnatan.inventoryframework.View
import me.devnatan.inventoryframework.ViewConfigBuilder
import me.devnatan.inventoryframework.context.RenderContext
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import net.minestom.server.component.DataComponents
import net.minestom.server.coordinate.Pos
import net.minestom.server.entity.Player
import net.minestom.server.item.ItemStack
import net.minestom.server.item.Material
import net.minestom.server.sound.SoundEvent
import java.util.*

/**
 * The navigator: a resource pack background with invisible, labelled buttons for the survival and
 * event server (S, E), the lobby selector (L), the spawn (P), the rules (R) and the wardrobe (C).
 * The labels are rendered for the player who opens it.
 */
object NavigatorView : View() {
    override fun onInit(config: ViewConfigBuilder) {
        config.size(6).cancelInteractions().layout(
            "ASSSAEEEA",
            "ASSSAEEEA",
            "ASSSAEEEA",
            "AAAAAAAAA",
            "LLPPARRCC",
            "LLPPARRCC"
        ).titleBuilder {
            text("ꑈ", Colors.WHITE)
        }
    }

    override fun onFirstRender(render: RenderContext) {
        val uuid = render.player.uuid

        render.layoutSlot('S').withItem(survivalServerItem(uuid)).onClick { click ->
            val player = click.player
            player.closeInventory()

            if (player.hasPermission(LobbyPermissions.INSTANT_JOIN) && click.isLeftClick) {
                LobbyQueue.queueToSurvivalServer(player.uuid)
                return@onClick
            }

            player.teleportWithSound(LobbyLocations.SURVIVAL_TELEPORT.toPos(), pitch = 2.0f)
        }

        render.layoutSlot('E').withItem(eventServerItem(uuid)).onClick { click ->
            val player = click.player
            player.closeInventory()

            if (lobbyConfig.usesExternalEvent) {
                player.teleportWithSound(lobbyConfig.externalEventTeleportLocation.toPos(), pitch = 1.1f)
                return@onClick
            }

            if (player.hasPermission(LobbyPermissions.INSTANT_JOIN) && click.isLeftClick) {
                // Same gate as the event NPC: a closed event server only lets bypass holders in.
                when (decideEventJoin(player.uuid)) {
                    EventJoinAction.QUEUE -> LobbyQueue.queueToEventServer(player.uuid)
                    EventJoinAction.CLOSED_MESSAGE -> player.sendEventServerClosed()
                    EventJoinAction.EXTERNAL_TELEPORT ->
                        player.teleportWithSound(lobbyConfig.externalEventTeleportLocation.toPos(), pitch = 1.1f)
                }
                return@onClick
            }

            player.teleportWithSound(LobbyLocations.EVENT_TELEPORT.toPos(), pitch = 2.0f)
        }

        render.layoutSlot('L').withItem(labeledInvisibleItem(NavigatorContents.lobbySelectorName(uuid))).onClick { click ->
            click.openForPlayer(lobbySelectorView)
        }

        render.layoutSlot('P').withItem(labeledInvisibleItem(NavigatorContents.spawnName(uuid))).onClick { click ->
            val player = click.player
            player.closeInventory()
            player.teleportToSpawn().thenRun {
                player.sendNavigatorSpawnTeleported()
            }
        }

        render.layoutSlot('R').withItem(labeledInvisibleItem(NavigatorContents.rulesName(uuid))).onClick { click ->
            val player = click.player
            player.closeInventory()
            player.sendNavigatorRules()
        }

        render.layoutSlot('C').withItem(labeledInvisibleItem(NavigatorContents.wardrobeName(uuid))).onClick { click ->
            val player = click.player
            player.closeInventory()
            openWardrobe(player)
        }
    }

    private fun survivalServerItem(uuid: UUID) =
        labeledInvisibleItem(NavigatorContents.survivalServerName, NavigatorContents.survivalServerLore(uuid))

    private fun eventServerItem(uuid: UUID) =
        labeledInvisibleItem(NavigatorContents.eventServerName(), NavigatorContents.eventServerLore(uuid))
}

/**
 * The lobby servers of the network ([NavigatorContents.lobbyServers]); clicking one connects there.
 *
 * surf-api's `paginatedSurfView` instances share one class and views are opened by class, so the
 * plugin may only ever create one of them.
 */
val lobbySelectorView = paginatedSurfView("Lobbies") {
    pagination {
        lazySource {
            NavigatorContents.lobbyServers()
        }

        elementFactory { context, builder, _, server ->
            builder.withItem(Material.RECOVERY_COMPASS) {
                displayName(NavigatorContents.lobbyServerName(server))
                lore(*NavigatorContents.lobbyServerLore(context.player.uuid, server).toTypedArray())
            }.onItemClick {
                LobbySelectorService.connect(this.player.uuid, server)
            }
        }
    }

    layoutTarget('L')

    settings {
        paginationViewRows(PaginationViewRows.ONE)
    }

    onFirstRender {
        val uuid = player.uuid
        if (NavigatorContents.lobbyServers().isEmpty()) {
            slot(5, 2) {
                withItem(Material.BARRIER) {
                    displayName(NavigatorContents.noLobbyAvailableName(uuid))
                }
            }
        }
    }
}

private fun Player.teleportWithSound(pos: Pos, pitch: Float) {
    teleport(pos).thenRun {
        playSound(true) {
            type(SoundEvent.ENTITY_ENDERMAN_TELEPORT)
            pitch(pitch)
        }
    }
}

/** A navigator button: no icon of its own (the background shows it), only name and lore. */
private fun labeledInvisibleItem(name: Component, lore: List<Component> = emptyList()): ItemStack {
    var item = invisibleItem().with(
        DataComponents.CUSTOM_NAME,
        name.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE)
    )

    if (lore.isNotEmpty()) {
        item = item.with(
            DataComponents.LORE,
            lore.map { it.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE) }
        )
    }

    return item
}
