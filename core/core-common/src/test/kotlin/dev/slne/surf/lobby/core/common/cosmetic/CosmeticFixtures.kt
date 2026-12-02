package dev.slne.surf.lobby.core.common.cosmetic

import dev.slne.surf.lobby.api.cosmetic.model.*
import java.time.Instant

/** Catalog entries shared by the cosmetic tests. */
object CosmeticFixtures {
    val NOW: Instant = Instant.parse("2026-12-02T12:00:00Z")

    val chefHat = Cosmetic(
        id = "chef_hat",
        slot = CosmeticSlot.HEAD,
        name = "Kochmütze",
        description = "Für Meisterköche",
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
                name = "Goldene Kochmütze",
                model = "surf:chef_hat_gold",
                unlockType = UnlockType.PURCHASE,
                price = 250,
            ),
            CosmeticVariant(
                cosmeticId = "chef_hat",
                key = "veteran",
                name = "Veteranen-Kochmütze",
                unlockType = UnlockType.PLAYTIME,
                playtimeHours = 100,
            ),
        ),
    )

    val cat = Cosmetic(
        id = "cat",
        slot = CosmeticSlot.PET,
        name = "Katze",
        unlockType = UnlockType.FREE,
        pet = PetDetails(entityType = "minecraft:cat", canBeBaby = true, abilities = setOf(PetAbility.SHOULDER)),
    )

    val flameRing = Cosmetic(
        id = "flame_ring",
        slot = CosmeticSlot.PARTICLE,
        name = "Flammenring",
        unlockType = UnlockType.PREMIUM,
        effect = EffectDetails(EffectShape.SINE_RING, "minecraft:flame", radius = 1.2f, height = 0.5f, density = 12),
    )

    val grapple = Cosmetic(
        id = "grapple",
        slot = CosmeticSlot.GADGET,
        name = "Enterhaken",
        unlockType = UnlockType.GRANT,
        unlockHint = "Gewinne ein Event",
        gadget = GadgetDetails(GadgetType.GRAPPLE, cooldownSeconds = 5, maxRange = 20),
    )

    val title = Cosmetic(
        id = "builder_title",
        slot = CosmeticSlot.TITLE,
        name = "Baumeister",
        unlockType = UnlockType.PLAYTIME,
        playtimeHours = 10,
        title = TitleDetails("Baumeister", CosmeticColor.fromHex("#FFAA00")),
    )

    val wave = Cosmetic(
        id = "wave",
        slot = CosmeticSlot.EMOTE,
        name = "Winken",
        unlockType = UnlockType.FREE,
        emote = EmoteDetails(""),
    )

    val trophy = Cosmetic(
        id = "event_winner_2026",
        slot = CosmeticSlot.TROPHY,
        name = "Eventsieger 2026",
        unlockType = UnlockType.GRANT,
    )

    val catalog: Map<String, Cosmetic> =
        listOf(chefHat, cat, flameRing, grapple, title, wave, trophy).associateBy { it.id }
}
