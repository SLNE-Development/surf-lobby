package dev.slne.surf.lobby.core.client.lobby.hotbar

import dev.slne.surf.lobby.api.visibility.PlayerVisibilityState
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.*

class LobbyItemContentsTest {
    private val uuid = UUID.randomUUID()

    private fun plain(component: Component) = PlainTextComponentSerializer.plainText().serialize(component)

    @Test
    fun `navigator item has its name, description and hint`() {
        assertEquals("Navigator", plain(LobbyItemContents.Navigator.name(uuid)))
        assertEquals(
            listOf(
                "",
                "Beschreibung:",
                "- Teleport zum Event-Schiff",
                "- Teleport zum Survival-Schiff",
                "",
                "» Klicke, um den Navigator zu öffnen",
            ),
            LobbyItemContents.Navigator.lore(uuid).map(::plain)
        )
    }

    @Test
    fun `visibility lore marks the current state`() {
        val lore = LobbyItemContents.Visibility.lore(uuid, PlayerVisibilityState.TEAM).map(::plain)

        assertEquals(
            listOf("- Alle Spieler", " - Nur Teammitglieder", "- Nur Freunde", "- Keine Spieler"),
            lore.subList(lore.indexOf("Status") + 1, lore.indexOf("Status") + 5)
        )
        assertEquals("» Klicke, um zu wechseln", lore.last())
    }
}
