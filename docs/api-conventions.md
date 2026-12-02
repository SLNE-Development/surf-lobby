# API conventions

Every feature of surf-lobby exposes its public API in exactly the same shape (the shape of
surf-player). When you add or change a feature, follow these rules; reviewers reject anything that
deviates.

## 1. One entry point per feature: `Surf<Feature>Api`

Network-wide operations (everything that is not about one specific player) live in a single
interface in `dev.slne.surf.lobby.api.<feature>`:

```kotlin
private val instance = requiredService<SurfParkourApi>()

interface SurfParkourApi {
    fun isInParkour(playerUuid: UUID): Boolean
    suspend fun stats(playerUuid: UUID): ParkourStats?

    companion object : SurfParkourApi by instance {
        val INSTANCE: SurfParkourApi get() = instance
    }
}
```

- The file contains the private `instance` lookup, the interface and the companion — nothing else.
- Callers write `SurfParkourApi.isInParkour(...)`; `SurfParkourApi.INSTANCE` is only for passing
  the API around.
- There are no additional services, no top-level `val`s holding instances and no static helpers on
  domain types that duplicate the entry point.

| Feature    | Entry point         | Player capability      | Aggregator accessor       | Models, results, events |
|------------|---------------------|------------------------|---------------------------|-------------------------|
| navigator  | `SurfNavigatorApi`  | `NavigatorCapability`  | `SurfLobbyApi.navigator`  | |
| visibility | `SurfVisibilityApi` | `VisibilityCapability` | `SurfLobbyApi.visibility` | `PlayerVisibilityState` |
| parkour    | `SurfParkourApi`    | `ParkourCapability`    | `SurfLobbyApi.parkour`    | `model.ParkourStats`, `model.ParkourInfo`, `result.ParkourStartResult`, `event.ParkourRunFinishedEvent` |
| cosmetic   | `SurfCosmeticApi`   | `CosmeticCapability`   | `SurfLobbyApi.cosmetics`  | `model.Cosmetic`, `model.CosmeticVariant`, `model.CosmeticSlot`, `model.CosmeticStyle`, `model.Outfit`, `model.OwnedTrophy`, … `result.EquipResult`, `result.GrantResult`, `result.PurchaseResult`, `event.CosmeticEquipEvent`, `event.CosmeticUnlockEvent` |

`ParkourCapability` members: `isInParkour`, `currentParkour`, `openParkourMenu()`,
`parkourStats()` (suspend), `startParkour(identifier)` (suspend). `SurfParkourApi` is implemented
by `SurfParkourApiImpl` in `minestom.parkour.api`.

`CosmeticCapability` members: `equippedCosmetic(slot)`, `equippedCosmetics()`, `ownsCosmetic`,
`canUseCosmetic`, `cosmeticStyle`, `openWardrobe()`, and the suspending `equipCosmetic`,
`unequipCosmetic`, `grantCosmetic`, `revokeCosmetic`, `purchaseCosmetic`, `ownedTrophies()`.
`SurfCosmeticApi` is implemented by `SurfCosmeticApiImpl` in `core.client.cosmetic.api` (it needs
no platform types: `openWardrobe` goes through `LobbyHooks.wardrobe`). Non-suspending members
answer from the cached catalog and the cached data of players on this lobby server.

`SurfLobbyApi` (the aggregator object) exposes every entry point (`SurfLobbyApi.navigator`, `SurfLobbyApi.visibility`, ...) and
`SurfLobbyApi.player(uuid)`.

## 2. One capability per feature for a player: `<Feature>Capability`

Everything a single player can do or has in a feature lives in `<Feature>Capability` in the same
package:

```kotlin
interface VisibilityCapability {
    val uuid: UUID

    val visibilityState: PlayerVisibilityState
        get() = SurfVisibilityApi.visibilityState(uuid)

    fun setVisibilityState(state: PlayerVisibilityState) =
        SurfVisibilityApi.setVisibilityState(uuid, state)
}
```

- The only abstract member is `val uuid: UUID`. Every other member has a default implementation
  that delegates to the feature's entry point, so the capability needs no implementation of its
  own.
- `SurfLobbyPlayer` implements every capability, so member names must be unique across all
  `<Feature>Capability` interfaces. Name members after the feature when a name could clash
  (`parkourStats()`, not `stats()`; `equippedCosmetic(slot)`, not `equipped(slot)`).
- Player-specific functions on the entry point take the player's `UUID` as first parameter;
  `<Feature>Capability` is the convenient way to call them.
- Feature-specific "player" types that only exist to hold per-player functions are not part of
  the API; their members belong in `<Feature>Capability`. Real domain objects (`Cosmetic`,
  `ParkourInfo`) are.

## 3. One player type: `SurfLobbyPlayer`

```kotlin
val player = SurfLobbyApi.player(uuid)   // or SurfLobbyPlayer(uuid)
player.openNavigator()
player.visibilityState
```

`SurfLobbyPlayer` is a value class around the player's `UUID` that implements every
`<Feature>Capability`. It is cheap to create and never cached. Adding a feature adds its
capability to the class's list of interfaces and nothing else.

## 4. Common rules

- Players are identified by `UUID`; the API never exposes platform types (Minestom `Player`,
  `ItemStack`, ...). Platform conveniences live in the runtime module.
- `suspend` means the call may go over the network (microservice, Redis). Non-suspending members
  answer from local state.
- Expected failures are sealed result types, never exceptions or `null` with hidden meaning.
- Events extend surf-api `SurfEvent` and live in `api.<feature>.event`.
- Listeners are `fun interface`s.
- No nested classes except the variants of a sealed type and companions.

## 5. Implementation side (core-client and runtime modules)

- `Surf<Feature>ApiImpl` in `core.client.<feature>.api`, registered with
  `@AutoService(Surf<Feature>Api::class)` — either in core-client or, if it needs platform types,
  in the runtime module (`minestom.<feature>.api`, like `SurfNavigatorApiImpl`).
- Platform hooks a feature needs from Minestom form one interface `<Feature>Platform` in
  `core.client.<feature>.platform`, implemented once in the runtime module with `@AutoService`
  (`LobbyPlatform` / `MinestomLobbyPlatform`). That is the only other place AutoService is used.
- Lifecycle (load, enable, disable, join, quit) is driven by the runtime feature objects
  (`MinestomLobbyFeature`, registered in `LobbyMinestomPlugin`). There are no
  `<Feature>Instance` / `<Feature>Loader` singletons looked up through `requiredService`.
- Implementations are `object`s or classes referenced directly; `requiredService` is used only
  for the API entry points and the `<Feature>Platform` interfaces.
