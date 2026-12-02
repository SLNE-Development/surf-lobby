package dev.slne.surf.lobby.core.common.cosmetic

import dev.slne.surf.lobby.api.cosmetic.model.*
import java.time.Instant

/** Catalog entries shared by the cosmetic tests. */
object CosmeticFixtures {
    val NOW: Instant = Instant.parse("2026-12-02T12:00:00Z")

    val chefHat = Cosmetic(
        id = "chef_hat",
        slot = CosmeticSlot.HEAD,
        nameKey = "cosmetic.catalog.chef_hat.name",
        descriptionKey = "cosmetic.catalog.chef_hat.description",
        rarity = CosmeticRarity.RARE,
        model = "surf:chef_hat",
        tintable = true,
        defaultColor = CosmeticColor.fromHex("#FFFFFF"),
        unlockType = UnlockType.PURCHASE,
        price = 500,
        sortOrder = 3,
        updatedAt = NOW,
        variants = listOf(
            CosmeticVariant(
                cosmeticId = "chef_hat",
                key = "gold",
                nameKey = "cosmetic.catalog.chef_hat.gold.name",
                model = "surf:chef_hat_gold",
                unlockType = UnlockType.PURCHASE,
                price = 250,
            ),
            CosmeticVariant(
                cosmeticId = "chef_hat",
                key = "veteran",
                nameKey = "cosmetic.catalog.chef_hat.veteran.name",
                unlockType = UnlockType.PLAYTIME,
                playtimeHours = 100,
            ),
        ),
    )

    val cat = Cosmetic(
        id = "cat",
        slot = CosmeticSlot.PET,
        nameKey = "cosmetic.catalog.cat.name",
        unlockType = UnlockType.FREE,
        pet = PetDetails(entityType = "minecraft:cat", canBeBaby = true, abilities = setOf(PetAbility.SHOULDER)),
    )

    val flameRing = Cosmetic(
        id = "flame_ring",
        slot = CosmeticSlot.PARTICLE,
        nameKey = "cosmetic.catalog.flame_ring.name",
        unlockType = UnlockType.PREMIUM,
        effect = EffectDetails(EffectShape.SINE_RING, "minecraft:flame", radius = 1.2f, height = 0.5f, density = 12),
    )

    val grapple = Cosmetic(
        id = "grapple",
        slot = CosmeticSlot.GADGET,
        nameKey = "cosmetic.catalog.grapple.name",
        unlockType = UnlockType.GRANT,
        unlockHintKey = "cosmetic.catalog.grapple.unlock-hint",
        gadget = GadgetDetails(GadgetType.GRAPPLE, cooldownSeconds = 5, maxRange = 20),
    )

    val title = Cosmetic(
        id = "builder_title",
        slot = CosmeticSlot.TITLE,
        nameKey = "cosmetic.catalog.builder_title.name",
        unlockType = UnlockType.PLAYTIME,
        playtimeHours = 10,
        title = TitleDetails("Baumeister", CosmeticColor.fromHex("#FFAA00")),
    )

    val wave = Cosmetic(
        id = "wave",
        slot = CosmeticSlot.EMOTE,
        nameKey = "cosmetic.catalog.wave.name",
        unlockType = UnlockType.FREE,
        emote = EmoteDetails(""),
    )

    val trophy = Cosmetic(
        id = "event_winner_2026",
        slot = CosmeticSlot.TROPHY,
        nameKey = "cosmetic.catalog.event_winner_2026.name",
        unlockType = UnlockType.GRANT,
    )

    val catalog: Map<String, Cosmetic> =
        listOf(chefHat, cat, flameRing, grapple, title, wave, trophy).associateBy { it.id }
}
