package org.smssecure.smssecure.frostme;

/** Phone-number registration helpers for linking a .frost.me identity. */
public final class FrostMePhone {
  private FrostMePhone() {}

  public static boolean isRegistered(String value) {
    return normalize(value) != null;
  }

  /**
   * Keep a leading {@code +} and digits only. Requires 7–15 digits so short
   * codes and incomplete entries are rejected.
   */
  public static String normalize(String value) {
    if (value == null) return null;
    String raw = value.trim();
    if (raw.isEmpty()) return null;
    if ("No Stored Number".equals(raw)) return null;
    boolean plus = raw.charAt(0) == '+';
    StringBuilder digits = new StringBuilder(raw.length());
    for (int i = 0; i < raw.length(); i++) {
      char c = raw.charAt(i);
      if (c >= '0' && c <= '9') digits.append(c);
    }
    if (digits.length() < 7 || digits.length() > 15) return null;
    return plus ? "+" + digits : digits.toString();
  }

  public static boolean same(String left, String right) {
    String a = normalize(left);
    String b = normalize(right);
    if (a == null || b == null) return false;
    if (a.equals(b)) return true;
    String da = a.charAt(0) == '+' ? a.substring(1) : a;
    String db = b.charAt(0) == '+' ? b.substring(1) : b;
    return da.equals(db);
  }
}
