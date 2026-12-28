package org.smssecure.smssecure.crypto;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * WAV handshake wrapper around the existing FrostOpus FOP1 packet, or a short
 * pointer that names an externally hosted key WAV. Verification checks magic,
 * length, timestamp window, and the SHA-256 of the enclosed packet.
 */
public final class WavHandshake {
  public static final int MAGIC_FOP1 = 0x464f5031;
  public static final int MAGIC_PTR = 0x46505452; // FPTR
  public static final long WINDOW_MS = 15 * 60 * 1000L;
  private static final Charset UTF8 = Charset.forName("UTF-8");
  private static final int SIG = 4627;

  private WavHandshake() {}

  public static final class Packet {
    public final boolean pointer;
    public final byte[] raw;
    public final String url;
    public final long created;
    public final byte[] digest;
    Packet(boolean pointer, byte[] raw, String url, long created, byte[] digest) {
      this.pointer = pointer;
      this.raw = raw;
      this.url = url;
      this.created = created;
      this.digest = digest;
    }
  }

  public static byte[] wrapPacket(byte[] fop1) {
    verifyFop1(fop1, false);
    return AudioCipher.encode(AudioCipher.KIND_HANDSHAKE, fop1);
  }

  public static byte[] wrapPointer(String url, byte[] reference) {
    AudioKeyUrl.Resolved resolved = AudioKeyUrl.resolve(url);
    if (reference == null || reference.length != 16) {
      throw new IllegalArgumentException("pointer needs a 16-byte key reference");
    }
    byte[] urlBytes = resolved.fetchUrl.getBytes(UTF8);
    if (urlBytes.length < 8 || urlBytes.length > 512) {
      throw new IllegalArgumentException("pointer URL length");
    }
    ByteBuffer b = ByteBuffer.allocate(4 + 8 + 16 + 2 + urlBytes.length + 32).order(ByteOrder.BIG_ENDIAN);
    b.putInt(MAGIC_PTR);
    b.putLong(System.currentTimeMillis());
    b.put(reference);
    b.putShort((short) urlBytes.length);
    b.put(urlBytes);
    byte[] body = Arrays.copyOf(b.array(), b.position());
    b.put(AudioCipher.sha256(body));
    return AudioCipher.encode(AudioCipher.KIND_POINTER, b.array());
  }

  public static Packet unwrap(byte[] wav) {
    AudioCipher.Record record = AudioCipher.decode(wav);
    if (record.kind == AudioCipher.KIND_POINTER) return parsePointer(record.payload);
    if (record.kind != AudioCipher.KIND_HANDSHAKE && record.kind != AudioCipher.KIND_BUNDLE
        && record.kind != AudioCipher.KIND_KEY) {
      throw new IllegalArgumentException("WAV is not a handshake or key record");
    }
    if (record.kind == AudioCipher.KIND_HANDSHAKE) verifyFop1(record.payload, true);
    return new Packet(false, record.payload, null, createdOf(record.payload), AudioCipher.sha256(record.payload));
  }

  public static void verifyFop1(byte[] raw, boolean checkWindow) {
    if (raw == null || raw.length < 48 + SIG || raw.length > 20000) {
      throw new IllegalArgumentException("invalid FrostOpus packet length");
    }
    ByteBuffer b = ByteBuffer.wrap(raw); // FOP1 packets are written with default ByteBuffer order (big endian)
    if (b.getInt() != MAGIC_FOP1) throw new IllegalArgumentException("not a FrostOpus FOP1 packet");
    long created = b.getLong();
    if (checkWindow) {
      long now = System.currentTimeMillis();
      if (created < now - WINDOW_MS || created > now + 60000) {
        throw new IllegalArgumentException("handshake WAV is expired or clock-skewed");
      }
    }
  }

  public static boolean looksLikeWav(byte[] data) {
    return data != null && data.length >= 12
        && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F';
  }

  private static Packet parsePointer(byte[] raw) {
    if (raw == null || raw.length < 4 + 8 + 16 + 2 + 8 + 32) {
      throw new IllegalArgumentException("truncated pointer handshake");
    }
    ByteBuffer b = ByteBuffer.wrap(raw).order(ByteOrder.BIG_ENDIAN);
    if (b.getInt() != MAGIC_PTR) throw new IllegalArgumentException("not a pointer handshake");
    long created = b.getLong();
    long now = System.currentTimeMillis();
    if (created < now - WINDOW_MS || created > now + 60000) {
      throw new IllegalArgumentException("pointer handshake is expired or clock-skewed");
    }
    byte[] reference = new byte[16];
    b.get(reference);
    int n = b.getShort() & 0xffff;
    if (n < 8 || n > 512 || b.remaining() != n + 32) {
      throw new IllegalArgumentException("invalid pointer URL");
    }
    byte[] urlBytes = new byte[n];
    b.get(urlBytes);
    byte[] mac = new byte[32];
    b.get(mac);
    byte[] body = Arrays.copyOf(raw, raw.length - 32);
    if (!MessageDigest.isEqual(mac, AudioCipher.sha256(body))) {
      throw new IllegalArgumentException("pointer handshake hash mismatch");
    }
    String url = new String(urlBytes, UTF8);
    AudioKeyUrl.resolve(url);
    return new Packet(true, raw, url, created, reference);
  }

  private static long createdOf(byte[] raw) {
    if (raw != null && raw.length >= 12) {
      ByteBuffer b = ByteBuffer.wrap(raw);
      if (b.getInt() == MAGIC_FOP1) return b.getLong();
    }
    return 0L;
  }
}
