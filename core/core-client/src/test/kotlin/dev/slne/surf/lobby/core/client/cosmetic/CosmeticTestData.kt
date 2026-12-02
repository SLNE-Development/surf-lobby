package dev.slne.surf.lobby.core.client.cosmetic

import dev.slne.surf.lobby.api.cosmetic.model.*
import java.time.Instant
import java.util.*

/** Catalog entries and helpers shared by the cosmetic tests of core-client. */
object CosmeticTestData {
    val NOW: Instant = Instant.parse("2026-12-02T12:00:00Z")
    val PLAYER: UUID = UUID.fromString("00000000-0000-0000-0000-000000000001")

    fun cosmetic(
        id: String,
        slot: CosmeticSlot = CosmeticSlot.HEAD,
        unlockType: UnlockType = UnlockType.FREE,
        price: Long? = if (unlockType == UnlockType.PURCHASE) 100 else null,
        playtimeHours: Int? = if (unlockType == UnlockType.PLAYTIME) 10 else null,
        sortOrder: Int = 0,
        enabled: Boolean = true,
        published: Boolean = true,
        tintable: Boolean = false,
        defaultColor: CosmeticColor? = null,
        model: String? = "surf:$id",
        variants: List<CosmeticVariant> = emptyList(),
        availableFrom: Instant? = null,
        availableUntil: Instant? = null,
    ) = Cosmetic(
        id = id,
        slot = slot,
        name = id.replaceFirstChar { it.uppercase() },
        model = model,
        tintable = tintable,
        defaultColor = defaultColor,
        unlockType = unlockType,
        price = price,
        playtimeHours = playtimeHours,
        sortOrder = sortOrder,
        enabled = enabled,
        published = published,
        variants = variants,
        availableFrom = availableFrom,
        availableUntil = availableUntil,
    )

    fun variant(
        cosmeticId: String,
        key: String,
        unlockType: UnlockType = UnlockType.FREE,
        price: Long? = if (unlockType == UnlockType.PURCHASE) 50 else null,
        playtimeHours: Int? = if (unlockType == UnlockType.PLAYTIME) 20 else null,
        enabled: Boolean = true,
        published: Boolean = true,
        tintable: Boolean = false,
        model: String? = null,
    ) = CosmeticVariant(
        cosmeticId = cosmeticId,
        key = key,
        name = key.replaceFirstChar { it.uppercase() },
        model = model,
        tintable = tintable,
        unlockType = unlockType,
        price = price,
        playtimeHours = playtimeHours,
        enabled = enabled,
        published = published,
    )

    fun unlock(cosmeticId: String, variantKey: String? = null, source: UnlockSource = UnlockSource.GRANT) =
        CosmeticUnlock(cosmeticId, variantKey, source, unlockedAt = NOW)

    /** A permission check granting exactly [permissions]. */
    fun permissions(vararg permissions: String): (String) -> Boolean = { it in permissions }

    /** A permission check granting every `surf.lobby.cosmetic.use.*` node plus [extra]. */
    fun usePermissions(vararg extra: String): (String) -> Boolean =
        { it.startsWith("surf.lobby.cosmetic.use.") || it in extra }
}
