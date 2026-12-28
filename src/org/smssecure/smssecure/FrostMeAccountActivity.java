package org.smssecure.smssecure;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.support.annotation.NonNull;
import android.support.v7.app.AlertDialog;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.smssecure.smssecure.crypto.MasterSecret;
import org.smssecure.smssecure.frostme.FrostMeAccount;
import org.smssecure.smssecure.frostme.FrostMeAccount.Mode;
import org.smssecure.smssecure.frostme.FrostMeIdentity;
import org.smssecure.smssecure.frostme.FrostMePhone;
import org.smssecure.smssecure.frostme.FrostMeStore;
import org.smssecure.smssecure.frostme.FrostMeTransport;
import org.smssecure.smssecure.util.TelephonyUtil;

/** Account and transport settings for a .frost.me identity linked to a phone number. */
public class FrostMeAccountActivity extends PassphraseRequiredActionBarActivity {
  private static final int GOLD = 0xffffcc1a, GOLD2 = 0xffffce2d, BG = 0xff090909, CARD = 0xff131312, LINE = 0xff514321;
  private LinearLayout box;

  @Override
  protected void onCreate(Bundle icicle, @NonNull MasterSecret masterSecret) {
    getSupportActionBar().setDisplayHomeAsUpEnabled(true);
    getSupportActionBar().setTitle("Account & transport");

    ScrollView scroll = new ScrollView(this);
    scroll.setBackgroundColor(BG);
    box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(16), dp(12), dp(16), dp(16));
    scroll.addView(box);
    setContentView(scroll);
  }

  @Override
  protected void onResume() {
    super.onResume();
    render();
  }

  @Override
  public boolean onSupportNavigateUp() {
    finish();
    return true;
  }

  private void render() {
    box.removeAllViews();
    FrostMeAccount account = FrostMeStore.load(this);

    TextView brand = label("Frosted Messenger");
    brand.setTypeface(Typeface.SERIF, Typeface.BOLD);
    brand.setTextColor(GOLD);
    brand.setTextSize(20);
    box.addView(brand);

    box.addView(label("A .frost.me name is an XMPP identity. Link it with the phone number you register here, then choose Data or SMS."));

    box.addView(statusCard(account));

    action("Register .frost.me identity", v -> promptIdentity(account));
    action("Register phone number", v -> promptPhone(account));
    action("Link a contact’s .frost.me address", v -> promptPeer());

    if (account.toggleVisible()) {
      box.addView(label("Transport"));
      LinearLayout toggle = new LinearLayout(this);
      toggle.setOrientation(LinearLayout.HORIZONTAL);
      TextView data = modeChip("Data", account.effectiveMode() == Mode.DATA);
      TextView sms = modeChip("SMS", account.effectiveMode() == Mode.SMS);
      data.setOnClickListener(v -> setMode(Mode.DATA));
      sms.setOnClickListener(v -> setMode(Mode.SMS));
      LinearLayout.LayoutParams chip = new LinearLayout.LayoutParams(0, dp(48), 1);
      chip.setMargins(0, dp(8), dp(8), 0);
      toggle.addView(data, chip);
      LinearLayout.LayoutParams chip2 = new LinearLayout.LayoutParams(0, dp(48), 1);
      chip2.setMargins(dp(8), dp(8), 0, 0);
      toggle.addView(sms, chip2);
      box.addView(toggle);
      box.addView(label(account.effectiveMode() == Mode.DATA
          ? "Data sends 1:1 text over your .frost.me XMPP account using internet data."
          : "SMS sends encrypted SMS/MMS over the carrier network."));
    } else {
      box.addView(label("Register both a .frost.me identity and a phone number to unlock the Data vs SMS toggle."));
    }

    if (account.hasIdentity()) {
      action("Open XMPP chat as " + FrostMeIdentity.display(account.identity()), v -> {
        Intent intent = new Intent(this, FrostXmppActivity.class);
        startActivity(intent);
      });
    }
  }

  private TextView statusCard(FrostMeAccount account) {
    String identity = account.hasIdentity() ? FrostMeIdentity.display(account.identity()) : "Not registered";
    String phone = account.hasPhone() ? account.phone() : "Not registered";
    String mode = FrostMeTransport.statusNote(account.effectiveMode(), false);
    TextView card = label(".frost.me identity: " + identity
        + "\nPhone number: " + phone
        + "\nActive transport: " + mode
        + (account.isLinked() ? "\nLinked. Data uses XMPP; SMS uses the carrier." : "\nLink both to switch transports."));
    card.setBackground(round(CARD, LINE, 18));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.topMargin = dp(12);
    card.setLayoutParams(lp);
    return card;
  }

  private void promptIdentity(FrostMeAccount account) {
    EditText field = field(account.hasIdentity() ? account.identity() : "", "alice@frost.me or alice.frost.me");
    new AlertDialog.Builder(this)
        .setTitle("Register .frost.me identity")
        .setMessage("Enter your XMPP address or public .frost.me name. This is stored on this device.")
        .setView(field)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton("Save", (d, w) -> {
          String normalized = FrostMeIdentity.normalize(field.getText().toString());
          if (normalized == null) {
            toast("Enter a .frost.me name or user@frost.me XMPP address.");
            return;
          }
          FrostMeStore.registerIdentity(this, normalized);
          render();
        }).show();
  }

  private void promptPhone(FrostMeAccount account) {
    String preset = account.hasPhone() ? account.phone() : "";
    if (preset.isEmpty()) {
      try {
        String line = TelephonyUtil.getPhoneNumber(this);
        if (FrostMePhone.isRegistered(line)) preset = FrostMePhone.normalize(line);
      } catch (Exception ignored) {}
    }
    EditText field = field(preset, "+15551234567");
    new AlertDialog.Builder(this)
        .setTitle("Register phone number")
        .setMessage("This number is linked with your .frost.me identity so you can choose Data or SMS.")
        .setView(field)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton("Save", (d, w) -> {
          String normalized = FrostMePhone.normalize(field.getText().toString());
          if (normalized == null) {
            toast("Enter a phone number with 7 to 15 digits.");
            return;
          }
          FrostMeStore.registerPhone(this, normalized);
          render();
        }).show();
  }

  private void promptPeer() {
    LinearLayout form = new LinearLayout(this);
    form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(dp(8), dp(8), dp(8), dp(8));
    EditText phone = field("", "Contact phone number");
    EditText identity = field("", "contact@frost.me");
    form.addView(phone);
    form.addView(identity);
    new AlertDialog.Builder(this)
        .setTitle("Link contact to .frost.me")
        .setMessage("Data mode uses this mapping when you message their phone number.")
        .setView(form)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton("Save", (d, w) -> {
          if (!FrostMePhone.isRegistered(phone.getText().toString())
              || !FrostMeIdentity.isFrostMe(identity.getText().toString())) {
            toast("Enter a phone number and a .frost.me XMPP address.");
            return;
          }
          FrostMeStore.linkPeer(this, phone.getText().toString(), identity.getText().toString());
          toast("Contact linked for Data · frost.me.");
        }).show();
  }

  private void setMode(Mode mode) {
    FrostMeAccount account = FrostMeStore.setMode(this, mode);
    toast(account.effectiveMode() == Mode.DATA ? "Using Data · frost.me" : "Using SMS");
    render();
  }

  private EditText field(String value, String hint) {
    EditText field = new EditText(this);
    field.setSingleLine(true);
    field.setHint(hint);
    field.setText(value);
    field.setTextColor(0xfffaf4df);
    field.setHintTextColor(0xffb9ae8d);
    return field;
  }

  private TextView modeChip(String title, boolean on) {
    TextView t = label(title);
    t.setGravity(Gravity.CENTER);
    t.setTypeface(Typeface.DEFAULT_BOLD);
    t.setTextColor(on ? Color.BLACK : 0xffeee6d3);
    t.setBackground(round(on ? GOLD : CARD, on ? GOLD : LINE, 22));
    return t;
  }

  private void action(String title, android.view.View.OnClickListener listener) {
    TextView t = label(title);
    t.setTextColor(GOLD);
    t.setMinHeight(dp(52));
    t.setOnClickListener(listener);
    t.setBackground(round(CARD, LINE, 18));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.topMargin = dp(8);
    box.addView(t, lp);
  }

  private TextView label(String s) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(16);
    t.setTextColor(0xfff2efe6);
    t.setPadding(dp(16), dp(12), dp(16), dp(12));
    return t;
  }

  private GradientDrawable round(int fill, int stroke, int radius) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(fill);
    d.setCornerRadius(dp(radius));
    d.setStroke(dp(1), stroke);
    return d;
  }

  private int dp(int n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  private void toast(String s) {
    Toast.makeText(this, s, Toast.LENGTH_LONG).show();
  }
}
