/* Optional JNI bridge for a future libpurple + purple-facebook Android build.
 * This file is not compiled into the default APK. It documents the symbols
 * PurpleFacebookBridge expects and refuses to fake a Facebook session.
 */
#include <jni.h>
#include <stdio.h>

JNIEXPORT jstring JNICALL
Java_org_smssecure_smssecure_facebook_PurpleFacebookBridge_nativeStatus(JNIEnv *env, jclass cls) {
  (void)cls;
  return (*env)->NewStringUTF(env,
      "purple-facebook native bridge present. Link libpurple, GLib, json-glib, "
      "and purple-facebook, then implement Facebook login. This stub does not "
      "open a Facebook session.");
}

JNIEXPORT jboolean JNICALL
Java_org_smssecure_smssecure_facebook_PurpleFacebookBridge_nativeProtocolReady(JNIEnv *env, jclass cls) {
  (void)env;
  (void)cls;
  return JNI_FALSE;
}
