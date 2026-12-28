package org.smssecure.smssecure.crypto;

import org.junit.Test;

import java.nio.charset.Charset;
import java.util.Arrays;

import static org.junit.Assert.*;

public class AudioCipherTest {
  private static final Charset UTF8 = Charset.forName("UTF-8");

  @Test
  public void roundTripBundle() {
    byte[] payload = "frosted-prekey-bundle-v1".getBytes(UTF8);
    byte[] wav = AudioCipher.encode(AudioCipher.KIND_BUNDLE, payload);
    assertEquals('R', wav[0]);
    AudioCipher.Record record = AudioCipher.decode(wav);
    assertEquals(AudioCipher.KIND_BUNDLE, record.kind);
    assertArrayEquals(payload, record.payload);
    assertTrue(AudioCipher.looksLike(wav));
  }

  @Test
  public void rejectsTamperedPayload() {
    byte[] wav = AudioCipher.encode(AudioCipher.KIND_KEY, new byte[] {1, 2, 3, 4, 5});
    wav[wav.length - 2] ^= 0x01; // last payload byte; odd-length FAK1 chunks end with a pad byte
    try {
      AudioCipher.decode(wav);
      fail("tampered WAV should fail");
    } catch (IllegalArgumentException expected) {
      assertTrue(expected.getMessage().contains("hash") || expected.getMessage().contains("sine"));
    }
  }

  @Test
  public void rejectsTruncatedWav() {
    byte[] wav = AudioCipher.encode(AudioCipher.KIND_HANDSHAKE, new byte[64]);
    byte[] cut = Arrays.copyOf(wav, 100);
    try {
      AudioCipher.decode(cut);
      fail("truncated WAV should fail");
    } catch (RuntimeException expected) {
      assertNotNull(expected);
    }
  }
}
