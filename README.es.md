[English](README.md)

<p align="center"><img src="docs/banner@2x.png" width="720" alt="Hopline"></p>

# Hopline

> Juega con tus amigos en tu mundo de un jugador con un solo clic. Sin cuentas, sin reenvío de puertos, sin nube.

[Discord](https://discord.gg/bYCJXYBxtj) · [Ko-fi](https://ko-fi.com/lxgnzlz05) · [Avisar de un fallo](https://github.com/Gnevoo/hopline/issues)

## Cómo funciona (jugadores)

1. El anfitrión abre su mundo de un jugador y pulsa **Esc → «Invitar amigos»** (o escribe `/hopline invite`). El mod copia un código de invitación que empieza por `hop1:`.
2. El amigo abre **Multijugador → Conexión directa** (o **Añadir servidor**), pega el código y se une.
3. El mundo solo es accesible mientras el anfitrión está jugando.

El código de invitación aparece oculto (como asteriscos) en las cajas de texto.

## Métodos de conexión

Hopline los prueba automáticamente, del más rápido al más lento:

| # | Método | Cómo conecta |
|---|---|---|
| 1 | **Misma red (LAN)** | Conexión directa cuando el anfitrión y el amigo están en la misma red local. |
| 2 | **Redirección de puertos del router (UPnP)** | Abre un puerto en el router del anfitrión; también abre los puertos UDP del chat de voz (Simple Voice Chat, Plasmo Voice). |
| 3 | **Peer-to-peer directo** | UDP hole punching (STUN) con transporte fiable KCP y SecureChannel cifrado de extremo a extremo. |
| 4 | **Relay cifrado como alternativa** | Relés compatibles con iroh, que se usan cuando no se abre ninguna ruta directa. |

Las solicitudes de unión viajan por el relay y por ntfy.sh; no hace falta ninguna cuenta.

## Relays

Integrados están los cuatro relays públicos de n0 (Europa, EE. UU. Este, EE. UU. Oeste, Asia-Pacífico) y los relays propios de PermaLAN en Heroku, en Europa y EE. UU. (siempre activos); se usa el que responde más rápido. Los relays de Heroku necesitan un token de acceso que viene dentro de Hopline; cualquiera puede leerlo en el código (solo evita el abuso casual). `hopline.relays` y `hopline.relay.token` siguen sirviendo para usar tu propio relay; tu token solo se envía a los relays que indiques.

El relay de Europa lo dona [Jesús Rodríguez (@Jelosus2)](https://github.com/Jelosus2). ¡Gracias!

## Características

- **Chat de voz**: Hopline es compatible con Simple Voice Chat y Plasmo Voice en todas las rutas (LAN, Tailscale, UPnP, P2P directo y relay; Steam con el complemento Hopline Steam). El anfitrión y quien quiera hablar necesitan el mismo mod de voz; no hay que abrir más puertos. Es nuevo en la 1.1.0 y lo cubren tests automáticos; falta probarlo en el juego con dos personas por cada ruta, así que avisa si algo no suena bien.
- **Rutas adicionales**: otros mods pueden añadir formas de conectar (Transport API); la primera: Hopline Steam.
- **Estado en la lista de servidores**: las invitaciones guardadas muestran si el anfitrión está en línea, con el ping real.
- **`/ping` en directo**: los comandos `/ping`, `/ping <jugador>` y `/ping all` miden el tiempo de ida y vuelta real.
- **Consigue los mods que te faltan**: al entrar con un amigo, Hopline puede enseñarte los mods que no tienes y, si aceptas, descargarlos de Modrinth. Mira [Descarga de mods](#descarga-de-mods).
- **Avisos de conflictos entre mods**: avisa de mods que entran en conflicto con alojar en LAN (por ejemplo, otros mods de LAN o de túneles).
- **Amigos no premium**: pueden entrar y cada nombre conserva su identidad (y su inventario), aunque el mundo pase de modo online a offline y al revés.
- **Skins**: `/skin <nombre>`, `/skin url <enlace https> [slim|classic]` y `/skin reset`; las skins premium se cargan automáticamente.
- **Contraseñas opcionales**: desactivadas de entrada; el anfitrión activa las contraseñas de jugador, y las restablece, en los ajustes de Hopline (en los ajustes del mundo de PermaLAN si es permanente).
- **Fabric, NeoForge y Forge (de 1.7.10 a 1.20.1)**.

## Descarga de mods

Si un amigo no tiene los mods del anfitrión, Hopline puede ayudarle a conseguir los mismos.

- **Decide el anfitrión.** "Compartir mi lista de mods" está en los ajustes de Hopline y viene desactivado. Si lo activas, quien tenga tu invitación sabrá qué mods tienes: nombres, versiones, nombres de archivo, tamaños y hashes. No se envía nada más, y va cifrado hasta ese amigo.
- **También decide el amigo.** Antes de descargar nada, una pantalla enseña cada mod con su tamaño. No se instala nada sin pulsar Instalar.
- **Desde Modrinth.** Hopline pide a la API de Modrinth los archivos exactos por su hash SHA-512, los descarga de Modrinth y vuelve a comprobar el hash. Los mods que no están ahí aparecen en la lista para que se los pidas al anfitrión.
- **Cuándo ocurre.** La carpeta mods cambia al cerrar el juego. Hopline no abre ningún otro programa para hacerlo. Windows no deja que un juego abierto borre sus propios mods, así que ahí la versión nueva de un mod se escribe encima del archivo antiguo, que conserva su nombre. Solo si deshaces un cambio que añadió un mod, Hopline te dice qué archivo tienes que borrar.
- **Deshacer.** En los ajustes de Hopline, Mods, se deshace el último cambio. Ahí también puedes empaquetar tus mods en un archivo `.mrpack` para un amigo.

## Comparado con mods parecidos

| | **Hopline** | e4mc | Essential | World Host |
|---|---|---|---|---|
| Conexión directa | **LAN, UPnP y P2P** | P2P, si ambos tienen el mod | P2P | UPnP |
| Relay gratuito si no hay vía directa | **Sí** | Sí | Sí | Sí |
| Simple Voice Chat / Plasmo Voice | **Sí / Sí** | No incluido | Sí / Sí | Sí / Sin documentar |
| Amigos no premium | **Sí**, conservan su inventario | No incluido | No | Sin documentar |
| Los amigos entran sin el mod | No | **Sí** | No | **Sí**, por IP |
| Versiones de Minecraft | **1.7.10 a 26.4.1** (las principales) | 1.17 a 26.3 | 1.8.9 a 26.4.1 | 1.16.1 a 1.21.5 |
| Licencia | LGPL-3.0 | MIT | Código visible, no libre | MIT |

Hopline es el que reúne vías directas, relay, los dos chats de voz y amigos no premium. Si tus amigos no quieren instalar nada, te conviene más e4mc; si buscas lista de amigos y cosméticos, Essential. [Comparativa completa, con fuentes](https://github.com/Gnevoo/hopline/wiki/Comparison) (en inglés, diciembre de 2026).

## Versiones compatibles

| Minecraft | Fabric | NeoForge | Forge |
|---|---|---|---|
| 1.7.10 | — | — | Sí |
| 1.8.9 | — | — | Sí |
| 1.9.4 | — | — | Sí |
| 1.10.2 | — | — | Sí |
| 1.11.2 | — | — | Sí |
| 1.12.2 | — | — | Sí |
| 1.13.2 | — | — | Sí |
| 1.14.4 | Sí | — | Sí |
| 1.15.2 | Sí | — | Sí |
| 1.16.5 | Sí | — | Sí |
| 1.17.1 | Sí | — | Sí |
| 1.18.2 | Sí | — | Sí |
| 1.19.2 | Sí | — | Sí |
| 1.19.4 | Sí | — | Sí |
| 1.20.1 | Sí | — | Sí |
| 1.20.4 | Sí | — | — |
| 1.20.6 | Sí | Sí | — |
| 1.21.1 | Sí | Sí | — |
| 1.21.4 | Sí | Sí | — |
| 1.21.5 | Sí | Sí | — |
| 1.21.8 | Sí | Sí | — |
| 1.21.10 | Sí | Sí | — |
| 1.21.11 | Sí | Sí | — |
| 26.1.2 | Sí | Sí | — |
| 26.2 | Sí | Sí | — |
| 26.3 | Sí | Sí | — |
| 26.4 y 26.4.1 | Sí | Sí | — |

- **Requisitos**: Fabric API y Fabric Language Kotlin en Fabric; Kotlin for Forge en NeoForge y en Forge 1.20.1. Forge 1.13.2 y de 1.15.2 a 1.19.4 no necesitan nada más. Forge 1.14.4 necesita [MixinBootstrap](https://modrinth.com/mod/mixinbootstrap). Forge 1.12.2 necesita [MixinBooter](https://modrinth.com/mod/mixinbooter) 10.7 o posterior. Forge de 1.8.9 a 1.11.2 necesita MixinBooter [12.7](https://modrinth.com/mod/mixinbooter/version/12.7) exactamente: la 12.8 no arranca en esas versiones, con o sin Hopline. Forge 1.7.10 necesita [UniMixins](https://modrinth.com/mod/unimixins) 0.3.1 o posterior.
- **Chat de voz en 1.12.2**: funciona Simple Voice Chat; Plasmo Voice no es compatible en esa versión. Ninguno de los dos existe para 1.8.9 a 1.11.2.
- **En 1.7.10** no hay ningún mod de chat de voz compatible, y las skins se adaptan a su formato antiguo: brazos clásicos y la segunda capa pintada sobre la piel, sin relieve.
- **Contraseñas de 1.13.2 a 1.19.4**: si el anfitrión usa contraseñas de jugador, todos necesitan el mismo loader (Fabric o Forge) que él. Sin contraseñas se pueden mezclar.
- **Solo en el cliente**: solo lo necesitan los jugadores; funciona con el servidor integrado de vanilla.

## Privacidad y seguridad

- **Un código de invitación permite a cualquiera que lo tenga intentar unirse** mientras alojas el mundo: compártelo solo con amigos.
- **El tráfico va cifrado de extremo a extremo.**
- **Los relays públicos y ntfy solo ven datos cifrados.**
- **Sin telemetría.**

Hopline comprueba una vez al día si existe una versión nueva: pregunta a GitHub Releases por la última versión del repositorio de Hopline (y de los mods construidos sobre Hopline, como PermaLAN) y no envía nada más que esa petición, con un User-Agent `Hopline/<versión>`. La respuesta se guarda en caché durante 24 horas en `<gameDir>/hopline/update-check.json`. Puedes desactivar la comprobación con la propiedad de sistema `-Dhopline.updateCheck=false` o con el ajuste "Buscar actualizaciones".

## Hopline y PermaLAN

[PermaLAN](https://github.com/Gnevoo/permalan) se construye sobre Hopline para hacer los mundos permanentes: el mundo se guarda en la nube de los propios jugadores y lo aloja quien esté jugando. PermaLAN necesita Hopline como mod aparte (igual que el mod de Kotlin), así que los jugadores de PermaLAN instalan los dos. Usa Hopline por separado cuando solo quieras jugar juntos mientras el anfitrión está en línea.

## Para desarrolladores

Compila con **JDK 25**: `./gradlew build` (todas las versiones) o `./gradlew :1.21.1-fabric:build` (una sola). La compatibilidad multiversión la aporta Stonecutter (ver [DECISIONS.md](DECISIONS.md)).

Artefactos Maven: `./gradlew publishToMavenLocal` publica `dev.hopline:hopline-<loader>-<mc>:<version>` (por ejemplo `dev.hopline:hopline-fabric-1.21.1:1.0.0`). Los mods pueden compilar contra él y declararlo como dependencia obligatoria.

API pública: los mods construidos sobre Hopline compilan contra la lista de [PUBLIC_API.md](PUBLIC_API.md); esos nombres siguen versionado semántico y todo lo demás en los jars de Hopline es interno.

Propiedades de sistema para desarrolladores:

| Propiedad (ejemplo) | Efecto |
|---|---|
| `-Dhopline.transports=upnp,p2p` | Un invitado solo prueba estos tipos de transporte. |
| `-Dhopline.host.transports=p2p` | Un anfitrión solo publica estos tipos de transporte. |
| `-Dhopline.ntfy.base=<url>` | Usa tu propio servidor ntfy para la señalización P2P. |
| `-Dhopline.relays=<url,url\|off>` | Usa tus propios relays iroh (separados por comas); `off` desactiva el relay. |
| `-Dhopline.relay.token=<token>` | Token de acceso para los relays indicados en `hopline.relays` (solo se envía a ellos). |
| `-Dhopline.p2p.relayOnly=true` | Un jugador que se une se salta todas las rutas directas y juega a través del relay (para pruebas). |

Los nombres antiguos de PermaLAN 1.2.x (`-Dpermalan.transports`, `-Dpermalan.host.transports`, `-Dpermalan.ntfy.base`) se siguen aceptando cuando la propiedad `hopline.*` correspondiente no está definida, con un aviso de obsolescencia.

Las pruebas en vivo de los relays se ejecutan con la variable de entorno `HOPLINE_LIVE_RELAY=1` (opcional `HOPLINE_LIVE_RELAY_URL`).

## Créditos

- **Protocolo de relay de iroh** — n0, inc. (MIT/Apache-2.0)
- **Referencia de BLAKE3** (CC0/Apache-2.0)
- **Ideas de P2PClient** — Tyuanfang

Consulta [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) para ver las licencias completas.

## Apoyo

Hopline es gratuito y de código abierto. Si te ahorra pagar un servidor, puedes apoyarlo en [Ko-fi](https://ko-fi.com/lxgnzlz05). Ayuda, novedades y versiones beta en [Discord](https://discord.gg/bYCJXYBxtj).

## Licencia

Hopline se publica bajo la [GNU LGPL, versión 3](LICENSE) © 2026 **Gnevoo**. Puedes usarlo, modificarlo y redistribuirlo (también en modpacks). Si publicas una versión modificada, da crédito a Gnevoo como indica [NOTICE.md](NOTICE.md), señala tus cambios y comparte su código fuente con la misma licencia. Enlaza también, por favor, el [servidor de Discord](https://discord.gg/bYCJXYBxtj). Otros mods pueden usar Hopline como dependencia y conservar su propia licencia. Las versiones hasta la 1.2.3 se publicaron con licencia MIT.
