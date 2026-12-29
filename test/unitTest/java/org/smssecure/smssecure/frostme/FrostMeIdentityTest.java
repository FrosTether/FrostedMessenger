package org.smssecure.smssecure.frostme;

import org.junit.Test;

import static org.junit.Assert.*;

public class FrostMeIdentityTest {
  @Test
  public void detectsCardNamesAndXmppJids() {
    assertTrue(FrostMeIdentity.isFrostMe("alice.frost.me"));
    assertTrue(FrostMeIdentity.isFrostMe("Alice.Frost.me"));
    assertTrue(FrostMeIdentity.isFrostMe("alice@frost.me"));
    assertTrue(FrostMeIdentity.isFrostMe("alice@chat.frost.me"));
    assertTrue(FrostMeIdentity.isFrostMe("xmpp:alice@frost.me"));
    assertTrue(FrostMeIdentity.isFrostMe("alice@frost.me/phone"));
    assertFalse(FrostMeIdentity.isFrostMe("alice@example.com"));
    assertFalse(FrostMeIdentity.isFrostMe("+15551234567"));
    assertFalse(FrostMeIdentity.isFrostMe("frost.me"));
    assertFalse(FrostMeIdentity.isFrostMe("not frost.me"));
    assertFalse(FrostMeIdentity.isFrostMe(null));
  }

  @Test
  public void normalizesToBareJid() {
    assertEquals("alice@frost.me", FrostMeIdentity.normalize("alice.frost.me"));
    assertEquals("alice@frost.me", FrostMeIdentity.normalize("  Alice@Frost.me/resource "));
    assertEquals("alice@frost.me", FrostMeIdentity.normalize("xmpp:alice@frost.me?message"));
    assertEquals("bob@chat.frost.me", FrostMeIdentity.normalize("bob@chat.frost.me"));
    assertNull(FrostMeIdentity.normalize("alice@evilfrost.me"));
    assertNull(FrostMeIdentity.normalize("alice@frost.me.example"));
  }

  @Test
  public void displayUsesPublicCardNameWhenPossible() {
    assertEquals("alice.frost.me", FrostMeIdentity.display("alice@frost.me"));
    assertEquals("bob@chat.frost.me", FrostMeIdentity.display("bob@chat.frost.me"));
    assertEquals("frost.me", FrostMeIdentity.domainOf("alice.frost.me"));
    assertEquals("chat.frost.me", FrostMeIdentity.domainOf("bob@chat.frost.me"));
  }
}
