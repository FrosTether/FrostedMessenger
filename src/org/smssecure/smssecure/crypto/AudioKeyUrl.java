package org.smssecure.smssecure.crypto;

import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLDecoder;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves externally hosted audio-key locations. SoundCloud, Google Drive, and
 * any direct HTTPS audio URL can stand in for a Signal-style key server.
 */
public final class AudioKeyUrl {
  public enum Provider { DIRECT, GOOGLE_DRIVE, SOUNDCLOUD }

  public static final class Resolved {
    public final Provider provider;
    public final String original;
    public final String fetchUrl;
    public final String id;
    Resolved(Provider provider, String original, String fetchUrl, String id) {
      this.provider = provider;
      this.original = original;
      this.fetchUrl = fetchUrl;
      this.id = id;
    }
  }

  private static final Pattern DRIVE_FILE = Pattern.compile(
      "(?:drive\\.google\\.com/(?:file/d/|open\\?id=|uc\\?(?:export=download&)?id=)|docs\\.google\\.com/uc\\?(?:export=download&)?id=)([a-zA-Z0-9_-]{10,})");
  private static final Pattern DRIVE_ID = Pattern.compile("[?&]id=([a-zA-Z0-9_-]{10,})");
  private static final Pattern SOUNDCLOUD = Pattern.compile(
      "^(?:https?://)?(?:www\\.|m\\.)?(?:soundcloud\\.com|snd\\.sc)/.+", Pattern.CASE_INSENSITIVE);

  private AudioKeyUrl() {}

  public static Resolved resolve(String input) {
    if (input == null) throw new IllegalArgumentException("missing audio key URL");
    String raw = input.trim();
    if (raw.isEmpty()) throw new IllegalArgumentException("missing audio key URL");
    if (!raw.contains("://")) raw = "https://" + raw;

    URI uri;
    try {
      uri = URI.create(raw);
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException("invalid audio key URL");
    }
    String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.US);
    if (!"https".equals(scheme) && !"http".equals(scheme)) {
      throw new IllegalArgumentException("audio key URL must be http(s)");
    }
    String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.US);
    if (host.isEmpty()) throw new IllegalArgumentException("audio key URL has no host");

    if (isDrive(host)) {
      String id = driveId(raw);
      if (id == null) throw new IllegalArgumentException("Google Drive URL is missing a file id");
      return new Resolved(Provider.GOOGLE_DRIVE, input.trim(),
          "https://drive.google.com/uc?export=download&id=" + id, id);
    }
    if (isSoundCloud(host, raw)) {
      return new Resolved(Provider.SOUNDCLOUD, input.trim(), raw, raw);
    }
    return new Resolved(Provider.DIRECT, input.trim(), raw, raw);
  }

  public static boolean isSupported(String input) {
    try {
      resolve(input);
      return true;
    } catch (RuntimeException e) {
      return false;
    }
  }

  static String driveId(String raw) {
    Matcher m = DRIVE_FILE.matcher(raw);
    if (m.find()) return m.group(1);
    Matcher q = DRIVE_ID.matcher(raw);
    if (q.find() && raw.toLowerCase(Locale.US).contains("drive.google.com")) return q.group(1);
    return null;
  }

  private static boolean isDrive(String host) {
    return host.equals("drive.google.com") || host.equals("docs.google.com")
        || host.endsWith(".drive.google.com");
  }

  private static boolean isSoundCloud(String host, String raw) {
    if (host.equals("soundcloud.com") || host.equals("www.soundcloud.com")
        || host.equals("m.soundcloud.com") || host.equals("snd.sc")
        || host.equals("api.soundcloud.com") || host.endsWith(".soundcloud.com")) {
      return true;
    }
    return SOUNDCLOUD.matcher(raw).matches();
  }

  static String decode(String value) {
    try {
      return URLDecoder.decode(value, "UTF-8");
    } catch (UnsupportedEncodingException e) {
      return value;
    }
  }
}
