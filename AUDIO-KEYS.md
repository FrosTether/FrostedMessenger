# External audio key directory

Frosted Messenger keeps the Silence / Signal ratchet and disappearing messages.
The large post-quantum handshake parts can travel the same way Signal uses a
key server, except the directory entry is a sine-wave WAV hosted by the user.

## Hosts

`AudioKeyUrl` accepts:

- Google Drive share, open, or `uc?id=` links, rewritten to a download URL
- SoundCloud track URLs
- Any direct HTTP(S) audio URL

The original WAV must survive the host. SoundCloud and other sites often
transcode uploads to MP3, which strips the SINE4 header and the FAK1 chunk.
If a host returns HTML or transcoded audio, fetch fails closed.

## Files

`AudioCipher` writes a 4-second 48 kHz stereo WAV:

1. Solfeggio preamble plus SINE4 nibble tones carrying version, kind, length,
   and a SHA-256 prefix
2. A `FAK1` RIFF chunk with the public key, prekey bundle, handshake packet,
   or pointer

`WavHandshake` wraps the existing FrostOpus `FOP1` packet, or a short `FPTR`
pointer that names a hosted WAV and the 16-byte key reference.

## Handshake

Starting a private SMS conversation sends a WAV MMS when the packet can be
wrapped. Incoming MMS audio is accepted as WAV or as the older FrostOpus Ogg
file. A pointer WAV is fetched, decoded, and hash-checked before the session
is reviewed.

`FrostedAudioKeyRelay` still tries `https://frosted-keys.finux.tech/v1/` first,
then the configured Drive / SoundCloud / direct URL.

## Tests

```
./gradlew test
```

Unit tests cover WAV encode/decode, URL/provider resolution, and handshake
verification, including tamper and expiry failures.
