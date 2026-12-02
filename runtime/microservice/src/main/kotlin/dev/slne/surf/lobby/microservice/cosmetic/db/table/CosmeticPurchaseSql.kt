package dev.slne.surf.lobby.microservice.cosmetic.db.table

/**
 * Raw SQL of the purchase safeguards that Exposed cannot express as table metadata. Kept as plain
 * strings, free of database access, so they can be unit-tested and mirrored exactly in
 * `docs/cosmetics-schema.md` (surf-web copies the index into its Drizzle schema).
 */
object CosmeticPurchaseSql {
    /** Name of the partial unique index allowing one PENDING purchase per player and entry. */
    const val PENDING_INDEX = "cosmetic_purchase_pending_uq"

    /**
     * Namespace (first key) of the per-player advisory locks: `"cosm"` in ASCII, so the locks
     * cannot collide with two-key advisory locks of other features on the same database.
     */
    const val PLAYER_LOCK_NAMESPACE = 0x636F736D

    /**
     * Takes the transaction-level advisory lock of one player (the only parameter: the player
     * uuid as text). Held until commit/rollback; serializes every statement sequence that writes
     * the player's unlocks (purchases, grants, revokes, playtime claims).
     */
    const val PLAYER_LOCK = "SELECT pg_advisory_xact_lock($PLAYER_LOCK_NAMESPACE, hashtext(?))"

    /** `"schema".table`; the schema may contain `-` and must therefore be quoted. */
    fun qualified(schema: String, table: String): String = "\"$schema\".$table"

    /**
     * The partial unique index on `cosmetic_purchase` (in [schema]): at most one PENDING
     * purchase of the same player, cosmetic and variant (`NULL` = base, hence the `coalesce`).
     * Idempotent (`IF NOT EXISTS`).
     */
    fun pendingIndex(schema: String): String =
        "CREATE UNIQUE INDEX IF NOT EXISTS $PENDING_INDEX ON ${qualified(schema, "cosmetic_purchase")} " +
                "(player_uuid, cosmetic_id, coalesce(variant_key, '')) WHERE state = 'PENDING'"

    /**
     * One row if `cosmetic_purchase` (in [schema]) holds two PENDING purchases of the same entry,
     * which would make [pendingIndex] fail; no row otherwise.
     */
    fun pendingDuplicates(schema: String): String =
        "SELECT 1 FROM ${qualified(schema, "cosmetic_purchase")} WHERE state = 'PENDING' " +
                "GROUP BY player_uuid, cosmetic_id, coalesce(variant_key, '') HAVING count(*) > 1 LIMIT 1"
}
