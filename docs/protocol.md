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
| parkour   | `public`     | `SURF_LOBBY_SCHEMA_PARKOUR`   |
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

Tables (schema `LobbySchemas.parkour`, default `public`, unchanged from surf-parkour):

```
parkour_runs(id bigserial pk, parkour_uuid uuid, player_uuid uuid indexed,
             run_jumps int default 0, run_time bigint default 0)
parkour_textures(id bigserial pk, player_uuid uuid unique, player_name varchar(16), texture text)
```

Redis: none. A finished run fires `ParkourRunFinishedEvent` locally (surf-api event bus).
