package dev.slne.surf.lobby.microservice.cosmetic.db

import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticPurchaseSql
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The purchase safeguards are mirrored verbatim in docs/cosmetics-schema.md; these tests pin them. */
class CosmeticPurchaseSqlTest {

    @Test
    fun `the pending index allows one pending purchase per player and entry`() {
        assertEquals(
            "CREATE UNIQUE INDEX IF NOT EXISTS cosmetic_purchase_pending_uq ON \"surf-lobby\".cosmetic_purchase " +
                    "(player_uuid, cosmetic_id, coalesce(variant_key, '')) WHERE state = 'PENDING'",
            CosmeticPurchaseSql.pendingIndex("surf-lobby"),
        )
    }

    @Test
    fun `duplicates are looked for with the same key as the index`() {
        assertEquals(
            "SELECT 1 FROM \"surf-lobby\".cosmetic_purchase WHERE state = 'PENDING' " +
                    "GROUP BY player_uuid, cosmetic_id, coalesce(variant_key, '') HAVING count(*) > 1 LIMIT 1",
            CosmeticPurchaseSql.pendingDuplicates("surf-lobby"),
        )
    }

    @Test
    fun `the player lock is a namespaced transaction-level advisory lock`() {
        assertEquals(1668248429, CosmeticPurchaseSql.PLAYER_LOCK_NAMESPACE)
        assertEquals("SELECT pg_advisory_xact_lock(1668248429, hashtext(?))", CosmeticPurchaseSql.PLAYER_LOCK)
    }
}
