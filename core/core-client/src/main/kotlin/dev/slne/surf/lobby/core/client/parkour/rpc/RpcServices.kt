package dev.slne.surf.lobby.core.client.parkour.rpc

import dev.slne.surf.lobby.core.client.LobbyClient
import dev.slne.surf.lobby.core.common.parkour.rpc.ParkourRpcService

val parkourRpcService by lazy { LobbyClient.rabbitApi.createRpcService<ParkourRpcService>() }
