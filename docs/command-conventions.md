# Command conventions

Every command of surf-lobby follows these rules (the rules of surf-player, adapted).

## 1. Three kinds of commands

| Kind | Who | Where | Permission |
|------|-----|-------|------------|
| Player | every player | one root command per feature (`/spawn`, `/parkour`, `/wardrobe`, …) plus a few short aliases | `surf.lobby.command.<feature>[.<sub>]` |
| Team | staff in game (tools used while playing) | own root command | `surf.lobby.team.<name>` |
| Admin | administration, maintenance, debugging | **only** below `/surflobby` | `surf.lobby.admin.<feature>.<action>` |

- **Admin** means: reloads, cache resets, debug switches, server-wide toggles, lookups in stored
  data, granting and taking things from other players. All of it lives under one command:
  `/surflobby <feature> <action> [arguments]`. There are no other admin roots.
- **Player** commands are everything a normal player uses.

## 2. `/surflobby`

- `/surflobby` alone lists the features the sender may administrate; `/surflobby <feature>` lists
  that feature's actions. A feature or action the sender lacks the permission for is not shown and
  not suggested.
- A feature contributes its subtree through `MinestomLobbyFeature.adminActions()`; the actions are
  collected by `MinestomAdminCommand` once every feature is enabled.
- Actions that make sense without a player (reloads) accept the console as sender.
- Every feature with a config has `/surflobby <feature> reload` (`/surflobby lobby reload`).

## 3. Player commands

- One root per feature; the root alone shows the same styled help (`CommandHelp`): one line per
  subcommand the sender may use, with arguments and a short description (a translation key of a
  plain text, `<feature>.help.<sub>`; admin actions `<feature>.admin.help.<action>`).
- Subcommand verbs are the same everywhere: `add`, `remove`, `list`, `info`, `accept`, `deny`,
  `create`, `delete`, `toggle`, `give`, `take`. No synonyms.
- Short aliases exist only for the most used actions and are listed in the help (`/garderobe` =
  `/wardrobe`).
- Arguments look the same everywhere: a player argument is surf-core's vanish-aware
  `playerArgument` (online only) or `offlinePlayerArgument` (also offline players); both suggest
  the players online in the network the sender may see (names, case-insensitive). Pages are `[seite]`.

## 4. Messages

- All player-facing texts are translation keys of surf-core's i18n (see [i18n.md](i18n.md)), German
  and English, rendered in each receiver's language. The texts use the prefix tags
  (`<success-prefix/>`, `<error-prefix/>`, `<info-prefix/>`) so prefix, colours and tone are the
  same in every feature. Success uses the success prefix, failures the error prefix, neutral
  information the info prefix.
- The same situation produces the same text in every feature: `CommandMessages` (core-client)
  points at surf-core's `common.command.*` keys (unknown player, no permission, player not online,
  config reloaded, service unavailable).
- Errors abort the command (`failCommand(sender, key)`, runtime/minestom `command/command-failure.kt`).
- Commands that call the microservice use `anyExecutorSuspend` / `playerExecutorSuspend` /
  `serviceCall` from the same file: they wait at most `INTERACTIVE_RPC_TIMEOUT` (10 s) and then fail
  with "Der Dienst ist gerade nicht erreichbar. Bitte versuche es später erneut." Clicks in menus
  and hotbar actions use `runServiceAction` (core-client `command/ServiceCalls.kt`).

## 5. Permissions

`surf.lobby.command.<feature>[.<sub>]` for player commands, `surf.lobby.team.<name>` for team
commands, `surf.lobby.admin.<feature>.<action>` for admin actions (`surf.lobby.admin` to see
`/surflobby` at all). Other permissions a feature checks (bypasses, items) are
`surf.lobby.<feature>.<name>`. All permission nodes of a feature are declared in one
`<Feature>Permissions` object.

Nodes that existed before these conventions keep their name where their meaning is unchanged
(`surf.lobby.elytraboost`, `surf.lobby.pushback.attack`, `surf.lobby.pushback.item`,
`surf.lobby.playervisibility.item`, `surf.lobby.playervisibility.team`, `surf.lobby.queue.bypass`,
`surf.lobby.event.bypass`, `surf.lobby.survival.bypass`, `surf.lobby.instantjoin`,
`surf.lobby.command.spawn`).

Changed nodes (LuckPerms groups on the live network must be updated):

| Old | New |
|-----|-----|
| `surf.lobby.command.lobby` (`/surflobby`) | `surf.lobby.admin` |
| `surf.lobby.command.lobby.reload` (`/surflobby reload`) | `surf.lobby.admin.lobby.reload` (`/surflobby lobby reload`) |
| `surf.parkour.command.parkour` (`/parkour`) | `surf.lobby.command.parkour` |
| `surf.parkour.command.parkour.play` (`/parkour play`) | `surf.lobby.command.parkour.play` |
| `surf.parkour.command.parkour.list` (`/parkour list`) | `surf.lobby.command.parkour.list` |
| `surf.parkour.command.parkour.stats` (`/parkour stats`) | `surf.lobby.command.parkour.stats` |
| `surf.parkour.command.parkour.create` (`/parkour create`) | `surf.lobby.admin.parkour.create` (`/surflobby parkour create`) |
| `surf.parkour.command.parkour.reload` (`/parkour reload`) | `surf.lobby.admin.parkour.reload` (`/surflobby parkour reload`) |
| — | `surf.lobby.admin.parkour.list` (`/surflobby parkour list`, new: every detail of every parkour) |
| `surf.parkour.command.parkour.recreateNames` (`/parkour reCreateNames`) | removed (names and skins are stored after every run) |

`/parkour` alone shows the help (it used to open the parkour menu; the menu is opened with the
hotbar item).
