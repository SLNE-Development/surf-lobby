# Port to surf-core 3.0 (prepared, not done)

surf-core 3.0.0 is surf-player merged with surf-core 2.x and several plugins (branch
`feat/surf-core` of SLNE-Development/surf-player, to be renamed to `surf-core`). It is **not
published yet**; do the port only once `dev.slne.surf.core:surf-core-api-*:3.0.0` is on reposilite.
The infrastructure (surf-rabbitmq RPC, surf-redis, surf-database R2DBC, surf-microservice,
surf-api plugin bases) stays the same, so for surf-lobby this is an API/import port.

An older migration PR for the pre-monorepo layout exists (SLNE-Development/surf-lobby#53,
`feat/surf-core-3` → `version/26.2`); it is the template for the calls below but does not apply to
this layout. Close or replace it when this branch lands.

## Checklist

1. Root `build.gradle.kts`, in `allprojects`: pin the API (surf-api's `withCore*()` uses `+`):
   ```kotlin
   configurations.configureEach {
       resolutionStrategy.eachDependency {
           if (requested.group == "dev.slne.surf.core" && requested.name.startsWith("surf-core-api-")) {
               useVersion("3.0.0")
               because("surf-core 3.0.0 restructured the API (dev.slne.surf.core.api.*)")
           }
       }
   }
   ```
2. Remove `surf-player-api` from `gradle/libs.versions.toml` and every `compileOnly(libs.surf.player.api)`;
   remove `register("surf-player-minestom")` from `runtime/minestom/build.gradle.kts`
   (`withCoreMinestom()` already requires `surf-core-minestom`).
3. Imports: `dev.slne.surf.core.api.common.` → `dev.slne.surf.core.api.` (`SurfCoreApi`,
   `server.SurfServer`, `server.state.SurfServerState`); `dev.slne.surf.player.api.` →
   `dev.slne.surf.core.api.` (`queue.SurfQueueApi`, `profile.SurfProfileApi`,
   `settings.SurfSettingsApi`, `settings.setting.SettingKeys`, `friends.SurfFriendsApi`).
4. Calls: `SurfCoreApi.getPlayer(uuid)` → `SurfCoreApi.player(uuid).takeIf { it.isOnline }`;
   `getPlayer(name)` → `onlinePlayer(name)`; `SurfCoreApi.sendPlayerAwaiting(p, server)` →
   `p.send(server)` (suspend, same `SurfServerConnectResult`); `getOnlinePlayers()` →
   `onlinePlayers()` (List); `Player.toSurfPlayer()` → `Player.surfPlayer`
   (`dev.slne.surf.core.api.minestom.util`); exhaustive `when` on
   `SurfServerConnectResult.Status` needs `NO_PROXY`.
4a. surf-transaction is imported into surf-core 3.0 (confirmed by the import session, 2026-12-02;
   the Funken changes of surf-transaction#31 are included): the API moves to
   `surf-core-api-common`, packages `dev.slne.surf.transaction.api.transaction.X` →
   `dev.slne.surf.core.api.transaction.X` and `dev.slne.surf.transaction.api.<sub>.X` →
   `dev.slne.surf.core.api.transaction.<sub>.X` (e.g. `...transaction.currency.Currency`); class
   and member names stay. Drop `compileOnly(libs.surf.transaction.api)` and the plugin dependency
   `surf-transaction-minestom` (it becomes feature `transaction` of `surf-core-minestom`). New
   shortcut `SurfPlayer.transactionUser`. Calls throw `FeatureDisabledException` when the
   `transaction` feature is off. The Tebex command becomes
   `/surfcore transaction deposit <uuid> <currency> <amount> <reference>`.
5. surf-core features can be switched off per server (`FeatureDisabledException`): guard profile,
   settings, queue and friends calls with `SurfFeatures.isEnabled("<feature>")`.
6. Permission nodes of surf-player (`surf.player.*`) became `surf.core.*` (see surf-core
   `docs/command-migration.md`); the lobby only checks its own `surf.lobby.*` nodes today.
7. Optional conventions to mirror: `registerReportedRpcService` in the microservice, Redis connect
   at the end of `onLoad`.
8. Verify: `./gradlew publishToMavenLocal` in surf-core, build surf-lobby with an init script that
   adds `mavenLocal()` for group `dev.slne.surf.core`, check `dependencyInsight` resolves
   `surf-core-api-*` to 3.0.0. Cutover is hard (class-name based Redis/RabbitMQ messages).
