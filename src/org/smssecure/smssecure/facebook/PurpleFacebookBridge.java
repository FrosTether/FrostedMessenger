package org.smssecure.smssecure.facebook;

/**
 * Optional native bridge for libpurple + purple-facebook.
 * The APK does not bundle libpurple. If a device build later provides
 * libpurplefacebook.so, this class reports that the library loaded.
 * It never pretends that Facebook login or E2EE succeeded.
 */
public final class PurpleFacebookBridge {
  public static final class Status {
    public final boolean nativeLoaded;
    public final boolean protocolReady;
    public final String summary;
    public final String detail;
    Status(boolean nativeLoaded, boolean protocolReady, String summary, String detail) {
      this.nativeLoaded = nativeLoaded;
      this.protocolReady = protocolReady;
      this.summary = summary;
      this.detail = detail;
    }
  }

  private static Boolean loaded;

  private PurpleFacebookBridge() {}

  public static synchronized boolean loadNative() {
    if (loaded != null) return loaded;
    try {
      System.loadLibrary("purplefacebook");
      loaded = true;
    } catch (UnsatisfiedLinkError e) {
      loaded = false;
    }
    return loaded;
  }

  public static Status status() {
    boolean nativeLoaded = loadNative();
    if (!nativeLoaded) {
      return new Status(false, false,
          "native library not bundled",
          "purple-facebook is a libpurple C plugin (GPL-2.0). A real Android integration needs libpurple, GLib, and the Facebook protocol plugin built with the NDK. Those native libraries are not in this APK.\n\n"
              + "Upstream purple-facebook has also been unable to complete Facebook login since Meta changed Messenger login and encryption in February 2025 (thrift/login failures). Live Facebook E2EE is therefore not available here.\n\n"
              + "What is wired: this status check, the Meta tab entry points, and native/purple_facebook_bridge.c for a future NDK build. Messenger web and a trusted XMPP gateway remain the working Meta paths.");
    }
    try {
      String nativeStatus = nativeStatus();
      boolean ready = nativeProtocolReady();
      return new Status(true, ready, ready ? "native protocol ready" : "native library loaded, protocol not ready",
          nativeStatus);
    } catch (UnsatisfiedLinkError e) {
      return new Status(true, false, "native library loaded without protocol symbols",
          "libpurplefacebook.so loaded, but the purple-facebook protocol entry points are missing.");
    }
  }

  private static native String nativeStatus();
  private static native boolean nativeProtocolReady();
}
