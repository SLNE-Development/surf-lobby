package dev.slne.surf.lobby.microservice.cosmetic.db

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The CHECK SQL is mirrored verbatim in docs/cosmetics-schema.md; these tests pin it. */
class CosmeticSqlChecksTest {

    @Test
    fun `enum checks list every kotlin name in order`() {
        assertEquals(
            "\"unlock_type\" IN ('PURCHASE', 'PLAYTIME', 'PREMIUM', 'FREE', 'GRANT')",
            CosmeticSqlChecks.enumIn("unlock_type", UnlockType.entries)
        )
        assertEquals(
            "\"slot\" IN ('HEAD', 'CHEST', 'LEGS', 'FEET', 'BACK', 'TITLE', 'TROPHY', 'BALLOON', 'PET', " +
                    "'PARTICLE', 'GROUND', 'TRAIL', 'JUMP', 'ARRIVAL', 'GADGET', 'EMOTE')",
            CosmeticSqlChecks.enumIn("slot", CosmeticSlot.entries)
        )
    }

    @Test
    fun `format checks`() {
        assertEquals("\"default_color\" ~ '^#[0-9A-F]{6}$'", CosmeticSqlChecks.colorFormat("default_color"))
        assertEquals("\"id\" ~ '^[a-z0-9][a-z0-9_-]*$'", CosmeticSqlChecks.keyFormat("id"))
        assertEquals("length(btrim(\"name\")) > 0", CosmeticSqlChecks.notBlank("name"))
        assertEquals("\"radius\" > 0", CosmeticSqlChecks.compare("radius", ">", 0))
    }

    @Test
    fun `unlock rules tie price and playtime to the unlock type`() {
        assertEquals(
            "(\"unlock_type\" = 'PURCHASE') = (\"price\" IS NOT NULL AND \"price\" > 0)",
            CosmeticSqlChecks.PRICE_RULE
        )
        assertEquals(
            "(\"unlock_type\" = 'PLAYTIME') = (\"playtime_hours\" IS NOT NULL AND \"playtime_hours\" > 0)",
            CosmeticSqlChecks.PLAYTIME_RULE
        )
    }
}
