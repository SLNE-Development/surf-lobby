package dev.slne.surf.lobby.core.common.cosmetic

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.api.cosmetic.result.GrantResult
import dev.slne.surf.lobby.core.common.cosmetic.CosmeticFixtures.catalog
import dev.slne.surf.lobby.core.common.cosmetic.validation.GrantRules
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GrantRulesTest {
    private fun check(id: String, variantKey: String? = null, requiredSlot: CosmeticSlot? = null) =
        GrantRules.check(id, catalog[id], variantKey, requiredSlot)

    @Test
    fun `grantable entries pass without a slot restriction`() {
        assertNull(check("grapple"))
        assertNull(check("chef_hat"))
        assertNull(check("chef_hat", "veteran"))
        assertNull(check("event_winner_2026"))
    }

    @Test
    fun `unknown entries and free or premium entries are rejected`() {
        assertEquals(GrantResult.UnknownCosmetic("missing"), check("missing"))
        assertEquals(GrantResult.UnknownVariant("chef_hat", "missing"), check("chef_hat", "missing"))
        assertEquals(GrantResult.NotGrantable("cat", null, UnlockType.FREE), check("cat"))
        assertEquals(GrantResult.NotGrantable("flame_ring", null, UnlockType.PREMIUM), check("flame_ring"))
    }

    @Test
    fun `a slot restriction only lets cosmetics of that slot through`() {
        assertNull(check("event_winner_2026", requiredSlot = CosmeticSlot.TROPHY))
        assertEquals(
            GrantResult.WrongSlot("grapple", CosmeticSlot.GADGET, CosmeticSlot.TROPHY),
            check("grapple", requiredSlot = CosmeticSlot.TROPHY),
        )
        // The slot is checked before the variant and the unlock type.
        assertEquals(
            GrantResult.WrongSlot("chef_hat", CosmeticSlot.HEAD, CosmeticSlot.TROPHY),
            check("chef_hat", "missing", CosmeticSlot.TROPHY),
        )
        assertEquals(GrantResult.UnknownCosmetic("missing"), check("missing", requiredSlot = CosmeticSlot.TROPHY))
    }

    @Test
    fun `a restricted revoke needs a known cosmetic of that slot`() {
        assertTrue(GrantRules.mayRevoke(catalog["event_winner_2026"], CosmeticSlot.TROPHY))
        assertFalse(GrantRules.mayRevoke(catalog["grapple"], CosmeticSlot.TROPHY))
        assertFalse(GrantRules.mayRevoke(null, CosmeticSlot.TROPHY))
        assertTrue(GrantRules.mayRevoke(catalog["grapple"], null))
        assertTrue(GrantRules.mayRevoke(null, null))
    }
}
