package dev.slne.surf.lobby.microservice.cosmetic.db

import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.microservice.cosmetic.db.repository.CatalogParts
import dev.slne.surf.lobby.microservice.cosmetic.db.repository.CosmeticCatalogAssembler
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CosmeticCatalogAssemblerTest {
    private val hat = Cosmetic(id = "hat", slot = CosmeticSlot.HEAD, nameKey = "cosmetic.catalog.hut.name", unlockType = UnlockType.FREE, sortOrder = 2)
    private val cap = Cosmetic(id = "cap", slot = CosmeticSlot.HEAD, nameKey = "cosmetic.catalog.kappe.name", unlockType = UnlockType.FREE, sortOrder = 2)
    private val first = Cosmetic(id = "z", slot = CosmeticSlot.HEAD, nameKey = "cosmetic.catalog.z.name", unlockType = UnlockType.FREE, sortOrder = 1)
    private val cat = Cosmetic(id = "cat", slot = CosmeticSlot.PET, nameKey = "cosmetic.catalog.katze.name", unlockType = UnlockType.FREE)
    private val ring = Cosmetic(id = "ring", slot = CosmeticSlot.PARTICLE, nameKey = "cosmetic.catalog.ring.name", unlockType = UnlockType.FREE)

    @Test
    fun `entries are ordered by slot sort order and id with sorted variants`() {
        val variants = listOf(
            CosmeticVariant("hat", "b", "cosmetic.catalog.hat.b.name", unlockType = UnlockType.FREE, sortOrder = 1),
            CosmeticVariant("hat", "a", "cosmetic.catalog.hat.a.name", unlockType = UnlockType.FREE, sortOrder = 1),
            CosmeticVariant("hat", "c", "cosmetic.catalog.hat.c.name", unlockType = UnlockType.FREE, sortOrder = 0),
        )
        val catalog = CosmeticCatalogAssembler.assemble(
            CatalogParts(cosmetics = listOf(cat.copy(pet = null), hat, cap, first), variants = variants,
                pets = mapOf("cat" to PetDetails("minecraft:cat")))
        )

        assertEquals(listOf("z", "cap", "hat", "cat"), catalog.valid.map { it.id })
        assertEquals(listOf("c", "a", "b"), catalog.valid.single { it.id == "hat" }.variants.map { it.key })
    }

    @Test
    fun `details and pet abilities are attached to their cosmetic`() {
        val catalog = CosmeticCatalogAssembler.assemble(
            CatalogParts(
                cosmetics = listOf(cat, ring),
                pets = mapOf("cat" to PetDetails("minecraft:cat", canBeBaby = true)),
                petAbilities = listOf("cat" to PetAbility.TRICK, "cat" to PetAbility.RIDE, "ghost" to PetAbility.RIDE),
                effects = mapOf("ring" to EffectDetails(EffectShape.HALO, "minecraft:flame", 1f, 0f, 8)),
            )
        )

        val pet = catalog.valid.single { it.id == "cat" }.pet!!
        assertEquals(listOf(PetAbility.RIDE, PetAbility.TRICK), pet.abilities.toList())
        assertEquals(EffectShape.HALO, catalog.valid.single { it.id == "ring" }.effect!!.shape)
    }

    @Test
    fun `entries breaking a rule are left out with their violations`() {
        val catalog = CosmeticCatalogAssembler.assemble(CatalogParts(cosmetics = listOf(ring, hat)))

        assertEquals(listOf("hat"), catalog.valid.map { it.id })
        assertTrue(catalog.invalid.getValue("ring").any { it.path == "effect" })
    }
}
