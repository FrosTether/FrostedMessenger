# Facebook Purple (`purple-facebook`)

## What was investigated

[dequis/purple-facebook](https://github.com/dequis/purple-facebook) is a
libpurple plugin written in C. It is not an Android library. Using it on
Android requires:

- libpurple
- GLib / json-glib and the rest of the Pidgin native stack
- an NDK build of those libraries for each ABI
- a JNI bridge into the Messenger UI

This repository adds that bridge shape without faking a login:

- `src/org/smssecure/smssecure/facebook/PurpleFacebookBridge.java`
- `native/purple_facebook_bridge.c`
- Meta tab status and a Check Facebook Purple action

The default Gradle APK does **not** compile or ship `libpurplefacebook.so`.
`PurpleFacebookBridge.status()` therefore reports that the native library is
not bundled.

## What still blocks live Facebook Messenger

1. **Native toolchain.** libpurple is a desktop C stack. Shipping it inside
   this Silence-based APK is a separate NDK project, not a Java dependency.
2. **Upstream protocol breakage.** purple-facebook login has been failing
   since Meta changed Messenger login and encryption in February 2025
   (`Failed to read thrift`). The plugin has no complete fix in tree.
3. **E2EE.** purple-facebook never provided a complete Facebook end-to-end
   encrypted Messenger client comparable to Meta's current Secret
   Conversations / Lightspeed stack.

## What works today

- Meta tab opens Messenger on the web or in the browser
- A configured XMPP gateway contact can still be opened
- The bridge reports real native availability and does not claim a session

Live Facebook login, contact sync, and E2EE still need an NDK libpurple
build, a working upstream protocol, and on-device testing with a real
Facebook account.
