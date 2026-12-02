# surf-lobby monorepo: lobby, parkour, cosmetics — design

Status: approved by the project owner on 2026-12-02 (chat). Player-facing concept:
"Lobby-Garderobe" artifact (https://claude.ai/artifact/Sizx3nT45Y6YYa1McpB8jx), GUI drafts:
https://claude.ai/artifact/Nd5qrbbi65gDeiFmwx5Xxs. This document is the technical source of truth;
where it is more specific than the concept, this document wins.

## 1. Intent

surf-lobby becomes the single repository for everything that runs on the lobby:

- the existing lobby features (hotbar, navigator, lobby selector, double jump, elytra boost,
  pushback, player visibility, NPCs, queue/event join, world protection, spawn/void handling),
- **parkour** (merged from surf-parkour, which is retired afterwards),
- **cosmetics** ("Garderobe") including **trophies** (surf-trophy is retired; trophies become
  cosmetics of slot `TROPHY`),
- a public **API** in the shape of surf-player.

Decisions taken with the owner:

| Topic | Decision |
|---|---|
| Platforms | **Minestom only.** The Paper runtime is removed. |
| Structure | Copy surf-player: `api`, `core/core-common`, `core/core-client`, `runtime/microservice`, `runtime/minestom`, artifact names `surf-lobby-*`. |
| API | `Surf<Feature>Api` entry points + `<Feature>Capability`, one player type `SurfLobbyPlayer` (value class), aggregator `SurfLobbyApi`. Same rules as surf-player `docs/api-conventions.md`. |
| Parkour data | Existing tables `parkour_runs` and `parkour_textures` are kept as they are (names, columns). Their Postgres schema is configurable via env like surf-player (`LobbySchemas`), defaulting to the schema they live in today (`surf-parkour`). |
| Trophy data | Not migrated automatically. After release the owner sends a Postgres export of `trophy_*`; we answer with SQL that creates `cosmetic` rows + unlocks + equipped trophies. |
| DB style | No JSON columns. Normalised tables, enums, CHECK constraints. |
| Kill switches | `enabled` + `published` on cosmetics and variants **and** the permission `surf.lobby.cosmetic.use.<id>`. |
| Currency | "Funken", surf-core transaction currency `funken` (surf-transaction until surf-core 3.0), 0 decimals, 1 € = 100. Changes in surf-core happen in their own repo/PR. |
| Catalog admin | surf-web edits the catalog tables and publishes a Redis message (section 7). Changes in surf-web happen in their own repo/PR. |
| Delivery | Branch `feat/lobby-monorepo-cosmetics`, draft PR, nothing merged. |

Non-goals (v1): size/glow cosmetics, transformations, Paper support, a migration framework.

## 2. Repository layout

```
settings.gradle.kts            module(":surf-lobby-api", "api") … (surf-player style)
build.gradle.kts               group dev.slne.surf.lobby; only :surf-lobby-api is published
gradle/libs.versions.toml      third-party libs only
api/                           :surf-lobby-api
core/core-common/              :surf-lobby-core:surf-lobby-core-common
core/core-client/              :surf-lobby-core:surf-lobby-core-client
runtime/microservice/          :surf-lobby-microservice
runtime/minestom/              :surf-lobby-minestom
docs/                          api-conventions.md, command-conventions.md, protocol.md, this spec
.github/workflows/publish.yml  modules: surf-lobby-minestom-*-all.jar;surf-lobby-microservice-*-all.jar
```

The old modules `surf-lobby-core-client`, `surf-lobby-paper`, `surf-lobby-minestom` are deleted.
Build files are copied from surf-player (`ref`: its `api`, `core/*`, `runtime/microservice`,
`runtime/minestom` build files) with these differences:

- core-client: `implementation("dev.slne.surf.event:surf-event-base-server-state:+")`,
  `implementation("dev.slne.surf.event.data:surf-event-data-source:+")` (relocated in the shadow
  jar as today), `compileOnly(libs.surf.core.api.common)` (surf-core 3.0.0, which contains the
  former surf-player and surf-transaction APIs; see `docs/surf-core-3-port.md`).
- minestom: `compileOnly(libs.surf.core.api.minestom)`,
  `pluginDependencies { surf-rabbitmq-minestom, surf-redis-minestom, surf-core-minestom }`.
- microservice: `withSurfDatabaseR2dbc("2.3.5", "dev.slne.surf.lobby.libs.database")`.

Packages: `dev.slne.surf.lobby.{api|core.common|core.client|microservice|minestom}.<feature>.<layer>`
with features `lobby` (hotbar, navigator, movement, visibility, npc, queue, event, protection,
config), `parkour`, `cosmetic`, `currency` (Funken helpers).

## 3. Public API (`api`)

```
dev.slne.surf.lobby.api
  SurfLobbyPlayer            @JvmInline value class (uuid) : NavigatorCapability, VisibilityCapability, ParkourCapability, CosmeticCapability
  SurfLobbyApi               object (aggregator, like SurfPlayerApi): player(uuid), navigator, visibility, parkour, cosmetics
  navigator/SurfNavigatorApi openNavigator(uuid), teleportToSpawn(uuid)
  navigator/NavigatorCapability
  visibility/SurfVisibilityApi visibilityState(uuid), setVisibilityState(uuid, state)
  visibility/VisibilityCapability
  visibility/PlayerVisibilityState enum
  parkour/SurfParkourApi     isInParkour(uuid), openParkourMenu(uuid), suspend stats(uuid), parkours()
  parkour/ParkourCapability
  parkour/model/…            ParkourStats, ParkourInfo (no platform types)
  parkour/event/…            ParkourRunFinishedEvent (SurfSyncEvent)
  cosmetic/SurfCosmeticApi   catalog lookups, suspend unlock/grant/revoke, equipped(uuid, slot), openWardrobe(uuid)
  cosmetic/CosmeticCapability
  cosmetic/model/…           Cosmetic, CosmeticVariant, CosmeticSlot, CosmeticRarity, UnlockType, …
  cosmetic/result/…          sealed results (GrantResult, PurchaseResult, EquipResult)
  cosmetic/event/…           CosmeticEquipEvent, CosmeticUnlockEvent
```

Rules: surf-player `docs/api-conventions.md` (copied to `docs/api-conventions.md`, names
adapted). Entry-point files contain the private `requiredService` lookup, the interface and the
companion only. Implementations: `Surf<Feature>ApiImpl` in `core.client.<feature>.api` or in the
runtime module when platform types are needed, `@AutoService`.

## 4. Lifecycle

- `LobbyClient` (core-client, object) owns `ClientRabbitMQApi.create("surf-lobby", dataPath, LobbySerializerModule.module)`
  and `RedisApi.create("surf-lobby")`, same lifecycle as `SurfPlayerClient`
  (`load` → `connectRabbit` → features load (redis registrations) → `connectRedis` → `disable`).
  The event server state access (`EventServerStateAccess`) is created on this RedisApi before the freeze.
- `LobbyMinestomPlugin : SurfMinestomPlugin` with an ordered list of `MinestomLobbyFeature`
  objects (`id`, `dataDirectory`, `onLoad/onEnable/onDisable/onPlayerJoin/onPlayerQuit`,
  `adminActions()`), first-spawn join + disconnect forwarding with per-feature try/catch,
  reverse-order disable. Admin actions are aggregated under `/surflobby <feature> <action>`.
- `LobbyMicroservice : Microservice` (`@AutoService(Microservice::class)`) with
  `LobbyMicroserviceModule`s (`loadConfig` → `createTables` in one transaction →
  `registerRpcServices` → `freezeAndConnect`). The microservice uses no Redis.

## 5. Lobby feature (port of today's behaviour)

Everything the old code does (branch `version/26.2`, modules `surf-lobby-core-client`,
`surf-lobby-minestom`; Paper behaviour where Minestom lacks it) is kept on Minestom, with these changes:

- The trophy hotbar item is removed. A **"Garderobe"** hotbar item opens the wardrobe; the
  equipped gadget gets its own hotbar slot.
- Hotbar slots: 0 visibility, 1 parkour, 2 pushback, 4 navigator, 5 wardrobe, 6 gadget, 8 profile.
- Hooks for parkour/trophy disappear (parkour is local now). Profile/settings/queue/friends use
  the surf-core API (formerly surf-player-api), guarded for features switched off per server.
- The dead `NO_EVENT_MESSAGE` branch and the navigator "???" button become: the "C" button opens the wardrobe.
- Commands follow `docs/command-conventions.md`: `/spawn`, `/parkour …`, `/wardrobe` (`/garderobe`),
  `/emote <name>`, `/trophies [spieler]`; admin under `/surflobby <feature> <action>`
  (`lobby reload`, `parkour create|reload|list`, `cosmetic grant|revoke|reload`, `trophy give|take`).
  Permission nodes: `surf.lobby.command.<feature>[.<sub>]`, `surf.lobby.admin.<feature>.<action>`,
  `surf.lobby.<feature>.<name>` for other checks; existing lobby nodes keep their names where a
  node with the same meaning exists (e.g. `surf.lobby.elytraboost`).
- Paper-only behaviour that is needed on Minestom too is added: no damage/hunger, no interaction
  with blocks/entities outside creative, spawn point on first spawn.

## 6. Parkour feature (port of surf-parkour, Minestom only)

Behaviour as in surf-parkour 3.5.10 (local clone `C:/Users/hombe/AppData/Local/Temp/claude/e7a6af9120d2d4db/4e6dc857-52cb-4c1d-addb-c5ecb32991c4/scratchpad/ref/surf-parkour`, Minestom module as the
base; procedural endless jump-and-run, action bar, sounds, highscores, leaderboard with sorting and
search, active players, `/parkour`). Fixes during the port:

- `/surflobby parkour reload` really reloads the parkours.
- No hardcoded per-player block materials; the block material is random from the list.
- The start block and generated blocks are only placed where the world is air; blocks are restored
  to their previous state on stop (never blindly to AIR).
- A first run only announces a highscore when the stored highscore is lower (no `-1` sentinel; stats
  are nullable).
- Average time is the SQL average; the client cache is refreshed from the microservice after a run.
- Menus support several parkours (the overview lists them when more than one exists).
- `waitPlease` is always cleared (try/finally).
- Skins: heads use the stored texture when present (no hardcoded skin).
- World lookup: surf-minestom-lobby creates exactly one instance (before plugins load) and sets
  `Tag.String("surf_lobby_world_key")` to `surf:<database-key>` (default `surf:lobby`); this is a
  documented contract also used by surf-jumppad/surf-teleporter. The lobby instance is the instance
  carrying that tag; a parkour's `world` matches the tag's full key or its value (`lobby`). The
  dimension (`surf:space_lobby`) is not used for identification.
- Double jump and elytra boost stay blocked while in parkour.

Data: tables `parkour_runs(id, parkour_uuid, player_uuid, run_jumps, run_time)` and
`parkour_textures(id, player_uuid unique, player_name, texture)`, schema `LobbySchemas.parkour`
(env `SURF_LOBBY_SCHEMA_PARKOUR`, default `surf-parkour`, where the old microservice and surf-web keep them). `createTables` uses `SchemaUtils.create`
which is a no-op for existing tables. Config `parkour/parkours.yml` in the plugin data directory
(same fields as today's `config.yml`; the default parkour is kept).

RPC: `ParkourRpcService` (`findAllStats`, `findStats(uuid)`, `saveRun(run)`, `findTextures(uuids)`,
`saveTexture(...)`), see `docs/protocol.md`.

## 7. Cosmetic feature

Player-facing behaviour: concept artifact. Technical decisions:

### 7.1 Slots, types, enums

`CosmeticSlot`: HEAD, CHEST, LEGS, FEET, BACK, TITLE, TROPHY, BALLOON, PET, PARTICLE, GROUND,
TRAIL, JUMP, ARRIVAL, GADGET, EMOTE (EMOTE is never equipped; outfits store no EMOTE).
`CosmeticRarity`: COMMON, RARE, EPIC, LEGENDARY. `UnlockType`: PURCHASE, PLAYTIME, PREMIUM, FREE,
GRANT. `UnlockSource`: PURCHASE, PLAYTIME, GRANT. `PetAbility`: RIDE, SHOULDER, TRICK.
`PetBehavior`: FOLLOW, SIT. `EffectMode`: STANDING, WALKING, ALWAYS. `EffectShape`: SINE_RING,
HELIX, DOUBLE_HELIX, HALO, SPHERE, RAIN_CLOUD, RISING, TRIANGLE, GROUND_RING, FOOTPRINTS, BURST,
BEAM, SMOKE. `GadgetType`: CONFETTI, FIREWORK, SNOWBALL, GRAPPLE. `PurchaseState`: PENDING,
COMPLETED, FAILED.

### 7.2 Database (schema `LobbySchemas.cosmetics`, env `SURF_LOBBY_SCHEMA_COSMETICS`, default `surf-lobby`)

Catalog (written by surf-web, read by the microservice):

```
cosmetic(id varchar(64) pk, slot, name varchar(64), description varchar(255), rarity,
         model varchar(128) null, tintable bool, default_color char(7) null,
         unlock_type, price bigint null, playtime_hours int null, unlock_hint varchar(128) null,
         available_from timestamptz null, available_until timestamptz null,
         sort_order int, published bool, enabled bool, updated_at timestamptz)
  CHECK (unlock_type = 'PURCHASE') = (price IS NOT NULL AND price > 0)
  CHECK (unlock_type = 'PLAYTIME') = (playtime_hours IS NOT NULL AND playtime_hours > 0)
  CHECK default_color ~ '^#[0-9A-F]{6}$'
cosmetic_variant(cosmetic_id fk, variant_key varchar(32), name, description, model null,
                 pet_variant varchar(32) null, tintable, default_color null, unlock_type, price null,
                 playtime_hours null, unlock_hint null, sort_order, published, enabled,
                 pk(cosmetic_id, variant_key))  -- same CHECKs
cosmetic_pet(cosmetic_id pk fk, entity_type varchar(64) null, can_be_baby bool)
cosmetic_pet_ability(cosmetic_id fk, ability, pk(cosmetic_id, ability))
cosmetic_effect(cosmetic_id pk fk, shape, particle varchar(64), radius real, height real,
                density smallint, sound varchar(64) null)
cosmetic_gadget(cosmetic_id pk fk, gadget_type, cooldown_seconds smallint, max_range smallint null)
cosmetic_title(cosmetic_id pk fk, text varchar(32), color char(7))
cosmetic_emote(cosmetic_id pk fk, glyph varchar(8))
```

Player data (written by the microservice):

```
cosmetic_unlock(player_uuid, cosmetic_id fk, source, purchase_id uuid null, unlocked_at, pk(player_uuid, cosmetic_id))
cosmetic_variant_unlock(player_uuid, cosmetic_id, variant_key, source, purchase_id null, unlocked_at,
                        pk(player_uuid, cosmetic_id, variant_key), fk(cosmetic_id, variant_key))
cosmetic_style(player_uuid, cosmetic_id fk, variant_key null, color char(7) null, pk(player_uuid, cosmetic_id))
cosmetic_pet_settings(player_uuid, cosmetic_id fk, name varchar(16) null, show_name bool, baby bool,
                      behavior, pk(player_uuid, cosmetic_id))
cosmetic_effect_settings(player_uuid, cosmetic_id fk, mode, pk(player_uuid, cosmetic_id))
cosmetic_equipped(player_uuid, slot, cosmetic_id fk, equipped_at, pk(player_uuid, slot))
cosmetic_outfit(id identity pk, player_uuid, position smallint, name varchar(24), unique(player_uuid, position))
cosmetic_outfit_item(outfit_id fk cascade, slot, cosmetic_id fk, variant_key null, color null, pk(outfit_id, slot))
cosmetic_purchase(purchase_id uuid pk, player_uuid, cosmetic_id, variant_key null, price bigint,
                  transaction_id uuid null, state, created_at, updated_at, lease_until timestamptz null)
```

Enums are Postgres-native enum types created by an idempotent migration (`DO $$ … $$`) before the
tables, or varchar + CHECK where Exposed's enum support makes that simpler — no JSON either way.
The microservice owns the DDL; surf-web mirrors it in Drizzle.

### 7.3 Rule (core-client, pure function, unit-tested)

```
usable(cosmetic, variant?) =
  cosmetic.enabled && cosmetic.published && hasPermission("surf.lobby.cosmetic.use.<id>")
  && cosmeticUnlocked && (variant == null || variant.enabled && variant.published && variantUnlocked)
cosmeticUnlocked = FREE || owned(source any) || (PREMIUM && hasPermission("surf.lobby.cosmetic.premium.<id>"))
variantUnlocked  = FREE || owned || (PREMIUM && hasPermission("surf.lobby.cosmetic.premium.<id>.<key>"))
available-for-purchase also requires now in [available_from, available_until]
```

Applied on join, on equip, when opening the wardrobe, and for online players when a catalog
change arrives. Variant not usable → fall back to the base; cosmetic not usable → unequip.

### 7.4 RPC (`CosmeticRpcService`, microservice)

`findCatalog()`, `findCosmetic(id)`, `findPlayerData(uuid)` (unlocks, variant unlocks, styles,
pet/effect settings, equipped, outfits), `saveEquipped(uuid, slot, cosmeticId?)`,
`saveStyle(uuid, cosmeticId, variantKey?, color?)`, `savePetSettings(...)`,
`saveEffectSettings(...)`, `claimPlaytime(uuid, hours)` → newly unlocked,
`grant(uuid, cosmeticId, variantKey?, source)` → `GrantResult`, `revoke(...)` → Boolean,
`createPurchase(purchaseId, uuid, cosmeticId, variantKey?)` → `PurchaseStart` (validated price or
reason), `attachPurchaseTransaction(purchaseId, transactionId)` (grants ownership in the same DB
transaction, state stays PENDING), `completePurchase(purchaseId)`, `failPurchase(purchaseId)`
(removes ownership if granted), `claimStalePurchases(limit, leaseSeconds)` (sets lease, returns
purchases PENDING for > 2 min), `saveOutfit(...)`, `deleteOutfit(...)`, `findTrophies(uuid)`.
Equip validation of ownership/flags happens in the microservice; permissions in the lobby.

### 7.5 Purchase flow (core-client)

1. Lobby generates `purchaseId`, calls `createPurchase` (microservice checks existence, flags,
   availability, not owned, base owned for variants; stores PENDING with the catalog price).
2. `TransactionUser.byUuid(uuid).withPendingWithdrawalDecision(amount = price, currency = funken,
   additionalData = {cosmetic, variant, purchase}) { txId -> attachPurchaseTransaction(purchaseId, txId) → Commit or Rollback }`.
3. On commit success → `completePurchase`; on reservation failure (insufficient funds, currency
   disabled) or rollback → `failPurchase` and a message.
4. Recovery: every lobby server runs a job each minute: `claimStalePurchases` (lease prevents two
   servers handling the same purchase), looks the transaction up via the surf-core transaction API and
   calls `completePurchase` (COMMITTED) or `failPurchase` (EXPIRED/ROLLED_BACK/missing).
   Multiple microservice instances are safe because every state change is
   `UPDATE … WHERE purchase_id = ? AND state = 'PENDING'`.

### 7.6 Catalog distribution

- Lobby servers cache the catalog (`CosmeticCatalog`, immutable snapshot in an `AtomicReference`).
- surf-web (and `/surflobby cosmetic reload`) publishes to the plain Redis pub/sub channel
  **`surf-lobby:cosmetic:catalog-changed`** the JSON `{"cosmeticId":"chef_hat"}` or `{}` (= all).
  Lobby servers subscribe through the Redisson client of `LobbyClient.redisApi` (raw topic, String
  codec) so a non-Kotlin sender works; they reload the entry via `findCosmetic` / `findCatalog`
  and re-check online players. Documented in `docs/protocol.md`.

### 7.7 Rendering (runtime/minestom)

One `CosmeticRenderer` per slot family behind a `CosmeticRenderService` that reacts to
equip/unequip/style changes and to player visibility. Every 1 tick a shared task updates balloons,
pets, back items, titles and effects for online players.

- HEAD: helmet item with `item_model` and `dyed_color`; no armour attributes.
- CHEST/LEGS/FEET: item with `equippable` (asset id = model) and `dyed_color`.
  `WearableService` owns armour/offhand slots; the elytra boost overlays the chestplate and restores it.
- BACK: ItemDisplay passenger, yaw synced to body yaw each tick.
- TITLE: TextDisplay passenger above the name, hidden while sneaking.
- TROPHY: offhand item.
- BALLOON: ItemDisplay + invisible leash anchor entity, spring physics (spec in concept), snap on
  teleport/world change/> 8 blocks, interpolation 2 ticks.
- PET: vanilla entity (EntityCreature, no damage, follow via navigator, teleport > 12 blocks) or
  ItemDisplay for custom models; name tag, baby, variant, sit; abilities RIDE/SHOULDER/TRICK.
- PARTICLE/GROUND/TRAIL/JUMP/ARRIVAL: pure shape functions in core-client (unit-tested) producing
  points; the runtime sends particle packets to viewers within 32 blocks, max 12 per player and tick.
- GADGET: hotbar item; CONFETTI/FIREWORK/SNOWBALL are visual only; GRAPPLE pulls ≤ 20 blocks;
  disabled in parkour; cooldown in the action bar.
- EMOTE: TextDisplay bubble 3 s, 10 s cooldown.
- Visibility: cosmetic entities follow the owner's visibility rule (`PlayerVisibility`).

### 7.8 GUIs (runtime/minestom, surf-api inventory framework + dialogs)

As in the canvas: main menu (6 rows, 15 categories, progress, outfit row, bottom bar), category
(paged, filter Alle/Besessen/Fehlend), variants (3 rows), purchase dialog, colour dialog (hex
field, 12 swatches, recent colours kept in memory), pet dialog, effect dialog, outfits (3 rows,
3 slots / 9 with `surf.lobby.cosmetic.outfits.premium`), trophies of another player, emote wheel.
Placeholder icons: the cosmetic's own `item_model`; fallback materials when a model is missing.

## 8. Sources

- surf-player (structure to copy): `C:/Users/hombe/AppData/Local/Temp/claude/e7a6af9120d2d4db/4e6dc857-52cb-4c1d-addb-c5ecb32991c4/scratchpad/ref/surf-player` (branch version/26.3), docs in its `docs/`.
- surf-parkour: `C:/Users/hombe/AppData/Local/Temp/claude/e7a6af9120d2d4db/4e6dc857-52cb-4c1d-addb-c5ecb32991c4/scratchpad/ref/surf-parkour`; surf-trophy: `C:/Users/hombe/AppData/Local/Temp/claude/e7a6af9120d2d4db/4e6dc857-52cb-4c1d-addb-c5ecb32991c4/scratchpad/ref/surf-trophy`; surf-transaction: `C:/Users/hombe/AppData/Local/Temp/claude/e7a6af9120d2d4db/4e6dc857-52cb-4c1d-addb-c5ecb32991c4/scratchpad/ref/surf-transaction`.
- Old lobby code: `git show version/26.2:<path>` in this repo.

## 9. Testing and verification

- Unit tests (JUnit 5, backtick names) for: usability rule, purchase state transitions (pure
  helper), catalog validation, colour parsing, outfit application filter, balloon spring and snap,
  effect shape functions, parkour jump generation and move detection, stats ranking, time format,
  double jump and elytra trackers (ported), RPC payload CBOR round trips.
- Microservice repository logic tested where it is pure; SQL is reviewed.
- `./gradlew build` must pass. No live server test is possible in this environment; the PR says so.

## 10. Work outside this repository

- surf-transaction (now part of surf-core 3.0): currency `funken` bootstrap docs/command,
  per-currency `/pay` lock, idempotent deposit by external reference (Tebex transaction id).
- surf-web: Drizzle schema for the new tables (sections 6, 7.2), trophy pages on the new tables,
  catalog editor that publishes `surf-lobby:cosmetic:catalog-changed`.
- surf-minestom-lobby: plugin list/egg (`surf-lobby-minestom`, no `surf-parkour-minestom`,
  `surf-trophy-minestom`), anything the server must provide.
