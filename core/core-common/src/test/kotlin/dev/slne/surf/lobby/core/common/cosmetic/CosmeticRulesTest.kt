package dev.slne.surf.lobby.core.common.cosmetic

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.OutfitItem
import dev.slne.surf.lobby.core.common.cosmetic.CosmeticFixtures.catalog
import dev.slne.surf.lobby.core.common.cosmetic.rpc.OutfitSaveResult
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class CosmeticRulesTest {

    @Test
    fun `ids and variant keys are lower case keys with length limits`() {
        assertTrue(CosmeticRules.isValidCosmeticId("chef_hat"))
        assertTrue(CosmeticRules.isValidCosmeticId("2026-winner"))
        assertFalse(CosmeticRules.isValidCosmeticId("Chef_Hat"))
        assertFalse(CosmeticRules.isValidCosmeticId("_hat"))
        assertFalse(CosmeticRules.isValidCosmeticId("chef.hat"))
        assertFalse(CosmeticRules.isValidCosmeticId("a".repeat(65)))
        assertTrue(CosmeticRules.isValidVariantKey("a".repeat(32)))
        assertFalse(CosmeticRules.isValidVariantKey("a".repeat(33)))
    }

    @Test
    fun `pet names are trimmed and blank names mean the default`() {
        assertEquals("Mietze", CosmeticRules.normalizePetName("  Mietze "))
        assertNull(CosmeticRules.normalizePetName("   "))
        assertNull(CosmeticRules.normalizePetName(null))
    }

    @Test
    fun `pet names are at most 16 characters of plain text`() {
        assertTrue(CosmeticRules.isValidPetName("a".repeat(16)))
        assertFalse(CosmeticRules.isValidPetName("a".repeat(17)))
        assertFalse(CosmeticRules.isValidPetName(""))
        assertFalse(CosmeticRules.isValidPetName("§cRot"))
        assertFalse(CosmeticRules.isValidPetName("Zeile\nzwei"))
        assertFalse(CosmeticRules.isValidPetName(" Mietze"))
    }

    @Test
    fun `outfit names are at most 24 characters after trimming`() {
        assertTrue(CosmeticRules.isValidOutfitName(" Sommer "))
        assertTrue(CosmeticRules.isValidOutfitName("a".repeat(24)))
        assertFalse(CosmeticRules.isValidOutfitName("a".repeat(25)))
        assertFalse(CosmeticRules.isValidOutfitName("  "))
    }

    private fun validate(
        items: List<OutfitItem>,
        position: Int = 0,
        name: String = "Sommer",
        maxOutfits: Int = CosmeticRules.DEFAULT_OUTFIT_LIMIT,
    ) = CosmeticRules.validateOutfit(position, name, items, maxOutfits) { catalog[it] }

    @Test
    fun `valid outfit passes`() {
        assertNull(
            validate(
                listOf(
                    OutfitItem(CosmeticSlot.HEAD, "chef_hat", "gold", null),
                    OutfitItem(CosmeticSlot.PET, "cat"),
                )
            )
        )
        assertNull(validate(emptyList(), position = 8, maxOutfits = CosmeticRules.PREMIUM_OUTFIT_LIMIT))
    }

    @Test
    fun `outfit position is limited by the outfit limit`() {
        assertEquals(OutfitSaveResult.PositionOutOfRange(3, 3), validate(emptyList(), position = 3))
        assertEquals(OutfitSaveResult.PositionOutOfRange(-1, 3), validate(emptyList(), position = -1))
        assertEquals(OutfitSaveResult.PositionOutOfRange(0, 10), validate(emptyList(), maxOutfits = 10))
    }

    @Test
    fun `outfit items are rejected for emotes duplicates unknown ids and wrong slots`() {
        assertEquals(OutfitSaveResult.InvalidName(""), validate(emptyList(), name = ""))
        assertEquals(
            OutfitSaveResult.NotEquippable(CosmeticSlot.EMOTE),
            validate(listOf(OutfitItem(CosmeticSlot.EMOTE, "wave")))
        )
        assertEquals(
            OutfitSaveResult.DuplicateSlot(CosmeticSlot.HEAD),
            validate(listOf(OutfitItem(CosmeticSlot.HEAD, "chef_hat"), OutfitItem(CosmeticSlot.HEAD, "chef_hat")))
        )
        assertEquals(
            OutfitSaveResult.UnknownCosmetic("nope"),
            validate(listOf(OutfitItem(CosmeticSlot.HEAD, "nope")))
        )
        assertEquals(
            OutfitSaveResult.WrongSlot("cat", CosmeticSlot.HEAD, CosmeticSlot.PET),
            validate(listOf(OutfitItem(CosmeticSlot.HEAD, "cat")))
        )
    }

    @Test
    fun `ownership needs an unlock unless the entry is free or premium`() {
        val chefHat = catalog.getValue("chef_hat")
        assertTrue(CosmeticRules.ownsCosmetic(chefHat, hasUnlock = true))
        assertFalse(CosmeticRules.ownsCosmetic(chefHat, hasUnlock = false))
        assertTrue(CosmeticRules.ownsCosmetic(catalog.getValue("cat"), hasUnlock = false))
        assertTrue(CosmeticRules.ownsCosmetic(catalog.getValue("flame_ring"), hasUnlock = false))

        val gold = chefHat.variant("gold")!!
        assertFalse(CosmeticRules.ownsVariant(gold, hasUnlock = false))
        assertTrue(CosmeticRules.ownsVariant(gold, hasUnlock = true))
    }
}
