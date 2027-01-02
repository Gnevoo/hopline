# Decisions

Short records of the choices behind Hopline's build and code, newest last. PermaLAN
(github.com/Gnevoo/permalan) follows the same build conventions.

## 1. Build stack: Stonecutter + Fabric Loom + NeoForge ModDevGradle

Compared in December 2026:

| Option | Verdict |
|---|---|
| **Stonecutter 0.10.1** (latest release) | **Kept.** One source tree, comment-based `//? if` blocks and string replacements per version, one Gradle project per version/loader. Covers 1.20.1 → 26.4.1 with no source copies, and it is what PermaLAN already uses. |
| Architectury Loom + Architectury API | Rejected. The API is a runtime dependency players must install; the "common" module split does not help a client-only mod with tiny loader entrypoints. |
| Fabric Loom (via `loom-back-compat` 0.4.3) + NeoForge ModDevGradle 2.0.151 | **Kept, under Stonecutter.** The official toolchains of each loader. `loom-back-compat` picks remapping Loom for obfuscated versions (≤ 1.21.11) and plain Loom for 26.1+. MDG moved to 2.0.151. Loom stays on 1.19: Loom 1.20 drops the mixin annotation processor by default (refmaps), a change to how mixins are remapped on obfuscated versions that needs in-game testing first. |
| Unimined 2.1 | Rejected. One plugin for every loader, but a smaller community and documentation, and it would replace two official tools that work. |
| MultiLoader-Template (jaredlll08) | Rejected. Common/Fabric/NeoForge modules per *one* Minecraft version; multiple versions would mean branches or copies. |
| Manifold / ReplayMod preprocessor | Rejected. Stonecutter does the same job with active maintenance and better IDE switching. |
| mod-publish-plugin 2.2.1 (modmuss50) | **Kept** for Modrinth/CurseForge uploads; dry run while Hopline has no store projects. |

## 2. Build layout

- Two build scripts, one per loader (`build.fabric.gradle.kts`, `build.neoforge.gradle.kts`), applied by
  Stonecutter to each version project. Each loader's logic exists once.
- **No buildSrc / convention plugin.** Stonecutter is a settings plugin and exposes its `sc` extension to
  build scripts; a precompiled plugin in buildSrc would load a second copy of Stonecutter's classes in
  another classloader and could not use `sc` safely. The per-loader scripts are the convention.
- **Versions in one place each:** tool and test library versions in `gradle/libs.versions.toml`;
  Minecraft, loader, Fabric API, Kotlin adapter versions (which change per Minecraft version) in
  `stonecutter.properties.toml`.
- **Java toolchains** per version: 17 for 1.17.1-1.20.4 (1.17.1 is compiled for Java 16), 21 for 1.20.5–1.21.x, 25 for 26.x. Gradle runs on 25.
- **Fast builds:** Gradle daemon and build cache on; `./gradlew :<version>-<loader>:build` builds one combo.
- **GitHub compiles only to release** (`.github/workflows/release.yml`, user decision 2027-01-01): every combo once, when a
  version is published. Commits, branches and pull requests build nothing; test the combo you touched locally. Six jobs
  share the combos and keep each finished one, so "Re-run failed jobs" compiles only what failed.

## 3. Maven artifacts for PermaLAN

Each GitHub release carries them in `hopline-maven-<version>.zip`, which is what PermaLAN's release downloads: a released
Hopline is never compiled again.

Each combo publishes `dev.hopline:hopline-<loader>-<mc>:<version>` (the same jar players install, plus
sources). `./gradlew publishToMavenLocal` for local work; `./gradlew publish` also writes a file
repository to `build/repo`. PermaLAN compiles against these coordinates and declares Hopline as a required dependency, not
nested in its jar (user decision, 2026-12-19): players install PermaLAN + Hopline, like the Kotlin mod. A composite build (`includeBuild`) was rejected: Loom's
remapping of included-build mods and Stonecutter's per-tree projects make it fragile, while plain
Maven coordinates work the same locally, in CI and from a future public Maven repository.

Forge before 1.20.1 is the exception to "the same jar": the installed one has its libraries renamed (see
"Minecraft 1.16.5, 1.18.2 and 1.19.2"), and a mod cannot be compiled against `dev.hopline.shadow.kotlin`. Maven gets the
classes with Kotlin's usual names and without the libraries. The mod compiles against those and relocates `kotlin` to
`dev.hopline.shadow.kotlin` in its own jar, so in the game both use the copy inside Hopline.

## 4. Kotlin, not pure Java (user decision)

Decided by the user: keep things exactly as PermaLAN has them. Hopline stays in Kotlin (no Java
rewrite), the Kotlin runtime is not bundled or relocated, and Fabric Language Kotlin (Fabric) / Kotlin
for Forge (NeoForge) are required dependencies that players install, as with PermaLAN. Loader
entrypoints and mixins are Java.

## 5. Players: skins, identities, passwords

Players keep their world data with the world, in Hopline as well as in PermaLAN:

- **Pluggable storage.** `dev.hopline.players.PlayerDataStore` is a tiny per-world file store
  (`readSmall`, `writeIfMatch`, `upload`, `readRange`, `list`, with SHA-256 content etags).
  Hopline alone uses `LocalPlayerDataStore` on `<world>/hopline/`; PermaLAN supplies its cloud
  folder as `CloudPlayerDataStore` (Part P), so the identity, skin and password code exists once.
- **Identities.** `identities.json` keeps a stable UUID per player name (premium or not) so
  inventories survive mod changes, VPNs and online/offline switches; the login is remapped by
  `ServerLoginRemapMixin` before the player list sees it. Same file format as PermaLAN.
- **Players from before.** Vanilla LAN and Essential save friends under their Mojang UUID, and a shared
  world is in offline mode by default, so they would come back as new players. `KnownPlayers` records
  every Mojang UUID with a player data file before the first login is resolved: names come from
  `usercache.json`, and from Mojang for the rest. Newer offline progress under the same name wins, and
  a name already recorded keeps its UUID.
- **Skins.** `skins.json` plus immutable `skins/<sha256>.png` blobs, `/skin`, automatic premium
  skins and a client cache (`SkinCache` + `PlayerInfoSkinMixin`). The `permalan:skin` payload id is
  unchanged.
- **Passwords (optional).** Ed25519 login proof (`AuthCore`) with the challenge issued during the
  configuration phase; `permalan:auth_challenge` / `permalan:auth_answer` payload ids and the
  `permalan-login-v1` message format stay unchanged for wire compatibility with PermaLAN 1.2.1.
  Keys live in `<gameDir>/hopline/keys/<worldKey>.json`; an existing `permalan/keys` file is
  copied once. Passwords are off by default. In a world Hopline shares the host turns them on in Hopline's
  settings; PermaLAN keeps the switch of permanent worlds with their other settings and supplies the
  auth domain through `PlayerHooks.registerAuthContext`. The screen to reset them (`PasswordsScreen`)
  is the same for both.
- **Heads in the Tab list.** Minecraft hides them without encryption, that is, in every world open to
  non-premium players. `PlayerTabOverlayMixin` shows them where skins are synced: after joining with a
  Hopline invite, or when a mod says so with `TabHeads.register`.
- **Join policy.** `JoinPolicy` (`onlineMode`, `passwordsEnabled`, `skins`) lives in
  `<world>/hopline/settings.json` and is applied with `JoinPolicy.applyOnlineMode` (exactly what
  PermaLAN's `WorldSettingsApplier` did). `onlineMode=false` lets non-premium friends join; the
  Invite screen toggles it.
- **Hooks.** Mods register listeners with `PlayerHooks.registerAuthContext` /
  `registerPlayerJoined` and `HoplineHooks.registerInviteHandledElsewhere`, and get a
  `HookRegistration` to close. `PlayerHooks.firePlayerJoined` is called from `PlayerListMixin`
  after a player joins (`placeNewPlayer` TAIL); PermaLAN registers its guest-link logic there.
  Hopline's mixins use `hopline$` handler/accessor names so they never clash with PermaLAN's on
  the same class.
- A world that reopened with `<world>/hopline/identities.json` re-activates its players at
  `IntegratedServer` creation (no seeding); Hopline's own invite activates them and seeds the
  players already online.

## 6. Public API and hooks

[PUBLIC_API.md](PUBLIC_API.md) is the contract for mods built on Hopline (PermaLAN): the classes
and functions listed there follow semantic versioning (breaking changes only in 2.0), and
everything else in Hopline's jars is internal. Some unlisted classes stay public in bytecode only
because Hopline's own Java mixins and loader entrypoints use them. Hooks are registries, not
assignable globals: a mod calls `PlayerHooks.registerAuthContext`,
`PlayerHooks.registerPlayerJoined` or `HoplineHooks.registerInviteHandledElsewhere` and gets a
`HookRegistration` to close. `WireCompat` holds the frozen wire identifiers (they still say
"permalan" because PermaLAN 1.2.1 uses the same bytes). Mixin targets shared with PermaLAN never
rely on injection order; PermaLAN changes Hopline's behaviour only through Hopline hooks.

Shared vanilla targets were checked: `IntegratedServer.<init>` TAIL (both: PermaLAN activates its cloud identities; Hopline returns early when `inviteHandledElsewhere` says the world is PermaLAN's, and that check reads PermaLAN's binding store, not state set by PermaLAN's own hook, so order does not matter); `PauseScreen.init` TAIL (both add a button at the same place, but Hopline's "Invite friends" is hidden through `inviteHandledElsewhere` exactly when PermaLAN adds its status button); `PlayerList` (Hopline `placeNewPlayer` TAIL vs PermaLAN `loadPlayerData`/`load` ModifyExpressionValue: different points); `Minecraft` (`tick` TAIL in both, independent; PermaLAN `stop` HEAD, Hopline `disconnect`/`setScreen` HEAD: different methods); `MinecraftServer` (accessors only, with distinct names, plus PermaLAN's stop/save hooks). No behaviour depends on injection order, so no mixin `priority` is set; PermaLAN changes Hopline's behaviour only through Hopline hooks.

Hopline's mixins use no `@Redirect`: only one mod can redirect a call, and the second one (with its usual `require` of 1) stops the game at startup, as happened with Moonrise and the keep-alive check. Use `@Inject`, `@ModifyVariable` or, where MixinExtras is bundled (Fabric and NeoForge, not Forge 1.20.1), `@WrapOperation`.

## 7. How iroh-relay 1.7.0 denies a rejected token

Observed against the local iroh-relay 1.7.0 (token `localtest123`), probing a wrong token and no
token with a raw WebSocket and with `RelayClient`: the WebSocket upgrade always succeeds (no HTTP
401/403 on the handshake). The relay then sends a `Challenge` frame (type 0, 16 bytes), the client
sends its signed `ClientAuth`, and the relay answers with an `AuthDenied` frame (type 3, reason
"not authorized", bytes `03 0e "not authorized"`). It does not send a WebSocket close frame for
this. `RelayClient` therefore treats an `AuthDenied` frame as terminal (`State.DENIED`, `onDenied`
called once per connection attempt, no reconnect); an HTTP 401/403 on the upgrade is handled the
same way defensively. The host marks that relay unhealthy for 30 minutes and restarts the relay
once on a new home pick (at most twice per host session); the guest only logs it and falls back to
the other session paths.

## 8. Built-in Heroku relay and per-relay tokens

User decision: PermaLAN runs its own iroh-relay 1.7.0 on Heroku in the US (always on), added to
`RelayMap.BUILTIN_RELAYS` next to n0's four public relays with region "us". It requires an access
token (the `HEROKU_TOKEN` constant in `RelayMap`); the token is public by design and lives in the
source, because it only stops casual abuse, and it is never logged (a rejection logs "access
denied", not the value). n0's relays get no token. `RelayMap.tokenFor` matches relays by normalized
origin (scheme, lowercase host, effective port; path ignored; `wss`≡`https`, `ws`≡`http`), so a
token is sent only to the host that owns it: a custom `hopline.relays` list gets
`hopline.relay.token` only on its own origins, and no token ever goes to another host. Regions
come from the built-in entries (Heroku and n0's use1/usw1 are "us") to break near-ties by the PC's
timezone; the lowest measured latency still wins first.

How a rejection is detected: see section 7 (iroh-relay 1.7.0 sends an `AuthDenied` frame after
the challenge instead of an HTTP 401/403; `RelayClient` also handles 401/403 defensively). A
rejected relay is marked unhealthy for 30 minutes and skipped by `pickHome`; the host restarts
once on a new home pick (at most twice per session), and the guest only logs it and falls back.

## 9. Update check

Hopline asks GitHub Releases once a launch (daemon thread, on the first client tick) whether a
newer version exists, and mods built on it (PermaLAN) register their own repo with
`UpdateChecker.register`. Endpoint: `GET <apiBase>/repos/<Owner>/name/releases/latest` with
`apiBase` defaulting to `https://api.github.com` (override `-Dhopline.updateCheck.apiBase`),
headers `User-Agent: Hopline/<hopline version>` and `Accept: application/vnd.github+json`,
5 s request and connect timeouts; drafts and pre-releases are ignored and any other status or
error is treated as "no answer". Each answer is cached for 24 hours in
`<gameDir>/hopline/update-check.json` (written atomically through a temporary file): a launch
within 24 h uses the cached releases and makes no request, and a failed fetch keeps the previous
cached release for that repo. Versions are compared numerically per part with `Versions`
(`1.3.0 < 1.3.1 < 1.10.0`); dismissed versions live in the same file and hide only that exact
version. Opt-out: `-Dhopline.updateCheck=false` or the setting (`UpdateChecker.setEnabled`,
persisted as `"enabled": false`); when disabled no request is made. Only the request itself is
sent (no game or player data, nothing else): GitHub sees the IP address and the User-Agent.

## Transport API for add-on routes (user decision, 2026-12-20; ships in 1.1.0)

The user: "Hacer una api en hopline para añadir conexiones y lanzar lo de steam como un añadido".
Hopline 1.0.0 (and PermaLAN 1.3.0) ship with neither the API nor Steam. From 1.1.0, other mods add
routes through `dev.hopline.api.transport` (version 1, additive only). The Steam route (app 480)
lives in the separate "Hopline Steam" add-on repo; Hopline itself has no Steam code.

- **No Minecraft classes in the API.** Fabric 1.20.1–1.21.11 run with intermediary names, so an
  add-on that touched `Component` would need one build per version. Texts are `Text` (translation
  key + plain args) that the add-on ships in its own lang files.
- **Join order.** Add-on routes start with the P2P phase. A direct P2P path wins and cancels them; a
  P2P session that only reached the host through a relay is kept as the fallback while the routes
  get `joinBudgetMs` (default 25 s), so a cold route has time to connect.
- **Slow-relay advice.** Hopline decides when a session is slow (`SlowRelay`: n0's public relay, or
  an own relay rate-limited, throttled over 10 s, or above 400 ms on two samples in a row) and asks
  each route `slowRelayAdvice`. It shows the first answer once per session: guest, a toast and a
  chat line; host, a status-screen section listing the players on the slow relay and a chat line.
  "Don't show again" is per route type (`/hopline hint off <type>`, `<gameDir>/hopline/settings.json`).
- **Status.** Each route gets a line in the status screen's invite section (ready, waiting,
  unavailable or its own `detail`), and its tunnel's `summary` goes to chat after joining.

## Voice chat without a fixed port (1.1.2, 2026-12-23)

Simple Voice Chat moves its server to the game's port number (UDP) when a world is opened to LAN. Two things broke that:

- **On the host**, Sable (part of Create Aeronautics) binds that same UDP port first, every time. Simple Voice Chat
  then stayed on its old port, which only the host's own game knew. `HostVoiceSocket` takes a free port instead and
  `HostVoicePort` remembers it. Everybody is told the real port (`VoiceHostEvent`); see below for tunnel guests.
- **On the guest**, any program could hold the host's port number. `GuestVoiceLink` needs no local port: Hopline is the
  socket of the voice client (`ClientVoicechatInitializationEvent`). Only packets for the host's port on loopback go
  into the session; the rest are plain UDP, as before.

Both go through Simple Voice Chat's own plugin API (`dev.hopline.voicechat.HoplineVoicechatPlugin`, compile-only
dependency), so there are no mixins into it and nothing loads without it. The host part needs Simple Voice Chat 2.6.13
(`VoiceHostEvent.getPlayer`); with an older one the host behaves as in 1.1.1. Hosts and guests with 1.1.1 and 1.1.2 mix.

### Plasmo Voice and add-on routes (1.1.3)

- **Offers carry the real port.** An add-on route such as Hopline Steam sends voice straight to the port of
  `HoplineVoice.hostEndpoints`, so that has to be the one the voice server really has. The voice server moves a moment
  after the world opens, so `HostVoicePort.offer` waits for it (3 s at most, on background threads). All routes offer the
  same port for as long as the world is shared, and a voice server that restarts takes it again if it can. If it opens
  too late, the usual port is offered: P2P and relay guests still get through `HostVoiceBridge`, Steam guests do not.
- **Plasmo Voice on the host** also wants the game's port. `PlasmoVoiceAddon` (Plasmo's own add-on API, compile only,
  loaded only with Plasmo Voice installed) wraps its UDP server and starts it on a free port when that one is taken.
  Plasmo tells its players the port it has. A port set in its config is never changed.
  Plasmo only tells the new port to players whose voice was connected. A world that opens as soon as the host is in
  (PermaLAN) would leave the host out, so 3 s after each start the add-on asks everyone who is not connected.

On the guest, Plasmo Voice keeps the port bridge, so it can still find its port taken there. Worlds are opened
on a port between 20000 and 32000 that is free over TCP and UDP (`GamePort`): systems hand out the ones above to any
program.

## Minecraft 1.16.5, 1.18.2 and 1.19.2 (2026-12-23)

Same sources, same wire protocol, same `hop1:` invites. What differs, and why:

- **Forge jars before 1.20.1 carry Kotlin.** Kotlin for Forge stops at Kotlin 1.8 there, so those jars
  contain the standard library, relocated to `dev.hopline.shadow.kotlin`, and need no other mod. It is
  there whole, not only the part Hopline uses: PermaLAN runs on the same copy (since 1.2.3 also on
  1.16.5 and 1.12.2). 1.20.1 and later still use Kotlin for Forge.
- **1.16.5 runs on Java 8.** `compat/java8` has small stand-ins for `java.net.http` and its WebSocket
  (same names, so the callers only change imports; PermaLAN uses them too), and X25519, Ed25519 and ChaCha20-Poly1305 come
  from a relocated Bouncy Castle. Keys are stored in the same DER formats. Old Java 8 runtimes lack
  recent root certificates: `assets/hopline/certs/extra-roots.pem` is trusted in addition to theirs.
  AES-256-GCM (the join requests) also comes from Bouncy Castle: before 8u161 Java refuses AES keys over
  128 bits, and Mojang's launcher installs 8u51 on Windows. The format of the messages is the same.
- **Forge 1.16.5 is a nested build** (`forge-1.16/`). ModDevGradle starts at 1.17, and Architectury Loom
  cannot share a build with Fabric Loom. Stonecutter generates the sources in `:1.16.5-forge`, which
  runs the nested build. It publishes to the stores and to Maven like the others.
- **Fabric and Forge players can mix below 1.20.** Forge would refuse a client without its channel, so
  the channel is optional there, and skins also travel as the plain packet Fabric uses. The password
  challenge still needs the same loader: a guest without the channel is kicked with
  `hopline.auth.required` instead of getting in. Forge 1.20.1 is unchanged (same loader only).
  Without the same loader the host's message names the loader to install (`hopline.auth.required_loader`).
- **Forge before 1.20 preloads Hopline's classes** (`ClassPreload`, 2-4 s on a background thread). It
  closes a jar for good when a thread is interrupted while loading a class from it, which happened
  after closing a shared world and crashed the next join. Newer Forge and NeoForge guard against it.
- **Skins before 1.20** close their own texture: vanilla's `release()` left it registered, and the next
  skin of that player was deleted as soon as it was set.
- **`compat/legacy`** has stand-ins for `GuiGraphics`, `Button`, `Tooltip` and `Component` factories, so
  the screens keep one source. None of `compat/legacy` or `compat/java8` is compiled into newer jars.
- **Voice chat is the same as on newer versions**, plugin and add-on included: the APIs of both voice mods are
  Java 8 classes. Only `CompletableFuture.delayedExecutor` (Java 9) needed a replacement on 1.16.5.
- **CI repeats failed downloads** (`.github/gradle/run.sh`), never compile errors or failed tests. Gradle reports any
  server error for a plugin as "not found"; the script prints the real one, and switches to Google's copy of Maven
  Central if Central is what refuses the runner.
- **`-Phopline.variants=1.19.2,1.18.2-forge`** configures only those variants (plus the active one):
  much faster for local work. Without it, every variant is built.

## Minecraft 1.12.2 (2026-12-24)

Forge only, same shared sources, same wire protocol and same `hop1:` invites.

- **Another nested build** (`forge-1.12/`), with RetroFuturaGradle: no other plugin of this project reaches back that
  far. Stonecutter generates the sources in `:1.12.2-forge`; `mapNames` copies them with the modern class and method
  names replaced by the old ones (`names.txt`), and `dev.hopline.mc` supplies what 1.12.2 has no equivalent for
  (text, commands, screens, images). Mixins, Forge events, networking and commands are written for 1.12.2.
- **MixinBooter is required.** Forge 1.12.2 has no Mixin of its own, and mods that bundle one conflict with each other.
  The jar names both `MixinConfigs` and the classic `TweakClass`: before version 12 MixinBooter only looks at the second
  (tested with 10.7 and 12.8). Without its mixins Hopline would load and do nothing, so it stops with a message instead.
- **Commands go through a bundled Brigadier**, relocated, so `/skin`, `/ping` and `/hopline` keep one definition.
- **Texts** keep one source: the build turns the JSON language files into the old `.lang` format.
- **Login order** (`LoginServerMixin`): Forge moves the connection to the game state from the server thread while
  "login accepted" may still wait on the network thread. On a busy computer the guest was thrown out with "Can't
  serialize unregistered packet", so the server thread waits until it is written.
- **No Plasmo Voice.** Simple Voice Chat works as on newer versions.

## Minecraft 1.8.9, 1.9.4, 1.10.2 and 1.11.2 (2027-01-02)

Forge only, same functions, same wire protocol and same `hop1:` invites as 1.12.2, whose sources they reuse.

- **A nested build of their own** (`forge-1.8/`). RetroFuturaGradle only knows 1.7.10 and 1.12.2, so the classes in
  `forge-1.8/buildSrc` do the little that is needed: patch the client with Forge's own binary patches, rename it to MCP
  names, apply Forge's access changes, and rename the finished jar back. Nothing is decompiled.
- **Layers instead of copies.** Each version takes a file from the first place that has it: `src-<version>`, then the
  ones of the newer versions up to `src-1.11.2`, then `forge-1.12/src`, then the shared sources. Plain renames go in
  `names-<version>.txt` ("newer name", tab, "older name"), which also add up from 1.11.2 down.
- **No lambdas or method references inside mixins.** Forge ships ASM 5.0.3 there, and Mixin stops the game when it has to
  move one. They live in `MixinCalls`, also for 1.12.2, since the mixins are shared.
- **MixinBooter 12.7, not 12.8.** 12.8 does not start on these versions even by itself (it needs a class that ASM 5.0.3
  lacks). 10.7, 11.0 and 11.18 fail too. The store pages ask for 12.7. Try the next one before raising it.
- **What they lack and Hopline brings**: notices in the corner (they came with 1.12), a disconnect text in the player's
  language (the host turns it into plain text) and, before 1.11, commands that only run on the player's side.
- **Language files** end in capitals before 1.11 (`es_ES.lang`). With the wrong name the game shows the keys.
- **Members only dedicated servers have** (`@SideOnly(Side.SERVER)`) are taken out of what the mod is compiled against.
  Forge removes them while the game loads: code that used one compiled and closed 1.8.9 when inviting.
- **No voice chat**: neither supported mod has a version for them.

## Minecraft 1.7.10 (2027-01-02)

Built like 1.12.2 (`forge-1.7/`, RetroFuturaGradle, `names.txt`, `dev.hopline.mc`), with the same protocol and invites.

- **UniMixins is required**: Forge 1.7.10 has no Mixin, and UniMixins is the one mod packs of that version already carry.
- **Faults of 1.7.10 that a guest would meet**, all worked around by the host's Hopline:
  - `NetworkSystemMixin`: a server tick between listing a connection and opening it dropped it, and the guest waited at
    "Logging in..." until the time ran out.
  - Closing the connection before the guest's game has loaded the world crashes that game. A guest without Hopline in a
    world with passwords stays frozen until it has sent its settings, and only then is told why (`onClientReady`).
  - There is no task queue on the server: `ServerMixin` adds one.
- **A guest without Forge cannot join**: Forge 1.7.10 itself refuses it. A guest with Forge and no Hopline can, over LAN.
- **`/ping` is answered by Hopline at once** on the guest (`NetworkManagerMixin`): the game would wait for its next tick.
- **Names only dedicated servers have** (such as `getPort`) compile and then fail in the game: look for `@SideOnly(SERVER)`.
- **Left out**: voice chat (no supported mod) and what the game cannot draw (slim arms, a raised second skin layer, heads in the
  player list). Notices at the top right are drawn by Hopline with the look of the old achievements.

## Minecraft 1.17.1, 1.19.4, 1.20.4, 1.20.6, 1.21.4, 1.21.5, 1.21.8 and 1.21.10 (2026-12-27)

The versions between the ones already covered, from the same sources: only `//? if` thresholds changed.

- **1.20.4 is Fabric only.** NeoForge was still changing its networking API there, and Forge from 1.20.2 on would be a
  fourth loader setup for one version.
- **1.17.1 is compiled for Java 16**, the version Minecraft 1.17 ships with, using a Java 17 toolchain. Forge 1.17 has the
  networking classes in `net.minecraftforge.fmllegacy.network`; a replacement in `stonecutter.gradle.kts` swaps them.
- **Compiling does not prove that a mixin applies.** Three hooks compiled and would have stopped the game: the chat box
  of 1.21.10, the pause screen of 1.21.8 (PermaLAN) and the join address on Forge 1.19.4. When a version is added, load
  every class with a mixin once with Mixin running before calling it done.

## Minecraft 1.14.4 and 1.15.2 (2026-12-27)

- **Same screens, not a second set.** `compat/legacy/Before116.kt` gives these versions the few 1.16 classes the screens use
  (text styles, `GuiGraphics`, multi-line labels, buttons with a text component), and `stonecutter.gradle.kts` imports it
  below 1.16. A change in a screen reaches 1.14.4 without extra work.
- **Text has 16 colours**: other colours fall back to the nearest one.
- **`/hopline` is read from the chat box** (`TypedCommands`), because the Fabric API there has no client commands.
- **Forge uses the nested build of 1.16.5** (`forge-1.16/`, told the version by `hopline.minecraft`). Each version keeps
  its own Gradle history (`projectCacheDir`): with a shared one, building two at once deletes each other's classes.
- **Forge 1.14.4 has no Mixin**, so players install MixinBootstrap. Its jar is not a mod to Forge and `mods.toml` cannot
  ask for it: Hopline checks at startup and says what to install.
- **On 1.14.4 a mixin must not extend `Screen`** or name a game widget in a method or field type. Forge loads the
  superclasses of whatever it looks at, and the class is then "loaded too early" for other mixins. Buttons are made in
  `MenuButtons` and added through `ScreenAccessor`.
- **The channels a guest announces at login are remembered** (`HandshakeChannelsMixin`): Forge drops them before 1.16, and
  the host needs them to know who has the mod.

## Minecraft 1.13.2 (2026-12-27)

Forge only: Fabric starts at 1.14. Same sources and same nested build as 1.14.4, with `<1.14` branches.

- **The names are worked out by the build.** Mojang published its names from 1.14.4 on. MCP's own (`func_123_a`) stay the
  same between versions, so `forge-1.16/mappings-1.13.2.gradle.kts` takes Mojang's name for whatever has the same one in
  1.13.2 and 1.14.4. The GUI was rewritten in between: its names are written by hand in `names-1.13.2.txt`. A compile error
  about a `func_...` method usually means one line is missing there.
- **Hopline carries Mixin 0.8.2.** Forge 1.13.2 has none, no mod provides one, and its ModLauncher is older than any Mixin
  supports. `dev.hopline.forge.boot` runs it as a plain ModLauncher transformer: `MixinBoot` reads `MixinConfigs` from the
  manifest of every jar in `mods`, so mods built on Hopline need nothing of their own. A jar with a ModLauncher service is
  not a mod to Forge any more: `OwnJarLocator` offers it again.
- **Buttons and text boxes are not the same kind of thing** in 1.13. `HoplineScreen` draws the text boxes, moves between them with Tab and passes on the
  mouse wheel, and `Before116.kt` has a `Button` with 1.14's shape.
- **Hover texts are drawn after the whole screen** below 1.16 (`Tooltips`): drawn with their button, the next one covers them.

## Other mods' packets while the password is missing (2026-12-24)

On Forge up to 1.20.1 the guest is already in the world when the password is asked, and what other mods sent until
then was dropped. Simple Voice Chat asks for its key once, on joining, so a world with passwords had no voice for
guests. Those packets now wait (`HeldPackets`, 64 packets or 256 KB per guest) and are handled once the password is
right; after a wrong one they are thrown away.

## Preparing the host before the world opens (1.3.0)

Finding the router, the public address and the relay takes seconds and does not depend on the world. `P2pHost.prepare`
does it while the world is still loading and `P2pHost.open` adds what does: the game port, the voice servers and the
offer. `start` is both in a row. The idea comes from KorahX365's fork StageHop; the code is new.

- **Nobody enters early.** A guest that already knows this host (its key and relay stay the same) can connect during the
  preparation. Its connection waits up to 20 s for the world, less than the 30 s the game waits, and is then closed.
  Presence questions stay unanswered: "online" means a world to enter.
- **The offer is made in `open`**, never before, so it names the relay in use at that moment and the real voice ports.
- **Only one caller**: PermaLAN, when somebody takes over a permanent world. Hopline alone shares a world that is already
  open, so it has nothing to wait for.

## Voice with an invite older than the host's voice mod (2026-12-24)

The voice servers were only named in the invite. A guest with a saved one, from before the host installed a voice mod
or with the port of an earlier session, had no voice until it got a new invite. Now the guest asks the host.

- **Where:** over the established P2P session, encrypted, on datagram channel 7 (`VoiceQuery`). Considered and dropped:
  the handshake's `WELCOME` (released guests only accept its exact acknowledgement), the signaling (it only goes from
  guest to host; an answer would need a new path on the relay, ntfy and the cloud) and a KCP stream (an older host would
  connect it to the game's port).
- **Only the guest starts, and the host only answers**, so neither side has to know the other's version. Every released
  host ignores the question: from 1.1.0 the channel has no handler, and in 1.0.0 its number is even, which never opens
  a stream. A new channel for another purpose must also be an odd one (3, 5) to keep that.
- **Nothing waits for the answer** (`GuestVoices`). The bridges start with what the invite says and are corrected when
  the answer comes, normally one round trip after connecting. The question is repeated for 10 s: datagrams get lost, and
  a host that just opened its world may still be waiting for its voice server's port. Without an answer the invite's
  values stay. "The host doesn't have it" is only written to the chat after the answer, or after those 10 s.
- The answer wins over the invite, also when it is empty (the host removed the mod).

## Every variant of Spanish (2026-12-27)

Minecraft shows English when a mod lacks the exact language chosen, so `es_ar` or `es_mx` did not get the texts of
`es_es`. The build copies `es_es` to every variant the game has (`gradle/spanish.gradle.kts`). Only `es_es` is edited.

## Getting a world's mods (2026-12-27)

A friend who lacked mods had to find each one by hand. Hopline now compares lists, downloads what is missing and puts it in
place (`dev.hopline.mods`). It does not know who may decide a world's mods: PermaLAN checks that and hands over a list
it trusts.

- **Identity is the SHA-512 of the file.** The name, version and size in a list are only for showing. Modrinth is asked
  "do you have this file?", so a list cannot point anywhere else, and what is downloaded is checked again. A file Modrinth
  does not have is marked as not verified and left out unless the player turns it on.
- **"Modrinth did not answer" is not "Modrinth does not have it".** In the first case nothing is offered.
- **Changes wait for the game to close**: Windows locks the jars of a running game. The game keeps a file lock while it
  runs; on exit it starts a small Java process (`ModChangeHelper`, one class copied out of the jar, because the jar of
  Hopline itself must not stay open) that waits for the lock and moves the files, all or none. If the game is killed the
  change waits for the next exit. Loading mods into a running game was discarded: no loader supports it.
- **Undo** keeps the replaced jars of the last five changes in `hopline/mods/replaced`.
- **Hopline and PermaLAN are never offered or replaced** by a list, and mods the friend has besides the list stay.
- **Hopline's own worlds**: the guest asks the host through the relay while it connects (`ModListQuery`, message kinds 4
  and 5), sealed like a presence ping. It works for every route, since LAN and UPnP have no channel but the game's own.
  The answer often comes after the connection is ready, so the guest waits for it: up to 15 s when the invite says the host
  answers (`m`), and 3 s otherwise, because an older host ignores the question. Then it joins as before and logs why.
- **An invite is not given out half made.** One copied in the first seconds had no relay, so its guests could not ask. The
  code now appears when the P2P part has finished or failed, and after 20 s in any case.
- **.mrpack** (Prism Launcher, Modrinth App) links the files Modrinth has and carries the others inside.
- AutoModpack does this for servers. Nothing of it is copied: its licence is LGPL-3.0, and it needs a server address.

## A reset password and a world that becomes permanent (2026-12-27)

- **A saved password only answers a host that knows the player.** The guest used to register its saved password again
  without asking, so resetting it changed nothing on that PC. Now it asks for a new one. The cost: if a host loses a
  player's key for another reason, that player also has to choose a password again. The check is in the guest's mod, so
  a guest with an older Hopline still registers the old one.
- **Hopline hides its own invite when another mod takes the world over** (`HoplineClient.shownSession`), also from the
  automatic copy. The session itself keeps running until the world closes: stopping it would cut off friends already inside.

## Clicked `/hopline` commands (2026-12-30)

- Forge 1.19 to 1.20.1 and NeoForge up to 1.21.1 run the client commands that are typed, but send the clicked ones to
  the server, which does not know them: "Don't show again" did nothing. `ScreenChatMixin` runs Hopline's own there.

## A direct path has to work both ways (2026-12-31)

- Two friends could not join each other: direct packets arrived from one PC to the other but not back. The side that
  heard them took the direct path, left the relay that worked, and its answers were lost. Receiving a probe is no longer
  enough: that side probes back and changes path only when the answer arrives.
- Probes do not keep a direct path alive either, because a peer on the relay keeps sending them.
- **The log says why there is no direct path** (`DirectPathReport`), once per session, after 10 s without one: whose
  packets do not arrive and the likely causes. Hopline cannot see what drops them (firewall, antivirus or router), so it
  does not claim to know. Nothing is sent anywhere.

## Mod downloads within CurseForge's rules (2026-12-31)

CurseForge held 1.3.0, and 1.3.1 without the mod downloads went through. This replaces what "Getting a world's mods" says
about these points ([rules](https://support.curseforge.com/support/solutions/articles/9000305672-code-and-file-safety-policy)):

- **The host's mod list is shared only if the host turns it on** (`ModSharing`, off by default). Otherwise the answer to a
  guest is "not shared", so that the guest does not wait, and the mods are not even read.
- **Only from Modrinth** (2027-01-01), whose addresses are fixed in the code. CurseForge's rules let a mod download jars only
  from its API or Modrinth's, so files from a PermaLAN world's cloud are out: `ModSource` stays so that PermaLAN compiles,
  but nothing reads from it. What Modrinth does not have is only listed.
- **No other program is started** (2027-01-01) and nothing executable is written outside the mods folder. The files are moved
  in a shutdown hook of the game itself. 1.3.3 ran a Java process on Windows to do it.
- **On Windows the new version is written over the old jar** (2027-01-01). Java opens its jars there without allowing anyone to
  move or delete them, but it does allow writing, so the file keeps its old name with the new contents. The old contents are
  copied first to `hopline/mods/replaced`, and go back if something fails. It waits for the world to be saved. A game killed
  in the middle of the write leaves that jar broken: the copy in `replaced` is the way back. A mod that goes without a new
  version (undoing one that was added) still has to be deleted by the player.
- **"Join without them" is only offered when it can work** (2027-01-01). Every loader turns away a player who lacks blocks,
  items or creatures the host has, so the host marks the mods that registered any (`SharedMod.needed`) and the button goes
  away when one of them is missing. Entering without a mod never harms the world, which only the host saves. With a host up
  to 1.3.5 the button stays, because it does not say.
- The mod's page has to explain all of this when a version with it is published.
