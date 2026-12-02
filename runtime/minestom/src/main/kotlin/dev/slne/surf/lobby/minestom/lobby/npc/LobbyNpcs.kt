package dev.slne.surf.lobby.minestom.lobby.npc

import dev.slne.surf.api.core.messages.adventure.playSound
import dev.slne.surf.api.minestom.extension.SchedulerManager
import dev.slne.surf.api.minestom.npc.MannequinNpc
import dev.slne.surf.api.minestom.npc.mannequinNpc
import dev.slne.surf.lobby.core.client.lobby.config.lobbyConfig
import dev.slne.surf.lobby.core.client.lobby.config.usesExternalEvent
import dev.slne.surf.lobby.core.client.lobby.event.EventJoinAction
import dev.slne.surf.lobby.core.client.lobby.event.EventServerDisplayName
import dev.slne.surf.lobby.core.client.lobby.event.decideEventJoin
import dev.slne.surf.lobby.core.client.lobby.location.LobbyLocations
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendEventServerClosed
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendNpcRules
import dev.slne.surf.lobby.core.client.lobby.message.LobbyMessages.sendNpcSocialMedia
import dev.slne.surf.lobby.core.client.lobby.npc.LobbyNpcContents
import dev.slne.surf.lobby.core.client.lobby.npc.LobbyNpcSkins
import dev.slne.surf.lobby.core.client.lobby.queue.LobbyQueue
import dev.slne.surf.lobby.minestom.lobby.spawn.toPos
import net.minestom.server.component.DataComponents
import net.minestom.server.coordinate.Pos
import net.minestom.server.entity.EquipmentSlot
import net.minestom.server.entity.Player
import net.minestom.server.entity.PlayerSkin
import net.minestom.server.instance.Instance
import net.minestom.server.item.ItemStack
import net.minestom.server.item.Material
import net.minestom.server.network.player.ResolvableProfile
import net.minestom.server.sound.SoundEvent
import net.minestom.server.timer.Task
import java.time.temporal.ChronoUnit

/**
 * The NPCs of the lobby: survival and event NPC at the ships (queue to the server), the NPCs at
 * the spawn (teleport to the ships, rules) and the social media NPC.
 */
object LobbyNpcs {
    private const val NPC_SCALE = 1.5

    private lateinit var eventNpc: MannequinNpc

    @Volatile
    private var syncTask: Task? = null

    fun spawnAll(instance: Instance) {
        mannequinNpc("survival", instance, LobbyLocations.SURVIVAL_NPC.toPos()) {
            displayName = LobbyNpcContents.survivalNpcName
            profile = LobbyNpcSkins.SURVIVAL.toResolvableProfile()
            scale = NPC_SCALE

            onInteract {
                LobbyQueue.queueToSurvivalServer(it.player.uuid)
            }

            setEquipment(EquipmentSlot.MAIN_HAND, modelItem("nexo:stoned-pickaxe"))
        }

        eventNpc = mannequinNpc("event", instance, LobbyLocations.EVENT_NPC.toPos()) {
            displayName = LobbyNpcContents.eventNpcName(EventServerDisplayName.current)
            profile = LobbyNpcSkins.EVENT.toResolvableProfile()
            scale = NPC_SCALE

            onInteract {
                val player = it.player

                when (decideEventJoin(player.uuid)) {
                    EventJoinAction.EXTERNAL_TELEPORT ->
                        player.teleportWithSound(lobbyConfig.externalEventTeleportLocation.toPos(), pitch = 1.1f)

                    EventJoinAction.QUEUE -> LobbyQueue.queueToEventServer(player.uuid)
                    EventJoinAction.CLOSED_MESSAGE -> player.sendEventServerClosed()
                }
            }

            setEquipment(EquipmentSlot.MAIN_HAND, modelItem("nexo:astronaut-hat"))
        }

        mannequinNpc("spawn_rules", instance, LobbyLocations.SPAWN_RULES.toPos()) {
            displayName = LobbyNpcContents.rulesNpcName()
            profile = LobbyNpcSkins.RULES.toResolvableProfile()
            scale = NPC_SCALE

            onInteract {
                it.player.sendNpcRules()
            }
        }

        mannequinNpc("spawn_survival", instance, LobbyLocations.SPAWN_SURVIVAL.toPos()) {
            displayName = LobbyNpcContents.spawnSurvivalNpcName
            profile = LobbyNpcSkins.SURVIVAL.toResolvableProfile()
            scale = NPC_SCALE

            onInteract {
                it.player.teleportWithSound(LobbyLocations.SURVIVAL_TELEPORT.toPos(), pitch = 1.5f)
            }
        }

        mannequinNpc("spawn_event", instance, LobbyLocations.SPAWN_EVENT.toPos()) {
            displayName = LobbyNpcContents.spawnEventNpcName
            profile = LobbyNpcSkins.EVENT.toResolvableProfile()
            scale = NPC_SCALE

            onInteract {
                val player = it.player

                if (lobbyConfig.usesExternalEvent) {
                    player.teleportWithSound(lobbyConfig.externalEventTeleportLocation.toPos(), pitch = 1.1f)
                } else {
                    player.teleportWithSound(LobbyLocations.EVENT_TELEPORT.toPos(), pitch = 1.5f)
                }
            }
        }

        mannequinNpc("spawn_social_media", instance, LobbyLocations.SPAWN_SOCIAL_MEDIA.toPos()) {
            displayName = LobbyNpcContents.socialMediaNpcName
            profile = LobbyNpcSkins.UNKNOWN.toResolvableProfile()
            scale = NPC_SCALE

            onInteract { it.player.sendNpcSocialMedia() }
        }
    }

    /** Renames the event NPC whenever the event server's display name changes. */
    fun startSyncTask() {
        syncTask = SchedulerManager.buildTask {
            val displayName = EventServerDisplayName.refresh()

            if (displayName != null) {
                eventNpc.updateDisplayName(LobbyNpcContents.eventNpcName(displayName))
            }
        }.repeat(30, ChronoUnit.SECONDS).schedule()
    }

    fun stopSyncTask() {
        syncTask?.cancel()
        syncTask = null
    }

    private fun Player.teleportWithSound(pos: Pos, pitch: Float) {
        teleport(pos).thenRun {
            playSound(true) {
                type(SoundEvent.ENTITY_ENDERMAN_TELEPORT)
                pitch(pitch)
            }
        }
    }

    /** An item the resource pack renders with [model]. */
    private fun modelItem(model: String) =
        ItemStack.builder(Material.PAPER).set(DataComponents.ITEM_MODEL, model).build()

    private fun LobbyNpcSkins.toResolvableProfile() = ResolvableProfile(PlayerSkin(skinValue, skinSignature))
}
