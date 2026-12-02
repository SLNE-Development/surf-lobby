package dev.slne.surf.lobby.microservice.cosmetic.db.table

import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.Op
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.QueryBuilder
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.Table
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor
import kotlin.enums.EnumEntries

/**
 * The SQL of the cosmetic CHECK constraints. Kept as plain strings, free of database access, so
 * they can be unit-tested and mirrored exactly in `docs/cosmetics-schema.md` (surf-web copies
 * them into its Drizzle schema).
 *
 * Enums are stored as `varchar` with an `IN (...)` check over the Kotlin enum names (no Postgres
 * enum types: adding a value is then a plain constraint change for surf-web as well).
 */
object CosmeticSqlChecks {
    /** `"column" IN ('A', 'B', ...)` over every entry of [entries], in declaration order. */
    fun enumIn(column: String, entries: EnumEntries<*>): String =
        "${quote(column)} IN (${entries.joinToString(", ") { "'${it.name}'" }})"

    /** Cosmetic ids and variant keys: lower-case letters, digits, `_` and `-`, starting with a letter or digit. */
    fun keyFormat(column: String): String = "${quote(column)} ~ '^[a-z0-9][a-z0-9_-]*$'"

    /** `#RRGGBB` with upper-case hex digits ([CosmeticColor.CANONICAL_PATTERN]); NULL passes. */
    fun colorFormat(column: String): String = "${quote(column)} ~ '${CosmeticColor.CANONICAL_PATTERN.pattern}'"

    /** A price exactly for PURCHASE entries, and then > 0. */
    const val PRICE_RULE = "(\"unlock_type\" = 'PURCHASE') = (\"price\" IS NOT NULL AND \"price\" > 0)"

    /** Playtime hours exactly for PLAYTIME entries, and then > 0. */
    const val PLAYTIME_RULE =
        "(\"unlock_type\" = 'PLAYTIME') = (\"playtime_hours\" IS NOT NULL AND \"playtime_hours\" > 0)"

    /** Trophies are only granted. */
    const val TROPHY_RULE = "\"slot\" <> 'TROPHY' OR \"unlock_type\" = 'GRANT'"

    /** The sale window is not empty. */
    const val AVAILABILITY_RULE =
        "\"available_from\" IS NULL OR \"available_until\" IS NULL OR \"available_from\" < \"available_until\""

    /** Emotes are never equipped nor stored in outfits. */
    const val EQUIPPABLE_SLOT_RULE = "\"slot\" <> 'EMOTE'"

    /** Only purchases carry a purchase id. */
    const val PURCHASE_ID_RULE = "\"purchase_id\" IS NULL OR \"source\" = 'PURCHASE'"

    /** `"column" <op> <value>`, e.g. `"radius" > 0`. */
    fun compare(column: String, op: String, value: Number): String = "${quote(column)} $op $value"

    /** `"column"` is not blank. */
    fun notBlank(column: String): String = "length(btrim(${quote(column)})) > 0"

    /** A catalog text key ([CosmeticRules.TEXT_KEY_PATTERN]); NULL passes, [allowEmpty] lets `''` pass. */
    fun textKey(column: String, allowEmpty: Boolean = false): String {
        val match = "${quote(column)} ~ '${CosmeticRules.TEXT_KEY_PATTERN.pattern}'"
        return if (allowEmpty) "(${quote(column)} = '' OR $match)" else match
    }

    fun quote(column: String): String = "\"$column\""
}

/** A boolean SQL condition used verbatim, e.g. in a CHECK constraint. */
internal class RawCondition(private val sql: String) : Op<Boolean>() {
    override fun toQueryBuilder(queryBuilder: QueryBuilder) {
        queryBuilder.append(sql)
    }
}

/** Adds the CHECK constraint [name] with the verbatim condition [sql]. */
internal fun Table.checkSql(name: String, sql: String) = check(name) { RawCondition(sql) }
