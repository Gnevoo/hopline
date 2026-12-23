# Hopline roadmap

## 1.1.x

### Voice chat: Simple Voice Chat and Plasmo Voice, on every channel

Released in 1.1.0: both voice mods are carried on every transport Hopline offers (LAN, Tailscale, UPnP, direct P2P,
relay, and Steam with the Hopline Steam add-on). Still to do: the in-game tests below, with two players talking.

Work items:
- [x] Detect Plasmo Voice (server side: its UDP port from its config) next to SVC.
- [x] Carry the Plasmo Voice UDP traffic over the P2P/relay tunnel, as for SVC (`HostOffer.voice`).
- [x] Show the voice state for both mods in the status screen.
- [x] Steam transport: `HoplineVoice` API, used by Hopline Steam.

In-game tests (one per voice mod and channel; two players talking both ways):

| Channel     | Simple Voice Chat | Plasmo Voice |
|-------------|-------------------|--------------|
| LAN         | [ ]               | [ ]          |
| Tailscale   | [ ]               | [ ]          |
| UPnP        | [ ]               | [ ]          |
| Direct P2P  | [ ]               | [ ]          |
| Relay       | [ ]               | [ ]          |
| Steam       | [ ] | [ ] |
