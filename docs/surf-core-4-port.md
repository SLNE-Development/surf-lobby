# Port to surf-core 4.0

surf-lobby builds against surf-core 4.0.0 and does not run with 3.x. Its wire format is
incompatible too, so the whole network is updated at once. The general guide is surf-core's
`docs/api-migration-4.0.md`; the step before this one is [surf-core-3-port.md](surf-core-3-port.md).

## What changed

- **Connecting players** (`LobbySelectorService`, `LobbyQueue`): `send(server)` returns
  `SurfConnectResult`. `ConnectResults.kt` maps it to the status codes players saw with 3.x
  (`SERVER_NOT_FOUND`, `CONNECTION_CANCELLED`, ...) and to the reason the proxy or server gave.
- **`PlayerOffline`** replaces the lobby's own online check, with the same messages: "unreachable"
  in the lobby selector, "could not be connected" for the event and survival server.
- **Servers that are not running**: surf-core 4.0 also drops a crashed server from the registry
  (after 30 s), where 3.x kept it as running. A click on a server that is not registered now
  answers with the same two messages instead of doing nothing.
- **Servers**: `server(name)`, `serversIn(category)` and the live `playerCount` replace the old names.
- **Transactions**: results and states that surf-core adds later are left to the purchase recovery.

surf-lobby does not use playtime per server, queue positions or surf-core's network events, so
those changes do not affect it.
