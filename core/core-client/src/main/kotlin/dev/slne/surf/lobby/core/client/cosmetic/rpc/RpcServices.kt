package dev.slne.surf.lobby.core.client.cosmetic.rpc

import dev.slne.surf.lobby.core.client.LobbyClient
import dev.slne.surf.lobby.core.common.cosmetic.rpc.CosmeticRpcService

val cosmeticRpcService by lazy { LobbyClient.rabbitApi.createRpcService<CosmeticRpcService>() }
