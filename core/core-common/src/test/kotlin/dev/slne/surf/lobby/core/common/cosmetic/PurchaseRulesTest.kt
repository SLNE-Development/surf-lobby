package dev.slne.surf.lobby.core.common.cosmetic

import dev.slne.surf.lobby.core.common.cosmetic.CosmeticFixtures.NOW
import dev.slne.surf.lobby.core.common.cosmetic.CosmeticFixtures.cat
import dev.slne.surf.lobby.core.common.cosmetic.CosmeticFixtures.chefHat
import dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseContext
import dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseRules
import dev.slne.surf.lobby.core.common.cosmetic.rpc.PurchaseStart
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.*

class PurchaseRulesTest {
    private val nothingOwned = PurchaseContext(hasBaseUnlock = false, hasVariantUnlock = false, pendingPurchaseId = null)
    private val baseOwned = nothingOwned.copy(hasBaseUnlock = true)

    @Test
    fun `base purchase passes and costs the catalog price`() {
        assertNull(PurchaseRules.check("chef_hat", chefHat, null, NOW, nothingOwned))
        assertEquals(500, PurchaseRules.price(chefHat, null))
        assertEquals(250, PurchaseRules.price(chefHat, "gold"))
    }

    @Test
    fun `unknown and not for sale entries are rejected`() {
        assertEquals(PurchaseStart.UnknownCosmetic("x"), PurchaseRules.check("x", null, null, NOW, nothingOwned))
        assertEquals(PurchaseStart.UnknownVariant("chef_hat", "x"), PurchaseRules.check("chef_hat", chefHat, "x", NOW, baseOwned))
        assertEquals(PurchaseStart.NotForSale("cat", null), PurchaseRules.check("cat", cat, null, NOW, nothingOwned))
        assertEquals(PurchaseStart.NotForSale("chef_hat", null), PurchaseRules.check("chef_hat", chefHat.copy(published = false), null, NOW, nothingOwned))
        assertEquals(PurchaseStart.NotForSale("chef_hat", "veteran"), PurchaseRules.check("chef_hat", chefHat, "veteran", NOW, baseOwned))
    }

    @Test
    fun `sale window applies to base and variants`() {
        val expired = chefHat.copy(availableUntil = NOW)
        assertEquals(PurchaseStart.OutsideSaleWindow("chef_hat"), PurchaseRules.check("chef_hat", expired, null, NOW, nothingOwned))
        assertEquals(PurchaseStart.OutsideSaleWindow("chef_hat"), PurchaseRules.check("chef_hat", expired, "gold", NOW, baseOwned))
    }

    @Test
    fun `ownership rules`() {
        assertEquals(PurchaseStart.AlreadyOwned("chef_hat", null), PurchaseRules.check("chef_hat", chefHat, null, NOW, baseOwned))
        assertEquals(PurchaseStart.BaseNotOwned("chef_hat", "gold"), PurchaseRules.check("chef_hat", chefHat, "gold", NOW, nothingOwned))
        assertNull(PurchaseRules.check("chef_hat", chefHat, "gold", NOW, baseOwned))
        assertEquals(
            PurchaseStart.AlreadyOwned("chef_hat", "gold"),
            PurchaseRules.check("chef_hat", chefHat, "gold", NOW, baseOwned.copy(hasVariantUnlock = true))
        )
    }

    @Test
    fun `a pending purchase of the same entry blocks a second one`() {
        val pending = UUID.randomUUID()
        assertEquals(
            PurchaseStart.AlreadyPending("chef_hat", null, pending),
            PurchaseRules.check("chef_hat", chefHat, null, NOW, nothingOwned.copy(pendingPurchaseId = pending))
        )
    }
}
