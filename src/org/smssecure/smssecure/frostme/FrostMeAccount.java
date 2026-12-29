package org.smssecure.smssecure.frostme;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Linked .frost.me identity, registered phone number, and Data vs SMS mode. */
public final class FrostMeAccount {
  public enum Mode { DATA, SMS }

  private final String identity;
  private final String phone;
  private final Mode mode;
  private final Map<String, String> peers;

  public FrostMeAccount(String identity, String phone, Mode mode, Map<String, String> peers) {
    this.identity = identity == null ? "" : identity;
    this.phone = phone == null ? "" : phone;
    this.mode = mode == null ? Mode.SMS : mode;
    this.peers = peers == null
        ? Collections.<String, String>emptyMap()
        : Collections.unmodifiableMap(new LinkedHashMap<String, String>(peers));
  }

  public static FrostMeAccount empty() {
    return new FrostMeAccount("", "", Mode.SMS, null);
  }

  public String identity() { return identity; }
  public String phone() { return phone; }
  public Mode mode() { return mode; }
  public Map<String, String> peers() { return peers; }

  public boolean hasIdentity() { return FrostMeIdentity.isFrostMe(identity); }
  public boolean hasPhone() { return FrostMePhone.isRegistered(phone); }
  public boolean isLinked() { return hasIdentity() && hasPhone(); }
  public boolean toggleVisible() { return isLinked(); }

  /** Unlinked accounts always stay on SMS/MMS. */
  public Mode effectiveMode() {
    return isLinked() ? mode : Mode.SMS;
  }

  public String peerJid(String recipient) {
    if (recipient == null) return null;
    String frost = FrostMeIdentity.normalize(recipient);
    if (frost != null) return frost;
    String phoneKey = FrostMePhone.normalize(recipient);
    if (phoneKey == null) return null;
    String mapped = peers.get(phoneKey);
    if (mapped != null) return FrostMeIdentity.normalize(mapped);
    for (Map.Entry<String, String> entry : peers.entrySet()) {
      if (FrostMePhone.same(entry.getKey(), phoneKey)) {
        return FrostMeIdentity.normalize(entry.getValue());
      }
    }
    return null;
  }

  public FrostMeAccount withIdentity(String value) {
    String normalized = FrostMeIdentity.normalize(value);
    return new FrostMeAccount(normalized == null ? "" : normalized, phone, mode, peers);
  }

  public FrostMeAccount withPhone(String value) {
    String normalized = FrostMePhone.normalize(value);
    return new FrostMeAccount(identity, normalized == null ? "" : normalized, mode, peers);
  }

  public FrostMeAccount withMode(Mode next) {
    Mode chosen = next == null ? Mode.SMS : next;
    if (!isLinked()) chosen = Mode.SMS;
    return new FrostMeAccount(identity, phone, chosen, peers);
  }

  public FrostMeAccount withPeer(String peerPhone, String peerIdentity) {
    String number = FrostMePhone.normalize(peerPhone);
    String jid = FrostMeIdentity.normalize(peerIdentity);
    if (number == null || jid == null) return this;
    Map<String, String> next = new LinkedHashMap<String, String>(peers);
    next.put(number, jid);
    return new FrostMeAccount(identity, phone, mode, next);
  }

  public FrostMeAccount cleared() {
    return empty();
  }
}
