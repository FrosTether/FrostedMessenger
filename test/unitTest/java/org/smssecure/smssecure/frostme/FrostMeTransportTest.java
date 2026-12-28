package org.smssecure.smssecure.frostme;

import org.junit.Test;
import org.smssecure.smssecure.frostme.FrostMeAccount.Mode;

import static org.junit.Assert.*;

public class FrostMeTransportTest {
  private FrostMeAccount linked(Mode mode) {
    return FrostMeAccount.empty()
        .withIdentity("alice@frost.me")
        .withPhone("+15551234567")
        .withPeer("+15550001111", "bob@frost.me")
        .withMode(mode);
  }

  @Test
  public void unlinkedAccountsAlwaysUseSms() {
    FrostMeAccount account = FrostMeAccount.empty().withPhone("+15551234567");
    assertEquals(Mode.SMS, FrostMeTransport.select(account, "+15550001111"));
    assertEquals("SMS", FrostMeTransport.threadNote(account, "+15550001111", false));
    assertEquals("MMS", FrostMeTransport.incomingNote("+15550001111", true));
  }

  @Test
  public void linkedDataModeRoutesPhoneThreadsOverFrostMe() {
    FrostMeAccount account = linked(Mode.DATA);
    assertEquals(Mode.DATA, FrostMeTransport.select(account, "+15550001111"));
    assertEquals("bob@frost.me", FrostMeTransport.destinationJid(account, "+15550001111"));
    assertEquals("Data · frost.me", FrostMeTransport.statusNote(Mode.DATA, false));
    assertEquals("Send via Data · frost.me", FrostMeTransport.composeHint(Mode.DATA, false));
    assertTrue(FrostMeTransport.usesData(account, "bob.frost.me"));
  }

  @Test
  public void linkedSmsModeKeepsCarrierTransport() {
    FrostMeAccount account = linked(Mode.SMS);
    assertEquals(Mode.SMS, FrostMeTransport.select(account, "+15550001111"));
    assertNull(FrostMeTransport.destinationJid(account, "+15550001111"));
    assertEquals("SMS", FrostMeTransport.threadNote(account, "+15550001111", false));
    assertEquals("Data · frost.me", FrostMeTransport.select(account, "carol@frost.me") == Mode.DATA
        ? FrostMeTransport.incomingNote("carol@frost.me", false) : "missing");
  }

  @Test
  public void modePreferenceParsesAndPersists() {
    assertEquals(Mode.DATA, FrostMeTransport.parseMode("data"));
    assertEquals(Mode.SMS, FrostMeTransport.parseMode("sms"));
    assertEquals("data", FrostMeTransport.persistMode(Mode.DATA));
    assertEquals("sms", FrostMeTransport.persistMode(Mode.SMS));
  }
}
