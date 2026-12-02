package dev.slne.surf.lobby.core.client.cosmetic.access

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.api.cosmetic.result.EquipResult
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.NOW
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.PLAYER
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.cosmetic
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.permissions
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.unlock
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.usePermissions
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.variant
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerState
import dev.slne.surf.lobby.core.client.cosmetic.player.UnlockLookup
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CosmeticUsabilityTest {
    private val none = UnlockLookup.NONE
    private fun owning(vararg unlocks: Pair<String, String?>) =
        CosmeticPlayerState.empty(PLAYER).withUnlocks(unlocks.map { unlock(it.first, it.second) })

    @Test
    fun `a free active cosmetic is usable with the use permission`() {
        val hat = cosmetic("hat")
        assertEquals(Usability.USABLE, CosmeticUsability.check(hat, null, none, usePermissions()))
    }

    @Test
    fun `the use permission is required even for free cosmetics`() {
        val hat = cosmetic("hat")
        assertEquals(Usability.NO_PERMISSION, CosmeticUsability.check(hat, null, none, permissions()))
        assertTrue(CosmeticUsability.isUsable(hat, null, none, permissions("surf.lobby.cosmetic.use.hat")))
    }

    @Test
    fun `disabled or unpublished cosmetics are inactive`() {
        assertEquals(Usability.INACTIVE, CosmeticUsability.check(cosmetic("a", enabled = false), null, none, usePermissions()))
        assertEquals(Usability.INACTIVE, CosmeticUsability.check(cosmetic("b", published = false), null, none, usePermissions()))
    }

    @Test
    fun `purchase playtime and grant cosmetics need an unlock`() {
        for (type in listOf(UnlockType.PURCHASE, UnlockType.PLAYTIME, UnlockType.GRANT)) {
            val hat = cosmetic("hat", unlockType = type)
            assertEquals(Usability.LOCKED, CosmeticUsability.check(hat, null, none, usePermissions()), type.name)
            assertEquals(Usability.USABLE, CosmeticUsability.check(hat, null, owning("hat" to null), usePermissions()), type.name)
        }
    }

    @Test
    fun `premium cosmetics need the premium permission or an unlock`() {
        val hat = cosmetic("hat", unlockType = UnlockType.PREMIUM)
        assertEquals(Usability.PREMIUM_REQUIRED, CosmeticUsability.check(hat, null, none, usePermissions()))
        assertEquals(Usability.USABLE, CosmeticUsability.check(hat, null, none, usePermissions("surf.lobby.cosmetic.premium.hat")))
        assertEquals(Usability.USABLE, CosmeticUsability.check(hat, null, owning("hat" to null), usePermissions()))
    }

    @Test
    fun `a variant must be active and unlocked on its own`() {
        val gold = variant("hat", "gold", unlockType = UnlockType.PURCHASE)
        val hat = cosmetic("hat", variants = listOf(gold))
        assertEquals(Usability.VARIANT_LOCKED, CosmeticUsability.check(hat, gold, none, usePermissions()))
        assertEquals(Usability.USABLE, CosmeticUsability.check(hat, gold, owning("hat" to "gold"), usePermissions()))

        val disabled = gold.copy(enabled = false)
        assertEquals(Usability.VARIANT_INACTIVE, CosmeticUsability.check(hat, disabled, owning("hat" to "gold"), usePermissions()))
    }

    @Test
    fun `a premium variant needs its own premium permission`() {
        val gold = variant("hat", "gold", unlockType = UnlockType.PREMIUM)
        val hat = cosmetic("hat", variants = listOf(gold))
        assertEquals(Usability.VARIANT_LOCKED, CosmeticUsability.check(hat, gold, none, usePermissions("surf.lobby.cosmetic.premium.hat")))
        assertEquals(Usability.USABLE, CosmeticUsability.check(hat, gold, none, usePermissions("surf.lobby.cosmetic.premium.hat.gold")))
    }

    @Test
    fun `the base is checked before the variant`() {
        val gold = variant("hat", "gold")
        val hat = cosmetic("hat", unlockType = UnlockType.PURCHASE, variants = listOf(gold))
        assertEquals(Usability.LOCKED, CosmeticUsability.check(hat, gold, none, usePermissions()))
    }

    @Test
    fun `an unknown variant key is inactive`() {
        val hat = cosmetic("hat")
        assertEquals(Usability.VARIANT_INACTIVE, CosmeticUsability.checkVariantKey(hat, "missing", none, usePermissions()))
        assertEquals(Usability.USABLE, CosmeticUsability.checkVariantKey(hat, null, none, usePermissions()))
    }

    @Test
    fun `the equip check keeps falls back or unequips`() {
        val gold = variant("hat", "gold", unlockType = UnlockType.PURCHASE)
        val hat = cosmetic("hat", variants = listOf(gold))

        assertEquals(EquipCheck.KEEP, CosmeticUsability.equipCheck(hat, null, none, usePermissions()))
        assertEquals(EquipCheck.KEEP, CosmeticUsability.equipCheck(hat, "gold", owning("hat" to "gold"), usePermissions()))
        assertEquals(EquipCheck.BASE_VARIANT, CosmeticUsability.equipCheck(hat, "gold", none, usePermissions()))
        assertEquals(EquipCheck.BASE_VARIANT, CosmeticUsability.equipCheck(hat, "gone", none, usePermissions()))
        assertEquals(EquipCheck.UNEQUIP, CosmeticUsability.equipCheck(hat, null, none, permissions()))
        assertEquals(EquipCheck.UNEQUIP, CosmeticUsability.equipCheck(hat.copy(enabled = false), null, none, usePermissions()))
        assertEquals(EquipCheck.UNEQUIP, CosmeticUsability.equipCheck(null, null, none, usePermissions()))
        assertEquals(EquipCheck.UNEQUIP, CosmeticUsability.equipCheck(cosmetic("wave", slot = CosmeticSlot.EMOTE), null, none, usePermissions()))
    }

    @Test
    fun `a cosmetic is for sale only while not unlocked and in the sale window`() {
        val hat = cosmetic("hat", unlockType = UnlockType.PURCHASE, availableUntil = NOW.plusSeconds(60))
        assertTrue(CosmeticUsability.isAvailableForPurchase(hat, null, NOW, none, usePermissions()))
        assertFalse(CosmeticUsability.isAvailableForPurchase(hat, null, NOW.plusSeconds(60), none, usePermissions()))
        assertFalse(CosmeticUsability.isAvailableForPurchase(hat, null, NOW, owning("hat" to null), usePermissions()))
        assertFalse(CosmeticUsability.isAvailableForPurchase(hat, null, NOW, none, permissions()))
        assertFalse(CosmeticUsability.isAvailableForPurchase(cosmetic("free"), null, NOW, none, usePermissions()))
    }

    @Test
    fun `a variant is for sale only with the base unlocked`() {
        val gold = variant("hat", "gold", unlockType = UnlockType.PURCHASE)
        val hat = cosmetic("hat", unlockType = UnlockType.PURCHASE, variants = listOf(gold))
        assertFalse(CosmeticUsability.isAvailableForPurchase(hat, gold, NOW, none, usePermissions()))
        assertTrue(CosmeticUsability.isAvailableForPurchase(hat, gold, NOW, owning("hat" to null), usePermissions()))
        assertFalse(CosmeticUsability.isAvailableForPurchase(hat, gold, NOW, owning("hat" to null, "hat" to "gold"), usePermissions()))
    }

    @Test
    fun `rejections map to equip results`() {
        assertNull(CosmeticUsability.toEquipRejection("hat", Usability.USABLE))
        assertEquals(EquipResult.Inactive("hat"), CosmeticUsability.toEquipRejection("hat", Usability.INACTIVE))
        assertEquals(EquipResult.NoPermission("hat"), CosmeticUsability.toEquipRejection("hat", Usability.NO_PERMISSION))
        assertEquals(EquipResult.NoPermission("hat"), CosmeticUsability.toEquipRejection("hat", Usability.PREMIUM_REQUIRED))
        assertEquals(EquipResult.NotOwned("hat"), CosmeticUsability.toEquipRejection("hat", Usability.LOCKED))
    }
}
