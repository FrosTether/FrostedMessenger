package org.smssecure.smssecure.crypto;

import org.junit.Test;

import java.nio.ByteBuffer;

import static org.junit.Assert.*;

public class WavHandshakeTest {
  private static byte[] sampleFop1() {
    byte[] raw = new byte[48 + 4627 + 8];
    ByteBuffer b = ByteBuffer.wrap(raw);
    b.putInt(WavHandshake.MAGIC_FOP1);
    b.putLong(System.currentTimeMillis());
    b.put(new byte[32]);
    b.putInt(8);
    b.put(new byte[8 + 4627]);
    return raw;
  }

  @Test
  public void wrapsAndVerifiesHandshakePacket() {
    byte[] packet = sampleFop1();
    byte[] wav = WavHandshake.wrapPacket(packet);
    WavHandshake.Packet out = WavHandshake.unwrap(wav);
    assertFalse(out.pointer);
    assertArrayEquals(packet, out.raw);
    assertArrayEquals(AudioCipher.sha256(packet), out.digest);
  }

  @Test
  public void wrapsAndVerifiesPointerHandshake() {
    byte[] ref = new byte[16];
    for (int i = 0; i < 16; i++) ref[i] = (byte) i;
    byte[] wav = WavHandshake.wrapPointer("https://drive.google.com/file/d/1AbCDefGhijkLMNOPqrstUV/view", ref);
    WavHandshake.Packet out = WavHandshake.unwrap(wav);
    assertTrue(out.pointer);
    assertTrue(out.url.contains("drive.google.com"));
    assertArrayEquals(ref, out.digest);
  }

  @Test
  public void rejectsExpiredHandshake() {
    byte[] packet = sampleFop1();
    ByteBuffer.wrap(packet).putLong(4, System.currentTimeMillis() - WavHandshake.WINDOW_MS - 5000);
    byte[] wav = AudioCipher.encode(AudioCipher.KIND_HANDSHAKE, packet);
    try {
      WavHandshake.unwrap(wav);
      fail("expired handshake should fail");
    } catch (IllegalArgumentException expected) {
      assertTrue(expected.getMessage().contains("expired"));
    }
  }

  @Test
  public void rejectsTamperedPointer() {
    byte[] ref = new byte[16];
    byte[] wav = WavHandshake.wrapPointer("https://cdn.example/alice.wav", ref);
    wav[wav.length - 3] ^= 0x7f;
    try {
      WavHandshake.unwrap(wav);
      fail("tampered pointer should fail");
    } catch (RuntimeException expected) {
      assertNotNull(expected);
    }
  }
}
