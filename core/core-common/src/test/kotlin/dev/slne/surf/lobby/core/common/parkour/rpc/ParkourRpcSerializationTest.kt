package dev.slne.surf.lobby.core.common.parkour.rpc

import dev.slne.surf.lobby.core.common.LobbySerializerModule
import dev.slne.surf.rabbitmq.api.InternalRabbitMQ
import dev.slne.surf.rabbitmq.api.RabbitMQApi
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.serializer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.*

/**
 * Round trips of the [ParkourRpcService] payloads through the CBOR format the RPC connection uses.
 */
@OptIn(InternalRabbitMQ::class, ExperimentalSerializationApi::class)
class ParkourRpcSerializationTest {
    private val cbor = RabbitMQApi.createCbor(LobbySerializerModule.module)

    private fun <T> roundTrip(serializer: KSerializer<T>, value: T): T =
        cbor.decodeFromByteArray(serializer, cbor.encodeToByteArray(serializer, value))

    private val stats = ParkourStatsDto(UUID.randomUUID(), 12, 340, 57, 81_250L)

    @Test
    fun `stats survive a round trip`() {
        assertEquals(stats, roundTrip(ParkourStatsDto.serializer(), stats))
    }

    @Test
    fun `a run survives a round trip`() {
        val run = ParkourRunDto(UUID.randomUUID(), UUID.randomUUID(), 23, 45_000L)

        assertEquals(run, roundTrip(ParkourRunDto.serializer(), run))
    }

    @Test
    fun `a first saved run without previous stats survives a round trip`() {
        val saved = SavedParkourRunDto(previous = null, current = stats)

        assertEquals(saved, roundTrip(SavedParkourRunDto.serializer(), saved))
    }

    @Test
    fun `a saved run with previous stats survives a round trip`() {
        val saved = SavedParkourRunDto(previous = stats.copy(totalRuns = 11, highscore = 40), current = stats)

        assertEquals(saved, roundTrip(SavedParkourRunDto.serializer(), saved))
    }

    @Test
    fun `textures with and without a skin survive a round trip`() {
        val textures = listOf(
            ParkourTextureDto(UUID.randomUUID(), "Steve", "eyJ0ZXh0dXJlcyI6e319"),
            ParkourTextureDto(UUID.randomUUID(), "Alex", ""),
        )

        assertEquals(textures, roundTrip(ListSerializer(ParkourTextureDto.serializer()), textures))
    }

    @Test
    fun `a list of player uuids survives a round trip`() {
        val uuids = listOf(UUID.randomUUID(), UUID.randomUUID())

        assertEquals(uuids, roundTrip(cbor.serializersModule.serializer<List<UUID>>(), uuids))
    }
}
