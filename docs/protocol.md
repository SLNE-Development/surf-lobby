# Wire protocol

surf-lobby talks over two connections, both named `surf-lobby` (`LOBBY_CONNECTION_NAME`,
core-common):

- **RabbitMQ RPC** between the lobby servers (`surf-lobby-minestom`) and the single microservice
  (`surf-lobby-microservice`). Every service is an `@RpcService` interface in
  `core.common.<feature>.rpc`, implemented by an `object` in `microservice.<feature>.rpc` and
  registered by the feature's `<Feature>MicroserviceModule`; clients use the lazies in
  `core.client.<feature>.rpc/RpcServices.kt`. Polymorphic payloads are registered in
  `LobbySerializerModule` (core-common), which both sides use. Requests time out after the
  configured `requestTimeoutSeconds` (default 60 s); commands wait at most 10 s
  (`INTERACTIVE_RPC_TIMEOUT`, core-client `command/ServiceCalls.kt`) and then fail with "Der Dienst
  ist gerade nicht erreichbar. Bitte versuche es später erneut."
- **Redis** (surf-redis, `LobbyClient.redisApi`) between the lobby servers. The microservice does
  not use Redis.

The protocol is internal and may change in any release, except the formats consumed by external
systems:

| Format                                    | Consumer / producer                     |
|-------------------------------------------|-----------------------------------------|
| Redis sync value `surf-event:event-server-state` | written by the event server         |
| Postgres tables `parkour_runs`, `parkour_textures` | kept from surf-parkour            |
| Postgres tables `cosmetic*` (`docs/cosmetics-schema.md`) | catalog written by surf-web, player tables read by surf-web |
| Redis channel `surf-lobby:cosmetic:catalog-changed` | published by surf-web and `/surflobby cosmetic reload` |
| Redis channel `surf-lobby:cosmetic:player-changed` | published by surf-web (trophy holders added/cleared) and lobby servers (grants/revokes for players on other servers) |

## Conventions

**RPC methods** use one verb per kind of operation:

| Verb       | Meaning                                                                 |
|------------|-------------------------------------------------------------------------|
| `find*`    | read; returns `null` / an empty collection if nothing matches           |
| `create*`  | insert                                                                  |
| `update*`  | change an existing row                                                  |
| `save*`    | insert or replace                                                       |
| `delete*`  | remove                                                                  |

Domain verbs are kept where they describe a state transition (`grant`, `revoke`,
`completePurchase`). Expected failures are sealed results. A client never calls an RPC method in a
loop; batch methods exist instead.

**Redis keys** of every raw Redisson structure, topic, cache and sync structure owned by
surf-lobby are `surf-lobby:<feature>:<name>` (`lobbyRedisKey(feature, name)` in core-common), in
kebab-case and without version suffixes. surf-redis stores its sync structures under keys of its
own: an id `surf-lobby:<feature>:<name>` becomes
`surf-redis:sync:<list|set|map|value>:<id with ':' replaced by '_'>:<part>`.

**Postgres schemas** are configured per feature in the microservice (`LobbySchemas`):

| Feature   | Default      | Environment variable          |
|-----------|--------------|-------------------------------|
| parkour   | `surf-parkour` | `SURF_LOBBY_SCHEMA_PARKOUR` (the schema the old surf-parkour microservice and surf-web use) |
| cosmetics | `surf-lobby` | `SURF_LOBBY_SCHEMA_COSMETICS` |

## lobby

RPC: none.

Redis:

| Kind       | Name                            | Purpose                                                                 |
|------------|---------------------------------|-------------------------------------------------------------------------|
| sync value | `surf-event:event-server-state` | **external**, written by the event server: whether it is `OPEN` or `CLOSED`; the event NPC queues players only while it is open (or with `surf.lobby.event.bypass`). Created on `LobbyClient.redisApi` before it is frozen (`EventServerStates`). |

The running events shown in the navigator come from surf-event-data (`EventDataSource`, HTTP),
refreshed every five minutes.

## parkour

RPC: `ParkourRpcService` (`core.common.parkour.rpc`), implemented by `ParkourRpcServiceImpl`
(`microservice.parkour.rpc`), registered by `ParkourMicroserviceModule`; client lazy
`parkourRpcService` (`core.client.parkour.rpc`). Replaces the RabbitMQ packets of surf-parkour.

| Method | Purpose |
|--------|---------|
| `findAllStats(): List<ParkourStatsDto>` | Stats of every player with at least one run, aggregated in SQL (`count`, `sum`, `max`, `avg` of `parkour_runs` grouped by `player_uuid`). Loaded once by every lobby server after it starts. |
| `findStats(playerUuid): ParkourStatsDto?` | Stats of one player; `null` without runs. Loaded when a player joins. |
| `saveRun(run: ParkourRunDto): SavedParkourRunDto` | Inserts a finished run and answers with the player's stats before (`previous`, `null` for the first run) and after (`current`) it, read in the same transaction. The client replaces its cached stats with `current` and announces a highscore only if the run beats `previous.highscore`. |
| `findTextures(playerUuids: List<UUID>): List<ParkourTextureDto>` | Stored name and skin (`texture` may be empty) of the given players; one call with every player that has stats, after `findAllStats`. |
| `saveTexture(texture: ParkourTextureDto)` | Upserts name and skin of a player after each run (an empty skin never overwrites a stored one). |

`ParkourStatsDto.averageTimeMillis` is the SQL average of `run_time`, rounded down. No polymorphic
payloads; `ParkourSerializerModule` is included in `LobbySerializerModule` for later ones.

Tables (schema `LobbySchemas.parkour`, default `surf-parkour`, unchanged from surf-parkour):

```
parkour_runs(id bigserial pk, parkour_uuid uuid, player_uuid uuid indexed,
             run_jumps int default 0, run_time bigint default 0)
parkour_textures(id bigserial pk, player_uuid uuid unique, player_name varchar(16), texture text)
```

Redis: none. A finished run fires `ParkourRunFinishedEvent` locally (surf-api event bus).

## cosmetic

RPC: `CosmeticRpcService` (`core.common.cosmetic.rpc`), implemented by `CosmeticRpcServiceImpl`
(`microservice.cosmetic.rpc`), registered by `CosmeticMicroserviceModule`. The microservice never
caches: catalog rows and prices are read from the database on every call. It checks existence,
slots, `enabled`/`published` and ownership; it knows no permissions, so FREE **and PREMIUM**
entries count as owned there and the lobby checks `surf.lobby.cosmetic.use.<id>` and
`surf.lobby.cosmetic.premium.<id>[.<key>]` before calling. Hence purchases, equips and variant
selections (also through `SurfCosmeticApi`) require the player to be online on the lobby server
that is asked; for anyone else it answers `NoPermission` (style: `NotOwned`) without calling the
microservice. All payloads are `@Serializable` final
or sealed types; nothing needs registering in `LobbySerializerModule`.

| Method | Returns | Notes |
|---|---|---|
| `findCatalog()` | `List<Cosmetic>` | whole catalog incl. inactive entries, ordered by slot, sort order, id; entries violating `CosmeticCatalogValidation` are left out and logged |
| `findCosmetic(cosmeticId)` | `Cosmetic?` | also inactive entries; `null` if missing or invalid |
| `findPlayerData(playerUuid)` | `CosmeticPlayerData` | unlocks (base and variant), styles, pet/effect settings, equipped, outfits |
| `saveEquipped(playerUuid, slot, cosmeticId?)` | `EquipResult` | `null` empties the slot; checks slot, equippable, active, owned; ownership check and write are one DB transaction with the unlock read `FOR SHARE` (a concurrent revoke/failed purchase waits and then removes the equipped row too) |
| `saveStyle(playerUuid, cosmeticId, variantKey?, color?)` | `StyleResult` | both `null` removes the style; a colour only for tintable entries; ownership of cosmetic and variant checked in the writing transaction (`FOR SHARE`) |
| `savePetSettings(playerUuid, settings)` | `CosmeticSettingsResult` | PET only; name trimmed, 1 to 16 chars, blank = `null`; baby only if `canBeBaby` |
| `saveEffectSettings(playerUuid, settings)` | `CosmeticSettingsResult` | effect slots only |
| `claimPlaytime(playerUuid, playtimeHours)` | `List<CosmeticUnlock>` | grants every **published** PLAYTIME cosmetic/variant with `playtime_hours <= playtimeHours`; returns only new unlocks |
| `grant(playerUuid, cosmeticId, variantKey?, source, requiredSlot?)` | `GrantResult` | idempotent (`AlreadyOwned`); FREE/PREMIUM entries are `NotGrantable`; with `requiredSlot` a cosmetic of another slot is `WrongSlot` (trophy commands pass `TROPHY`); checks in `GrantRules` |
| `revoke(playerUuid, cosmeticId, variantKey?, requiredSlot?)` | `Boolean` | base: also the variant unlocks and the equipped row; variant: resets styles selecting it; with `requiredSlot` `false` (nothing removed) unless the id is a known cosmetic of that slot |
| `createPurchase(purchaseId, playerUuid, cosmeticId, variantKey?)` | `PurchaseStart` | stores PENDING with the catalog price, checks in `PurchaseRules`; the insert is `ON CONFLICT DO NOTHING` against the partial unique index `cosmetic_purchase_pending_uq`, so of two concurrent purchases of the same entry the second answers `AlreadyPending` |
| `attachPurchaseTransaction(purchaseId, transactionId)` | `PurchaseUpdateResult` | locks the purchase row and the player (advisory lock), inserts the unlock, then stores the transaction, all in one DB transaction; `Leased` while `lease_until` is after the database's `now()` (the recovery job owns it); `AlreadyOwned` (nothing changed) unless the unlock now belongs to this purchase; state stays PENDING; idempotent for the same transaction |
| `completePurchase(purchaseId)` | `PurchaseUpdateResult` | PENDING with a transaction to COMPLETED, lease cleared |
| `failPurchase(purchaseId, expectedTransactionId?)` | `PurchaseUpdateResult` | PENDING to FAILED only if `transaction_id IS NOT DISTINCT FROM expectedTransactionId` (else `TransactionMismatch`, nothing changed); removes the unlocks with this `purchase_id`, unequips if the base unlock went |
| `claimStalePurchases(limit, leaseSeconds)` | `List<CosmeticPurchase>` | PENDING for over 2 min and not leased, by the database clock; `FOR UPDATE SKIP LOCKED`; limit capped at 100, lease 10 to 3600 s |
| `saveOutfit(playerUuid, position, name, items, maxOutfits)` | `OutfitSaveResult` | `position in 0 until maxOutfits` (3, or 9 with `surf.lobby.cosmetic.outfits.premium`); no EMOTE, one item per slot; ownership not required |
| `deleteOutfit(playerUuid, position)` | `Boolean` | |
| `findTrophies(playerUuid)` | `List<OwnedTrophy>` | unlocks of TROPHY cosmetics, oldest first, with `equipped` |

Purchase state machine (`PurchaseTransitions`): `PENDING -attach-> PENDING` (not while leased),
`PENDING -complete-> COMPLETED` (needs an attached transaction), `PENDING -fail-> FAILED` (only
with the expected transaction); COMPLETED and FAILED are final. Every transition is one
`UPDATE … WHERE purchase_id = ? AND state = 'PENDING' …`; when no row changed the result says why
(`UnknownPurchase`, `NotPending`, `TransactionMismatch`, `Leased`). Attach additionally answers
`AlreadyOwned` when the player obtained the entry another way after the purchase was created; the
lobby then rolls the reservation back and calls `failPurchase`. `created_at`, `updated_at`,
`lease_until` and every comparison with them (staleness, lease, sale window of `createPurchase`)
use the database clock (`CURRENT_TIMESTAMP`), never the JVM clock of a lobby server or
microservice instance.

Redis:

| Kind | Name | Purpose |
|------|------|---------|
| plain pub/sub channel | `surf-lobby:cosmetic:catalog-changed` (`COSMETIC_CATALOG_CHANGED_CHANNEL`) | **external**: surf-web and `/surflobby cosmetic reload` announce catalog changes; every lobby server subscribes (`CosmeticCatalogChannel`, see below). Raw Redisson topic with a String codec, no surf-redis envelope. Payload (`CosmeticCatalogChangedMessage`): `{"cosmeticId":"chef_hat"}` reloads that entry with `findCosmetic`; `{}` (or `{"cosmeticId":null}`) reloads everything with `findCatalog`. Unknown keys are ignored; an unparsable payload is treated as `{}`. |
| plain pub/sub channel | `surf-lobby:cosmetic:player-changed` (`COSMETIC_PLAYER_CHANGED_CHANNEL`) | **external**: announces that one player's cosmetic data changed outside the lobby server they are on. surf-web publishes it after writing `cosmetic_unlock` / `cosmetic_equipped` directly (trophy grants, clearing holders: GRANT rows are the only player rows surf-web may write); lobby servers publish it after a grant/revoke for a player who is not online on them. Every lobby server subscribes (`CosmeticPlayerChannel`) and, if the player is online there, reloads their data with `findPlayerData` and re-checks what they wear. Raw Redisson topic, String codec. Payload (`CosmeticPlayerChangedMessage`): `{"playerUuid":"<uuid with dashes>"}`; malformed payloads are ignored. |

Postgres: schema `LobbySchemas.cosmetics`; every table and constraint is listed in
`docs/cosmetics-schema.md`.

### Lobby side (core-client `core.client.cosmetic`)

Client lazy `cosmeticRpcService` (`core.client.cosmetic.rpc`). Everything is driven by
`CosmeticLifecycle`, which `CosmeticMinestomFeature` calls:

- **Catalog** (`CosmeticCatalog`): an immutable `CatalogSnapshot` in an `AtomicReference`. On enable
  `findCatalog` runs in the background and is retried (5 s, 10 s, 20 s, 40 s, then every minute)
  until the microservice answers; the server starts meanwhile and nothing is unequipped while the
  catalog is not loaded.
- **Catalog channel subscriber** (`CosmeticCatalogChannel`): subscribes
  `surf-lobby:cosmetic:catalog-changed` with `LobbyClient.redisApi.redisson.getTopic(name,
  StringCodec.INSTANCE)` (surf-redis shades Redisson to `dev.slne.surf.redis.libs.redisson`). A raw
  topic is no surf-redis structure, so it is subscribed in the enable phase, after
  `LobbyClient.connectRedis()` (`redisson` only exists once connected), not before the freeze.
  A message with `cosmeticId` reloads that entry with `findCosmetic` (removed when `null`), `{}` or
  an unparsable payload reloads everything. Afterwards the listeners are notified (renderer) and the
  online players wearing an affected cosmetic are re-checked; what is no longer usable is
  unequipped with "Dein <Name> wurde abgelegt, weil er gerade nicht verfügbar ist." When an entry
  is gone (deleted in surf-web: its unlocks, styles, settings and outfit items cascade in the
  database), the online players whose cached data still refers to it are reloaded with
  `findPlayerData` afterwards.
  `/surflobby cosmetic reload [cosmetic]` publishes `{}` / `{"cosmeticId":"…"}` on the same channel
  (every lobby server, this one included, reloads); if Redis is not reachable only this server
  reloads.
- **Player data** (`CosmeticPlayerCache`): `findPlayerData` on the first spawn, dropped again if the
  player left while it loaded, dropped on quit. Then the usability rule (spec 7.3) is applied, the
  renderer is told, and PLAYTIME unlocks are claimed: total playtime in whole hours from
  surf-core's `SurfPlaytimeApi.getTotalPlaytime` (skipped while its `playtime` feature is off) → `claimPlaytime` (skipped when the cached catalog shows nothing
  to unlock); each new unlock is announced ("Freigeschaltet: <Name> für <n> Stunden Spielzeit!").
  Opening the wardrobe repeats the re-check and the claim (claim at most once a minute).
- **Purchases** (`CosmeticPurchaseService`, surf-core transaction API `dev.slne.surf.core.api.transaction`;
  with the `transaction` feature off on the server the currency counts as unavailable):
  at most one purchase per player runs on a server at a time (a second one answers
  `AlreadyPending` at once); `createPurchase` → `TransactionUser.withPendingWithdrawalDecision`
  on currency `funken` with additional data `cosmetic`, `variant` (variants only) and `purchase`
  (purchase id); inside it `attachPurchaseTransaction` (Commit only on `Updated`) → `completePurchase`
  on `Completed`, `failPurchase(purchaseId, <the transaction it attached, or null>)` on
  `ReservationFailed` / `RolledBack` / a thrown block (a `TransactionMismatch` answer leaves it to
  the recovery job); commit or rollback failures are left to the recovery job. The Funken step runs
  non-cancellable.
- **Recovery** (`CosmeticPurchaseRecovery`, every lobby server with the `transaction` feature, every minute):
  `claimStalePurchases(50, 120)` → `Transaction.byIdentifier(transactionId)`: COMMITTED →
  `completePurchase`; ROLLED_BACK, EXPIRED, no transaction id or unknown transaction →
  `failPurchase(purchaseId, <transaction id of the claimed snapshot>)`; PENDING → retried after
  the lease (120 s) expired. While the lease runs no lobby server can attach a transaction
  (`Leased`, it rolls its reservation back), and a transaction attached just before the claim makes
  the fail answer `TransactionMismatch`, so the recovery never fails a purchase whose Funken are
  being committed.
