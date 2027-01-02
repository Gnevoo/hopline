[Español](README.es.md)

<p align="center"><img src="docs/banner@2x.png" width="720" alt="Hopline"></p>

# Hopline

> Play your singleplayer world with friends in one click. No accounts, no port forwarding, no cloud.

[Discord](https://discord.gg/bYCJXYBxtj) · [Ko-fi](https://ko-fi.com/lxgnzlz05) · [Report a bug](https://github.com/Gnevoo/hopline/issues)

## How it works (players)

1. The host opens their singleplayer world and presses **Esc → "Invite friends"** (or types `/hopline invite`). The mod copies an invite code that starts with `hop1:`.
2. The friend opens **Multiplayer → Direct Connection** (or **Add Server**), pastes the code and joins.
3. The world is only reachable while the host is playing.

The invite code is masked (shown as stars) in text boxes.

## Connection methods

Hopline tries these automatically, fastest first:

| # | Method | How it connects |
|---|---|---|
| 1 | **Same network (LAN)** | Direct connection when host and friend are on the same local network. |
| 2 | **Router port mapping (UPnP)** | Opens a port on the host's router; also opens the voice chat UDP ports (Simple Voice Chat, Plasmo Voice). |
| 3 | **Direct peer-to-peer** | UDP hole punching (STUN) with KCP reliable transport and an end-to-end encrypted SecureChannel. |
| 4 | **Encrypted relay fallback** | Relays compatible with iroh, used when no direct path opens. |

Join requests travel through the relay and ntfy.sh; no account is needed.

## Relays

Built in are n0's four public relays (Europe, US East, US West, Asia-Pacific) and PermaLAN's own relays on Heroku in Europe and the US (always on); the fastest one answering is used. The Heroku relays need an access token that is built into Hopline; anyone can read it in the source (it only stops casual abuse). `hopline.relays` and `hopline.relay.token` still let you use your own relay; your token is sent only to the relays you list.

The Europe relay is donated by [Jesús Rodríguez (@Jelosus2)](https://github.com/Jelosus2). Thank you!

## Features

- **Voice chat**: Simple Voice Chat and Plasmo Voice are supported on every route (LAN, Tailscale, UPnP, direct P2P, relay; Steam with the Hopline Steam add-on). The host and everyone who wants to talk need the same voice mod; there is no extra port to open. New in 1.1.0 and covered by automated tests; two-player tests in game are still pending on each route, so please report anything that sounds wrong.
- **Add-on routes**: other mods can add ways to connect (Transport API); first one: Hopline Steam.
- **Server list status**: saved invites show whether the host is online, with the real ping.
- **Live `/ping`**: the `/ping`, `/ping <player>` and `/ping all` commands measure real round-trip time.
- **Get the mods you are missing**: when you join a friend, Hopline can show the mods you lack and, if you agree, download them from Modrinth. See [Mod downloads](#mod-downloads).
- **Mod conflict warnings**: warns about mods that conflict with LAN hosting (for example, other LAN or tunnel mods).
- **Non-premium friends can join**: each player name keeps its own identity (and inventory), even when the world switches between online and offline mode.
- **Skins**: `/skin <name>`, `/skin url <https link> [slim|classic]` and `/skin reset`; premium skins load automatically.
- **Optional passwords**: off by default; the host turns on player passwords, and resets them, in Hopline's settings (in PermaLAN's world settings for a permanent world).
- **Fabric and NeoForge, plus Forge from 1.7.10 to 1.20.1**.

## Mod downloads

If a friend does not have the host's mods, Hopline can help them get the same ones.

- **The host decides.** "Share my mod list" is in Hopline's settings and is off until you turn it on. When it is on, anyone with your invite is told which mods you have: names, versions, file names, sizes and hashes. Nothing else is sent, and it goes encrypted to that friend.
- **The friend decides too.** Before anything is downloaded, a screen lists every mod with its size. Nothing is installed without pressing Install.
- **From Modrinth.** Hopline asks Modrinth's API for the exact files by their SHA-512 hash, downloads them from Modrinth and checks the hash again. Mods that are not there are listed so that you can ask the host for them.
- **When it happens.** Your mods folder changes when you close the game. Hopline starts no other program to do it. Windows does not let a running game delete its own mods, so there the new version of a mod is written over the old file, which keeps its name. Only if you undo a change that added a mod does Hopline tell you which file to delete.
- **Undo.** Hopline's settings, Mods, undoes the last change. There you can also pack your mods into a `.mrpack` file for a friend.

## Compared with similar mods

| | **Hopline** | e4mc | Essential | World Host |
|---|---|---|---|---|
| Direct connection | **LAN, UPnP and P2P** | P2P, when both have the mod | P2P | UPnP |
| Free relay when no direct path opens | **Yes** | Yes | Yes | Yes |
| Simple Voice Chat / Plasmo Voice | **Yes / Yes** | Not built in | Yes / Yes | Yes / Not documented |
| Non-premium friends | **Yes**, they keep their inventory | Not built in | No | Not documented |
| Friends can join without the mod | No | **Yes** | No | **Yes**, by IP |
| Minecraft versions | **1.7.10 to 26.4.1** (main ones) | 1.17 to 26.3 | 1.8.9 to 26.4.1 | 1.16.1 to 1.21.5 |
| License | LGPL-3.0 | MIT | Source available | MIT |

Hopline is the one that has direct routes, a relay, both voice chat mods and non-premium friends together. If your friends do not want to install anything, e4mc suits you better; if you want a friends list and cosmetics, Essential. [Full comparison, with sources](https://github.com/Gnevoo/hopline/wiki/Comparison) (December 2026).

## Supported versions

| Minecraft | Fabric | NeoForge | Forge |
|---|---|---|---|
| 1.7.10 | — | — | Yes |
| 1.8.9 | — | — | Yes |
| 1.9.4 | — | — | Yes |
| 1.10.2 | — | — | Yes |
| 1.11.2 | — | — | Yes |
| 1.12.2 | — | — | Yes |
| 1.13.2 | — | — | Yes |
| 1.14.4 | Yes | — | Yes |
| 1.15.2 | Yes | — | Yes |
| 1.16.5 | Yes | — | Yes |
| 1.17.1 | Yes | — | Yes |
| 1.18.2 | Yes | — | Yes |
| 1.19.2 | Yes | — | Yes |
| 1.19.4 | Yes | — | Yes |
| 1.20.1 | Yes | — | Yes |
| 1.20.4 | Yes | — | — |
| 1.20.6 | Yes | Yes | — |
| 1.21.1 | Yes | Yes | — |
| 1.21.4 | Yes | Yes | — |
| 1.21.5 | Yes | Yes | — |
| 1.21.8 | Yes | Yes | — |
| 1.21.10 | Yes | Yes | — |
| 1.21.11 | Yes | Yes | — |
| 26.1.2 | Yes | Yes | — |
| 26.2 | Yes | Yes | — |
| 26.3 | Yes | Yes | — |
| 26.4 and 26.4.1 | Yes | Yes | — |

- **Requirements**: Fabric API and Fabric Language Kotlin on Fabric; Kotlin for Forge on NeoForge and on Forge 1.20.1. Forge 1.13.2 and 1.15.2 to 1.19.4 need nothing else. Forge 1.14.4 needs [MixinBootstrap](https://modrinth.com/mod/mixinbootstrap). Forge 1.12.2 needs [MixinBooter](https://modrinth.com/mod/mixinbooter) 10.7 or newer. Forge 1.8.9 to 1.11.2 needs MixinBooter [12.7](https://modrinth.com/mod/mixinbooter/version/12.7) exactly: 12.8 does not start on those versions, with or without Hopline. Forge 1.7.10 needs [UniMixins](https://modrinth.com/mod/unimixins) 0.3.1 or newer.
- **Voice chat on 1.12.2**: Simple Voice Chat works; Plasmo Voice is not supported there. Neither of the two exists for 1.8.9 to 1.11.2.
- **On 1.7.10** no voice chat mod is supported, and skins are adapted to its older format: classic arms, and the second layer painted flat onto the skin.
- **Passwords on 1.13.2 to 1.19.4**: if the host uses player passwords, everyone needs the same loader (Fabric or Forge) as the host. Without passwords, loaders can be mixed.
- **Client-side only**: only the players need the mod; it works with the vanilla integrated server.

## Privacy & security

- **An invite code lets anyone who has it try to join** while you host: share it only with friends.
- **Traffic is encrypted end to end.**
- **Public relays and ntfy only see encrypted data.**
- **No telemetry.**

Hopline checks once a day whether a newer version exists: it asks GitHub Releases for the latest release of the Hopline repository (and of mods built on Hopline, such as PermaLAN) and sends nothing but that request, with a `Hopline/<version>` User-Agent. The answer is cached for 24 hours in `<gameDir>/hopline/update-check.json`. You can turn the check off with the `-Dhopline.updateCheck=false` system property or the "Check for updates" setting.

## Hopline and PermaLAN

[PermaLAN](https://github.com/Gnevoo/permalan) builds on Hopline to make worlds permanent: the world is stored in the players' own cloud and hosted by whoever is playing. PermaLAN requires Hopline as a separate mod (like the Kotlin language mod), so PermaLAN players install both. Use Hopline alone when you only want to play together while the host is online.

## For developers

Build with **JDK 25**: `./gradlew build` (all versions) or `./gradlew :1.21.1-fabric:build` (one version). Multi-version support comes from Stonecutter (see [DECISIONS.md](DECISIONS.md)).

Maven artifacts: `./gradlew publishToMavenLocal` publishes `dev.hopline:hopline-<loader>-<mc>:<version>` (for example `dev.hopline:hopline-fabric-1.21.1:1.0.0`). Mods can depend on it at compile time and declare it as a required dependency.

Public API: mods built on Hopline compile against the list in [PUBLIC_API.md](PUBLIC_API.md); those names follow semantic versioning and everything else in Hopline's jars is internal.

Developer system properties:

| Property (example) | Effect |
|---|---|
| `-Dhopline.transports=upnp,p2p` | A joining guest only tries these transport types. |
| `-Dhopline.host.transports=p2p` | A host only publishes these transport types. |
| `-Dhopline.ntfy.base=<url>` | Use your own ntfy server for P2P signaling. |
| `-Dhopline.relays=<url,url\|off>` | Use your own iroh relays (comma-separated); `off` turns the relay off. |
| `-Dhopline.relay.token=<token>` | Access token for the relays given in `hopline.relays` (sent only to them). |
| `-Dhopline.p2p.relayOnly=true` | A joining player skips every direct path and plays through the relay (for testing). |

The old PermaLAN 1.2.x names (`-Dpermalan.transports`, `-Dpermalan.host.transports`, `-Dpermalan.ntfy.base`) still work when the matching `hopline.*` property is unset, with a deprecation warning.

Live relay tests run with the environment variable `HOPLINE_LIVE_RELAY=1` (optional `HOPLINE_LIVE_RELAY_URL`).

## Credits

- **iroh relay protocol** — n0, inc. (MIT/Apache-2.0)
- **BLAKE3 reference** (CC0/Apache-2.0)
- **P2PClient ideas** — Tyuanfang

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for the full licenses.

## Support

Hopline is free and open source. If it saves you a server bill, you can support it on [Ko-fi](https://ko-fi.com/lxgnzlz05). Help, news and beta builds on [Discord](https://discord.gg/bYCJXYBxtj).

## License

Hopline is released under the [GNU LGPL, version 3](LICENSE) © 2026 **Gnevoo**. You may use, modify and redistribute it (also in modpacks). If you publish a modified version, credit Gnevoo as [NOTICE.md](NOTICE.md) says, state your changes and share its source code under the same license. Please also link the [Discord server](https://discord.gg/bYCJXYBxtj). Other mods can depend on Hopline and keep their own license. Versions up to 1.2.3 were released under the MIT License.
