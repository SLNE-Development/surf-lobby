package dev.slne.surf.lobby.core.client.cosmetic.player

import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.NOW
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.PLAYER
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.unlock
import dev.slne.surf.lobby.core.common.cosmetic.rpc.CosmeticPlayerData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CosmeticPlayerStateTest {

    private val data = CosmeticPlayerData(
        playerUuid = PLAYER,
        unlocks = listOf(unlock("hat"), unlock("hat", "gold")),
        styles = listOf(CosmeticStyle("hat", "gold")),
        equipped = listOf(EquippedCosmetic(CosmeticSlot.HEAD, "hat", NOW)),
        outfits = listOf(Outfit(1, 2, "Party")),
    )

    @Test
    fun `player data is split into base and variant unlocks`() {
        val state = CosmeticPlayerState.of(data)
        assertTrue(state.hasUnlock("hat", null))
        assertTrue(state.hasUnlock("hat", "gold"))
        assertFalse(state.hasUnlock("hat", "silver"))
        assertFalse(state.hasUnlock("gold", null))
        assertEquals("hat", state.equippedId(CosmeticSlot.HEAD))
        assertEquals(CosmeticSlot.HEAD, state.slotOf("hat"))
        assertEquals("Party", state.outfits[2]?.name)
    }

    @Test
    fun `a state refers to cosmetics it owns, wears, styles or keeps in an outfit`() {
        val state = CosmeticPlayerState.of(data.copy(outfits = listOf(Outfit(1, 2, "Party", listOf(OutfitItem(CosmeticSlot.BACK, "wings"))))))
        assertTrue(state.references("hat"))
        assertTrue(state.references("wings"))
        assertFalse(state.references("cape"))
    }

    @Test
    fun `equipping the same cosmetic again changes nothing`() {
        val state = CosmeticPlayerState.of(data)
        assertSame(state, state.withEquipped(CosmeticSlot.HEAD, "hat"))
        val emptied = state.withEquipped(CosmeticSlot.HEAD, null)
        assertNull(emptied.equippedId(CosmeticSlot.HEAD))
        assertEquals("cap", emptied.withEquipped(CosmeticSlot.HEAD, "cap").equippedId(CosmeticSlot.HEAD))
    }

    @Test
    fun `a default style removes the stored one`() {
        val state = CosmeticPlayerState.of(data)
        assertNull(state.withStyle(CosmeticStyle("hat")).style("hat"))
        val red = CosmeticColor.fromHex("#FF0000")
        assertEquals(red, state.withStyle(CosmeticStyle("hat", color = red)).style("hat")?.color)
    }

    @Test
    fun `settings fall back to the defaults`() {
        val state = CosmeticPlayerState.empty(PLAYER)
        assertEquals(PetSettings("dog"), state.petSettings("dog"))
        assertEquals(EffectMode.ALWAYS, state.effectSettings("flame").mode)
        val sitting = state.withPetSettings(PetSettings("dog", behavior = PetBehavior.SIT))
        assertEquals(PetBehavior.SIT, sitting.petSettings("dog").behavior)
    }

    @Test
    fun `outfits are added replaced and removed by position`() {
        val state = CosmeticPlayerState.of(data).withOutfit(Outfit(5, 0, "Alltag")).withOutfit(Outfit(6, 2, "Neu"))
        assertEquals(listOf("Alltag", "Neu"), state.outfitList.map { it.name })
        assertEquals(listOf(0), state.withoutOutfit(2).outfits.keys.toList())
    }
}
