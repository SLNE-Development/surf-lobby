# Cosmetics database schema

The microservice owns this DDL (`CosmeticMicroserviceModule`, tables in
`runtime/microservice/.../cosmetic/db/table`). surf-web mirrors it in Drizzle: it **writes the
catalog tables** and **reads the player tables**. Keep this file in sync with the table objects;
the CHECK expressions are pinned by `CosmeticSqlChecksTest`.

All tables live in the schema `LobbySchemas.cosmetics` (env `SURF_LOBBY_SCHEMA_COSMETICS`, default
`surf-lobby`, so it must be quoted: `"surf-lobby".cosmetic`). Tables are created with
`CREATE TABLE IF NOT EXISTS` semantics on every start (`SchemaUtils.create`); existing tables are
never altered automatically.

## Conventions

- **Catalog texts are translation keys** (`name`, `description`, `unlock_hint` of `cosmetic` and
  `cosmetic_variant`): keys of the `cosmetic` namespace such as `cosmetic.catalog.chef_hat.name`,
  never raw text. The German and English texts are rows of surf-core's `translations` table
  (`language`, `key`, `text`, `edited = true`), announced on `surf-core:changes` (surf-core
  `docs/translations.md` §7). The lobby shows a key without text as the key itself.
- **Enums are `varchar(16)` with a CHECK** listing the Kotlin enum names (no Postgres enum types,
  no JSON). Adding a value means changing the CHECK on both sides.
- **Colours** are `char(7)` in the form `#RRGGBB` with **upper-case** hex digits
  (`~ '^#[0-9A-F]{6}$'`).
- **Ids / keys** (`cosmetic.id`, `cosmetic_variant.variant_key`) match `^[a-z0-9][a-z0-9_-]*$`;
  they are part of permission nodes (`surf.lobby.cosmetic.use.<id>`,
  `surf.lobby.cosmetic.premium.<id>[.<key>]`).
- **Timestamps** are `timestamptz`.
- **Player UUIDs** are native `uuid`.
- Foreign keys are `ON DELETE CASCADE ON UPDATE CASCADE`: deleting a catalog row deletes its
  variants, details and all player data referencing it. Prefer `enabled = false` (kill switch) or
  `published = false` over deleting. `cosmetic_purchase` has no foreign key and keeps its history.
- Rules that span several tables are enforced by the microservice, not the database (it skips
  catalog entries that break them and logs a warning, see `CosmeticCatalogValidation`):
  - exactly the detail row matching the slot exists: `cosmetic_pet` for PET, `cosmetic_effect` for
    PARTICLE/GROUND/TRAIL/JUMP/ARRIVAL, `cosmetic_gadget` for GADGET, `cosmetic_title` for TITLE,
    `cosmetic_emote` for EMOTE, none for the other slots;
  - `cosmetic_equipped.slot` / `cosmetic_outfit_item.slot` equal the slot of the cosmetic;
  - texts without a `*_not_blank` CHECK (`model`, `particle`, `entity_type`, ...) are not blank.

### Enum values

| Enum (Kotlin) | Values (declaration order) |
|---|---|
| `CosmeticSlot` | `HEAD`, `CHEST`, `LEGS`, `FEET`, `BACK`, `TITLE`, `TROPHY`, `BALLOON`, `PET`, `PARTICLE`, `GROUND`, `TRAIL`, `JUMP`, `ARRIVAL`, `GADGET`, `EMOTE` |
| `CosmeticRarity` | `COMMON`, `RARE`, `EPIC`, `LEGENDARY` |
| `UnlockType` | `PURCHASE`, `PLAYTIME`, `PREMIUM`, `FREE`, `GRANT` |
| `UnlockSource` | `PURCHASE`, `PLAYTIME`, `GRANT` |
| `PetAbility` | `RIDE`, `SHOULDER`, `TRICK` |
| `PetBehavior` | `FOLLOW`, `SIT` |
| `EffectMode` | `STANDING`, `WALKING`, `ALWAYS` |
| `EffectShape` | `SINE_RING`, `HELIX`, `DOUBLE_HELIX`, `HALO`, `SPHERE`, `RAIN_CLOUD`, `RISING`, `TRIANGLE`, `GROUND_RING`, `FOOTPRINTS`, `BURST`, `BEAM`, `SMOKE` |
| `GadgetType` | `CONFETTI`, `FIREWORK`, `SNOWBALL`, `GRAPPLE` |
| `PurchaseState` | `PENDING`, `COMPLETED`, `FAILED` |

Below, `CHECK enum(col, Enum)` stands for `"col" IN ('V1', 'V2', ...)` over all values of `Enum`
in the order above.

## Catalog tables (written by surf-web)

### `cosmetic`

| Column | Type | Null | Default |
|---|---|---|---|
| `id` | `varchar(64)` | no | |
| `slot` | `varchar(16)` | no | |
| `name` | `varchar(64)` | no | translation key |
| `description` | `varchar(255)` | no | `''` (translation key or empty) |
| `rarity` | `varchar(16)` | no | `'COMMON'` |
| `model` | `varchar(128)` | yes | |
| `tintable` | `boolean` | no | `false` |
| `default_color` | `char(7)` | yes | |
| `unlock_type` | `varchar(16)` | no | |
| `price` | `bigint` | yes | |
| `playtime_hours` | `integer` | yes | |
| `unlock_hint` | `varchar(128)` | yes | translation key |
| `available_from` | `timestamptz` | yes | |
| `available_until` | `timestamptz` | yes | |
| `sort_order` | `integer` | no | `0` |
| `published` | `boolean` | no | `false` |
| `enabled` | `boolean` | no | `true` |
| `updated_at` | `timestamptz` | no | `CURRENT_TIMESTAMP` (surf-web sets it on every change) |

- `PRIMARY KEY (id)` — `cosmetic_pk`
- `cosmetic_id_format`: `"id" ~ '^[a-z0-9][a-z0-9_-]*$'`
- `cosmetic_slot_check`: `enum(slot, CosmeticSlot)`
- `cosmetic_rarity_check`: `enum(rarity, CosmeticRarity)`
- `cosmetic_unlock_type_check`: `enum(unlock_type, UnlockType)`
- `cosmetic_name_not_blank`: `length(btrim("name")) > 0`
- `cosmetic_name_key`: `"name" ~ '^cosmetic(\.[a-z0-9][a-z0-9_-]*)+$'`
- `cosmetic_description_key`: `("description" = '' OR "description" ~ '^cosmetic(\.[a-z0-9][a-z0-9_-]*)+$')`
- `cosmetic_unlock_hint_key`: `"unlock_hint" ~ '^cosmetic(\.[a-z0-9][a-z0-9_-]*)+$'`
- `cosmetic_default_color_format`: `"default_color" ~ '^#[0-9A-F]{6}$'`
- `cosmetic_price_rule`: `("unlock_type" = 'PURCHASE') = ("price" IS NOT NULL AND "price" > 0)`
- `cosmetic_playtime_rule`: `("unlock_type" = 'PLAYTIME') = ("playtime_hours" IS NOT NULL AND "playtime_hours" > 0)`
- `cosmetic_trophy_rule`: `"slot" <> 'TROPHY' OR "unlock_type" = 'GRANT'`
- `cosmetic_availability_rule`: `"available_from" IS NULL OR "available_until" IS NULL OR "available_from" < "available_until"`
- index `cosmetic_slot_sort_idx (slot, sort_order)`

Semantics: `price` in Funken; the sale window `[available_from, available_until)` only restricts
buying (and applies to the variants too); `published = false` is a draft (hidden, not claimable by
playtime); `enabled = false` hides and unequips the cosmetic everywhere.

### `cosmetic_variant`

| Column | Type | Null | Default |
|---|---|---|---|
| `cosmetic_id` | `varchar(64)` | no | FK `cosmetic(id)` (`cosmetic_variant_cosmetic_fk`) |
| `variant_key` | `varchar(32)` | no | |
| `name` | `varchar(64)` | no | translation key |
| `description` | `varchar(255)` | no | `''` (translation key or empty) |
| `model` | `varchar(128)` | yes | |
| `pet_variant` | `varchar(32)` | yes | |
| `tintable` | `boolean` | no | `false` |
| `default_color` | `char(7)` | yes | |
| `unlock_type` | `varchar(16)` | no | |
| `price` | `bigint` | yes | |
| `playtime_hours` | `integer` | yes | |
| `unlock_hint` | `varchar(128)` | yes | translation key |
| `sort_order` | `integer` | no | `0` |
| `published` | `boolean` | no | `false` |
| `enabled` | `boolean` | no | `true` |

- `PRIMARY KEY (cosmetic_id, variant_key)` — `cosmetic_variant_pk`
- `cosmetic_variant_key_format`: `"variant_key" ~ '^[a-z0-9][a-z0-9_-]*$'`
- `cosmetic_variant_unlock_type_check`: `enum(unlock_type, UnlockType)`
- `cosmetic_variant_name_not_blank`: `length(btrim("name")) > 0`
- `cosmetic_variant_name_key`: `"name" ~ '^cosmetic(\.[a-z0-9][a-z0-9_-]*)+$'`
- `cosmetic_variant_description_key`: `("description" = '' OR "description" ~ '^cosmetic(\.[a-z0-9][a-z0-9_-]*)+$')`
- `cosmetic_variant_unlock_hint_key`: `"unlock_hint" ~ '^cosmetic(\.[a-z0-9][a-z0-9_-]*)+$'`
- `cosmetic_variant_default_color_format`: `"default_color" ~ '^#[0-9A-F]{6}$'`
- `cosmetic_variant_price_rule`, `cosmetic_variant_playtime_rule`: same expressions as on `cosmetic`

### `cosmetic_pet`

| Column | Type | Null | Default |
|---|---|---|---|
| `cosmetic_id` | `varchar(64)` | no | FK `cosmetic(id)` (`cosmetic_pet_cosmetic_fk`) |
| `entity_type` | `varchar(64)` | yes | (`NULL` = custom model shown as item display) |
| `can_be_baby` | `boolean` | no | `false` |

- `PRIMARY KEY (cosmetic_id)` — `cosmetic_pet_pk`

### `cosmetic_pet_ability`

| Column | Type | Null | Default |
|---|---|---|---|
| `cosmetic_id` | `varchar(64)` | no | FK **`cosmetic_pet(cosmetic_id)`** (`cosmetic_pet_ability_pet_fk`) |
| `ability` | `varchar(16)` | no | |

- `PRIMARY KEY (cosmetic_id, ability)` — `cosmetic_pet_ability_pk`
- `cosmetic_pet_ability_check`: `enum(ability, PetAbility)`

### `cosmetic_effect`

| Column | Type | Null | Default |
|---|---|---|---|
| `cosmetic_id` | `varchar(64)` | no | FK `cosmetic(id)` (`cosmetic_effect_cosmetic_fk`) |
| `shape` | `varchar(16)` | no | |
| `particle` | `varchar(64)` | no | |
| `radius` | `real` | no | |
| `height` | `real` | no | |
| `density` | `smallint` | no | |
| `sound` | `varchar(64)` | yes | |

- `PRIMARY KEY (cosmetic_id)` — `cosmetic_effect_pk`
- `cosmetic_effect_shape_check`: `enum(shape, EffectShape)`
- `cosmetic_effect_radius_positive`: `"radius" > 0`
- `cosmetic_effect_height_not_negative`: `"height" >= 0`
- `cosmetic_effect_density_positive`: `"density" > 0`

### `cosmetic_gadget`

| Column | Type | Null | Default |
|---|---|---|---|
| `cosmetic_id` | `varchar(64)` | no | FK `cosmetic(id)` (`cosmetic_gadget_cosmetic_fk`) |
| `gadget_type` | `varchar(16)` | no | |
| `cooldown_seconds` | `smallint` | no | |
| `max_range` | `smallint` | yes | |

- `PRIMARY KEY (cosmetic_id)` — `cosmetic_gadget_pk`
- `cosmetic_gadget_type_check`: `enum(gadget_type, GadgetType)`
- `cosmetic_gadget_cooldown_not_negative`: `"cooldown_seconds" >= 0`
- `cosmetic_gadget_max_range_positive`: `"max_range" > 0`

### `cosmetic_title`

| Column | Type | Null | Default |
|---|---|---|---|
| `cosmetic_id` | `varchar(64)` | no | FK `cosmetic(id)` (`cosmetic_title_cosmetic_fk`) |
| `text` | `varchar(32)` | no | |
| `color` | `char(7)` | no | |

- `PRIMARY KEY (cosmetic_id)` — `cosmetic_title_pk`
- `cosmetic_title_text_not_blank`: `length(btrim("text")) > 0`
- `cosmetic_title_color_format`: `"color" ~ '^#[0-9A-F]{6}$'`

### `cosmetic_emote`

| Column | Type | Null | Default |
|---|---|---|---|
| `cosmetic_id` | `varchar(64)` | no | FK `cosmetic(id)` (`cosmetic_emote_cosmetic_fk`) |
| `glyph` | `varchar(8)` | no | |

- `PRIMARY KEY (cosmetic_id)` — `cosmetic_emote_pk`
- `cosmetic_emote_glyph_not_blank`: `length(btrim("glyph")) > 0`

## Player tables (written by the microservice)

FREE and PREMIUM entries are never stored as unlocks (PREMIUM is a permission). A PURCHASE unlock
carries the purchase that granted it.

### `cosmetic_unlock`

| Column | Type | Null | Default |
|---|---|---|---|
| `player_uuid` | `uuid` | no | |
| `cosmetic_id` | `varchar(64)` | no | FK `cosmetic(id)` (`cosmetic_unlock_cosmetic_fk`) |
| `source` | `varchar(16)` | no | |
| `purchase_id` | `uuid` | yes | |
| `unlocked_at` | `timestamptz` | no | `CURRENT_TIMESTAMP` |

- `PRIMARY KEY (player_uuid, cosmetic_id)` — `cosmetic_unlock_pk`
- `cosmetic_unlock_source_check`: `enum(source, UnlockSource)`
- `cosmetic_unlock_purchase_rule`: `"purchase_id" IS NULL OR "source" = 'PURCHASE'`
- index `cosmetic_unlock_purchase_idx (purchase_id)`

Trophies are the rows whose cosmetic has `slot = 'TROPHY'`.

### `cosmetic_variant_unlock`

| Column | Type | Null | Default |
|---|---|---|---|
| `player_uuid` | `uuid` | no | |
| `cosmetic_id` | `varchar(64)` | no | |
| `variant_key` | `varchar(32)` | no | |
| `source` | `varchar(16)` | no | |
| `purchase_id` | `uuid` | yes | |
| `unlocked_at` | `timestamptz` | no | `CURRENT_TIMESTAMP` |

- `PRIMARY KEY (player_uuid, cosmetic_id, variant_key)` — `cosmetic_variant_unlock_pk`
- `FOREIGN KEY (cosmetic_id, variant_key) REFERENCES cosmetic_variant (cosmetic_id, variant_key)` — `cosmetic_variant_unlock_variant_fk`
- `cosmetic_variant_unlock_source_check`: `enum(source, UnlockSource)`
- `cosmetic_variant_unlock_purchase_rule`: `"purchase_id" IS NULL OR "source" = 'PURCHASE'`
- index `cosmetic_variant_unlock_purchase_idx (purchase_id)`

### `cosmetic_style`

| Column | Type | Null | Default |
|---|---|---|---|
| `player_uuid` | `uuid` | no | |
| `cosmetic_id` | `varchar(64)` | no | FK `cosmetic(id)` (`cosmetic_style_cosmetic_fk`) |
| `variant_key` | `varchar(32)` | yes | (`NULL` = base; no FK, an unknown key falls back to the base) |
| `color` | `char(7)` | yes | (`NULL` = default colour) |

- `PRIMARY KEY (player_uuid, cosmetic_id)` — `cosmetic_style_pk`
- `cosmetic_style_color_format`: `"color" ~ '^#[0-9A-F]{6}$'`

A style with neither variant nor colour is deleted instead of stored.

### `cosmetic_pet_settings`

| Column | Type | Null | Default |
|---|---|---|---|
| `player_uuid` | `uuid` | no | |
| `cosmetic_id` | `varchar(64)` | no | FK `cosmetic(id)` (`cosmetic_pet_settings_cosmetic_fk`) |
| `name` | `varchar(16)` | yes | (`NULL` = cosmetic name) |
| `show_name` | `boolean` | no | `true` |
| `baby` | `boolean` | no | `false` |
| `behavior` | `varchar(16)` | no | `'FOLLOW'` |

- `PRIMARY KEY (player_uuid, cosmetic_id)` — `cosmetic_pet_settings_pk`
- `cosmetic_pet_settings_behavior_check`: `enum(behavior, PetBehavior)`
- `cosmetic_pet_settings_name_not_blank`: `length(btrim("name")) > 0`

### `cosmetic_effect_settings`

| Column | Type | Null | Default |
|---|---|---|---|
| `player_uuid` | `uuid` | no | |
| `cosmetic_id` | `varchar(64)` | no | FK `cosmetic(id)` (`cosmetic_effect_settings_cosmetic_fk`) |
| `mode` | `varchar(16)` | no | `'ALWAYS'` |

- `PRIMARY KEY (player_uuid, cosmetic_id)` — `cosmetic_effect_settings_pk`
- `cosmetic_effect_settings_mode_check`: `enum(mode, EffectMode)`

### `cosmetic_equipped`

| Column | Type | Null | Default |
|---|---|---|---|
| `player_uuid` | `uuid` | no | |
| `slot` | `varchar(16)` | no | |
| `cosmetic_id` | `varchar(64)` | no | FK `cosmetic(id)` (`cosmetic_equipped_cosmetic_fk`) |
| `equipped_at` | `timestamptz` | no | `CURRENT_TIMESTAMP` |

- `PRIMARY KEY (player_uuid, slot)` — `cosmetic_equipped_pk`
- `cosmetic_equipped_slot_check`: `enum(slot, CosmeticSlot)`
- `cosmetic_equipped_slot_equippable`: `"slot" <> 'EMOTE'`

### `cosmetic_outfit`

| Column | Type | Null | Default |
|---|---|---|---|
| `id` | `bigserial` | no | sequence |
| `player_uuid` | `uuid` | no | |
| `position` | `smallint` | no | |
| `name` | `varchar(24)` | no | |

- `PRIMARY KEY (id)` — `cosmetic_outfit_pk`
- `UNIQUE (player_uuid, position)` — `cosmetic_outfit_player_position_uq`
- `cosmetic_outfit_position_not_negative`: `"position" >= 0`
- `cosmetic_outfit_name_not_blank`: `length(btrim("name")) > 0`

The upper bound of `position` (3, or 9 with `surf.lobby.cosmetic.outfits.premium`) is enforced by
the microservice.

### `cosmetic_outfit_item`

| Column | Type | Null | Default |
|---|---|---|---|
| `outfit_id` | `bigint` | no | FK `cosmetic_outfit(id)` (`cosmetic_outfit_item_outfit_fk`) |
| `slot` | `varchar(16)` | no | |
| `cosmetic_id` | `varchar(64)` | no | FK `cosmetic(id)` (`cosmetic_outfit_item_cosmetic_fk`) |
| `variant_key` | `varchar(32)` | yes | (no FK, like `cosmetic_style`) |
| `color` | `char(7)` | yes | |

- `PRIMARY KEY (outfit_id, slot)` — `cosmetic_outfit_item_pk`
- `cosmetic_outfit_item_slot_check`: `enum(slot, CosmeticSlot)`
- `cosmetic_outfit_item_slot_equippable`: `"slot" <> 'EMOTE'`
- `cosmetic_outfit_item_color_format`: `"color" ~ '^#[0-9A-F]{6}$'`

### `cosmetic_purchase`

| Column | Type | Null | Default |
|---|---|---|---|
| `purchase_id` | `uuid` | no | (generated by the lobby) |
| `player_uuid` | `uuid` | no | |
| `cosmetic_id` | `varchar(64)` | no | (no FK) |
| `variant_key` | `varchar(32)` | yes | (`NULL` = base cosmetic) |
| `price` | `bigint` | no | (catalog price at creation) |
| `transaction_id` | `uuid` | yes | (surf-core transaction id, once attached) |
| `state` | `varchar(16)` | no | |
| `created_at` | `timestamptz` | no | `CURRENT_TIMESTAMP` (always the database clock) |
| `updated_at` | `timestamptz` | no | `CURRENT_TIMESTAMP` (set to it on every change) |
| `lease_until` | `timestamptz` | yes | (recovery lease, `CURRENT_TIMESTAMP` + lease; no transaction may be attached before it passed) |

- `PRIMARY KEY (purchase_id)` — `cosmetic_purchase_pk`
- `cosmetic_purchase_state_check`: `enum(state, PurchaseState)`
- `cosmetic_purchase_price_positive`: `"price" > 0`
- index `cosmetic_purchase_state_created_idx (state, created_at)`
- index `cosmetic_purchase_player_idx (player_uuid)`
- **partial unique index** `cosmetic_purchase_pending_uq`, not part of the table metadata but
  created by an idempotent migration on every start (`CosmeticPurchaseSql.pendingIndex`, skipped
  with an error while the table holds duplicate PENDING rows):

  ```sql
  CREATE UNIQUE INDEX IF NOT EXISTS cosmetic_purchase_pending_uq ON "surf-lobby".cosmetic_purchase
    (player_uuid, cosmetic_id, coalesce(variant_key, '')) WHERE state = 'PENDING'
  ```

  At most one PENDING purchase per player, cosmetic and variant. `createPurchase` inserts with
  `ON CONFLICT DO NOTHING` and answers `AlreadyPending` when it loses against this index. surf-web
  mirrors it in its Drizzle schema (a unique expression index with a `where` clause).

Every state change is `UPDATE … WHERE purchase_id = ? AND state = 'PENDING' …`; COMPLETED and
FAILED rows never change again. FAILED additionally requires
`transaction_id IS NOT DISTINCT FROM <expected transaction>`.

Every statement sequence that writes a player's unlocks (attach, complete, fail, grant, revoke,
playtime claim) first takes the transaction-level advisory lock
`pg_advisory_xact_lock(1668248429, hashtext('<player uuid>'))` (`CosmeticPurchaseSql.PLAYER_LOCK`,
namespace `"cosm"`). surf-web should take the same lock when it writes `cosmetic_unlock` rows
(trophy grants) so its writes are serialized with the microservice's.
