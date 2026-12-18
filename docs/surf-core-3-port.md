# Port to surf-core 3.0 (done)

Superseded by surf-core 4.0, see [surf-core-4-port.md](surf-core-4-port.md).

surf-lobby runs on surf-core 3.0.2 (surf-player, surf-core 2.x, surf-transaction and several
plugins merged into one; API `dev.slne.surf.core.api.*`). It replaces the old-layout migration
SLNE-Development/surf-lobby#53. The cutover is hard: Redis/RabbitMQ messages are class-name based,
so the lobby and surf-core 3.0 go live together.

## What changed

- **Dependencies**: no `withCoreCommon()` / `withCoreMinestom()` any more (they leave surf-api).
  `gradle/libs.versions.toml` pins `surf-core = "3.0.2"`; `core-client` has
  `compileOnly(libs.surf.core.api.common)`, the Minestom plugin `compileOnly(libs.surf.core.api.minestom)`.
  `api`, `core-common` and the microservice use no surf-core API. surf-player-api and
  surf-transaction-api are gone.
- **Plugin dependencies**: `surf-core-minestom`, `surf-rabbitmq-minestom`, `surf-redis-minestom`
  (no `surf-player-minestom`, `surf-transaction-minestom`). surf-api 2.5 pre-registers a disabled
  `surf-core-minestom` entry; `runtime/minestom/build.gradle.kts` replaces it with an enabled one.
- **Imports**: `dev.slne.surf.core.api.common.*` and `dev.slne.surf.player.api.*` →
  `dev.slne.surf.core.api.*`; `dev.slne.surf.transaction.api.transaction.X` /
  `dev.slne.surf.transaction.api.<sub>.X` → `dev.slne.surf.core.api.transaction[.<sub>].X`.
- **Calls**: `SurfCoreApi.getPlayer(uuid)` + `sendPlayerAwaiting(p, server)` →
  `SurfCoreApi.player(uuid).takeIf { it.isOnline }` + `p.send(server)` (selector, queue).
  The `<spieler>` arguments (`/trophies`, `/surflobby cosmetic grant|revoke`,
  `/surflobby trophy give|take`) are surf-core's vanish-aware `offlinePlayerArgument`.
- **Vanish**: cosmetic entities of a player are hidden from viewers that may not see the player
  (`SurfCoreApi.canSee` in `CosmeticVisibility`).
- **Features** (`CoreFeature` / `withCoreFeature` in core-client, `SurfFeatures.isEnabled` plus a
  catch of `FeatureDisabledException`):

  | feature | when off on this server |
  |---|---|
  | `queue` | players are sent to the event/survival server directly |
  | `transaction` | Funken unavailable: no balance, purchases answer "Funken sind auf diesem Server gerade nicht verfügbar", the recovery job skips its pass |
  | `playtime` | no playtime claims, no progress bars |
  | `friends` | nobody counts as friend for the visibility states |
  | `settings` | the scroll sound uses the setting's default (off) |
  | `profile` | the profile item answers "Das Profil ist auf diesem Server gerade nicht verfügbar." |

- **i18n** (3.0.2): all player texts are translation keys, see [i18n.md](i18n.md).
- **Transactions** (3.0.2): `TransactionUser.byUuid(uuid)` → `SurfCoreApi.player(uuid)` (its
  `TransactionCapability`), `Currency.byName` → `SurfTransactionApi.findCurrency`,
  `Transaction.byIdentifier` → `SurfTransactionApi.findTransaction`.

## Checked and not taken over

- surf-core's permission registry is internal; the lobby keeps its own `LobbyPermissions`.
- `SettingKeys` has no "show cosmetics of others" key (only `LOBBY_SCROLL_SOUND` for the lobby).
- No public word filter: `SurfChatApi.passAutoMod` moderates chat messages (with side effects), so
  pet and outfit names keep the lobby's own validation.

## Deployment

- Run surf-core-minestom 3.0.2 on the lobby servers instead of surf-player-minestom and
  surf-transaction-minestom, with the features the lobby needs enabled (`transaction` for Funken).
- The Tebex command becomes `/surfcore transaction deposit <uuid> <currency> <amount> <reference>`.
