package org.smssecure.smssecure.crypto;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Locale;

/**
 * LibreSignal-style directory backed by externally hosted audio files.
 * Public key / prekey blobs are stored as Frosted WAV ciphers on SoundCloud,
 * Google Drive, or any direct host, then fetched and hash-checked locally.
 */
public final class AudioKeyDirectory {
  private static final String TAG = "AudioKeyDirectory";
  private static final String PREFS = "frosted_audio_keys";
  private static final int MAX_BYTES = 2 * 1024 * 1024;

  private AudioKeyDirectory() {}

  public static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences(PREFS, 0);
  }

  public static void setOwnUrl(Context c, String url) {
    if (url == null || url.trim().isEmpty()) {
      prefs(c).edit().remove("own").apply();
      return;
    }
    AudioKeyUrl.resolve(url);
    prefs(c).edit().putString("own", url.trim()).apply();
  }

  public static String ownUrl(Context c) {
    return prefs(c).getString("own", "");
  }

  public static void setPeerUrl(Context c, String peer, String url) {
    if (peer == null) return;
    if (url == null || url.trim().isEmpty()) {
      prefs(c).edit().remove("peer:" + peer).apply();
      return;
    }
    AudioKeyUrl.resolve(url);
    prefs(c).edit().putString("peer:" + peer, url.trim()).apply();
  }

  public static String peerUrl(Context c, String peer) {
    return prefs(c).getString("peer:" + peer, "");
  }

  public static byte[] encodeBundle(byte[] blob) {
    return AudioCipher.encode(AudioCipher.KIND_BUNDLE, blob);
  }

  public static byte[] fetchWav(String url) {
    AudioKeyUrl.Resolved resolved = AudioKeyUrl.resolve(url);
    byte[] body = download(resolved.fetchUrl);
    if (resolved.provider == AudioKeyUrl.Provider.GOOGLE_DRIVE && looksLikeHtml(body)) {
      String confirm = confirmToken(body);
      if (confirm != null) {
        body = download(resolved.fetchUrl + "&confirm=" + confirm);
      }
    }
    if (resolved.provider == AudioKeyUrl.Provider.SOUNDCLOUD && looksLikeHtml(body)) {
      throw new IllegalArgumentException(
          "SoundCloud returned a web page. Host the original Frosted WAV as a downloadable file, or use Drive/direct URL.");
    }
    if (looksLikeHtml(body)) {
      throw new IllegalArgumentException("Host returned HTML instead of the original WAV.");
    }
    return body;
  }

  public static AudioCipher.Record fetchRecord(String url) {
    return AudioCipher.decode(fetchWav(url));
  }

  public static byte[] fetchBlob(String url, byte[] expectedReference) {
    AudioCipher.Record record = fetchRecord(url);
    if (expectedReference != null
        && !MessageDigest.isEqual(FrostedKeyRelay.referenceOf(record.payload), expectedReference)) {
      throw new IllegalArgumentException("hosted audio key does not match its reference");
    }
    return record.payload;
  }

  public static byte[] fetchPeerBlob(Context c, String peer, byte[] expectedReference) {
    String url = peerUrl(c, peer);
    if (url == null || url.isEmpty()) url = ownUrl(c);
    if (url == null || url.isEmpty()) return null;
    try {
      return fetchBlob(url, expectedReference);
    } catch (Exception e) {
      Log.w(TAG, "Audio key fetch failed", e);
      return null;
    }
  }

  private static byte[] download(String url) {
    HttpURLConnection connection = null;
    try {
      connection = (HttpURLConnection) new URL(url).openConnection();
      connection.setInstanceFollowRedirects(true);
      connection.setConnectTimeout(10000);
      connection.setReadTimeout(15000);
      connection.setRequestProperty("User-Agent", "FrostedMessenger/1.0");
      int code = connection.getResponseCode();
      if (code / 100 != 2) throw new IllegalArgumentException("audio host HTTP " + code);
      InputStream in = connection.getInputStream();
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buf = new byte[4096];
      int n;
      while ((n = in.read(buf)) != -1) {
        out.write(buf, 0, n);
        if (out.size() > MAX_BYTES) throw new IllegalArgumentException("hosted audio key is too large");
      }
      return out.toByteArray();
    } catch (IllegalArgumentException e) {
      throw e;
    } catch (Exception e) {
      throw new IllegalArgumentException("could not fetch hosted audio key", e);
    } finally {
      if (connection != null) connection.disconnect();
    }
  }

  private static boolean looksLikeHtml(byte[] body) {
    if (body == null || body.length < 15) return false;
    String head = new String(Arrays.copyOf(body, Math.min(body.length, 64))).toLowerCase(Locale.US);
    return head.contains("<html") || head.contains("<!doctype");
  }

  private static String confirmToken(byte[] html) {
    String text = new String(html);
    int i = text.indexOf("confirm=");
    if (i < 0) return null;
    int start = i + 8;
    int end = start;
    while (end < text.length()) {
      char ch = text.charAt(end);
      if (!Character.isLetterOrDigit(ch) && ch != '_' && ch != '-') break;
      end++;
    }
    return end > start ? text.substring(start, end) : null;
  }
}
