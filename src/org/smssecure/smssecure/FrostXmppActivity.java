package org.smssecure.smssecure;

import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.support.annotation.NonNull;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.smssecure.smssecure.crypto.MasterSecret;
import org.smssecure.smssecure.frostme.FrostMeAccount;
import org.smssecure.smssecure.frostme.FrostMeIdentity;
import org.smssecure.smssecure.frostme.FrostMeStore;
import org.smssecure.smssecure.frostme.FrostMeTransport;
import org.smssecure.smssecure.frostme.FrostMeAccount.Mode;

import java.io.ByteArrayInputStream;
import java.io.IOException;

/** Hosts Converse.js so Phone threads can send over .frost.me Data (XMPP). */
public class FrostXmppActivity extends PassphraseRequiredActionBarActivity {
  public static final String EXTRA_TO = "frost_to";
  public static final String EXTRA_BODY = "frost_body";
  public static final String EXTRA_ROOMS = "frost_rooms";

  private static final String HOST = "appassets.androidplatform.net";
  private WebView web;

  @Override
  protected void onCreate(Bundle icicle, @NonNull MasterSecret masterSecret) {
    getSupportActionBar().setDisplayHomeAsUpEnabled(true);
    getSupportActionBar().setTitle("Data · frost.me");

    FrostMeAccount account = FrostMeStore.load(this);
    String to = FrostMeIdentity.normalize(getIntent().getStringExtra(EXTRA_TO));
    String body = getIntent().getStringExtra(EXTRA_BODY);
    boolean rooms = getIntent().getBooleanExtra(EXTRA_ROOMS, false);

    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(0xff090909);

    TextView status = new TextView(this);
    status.setTextColor(0xffffcc1a);
    status.setPadding(dp(16), dp(10), dp(16), dp(10));
    status.setBackgroundColor(0xff131312);
    String note = FrostMeTransport.statusNote(Mode.DATA, false);
    if (account.hasIdentity()) note += " · " + FrostMeIdentity.display(account.identity());
    if (to != null) note += " → " + FrostMeIdentity.display(to);
    status.setText(note + "  ·  XMPP over internet data");
    root.addView(status, new LinearLayout.LayoutParams(-1, -2));

    if (Build.VERSION.SDK_INT < 28) {
      Toast.makeText(this, "Online chat requires Android 9 or newer.", Toast.LENGTH_LONG).show();
      setContentView(root);
      return;
    }

    web = new WebView(this);
    WebSettings settings = web.getSettings();
    settings.setAllowFileAccess(false);
    settings.setAllowContentAccess(false);
    settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    settings.setDomStorageEnabled(true);
    settings.setJavaScriptEnabled(true);
    web.setWebViewClient(new WebViewClient() {
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, String url) {
        return resource(url);
      }
      @Override public boolean shouldOverrideUrlLoading(WebView v, String url) { return true; }
    });
    root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
    setContentView(root);

    StringBuilder url = new StringBuilder("https://").append(HOST).append("/index.html?");
    url.append("mode=data");
    if (account.hasIdentity()) url.append("&jid=").append(Uri.encode(account.identity()));
    if (to != null) url.append("&to=").append(Uri.encode(to));
    if (body != null && body.length() > 0) url.append("&body=").append(Uri.encode(body));
    if (rooms) url.append("&rooms=1");
    web.loadUrl(url.toString());
  }

  @Override
  public boolean onSupportNavigateUp() {
    finish();
    return true;
  }

  @Override
  protected void onDestroy() {
    if (web != null) {
      web.stopLoading();
      web.destroy();
      web = null;
    }
    super.onDestroy();
  }

  private int dp(int n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  private WebResourceResponse resource(String url) {
    Uri uri = Uri.parse(url);
    if (!HOST.equals(uri.getHost())) {
      return "https".equals(uri.getScheme()) ? null : empty();
    }
    String path = uri.getPath();
    if (path == null || !path.matches("/[a-zA-Z0-9_./-]+") || path.contains("..")) return empty();
    String type = path.endsWith(".js") ? "application/javascript" : path.endsWith(".css") ? "text/css" :
        path.endsWith(".wasm") ? "application/wasm" : path.endsWith(".json") ? "application/json" :
        path.endsWith(".html") ? "text/html" : path.endsWith(".ttf") ? "font/ttf" : "image/png";
    try {
      return new WebResourceResponse(type, null, getAssets().open("frosted" + path));
    } catch (IOException e) {
      return empty();
    }
  }

  private WebResourceResponse empty() {
    return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
  }
}
