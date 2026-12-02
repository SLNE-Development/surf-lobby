package dev.slne.surf.lobby.core.client.cosmetic.service

import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.NOW
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.PLAYER
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.cosmetic
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.unlock
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.variant
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerState
import dev.slne.surf.lobby.core.client.cosmetic.player.UnlockLookup
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CosmeticServiceRulesTest {
    private val red = CosmeticColor.fromHex("#FF0000")

    @Test
    fun `an outfit applies usable items and skips the rest`() {
        val gold = variant("hat", "gold")
        val catalog = listOf(
            cosmetic("hat", variants = listOf(gold)),
            cosmetic("cape", CosmeticSlot.BACK),
            cosmetic("locked", CosmeticSlot.PET),
        ).associateBy { it.id }
        val outfit = Outfit(
            1, 0, "Party",
            listOf(
                OutfitItem(CosmeticSlot.HEAD, "hat", "gold", red),
                OutfitItem(CosmeticSlot.BACK, "cape"),
                OutfitItem(CosmeticSlot.PET, "locked"),
                OutfitItem(CosmeticSlot.FEET, "deleted"),
                OutfitItem(CosmeticSlot.CHEST, "cape"),
            ),
        )

        val plan = OutfitApplication.plan(outfit, catalog::get) { cosmetic, _ -> cosmetic.id != "locked" }

        assertEquals(listOf("hat", "cape"), plan.apply.map { it.cosmeticId })
        assertEquals(listOf(CosmeticSlot.PET, CosmeticSlot.FEET, CosmeticSlot.CHEST), plan.skipped.map { it.slot })
    }

    @Test
    fun `an outfit item with an unusable or unknown variant is skipped`() {
        val gold = variant("hat", "gold")
        val catalog = mapOf("hat" to cosmetic("hat", variants = listOf(gold)))
        val outfit = Outfit(
            1, 0, "x",
            listOf(OutfitItem(CosmeticSlot.HEAD, "hat", "gold")),
        )
        assertTrue(OutfitApplication.plan(outfit, catalog::get) { _, variant -> variant == null }.apply.isEmpty())

        val unknown = outfit.copy(items = listOf(OutfitItem(CosmeticSlot.HEAD, "hat", "gone")))
        assertTrue(OutfitApplication.plan(unknown, catalog::get) { _, _ -> true }.apply.isEmpty())
    }

    @Test
    fun `a saved outfit contains everything equipped with its style`() {
        val state = CosmeticPlayerState.empty(PLAYER)
            .withEquipped(CosmeticSlot.BACK, "cape", NOW)
            .withEquipped(CosmeticSlot.HEAD, "hat", NOW)
            .withStyle(CosmeticStyle("hat", "gold", red))

        assertEquals(
            listOf(OutfitItem(CosmeticSlot.HEAD, "hat", "gold", red), OutfitItem(CosmeticSlot.BACK, "cape")),
            OutfitApplication.itemsOf(state),
        )
    }

    @Test
    fun `playtime hours are whole hours`() {
        assertEquals(0, PlaytimeClaims.hours(3599))
        assertEquals(1, PlaytimeClaims.hours(3600))
        assertEquals(0, PlaytimeClaims.hours(-5))
        assertEquals(100, PlaytimeClaims.hours(360_000 + 59))
    }

    @Test
    fun `there is something to claim only for reached published playtime entries`() {
        val veteran = variant("hat", "veteran", unlockType = UnlockType.PLAYTIME, playtimeHours = 50)
        val catalog = listOf(
            cosmetic("hat", unlockType = UnlockType.PLAYTIME, playtimeHours = 10, variants = listOf(veteran)),
            cosmetic("draft", unlockType = UnlockType.PLAYTIME, playtimeHours = 1, published = false),
        )
        assertFalse(PlaytimeClaims.hasClaimable(catalog, UnlockLookup.NONE, 9))
        assertTrue(PlaytimeClaims.hasClaimable(catalog, UnlockLookup.NONE, 10))

        val owning = CosmeticPlayerState.empty(PLAYER).withUnlocks(listOf(unlock("hat")))
        assertFalse(PlaytimeClaims.hasClaimable(catalog, owning, 49))
        assertTrue(PlaytimeClaims.hasClaimable(catalog, owning, 50))
    }

    @Test
    fun `the unlock message names the required hours of the entry`() {
        val veteran = variant("hat", "veteran", unlockType = UnlockType.PLAYTIME, playtimeHours = 50)
        val hat = cosmetic("hat", unlockType = UnlockType.PLAYTIME, playtimeHours = 10, variants = listOf(veteran))
        assertEquals(10, PlaytimeClaims.requiredHours(hat, unlock("hat")))
        assertEquals(50, PlaytimeClaims.requiredHours(hat, unlock("hat", "veteran")))
        assertNull(PlaytimeClaims.requiredHours(null, unlock("hat")))
    }
}
