package org.smssecure.smssecure.frostme;

import org.smssecure.smssecure.frostme.FrostMeAccount.Mode;

/** Chooses Data (.frost.me XMPP) or SMS/MMS and labels the active transport. */
public final class FrostMeTransport {
  private FrostMeTransport() {}

  public static Mode select(FrostMeAccount account, String recipient) {
    if (account == null || !account.isLinked()) return Mode.SMS;
    if (FrostMeIdentity.isFrostMe(recipient)) return Mode.DATA;
    return account.effectiveMode();
  }

  public static boolean usesData(FrostMeAccount account, String recipient) {
    return select(account, recipient) == Mode.DATA;
  }

  public static String destinationJid(FrostMeAccount account, String recipient) {
    if (!usesData(account, recipient)) return null;
    if (account == null) return FrostMeIdentity.normalize(recipient);
    String mapped = account.peerJid(recipient);
    if (mapped != null) return mapped;
    return FrostMeIdentity.normalize(recipient);
  }

  public static String statusNote(Mode mode, boolean mms) {
    if (mode == Mode.DATA) return "Data · frost.me";
    return mms ? "MMS" : "SMS";
  }

  public static String threadNote(FrostMeAccount account, String recipient, boolean mms) {
    return statusNote(select(account, recipient), mms);
  }

  public static String incomingNote(String fromAddress, boolean mms) {
    if (FrostMeIdentity.isFrostMe(fromAddress)) return statusNote(Mode.DATA, false);
    return statusNote(Mode.SMS, mms);
  }

  public static String composeHint(Mode mode, boolean mms) {
    if (mode == Mode.DATA) return "Send via Data · frost.me";
    return mms ? "Send encrypted MMS" : "Send encrypted SMS";
  }

  public static Mode parseMode(String value) {
    if (value != null && "data".equalsIgnoreCase(value.trim())) return Mode.DATA;
    return Mode.SMS;
  }

  public static String persistMode(Mode mode) {
    return mode == Mode.DATA ? "data" : "sms";
  }
}
