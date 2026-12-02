package dev.slne.surf.lobby.microservice

import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.Schema
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.Table
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.SchemaUtils

/**
 * PostgreSQL schema names of the lobby features.
 *
 * The microservice has only one `DatabaseApi` and therefore one `SURF_DATABASE_SCHEMA`, so every
 * feature table is schema-qualified with the value from this object instead (for example
 * `"public.parkour_runs"`).
 *
 * The parkour tables already exist from the old surf-parkour deployment. **[parkour] MUST match the
 * schema they live in**; otherwise the feature starts against an empty schema: its tables are
 * created fresh there and the existing runs are silently ignored. Override a default with the
 * matching environment variable:
 *
 * | Feature   | Default      | Environment variable          |
 * |-----------|--------------|-------------------------------|
 * | parkour   | `surf-parkour` | `SURF_LOBBY_SCHEMA_PARKOUR` |
 * | cosmetics | `surf-lobby` | `SURF_LOBBY_SCHEMA_COSMETICS` |
 *
 * The variables are read once, when this object initializes (the microservice reads it at
 * bootstrap, so a bad value fails the start). Changing them requires a restart.
 *
 * Names must be lowercase and must not contain `.` or `"`: Exposed lower-cases the whole
 * schema-qualified table name on PostgreSQL and splits it at the last `.`, so anything else would
 * address a different schema than the one configured.
 */
object LobbySchemas {
    val parkour: String = schema("SURF_LOBBY_SCHEMA_PARKOUR", "surf-parkour")
    val cosmetics: String = schema("SURF_LOBBY_SCHEMA_COSMETICS", "surf-lobby")

    private fun schema(envVar: String, default: String): String =
        validateSchemaName(envVar, System.getenv(envVar)?.trim()?.takeIf { it.isNotEmpty() } ?: default)
}

/**
 * Returns [name] if it can be used as the schema of [envVar], see [LobbySchemas]; fails otherwise.
 */
internal fun validateSchemaName(envVar: String, name: String): String {
    require(name == name.lowercase()) { "$envVar must be lowercase, got '$name'" }
    require('.' !in name && '"' !in name) { "$envVar must not contain '.' or '\"', got '$name'" }
    return name
}

/**
 * Creates [schema] if it does not exist yet, then the missing [tables] in it.
 * Must be called inside a transaction.
 */
suspend fun createSchemaWithTables(schema: String, vararg tables: Table) {
    SchemaUtils.createSchema(Schema(schema))
    SchemaUtils.create(*tables)
}
