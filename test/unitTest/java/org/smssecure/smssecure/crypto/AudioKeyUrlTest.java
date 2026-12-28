package org.smssecure.smssecure.crypto;

import org.junit.Test;

import static org.junit.Assert.*;

public class AudioKeyUrlTest {
  @Test
  public void resolvesDirectHttps() {
    AudioKeyUrl.Resolved r = AudioKeyUrl.resolve("https://cdn.example/keys/alice.wav");
    assertEquals(AudioKeyUrl.Provider.DIRECT, r.provider);
    assertEquals("https://cdn.example/keys/alice.wav", r.fetchUrl);
  }

  @Test
  public void resolvesGoogleDriveShareLink() {
    AudioKeyUrl.Resolved r = AudioKeyUrl.resolve(
        "https://drive.google.com/file/d/1AbCDefGhijkLMNOPqrstUV/view?usp=sharing");
    assertEquals(AudioKeyUrl.Provider.GOOGLE_DRIVE, r.provider);
    assertEquals("1AbCDefGhijkLMNOPqrstUV", r.id);
    assertEquals("https://drive.google.com/uc?export=download&id=1AbCDefGhijkLMNOPqrstUV", r.fetchUrl);
  }

  @Test
  public void resolvesGoogleDriveOpenId() {
    AudioKeyUrl.Resolved r = AudioKeyUrl.resolve("https://drive.google.com/open?id=1AbCDefGhijkLMNOPqrstUV");
    assertEquals(AudioKeyUrl.Provider.GOOGLE_DRIVE, r.provider);
    assertTrue(r.fetchUrl.contains("export=download"));
  }

  @Test
  public void resolvesSoundCloudTrack() {
    AudioKeyUrl.Resolved r = AudioKeyUrl.resolve("https://soundcloud.com/frosted/alice-key");
    assertEquals(AudioKeyUrl.Provider.SOUNDCLOUD, r.provider);
    assertEquals("https://soundcloud.com/frosted/alice-key", r.fetchUrl);
  }

  @Test
  public void rejectsUnsupportedScheme() {
    try {
      AudioKeyUrl.resolve("ftp://example/key.wav");
      fail("ftp should be rejected");
    } catch (IllegalArgumentException expected) {
      assertTrue(expected.getMessage().contains("http"));
    }
  }
}
