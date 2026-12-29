# Frosted Messenger

One Android install with three messaging tabs:

- **Phone** — Silence / Frosted SMS, Signal ratchet, FrostOpus or WAV handshake, disappearing texts
- **Meta** — Messenger, optional XMPP gateway, Facebook Purple bridge status
- **XMPP** — Converse.js online chat and rooms

A `.frost.me` name is an XMPP identity. After you register that identity and a phone number, Account & transport lets you switch **Data** (`.frost.me` XMPP over internet) or **SMS** (encrypted SMS/MMS). Threads and the composer show which transport is active.

The visual theme is the Frosted charcoal and gold palette (`#ffcc1a` / `#ffce2d`).

## Start here

- [BUILDING.md](BUILDING.md) — Gradle build
- [FROST-ME.md](FROST-ME.md) — Frost.me WAV identity
- [FROSTED-MASTER-KEY.md](FROSTED-MASTER-KEY.md) — one seed, per-app keys
- [FROSTOPUS.md](FROSTOPUS.md) — MMS handshake
- [AUDIO-KEYS.md](AUDIO-KEYS.md) — SoundCloud / Drive / direct audio key directory
- [FACEBOOK-PURPLE.md](FACEBOOK-PURPLE.md) — what purple-facebook can and cannot do here
- [Frost.me.html](Frost.me.html) — offline key studio, also bundled in the app

## License

This repository keeps the MIT `LICENSE` created with Frosted Messenger.
The imported Silence / Frosted SMS tree remains GPL-3.0; see [COPYING](COPYING)
and [NOTICE-FROSTED.md](NOTICE-FROSTED.md).

## Build

```
./gradlew assembleDebug test
```

Needs JDK 11 and Android SDK 27.
