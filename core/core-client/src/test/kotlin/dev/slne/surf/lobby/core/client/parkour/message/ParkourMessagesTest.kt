package dev.slne.surf.lobby.core.client.parkour.message

import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ParkourMessagesTest {

    private val receiver = Audience.empty()

    private fun plain(component: Component) = PlainTextComponentSerializer.plainText().serialize(component)

    @Test
    fun `new highscore names the jumps`() {
        assertEquals(
            "Du hast mit 12 Sprüngen einen neuen Highscore aufgestellt.",
            plain(ParkourMessages.newHighscore(receiver, 12))
        )
    }

    @Test
    fun `action bar shows jumps and time`() {
        assertEquals("» Sprünge: 3 | Zeit: 1m 5s «", plain(ParkourMessages.actionBar(receiver, 3, 65_000L)))
    }

    @Test
    fun `unknown parkour names the identifier`() {
        assertEquals("Der Parkour foo wurde nicht gefunden.", plain(ParkourMessages.unknownParkour(receiver, "foo")))
    }
}
