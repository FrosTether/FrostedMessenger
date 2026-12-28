package org.smssecure.smssecure.crypto;

import android.content.Context;
import android.util.Log;

import java.security.MessageDigest;

/**
 * Tries the existing Frosted HTTPS key server first, then any configured
 * SoundCloud / Drive / direct audio URL for the same 16-byte reference.
 */
public final class FrostedAudioKeyRelay implements PqRelay {
  private static final String TAG = "FrostedAudioKeyRelay";
  private final Context context;
  private final FrostedKeyRelay server = new FrostedKeyRelay();
  private final String peer;

  public FrostedAudioKeyRelay(Context context) {
    this(context, null);
  }

  public FrostedAudioKeyRelay(Context context, String peer) {
    this.context = context.getApplicationContext();
    this.peer = peer;
  }

  @Override
  public byte[] upload(byte[] blob) {
    byte[] reference = server.upload(blob);
    try {
      byte[] wav = AudioKeyDirectory.encodeBundle(blob);
      context.openFileOutput(cacheName(FrostedKeyRelay.referenceOf(blob)), 0).write(wav);
    } catch (Exception e) {
      Log.w(TAG, "Could not cache local audio key WAV", e);
    }
    return reference;
  }

  @Override
  public byte[] fetch(byte[] reference) {
    byte[] blob = server.fetch(reference);
    if (blob != null) return blob;
    if (peer != null) {
      blob = AudioKeyDirectory.fetchPeerBlob(context, peer, reference);
      if (blob != null) return blob;
    }
    String own = AudioKeyDirectory.ownUrl(context);
    if (own != null && !own.isEmpty()) {
      try {
        blob = AudioKeyDirectory.fetchBlob(own, reference);
        if (blob != null && MessageDigest.isEqual(FrostedKeyRelay.referenceOf(blob), reference)) {
          return blob;
        }
      } catch (Exception e) {
        Log.w(TAG, "Own hosted audio key fetch failed", e);
      }
    }
    return null;
  }

  public static String cacheName(byte[] reference) {
    StringBuilder sb = new StringBuilder("frosted-key-");
    for (byte b : reference) sb.append(String.format("%02x", b & 0xff));
    return sb.append(".wav").toString();
  }
}
