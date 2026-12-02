package dev.slne.surf.lobby.core.common.cosmetic

import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.core.common.cosmetic.CosmeticFixtures.NOW
import dev.slne.surf.lobby.core.common.cosmetic.CosmeticFixtures.catalog
import dev.slne.surf.lobby.core.common.cosmetic.CosmeticFixtures.chefHat
import dev.slne.surf.lobby.core.common.cosmetic.CosmeticFixtures.flameRing
import dev.slne.surf.lobby.core.common.cosmetic.CosmeticFixtures.grapple
import dev.slne.surf.lobby.core.common.cosmetic.CosmeticFixtures.trophy
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticCatalogValidation
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class CosmeticCatalogValidationTest {

    private fun paths(cosmetic: Cosmetic) = CosmeticCatalogValidation.violations(cosmetic).map { it.path }

    @Test
    fun `fixture catalog is valid`() {
        catalog.values.forEach { assertEquals(emptyList<Any>(), CosmeticCatalogValidation.violations(it), it.id) }
    }

    @Test
    fun `price only for PURCHASE and then positive`() {
        assertTrue(CosmeticCatalogValidation.isValidUnlock(UnlockType.PURCHASE, 1, null))
        assertFalse(CosmeticCatalogValidation.isValidUnlock(UnlockType.PURCHASE, null, null))
        assertFalse(CosmeticCatalogValidation.isValidUnlock(UnlockType.PURCHASE, 0, null))
        assertFalse(CosmeticCatalogValidation.isValidUnlock(UnlockType.FREE, 100, null))
        assertEquals(listOf("price"), paths(chefHat.copy(price = null)))
    }

    @Test
    fun `playtime hours only for PLAYTIME and then positive`() {
        assertTrue(CosmeticCatalogValidation.isValidUnlock(UnlockType.PLAYTIME, null, 5))
        assertFalse(CosmeticCatalogValidation.isValidUnlock(UnlockType.PLAYTIME, null, 0))
        assertFalse(CosmeticCatalogValidation.isValidUnlock(UnlockType.GRANT, null, 5))
        assertFalse(CosmeticCatalogValidation.isValidUnlock(UnlockType.PLAYTIME, 10, 5))
    }

    @Test
    fun `variants follow the same unlock rule and need unique keys`() {
        val broken = chefHat.copy(
            variants = chefHat.variants + chefHat.variants.first().copy(price = null)
        )
        assertEquals(listOf("variants[gold]", "variants[gold].price"), paths(broken))
    }

    @Test
    fun `trophies must be GRANT`() {
        assertEquals(listOf("unlockType"), paths(trophy.copy(unlockType = UnlockType.FREE)))
    }

    @Test
    fun `details must match the slot`() {
        assertEquals(listOf("effect"), paths(flameRing.copy(effect = null)))
        assertEquals(
            listOf("pet"),
            paths(chefHat.copy(pet = PetDetails()))
        )
        assertEquals(
            listOf("effect.radius", "effect.density"),
            paths(flameRing.copy(effect = flameRing.effect!!.copy(radius = 0f, density = 0)))
        )
    }

    @Test
    fun `sale window must not be empty`() {
        assertEquals(listOf("availableUntil"), paths(chefHat.copy(availableFrom = NOW, availableUntil = NOW)))
    }

    @Test
    fun `ids names and lengths are checked`() {
        assertEquals(listOf("id", "nameKey"), paths(chefHat.copy(id = "Chef Hat", nameKey = " ", variants = emptyList())))
        assertEquals(listOf("descriptionKey"), paths(chefHat.copy(descriptionKey = "cosmetic." + "x".repeat(256))))
    }

    @Test
    fun `catalog texts are translation keys only`() {
        assertEquals(listOf("nameKey"), paths(chefHat.copy(nameKey = "Kochmütze")))
        assertEquals(listOf("nameKey"), paths(chefHat.copy(nameKey = "parkour.menu.title")))
        assertEquals(listOf("descriptionKey"), paths(chefHat.copy(descriptionKey = "Für Meisterköche")))
        assertEquals(listOf("unlockHintKey"), paths(grapple.copy(unlockHintKey = "Gewinne ein Event")))
        assertEquals(
            listOf("variants[gold].nameKey"),
            paths(chefHat.copy(variants = chefHat.variants.map { if (it.key == "gold") it.copy(nameKey = "Gold") else it })),
        )
        assertEquals(emptyList<String>(), paths(chefHat.copy(descriptionKey = "")))
    }

    @Test
    fun `sale window and for sale state`() {
        val windowed = chefHat.copy(availableFrom = NOW, availableUntil = NOW.plusSeconds(60))
        assertTrue(windowed.isForSale(NOW))
        assertFalse(windowed.isForSale(NOW.plusSeconds(60)))
        assertFalse(windowed.isForSale(NOW.minusSeconds(1)))
        assertFalse(chefHat.copy(enabled = false).isForSale(NOW))
        assertFalse(trophy.isForSale(NOW))
    }
}
