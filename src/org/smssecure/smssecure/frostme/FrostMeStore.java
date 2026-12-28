package org.smssecure.smssecure.frostme;

import android.content.Context;
import android.content.SharedPreferences;

import org.smssecure.smssecure.frostme.FrostMeAccount.Mode;
import org.smssecure.smssecure.util.SilencePreferences;

import java.util.LinkedHashMap;
import java.util.Map;

/** Persists the linked .frost.me account, phone registration, and transport mode. */
public final class FrostMeStore {
  public static final String PREFS = "frosted_frost_me";
  static final String KEY_IDENTITY = "identity";
  static final String KEY_PHONE = "phone";
  static final String KEY_MODE = "mode";
  static final String KEY_PEERS = "peers";
  static final String KEY_LAST_DATA = "last_data_note";

  private FrostMeStore() {}

  public static FrostMeAccount load(Context context) {
    return decode(snapshot(prefs(context)));
  }

  public static void save(Context context, FrostMeAccount account) {
    FrostMeAccount safe = account == null ? FrostMeAccount.empty() : account;
    Map<String, String> values = encode(safe);
    SharedPreferences.Editor editor = prefs(context).edit();
    editor.putString(KEY_IDENTITY, values.get(KEY_IDENTITY));
    editor.putString(KEY_PHONE, values.get(KEY_PHONE));
    editor.putString(KEY_MODE, values.get(KEY_MODE));
    editor.putString(KEY_PEERS, values.get(KEY_PEERS));
    editor.apply();
    if (safe.hasPhone()) SilencePreferences.setLocalNumber(context, safe.phone());
  }

  public static FrostMeAccount registerIdentity(Context context, String identity) {
    FrostMeAccount next = load(context).withIdentity(identity);
    if (!next.isLinked()) next = next.withMode(Mode.SMS);
    save(context, next);
    return next;
  }

  public static FrostMeAccount registerPhone(Context context, String phone) {
    FrostMeAccount next = load(context).withPhone(phone);
    if (!next.isLinked()) next = next.withMode(Mode.SMS);
    save(context, next);
    return next;
  }

  public static FrostMeAccount setMode(Context context, Mode mode) {
    FrostMeAccount next = load(context).withMode(mode);
    save(context, next);
    return next;
  }

  public static FrostMeAccount linkPeer(Context context, String phone, String identity) {
    FrostMeAccount next = load(context).withPeer(phone, identity);
    save(context, next);
    return next;
  }

  public static void rememberDataSend(Context context, String recipient, String body) {
    String note = "Data · frost.me · " + (body == null ? "" : body);
    prefs(context).edit().putString(KEY_LAST_DATA + ":" + recipientKey(recipient), note).apply();
  }

  public static String lastDataNote(Context context, String recipient) {
    return prefs(context).getString(KEY_LAST_DATA + ":" + recipientKey(recipient), null);
  }

  static Map<String, String> snapshot(SharedPreferences prefs) {
    Map<String, String> values = new LinkedHashMap<String, String>();
    values.put(KEY_IDENTITY, prefs.getString(KEY_IDENTITY, ""));
    values.put(KEY_PHONE, prefs.getString(KEY_PHONE, ""));
    values.put(KEY_MODE, prefs.getString(KEY_MODE, "sms"));
    values.put(KEY_PEERS, prefs.getString(KEY_PEERS, ""));
    return values;
  }

  public static Map<String, String> encode(FrostMeAccount account) {
    FrostMeAccount safe = account == null ? FrostMeAccount.empty() : account;
    Map<String, String> values = new LinkedHashMap<String, String>();
    values.put(KEY_IDENTITY, safe.identity());
    values.put(KEY_PHONE, safe.phone());
    values.put(KEY_MODE, FrostMeTransport.persistMode(safe.effectiveMode()));
    values.put(KEY_PEERS, encodePeers(safe.peers()));
    return values;
  }

  public static FrostMeAccount decode(Map<String, String> values) {
    if (values == null) return FrostMeAccount.empty();
    FrostMeAccount account = FrostMeAccount.empty()
        .withIdentity(values.get(KEY_IDENTITY))
        .withPhone(values.get(KEY_PHONE));
    account = decodePeers(account, values.get(KEY_PEERS));
    return account.withMode(FrostMeTransport.parseMode(values.get(KEY_MODE)));
  }

  static String encodePeers(Map<String, String> peers) {
    if (peers == null || peers.isEmpty()) return "";
    StringBuilder out = new StringBuilder();
    for (Map.Entry<String, String> entry : peers.entrySet()) {
      String phone = FrostMePhone.normalize(entry.getKey());
      String jid = FrostMeIdentity.normalize(entry.getValue());
      if (phone == null || jid == null) continue;
      if (out.length() > 0) out.append(';');
      out.append(phone).append('=').append(jid);
    }
    return out.toString();
  }

  static FrostMeAccount decodePeers(FrostMeAccount account, String raw) {
    FrostMeAccount next = account == null ? FrostMeAccount.empty() : account;
    if (raw == null || raw.trim().isEmpty()) return next;
    String[] parts = raw.split(";");
    for (String part : parts) {
      int eq = part.indexOf('=');
      if (eq <= 0 || eq == part.length() - 1) continue;
      next = next.withPeer(part.substring(0, eq), part.substring(eq + 1));
    }
    return next;
  }

  private static SharedPreferences prefs(Context context) {
    return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
  }

  private static String recipientKey(String recipient) {
    String jid = FrostMeIdentity.normalize(recipient);
    if (jid != null) return jid;
    String phone = FrostMePhone.normalize(recipient);
    return phone == null ? String.valueOf(recipient) : phone;
  }
}
