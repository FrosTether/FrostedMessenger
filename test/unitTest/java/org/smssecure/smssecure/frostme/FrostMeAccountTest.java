package org.smssecure.smssecure.frostme;

import org.junit.Test;
import org.smssecure.smssecure.frostme.FrostMeAccount.Mode;

import java.util.Map;

import static org.junit.Assert.*;

public class FrostMeAccountTest {
  @Test
  public void phoneRegistrationRequiresSevenToFifteenDigits() {
    assertEquals("+15551234567", FrostMePhone.normalize("+1 (555) 123-4567"));
    assertEquals("5551234567", FrostMePhone.normalize("555-123-4567"));
    assertNull(FrostMePhone.normalize("123"));
    assertNull(FrostMePhone.normalize("No Stored Number"));
    assertTrue(FrostMePhone.same("+15551234567", "15551234567"));
    assertFalse(FrostMePhone.isRegistered(""));
  }

  @Test
  public void toggleAppearsOnlyWhenIdentityAndPhoneAreLinked() {
    FrostMeAccount empty = FrostMeAccount.empty();
    assertFalse(empty.toggleVisible());
    assertEquals(Mode.SMS, empty.effectiveMode());

    FrostMeAccount identityOnly = empty.withIdentity("alice.frost.me");
    assertTrue(identityOnly.hasIdentity());
    assertFalse(identityOnly.toggleVisible());
    assertEquals("alice@frost.me", identityOnly.identity());

    FrostMeAccount phoneOnly = empty.withPhone("+1 555 123 4567");
    assertTrue(phoneOnly.hasPhone());
    assertFalse(phoneOnly.toggleVisible());

    FrostMeAccount linked = identityOnly.withPhone("+15551234567").withMode(Mode.DATA);
    assertTrue(linked.isLinked());
    assertTrue(linked.toggleVisible());
    assertEquals(Mode.DATA, linked.effectiveMode());
    assertEquals(Mode.SMS, linked.withIdentity("").effectiveMode());
  }

  @Test
  public void persistenceRoundTripKeepsLinkModeAndPeers() {
    FrostMeAccount original = FrostMeAccount.empty()
        .withIdentity("alice@frost.me")
        .withPhone("+15551234567")
        .withPeer("555-000-1111", "bob.frost.me")
        .withMode(Mode.DATA);

    Map<String, String> stored = FrostMeStore.encode(original);
    FrostMeAccount restored = FrostMeStore.decode(stored);

    assertEquals("alice@frost.me", restored.identity());
    assertEquals("+15551234567", restored.phone());
    assertEquals(Mode.DATA, restored.effectiveMode());
    assertEquals("bob@frost.me", restored.peerJid("5550001111"));
    assertTrue(restored.toggleVisible());
  }

  @Test
  public void unlinkedPersistenceCannotKeepDataMode() {
    FrostMeAccount partial = FrostMeAccount.empty().withIdentity("alice@frost.me").withMode(Mode.DATA);
    FrostMeAccount restored = FrostMeStore.decode(FrostMeStore.encode(partial));
    assertFalse(restored.isLinked());
    assertEquals(Mode.SMS, restored.effectiveMode());
  }
}
