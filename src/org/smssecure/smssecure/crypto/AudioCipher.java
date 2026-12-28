package org.smssecure.smssecure.crypto;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * Frosted audio cipher: 48 kHz stereo WAV files that carry public keys, prekey
 * bundles, or handshake packets. A SINE4 header (solfeggio preamble plus
 * three-band nibble tones) authenticates kind, length, and a SHA-256 prefix.
 * Payloads larger than the four-second sine window ride in a FAK1 RIFF chunk
 * so SoundCloud/Drive hosts can still serve the original WAV bytes.
 */
public final class AudioCipher {
  public static final int RATE = 48000;
  public static final int SECONDS = 4;
  public static final int FRAMES = RATE * SECONDS;
  public static final byte KIND_KEY = 1;
  public static final byte KIND_BUNDLE = 2;
  public static final byte KIND_HANDSHAKE = 3;
  public static final byte KIND_POINTER = 4;

  private static final Charset UTF8 = Charset.forName("UTF-8");
  private static final int[] SOLFEGGIO = {174, 285, 396, 417, 528, 639, 741, 852, 963};
  private static final int BEAT_HZ = 40;
  private static final double SLOT = 0.09, TONE = 0.07, RAMP = 0.005, PRE_END = 0.25, DATA_START = 0.3;
  private static final int[] BANDS = {1000, 3000, 5000};
  private static final int STEP = 100;
  private static final double AMP = 0.27;
  private static final int HEADER_BYTES = 23; // ver, kind, tone, len32, sha256[16]
  private static final byte[] FAK1 = {'F', 'A', 'K', '1'};
  private static final int PCM_BYTES = FRAMES * 4;
  private static final int BASE = 44 + PCM_BYTES; // start of FAK1 after canonical 4s WAV

  private AudioCipher() {}

  public static final class Record {
    public final byte kind;
    public final byte[] payload;
    public final byte[] wav;
    Record(byte kind, byte[] payload, byte[] wav) {
      this.kind = kind;
      this.payload = payload;
      this.wav = wav;
    }
  }

  public static byte[] encode(byte kind, byte[] payload) {
    return encode(kind, payload, 4);
  }

  public static byte[] encode(byte kind, byte[] payload, int tone) {
    if (payload == null) throw new IllegalArgumentException("payload");
    if (kind < KIND_KEY || kind > KIND_POINTER) throw new IllegalArgumentException("kind");
    if (tone < 0 || tone >= SOLFEGGIO.length) throw new IllegalArgumentException("tone");
    if (payload.length > 20000) throw new IllegalArgumentException("payload too large");

    byte[] digest = sha256(payload);
    byte[] header = new byte[HEADER_BYTES];
    header[0] = 1;
    header[1] = kind;
    header[2] = (byte) tone;
    header[3] = (byte) ((payload.length >>> 24) & 0xff);
    header[4] = (byte) ((payload.length >>> 16) & 0xff);
    header[5] = (byte) ((payload.length >>> 8) & 0xff);
    header[6] = (byte) (payload.length & 0xff);
    System.arraycopy(digest, 0, header, 7, 16);

    float[][] pcm = render(header, tone);
    byte[] wavPcm = toWav(pcm[0], pcm[1], RATE, 2);
    int chunk = 8 + payload.length + (payload.length & 1);
    byte[] wav = new byte[wavPcm.length + chunk];
    System.arraycopy(wavPcm, 0, wav, 0, wavPcm.length);
    ByteBuffer v = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
    v.putInt(4, wav.length - 8);
    System.arraycopy(FAK1, 0, wav, wavPcm.length, 4);
    v.putInt(wavPcm.length + 4, payload.length);
    System.arraycopy(payload, 0, wav, wavPcm.length + 8, payload.length);
    return wav;
  }

  public static Record decode(byte[] wav) {
    if (wav == null || wav.length < 44) throw new IllegalArgumentException("not a Frosted audio key");
    if (!tag(wav, 0).equals("RIFF") || !tag(wav, 8).equals("WAVE")) {
      throw new IllegalArgumentException("not a WAV file");
    }
    Header header = decodeHeader(wav);
    byte[] payload = readFak1(wav);
    if (payload == null) {
      throw new IllegalArgumentException("Frosted audio key is missing its FAK1 payload");
    }
    if (payload.length != header.length) {
      throw new IllegalArgumentException("payload length does not match the sine header");
    }
    byte[] digest = sha256(payload);
    for (int i = 0; i < 16; i++) {
      if (digest[i] != header.digest[i]) {
        throw new IllegalArgumentException("payload hash does not match the sine header");
      }
    }
    if (header.kind < KIND_KEY || header.kind > KIND_POINTER) {
      throw new IllegalArgumentException("unknown audio key kind");
    }
    return new Record(header.kind, payload, wav);
  }

  public static boolean looksLike(byte[] data) {
    if (data == null || data.length < 44) return false;
    if (data[0] != 'R' || data[1] != 'I' || data[2] != 'F' || data[3] != 'F') return false;
    try {
      decode(data);
      return true;
    } catch (RuntimeException e) {
      return false;
    }
  }

  private static final class Header {
    final byte kind;
    final int length;
    final byte[] digest;
    Header(byte kind, int length, byte[] digest) {
      this.kind = kind;
      this.length = length;
      this.digest = digest;
    }
  }

  private static Header decodeHeader(byte[] wav) {
    Audio audio = fromWav(wav);
    byte[] body = decodeAt(audio.samples, 0, audio.rate);
    if (body == null) {
      body = scan(audio.samples, audio.rate);
    }
    if (body == null || body.length != HEADER_BYTES || body[0] != 1) {
      throw new IllegalArgumentException("no Frosted sine header in this sound");
    }
    int length = ((body[3] & 0xff) << 24) | ((body[4] & 0xff) << 16) | ((body[5] & 0xff) << 8) | (body[6] & 0xff);
    if (length < 0 || length > 20000) throw new IllegalArgumentException("invalid payload length");
    return new Header(body[1], length, Arrays.copyOfRange(body, 7, 23));
  }

  private static byte[] readFak1(byte[] wav) {
    ByteBuffer v = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
    int o = 12;
    while (o + 8 <= wav.length) {
      String id = tag(wav, o);
      int size = v.getInt(o + 4);
      int body = o + 8;
      if (size < 0 || body + size > wav.length) return null;
      if ("FAK1".equals(id)) {
        return Arrays.copyOfRange(wav, body, body + size);
      }
      o = body + size + (size & 1);
    }
    return null;
  }

  private static float[][] render(byte[] header, int tone) {
    byte[] framed = concat(header, Arrays.copyOf(sha256(concat("FROSTED_AUDIO_V1".getBytes(UTF8), header)), 4));
    int[] ns = nibbles(framed);
    int slots = (int) Math.ceil(ns.length / 3.0);
    float[] L = new float[FRAMES], R = new float[FRAMES];
    tone(L, R, 0, PRE_END, new int[] {SOLFEGGIO[tone]});
    for (int k = 0; k < slots; k++) {
      int[] freqs = new int[3];
      for (int j = 0; j < 3; j++) {
        int n = 3 * k + j < ns.length ? ns[3 * k + j] : 0;
        freqs[j] = BANDS[j] + STEP * n;
      }
      tone(L, R, DATA_START + k * SLOT, TONE, freqs);
    }
    return new float[][] {L, R};
  }

  private static void tone(float[] L, float[] R, double start, double len, int[] freqs) {
    int s0 = (int) Math.round(start * RATE);
    int m = (int) Math.round(len * RATE);
    int ramp = (int) Math.round(RAMP * RATE);
    for (int i = 0; i < m && s0 + i < FRAMES; i++) {
      double env = Math.min(1, Math.min(i / (double) ramp, (m - 1 - i) / (double) ramp));
      double t = i / (double) RATE;
      double l = 0, r = 0;
      for (int f : freqs) {
        l += Math.sin(2 * Math.PI * f * t);
        r += Math.sin(2 * Math.PI * (f + BEAT_HZ) * t);
      }
      L[s0 + i] = (float) (AMP * env * l);
      R[s0 + i] = (float) (AMP * env * r);
    }
  }

  private static byte[] scan(float[] x, int rate) {
    if (x.length < Math.round((SECONDS - 0.3) * rate)) return null;
    int a0 = Math.round(0.03f * rate), a1 = Math.round(0.22f * rate);
    int step = Math.max(1, Math.round(0.01f * rate));
    double[] sq = new double[x.length + 1];
    for (int i = 0; i < x.length; i++) sq[i + 1] = sq[i] + x[i] * x[i];
    int bestO = 0;
    double best = -1;
    for (int o = 0; o + a1 <= x.length; o += step) {
      double e = sq[o + a1] - sq[o + a0];
      if (e <= 1e-9) continue;
      double peak = 0;
      for (int f : SOLFEGGIO) peak = Math.max(peak, power(x, o + a0, o + a1, f, rate));
      double score = peak / (e * (a1 - a0));
      if (score > best) { best = score; bestO = o; }
    }
    int ms = Math.max(1, Math.round(0.001f * rate));
    for (int d = 0; d <= 25; d++) {
      int[] offsets = d == 0 ? new int[] {bestO} : new int[] {bestO + d * ms, bestO - d * ms};
      for (int o : offsets) {
        byte[] body = decodeAt(x, o, rate);
        if (body != null) return body;
      }
    }
    return decodeAt(x, 0, rate);
  }

  private static byte[] decodeAt(float[] x, int o, int rate) {
    int framed = HEADER_BYTES + 4;
    int wantNibbles = framed * 2;
    int slots = (int) Math.ceil(wantNibbles / 3.0);
    int[] ns = new int[slots * 3];
    int idx = 0;
    for (int k = 0; k < slots; k++) {
      int a = o + (int) Math.round((DATA_START + k * SLOT + 0.01) * rate);
      int b = o + (int) Math.round((DATA_START + k * SLOT + 0.06) * rate);
      if (a < 0 || b > x.length) return null;
      for (int base : BANDS) {
        int best = 0;
        double bp = -1;
        for (int d = 0; d < 16; d++) {
          double p = power(x, a, b, base + STEP * d, rate);
          if (p > bp) { bp = p; best = d; }
        }
        ns[idx++] = best;
      }
    }
    byte[] bytes = new byte[framed];
    for (int i = 0; i < framed; i++) bytes[i] = (byte) ((ns[2 * i] << 4) | ns[2 * i + 1]);
    byte[] header = Arrays.copyOf(bytes, HEADER_BYTES);
    byte[] sum = Arrays.copyOf(sha256(concat("FROSTED_AUDIO_V1".getBytes(UTF8), header)), 4);
    for (int i = 0; i < 4; i++) if (sum[i] != bytes[HEADER_BYTES + i]) return null;
    return header;
  }

  private static double power(float[] x, int from, int to, double freq, int rate) {
    double c = 2 * Math.cos(2 * Math.PI * freq / rate), s1 = 0, s2 = 0;
    for (int i = from; i < to; i++) {
      double s = x[i] + c * s1 - s2;
      s2 = s1;
      s1 = s;
    }
    return s1 * s1 + s2 * s2 - c * s1 * s2;
  }

  static byte[] toWav(float[] L, float[] R, int rate, int channels) {
    int n = L.length;
    int data = n * channels * 2;
    byte[] wav = new byte[44 + data];
    ByteBuffer v = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
    put(wav, 0, "RIFF");
    v.putInt(4, 36 + data);
    put(wav, 8, "WAVE");
    put(wav, 12, "fmt ");
    v.putInt(16, 16);
    v.putShort(20, (short) 1);
    v.putShort(22, (short) channels);
    v.putInt(24, rate);
    v.putInt(28, rate * channels * 2);
    v.putShort(32, (short) (channels * 2));
    v.putShort(34, (short) 16);
    put(wav, 36, "data");
    v.putInt(40, data);
    for (int i = 0; i < n; i++) {
      v.putShort(44 + i * 4, q(L[i]));
      v.putShort(46 + i * 4, q(R == null ? L[i] : R[i]));
    }
    return wav;
  }

  private static short q(float s) {
    int v = Math.round(s * 32767f);
    if (v > 32767) v = 32767;
    if (v < -32767) v = -32767;
    return (short) v;
  }

  static final class Audio {
    final float[] samples;
    final int rate;
    Audio(float[] samples, int rate) { this.samples = samples; this.rate = rate; }
  }

  static Audio fromWav(byte[] bytes) {
    ByteBuffer v = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
    if (bytes.length < 12 || !tag(bytes, 0).equals("RIFF") || !tag(bytes, 8).equals("WAVE")) {
      throw new IllegalArgumentException("not a WAV file");
    }
    int o = 12, format = -1, channels = 0, rate = 0, bits = 0;
    while (o + 8 <= bytes.length) {
      String id = tag(bytes, o);
      int size = v.getInt(o + 4);
      int body = o + 8;
      if (size < 0 || body + size > bytes.length) throw new IllegalArgumentException("invalid WAV chunk");
      if ("fmt ".equals(id)) {
        format = v.getShort(body) & 0xffff;
        channels = v.getShort(body + 2) & 0xffff;
        rate = v.getInt(body + 4);
        bits = v.getShort(body + 14) & 0xffff;
      } else if ("data".equals(id) && format != -1) {
        int bps = bits / 8, frame = bps * channels;
        if (frame <= 0 || rate < 8000 || rate > 192000) throw new IllegalArgumentException("unsupported WAV format");
        int n = Math.min(size, bytes.length - body) / frame;
        float[] x = new float[n];
        for (int i = 0; i < n; i++) {
          int p = body + i * frame;
          if (bits == 16) x[i] = v.getShort(p) / 32768f;
          else if (bits == 8) x[i] = ((bytes[p] & 0xff) - 128) / 128f;
          else throw new IllegalArgumentException("unsupported WAV sample format");
        }
        return new Audio(x, rate);
      }
      o = body + size + (size & 1);
    }
    throw new IllegalArgumentException("WAV has no audio data");
  }

  static byte[] sha256(byte[] data) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(data);
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }

  private static int[] nibbles(byte[] bytes) {
    int[] ns = new int[bytes.length * 2];
    for (int i = 0; i < bytes.length; i++) {
      ns[2 * i] = (bytes[i] >> 4) & 15;
      ns[2 * i + 1] = bytes[i] & 15;
    }
    return ns;
  }

  private static byte[] concat(byte[] a, byte[] b) {
    byte[] out = new byte[a.length + b.length];
    System.arraycopy(a, 0, out, 0, a.length);
    System.arraycopy(b, 0, out, a.length, b.length);
    return out;
  }

  private static String tag(byte[] b, int o) {
    return new String(b, o, 4, UTF8);
  }

  private static void put(byte[] b, int o, String s) {
    byte[] t = s.getBytes(UTF8);
    System.arraycopy(t, 0, b, o, 4);
  }

  // Kept for tests that inspect the canonical PCM window.
  static int canonicalPcmEnd() { return BASE; }
}
