package org.smssecure.smssecure.frostme;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Detects and normalizes .frost.me XMPP identities.
 * Accepts public card names ({@code alice.frost.me}), bare JIDs
 * ({@code alice@frost.me}), subdomain JIDs, and {@code xmpp:} URIs.
 */
public final class FrostMeIdentity {
  public static final String DOMAIN = "frost.me";

  private static final Pattern CARD =
      Pattern.compile("[a-z0-9](?:[a-z0-9-]{0,30}[a-z0-9])?\\.frost\\.me");
  private static final Pattern LOCAL =
      Pattern.compile("[a-z0-9._+=-]{1,128}");
  private static final Pattern HOST =
      Pattern.compile("(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)*frost\\.me");

  private FrostMeIdentity() {}

  public static boolean isFrostMe(String value) {
    return normalize(value) != null;
  }

  /**
   * @return a bare lowercase JID such as {@code alice@frost.me}, or {@code null}
   *         when the value is not a .frost.me identity.
   */
  public static String normalize(String value) {
    if (value == null) return null;
    String raw = value.trim();
    if (raw.isEmpty()) return null;
    if (raw.regionMatches(true, 0, "xmpp:", 0, 5)) raw = raw.substring(5).trim();
    int query = raw.indexOf('?');
    if (query >= 0) raw = raw.substring(0, query);
    raw = raw.toLowerCase(Locale.US);
    if (raw.isEmpty()) return null;

    int slash = raw.indexOf('/');
    if (slash >= 0) raw = raw.substring(0, slash);
    if (raw.isEmpty()) return null;

    int at = raw.indexOf('@');
    if (at < 0) {
      if (!CARD.matcher(raw).matches()) return null;
      String local = raw.substring(0, raw.length() - ".frost.me".length());
      return local + "@" + DOMAIN;
    }
    if (raw.indexOf('@', at + 1) >= 0) return null;
    String local = raw.substring(0, at);
    String host = raw.substring(at + 1);
    if (!LOCAL.matcher(local).matches() || !HOST.matcher(host).matches()) return null;
    if (local.startsWith(".") || local.endsWith(".") || local.contains("..")) return null;
    return local + "@" + host;
  }

  /** Public card name for {@code alice@frost.me}, otherwise the bare JID. */
  public static String display(String value) {
    String jid = normalize(value);
    if (jid == null) return null;
    int at = jid.indexOf('@');
    String local = jid.substring(0, at);
    String host = jid.substring(at + 1);
    if (DOMAIN.equals(host) && CARD.matcher(local + ".frost.me").matches()) {
      return local + ".frost.me";
    }
    return jid;
  }

  public static String domainOf(String value) {
    String jid = normalize(value);
    if (jid == null) return null;
    return jid.substring(jid.indexOf('@') + 1);
  }
}
