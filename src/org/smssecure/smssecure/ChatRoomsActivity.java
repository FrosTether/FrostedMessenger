package org.smssecure.smssecure;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.support.annotation.NonNull;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.smssecure.smssecure.crypto.MasterSecret;
import org.smssecure.smssecure.database.ChatRoomStore;
import org.smssecure.smssecure.database.DatabaseFactory;
import org.smssecure.smssecure.database.ThreadDatabase;
import org.smssecure.smssecure.recipients.RecipientFactory;
import org.smssecure.smssecure.recipients.Recipients;

import java.util.List;

/** Browse, join, and open Frosted chat rooms beside 1:1 SMS threads. */
public class ChatRoomsActivity extends PassphraseRequiredActionBarActivity {
  private MasterSecret masterSecret;
  private LinearLayout list;

  @Override
  protected void onCreate(Bundle icicle, @NonNull MasterSecret masterSecret) {
    this.masterSecret = masterSecret;
    getSupportActionBar().setTitle("Chat rooms");
    getSupportActionBar().setDisplayHomeAsUpEnabled(true);

    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(0xff090909);
    root.setPadding(dp(16), dp(12), dp(16), dp(16));

    TextView intro = label("Rooms sit next to 1:1 threads. SMS rooms open the existing group conversation. XMPP rooms open after you sign in on the XMPP tab.");
    root.addView(intro);

    TextView create = button("New SMS chat room");
    create.setOnClickListener(v -> startActivity(new Intent(this, GroupCreateActivity.class)));
    root.addView(create);

    TextView join = button("Join or save a room");
    join.setOnClickListener(v -> promptJoin());
    root.addView(join);

    ScrollView scroll = new ScrollView(this);
    list = new LinearLayout(this);
    list.setOrientation(LinearLayout.VERTICAL);
    scroll.addView(list);
    root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    setContentView(root);
  }

  @Override
  protected void onResume() {
    super.onResume();
    refresh();
  }

  private void refresh() {
    list.removeAllViews();
    List<ChatRoomStore.Room> rooms = ChatRoomStore.list(this);
    if (rooms.isEmpty()) {
      list.addView(label("No saved rooms yet. Create an SMS group or save an XMPP room address."));
      return;
    }
    for (final ChatRoomStore.Room room : rooms) {
      TextView row = button(room.name + "\n" + room.kind + " · " + room.address);
      row.setOnClickListener(v -> open(room));
      list.addView(row);
    }
  }

  private void promptJoin() {
    final EditText name = new EditText(this); name.setHint("Room name");
    final EditText address = new EditText(this); address.setHint("phone numbers or xmpp room JID");
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.addView(name); box.addView(address);
    new android.support.v7.app.AlertDialog.Builder(this)
      .setTitle("Save chat room")
      .setView(box)
      .setNegativeButton(android.R.string.cancel, null)
      .setPositiveButton("Save", (d, w) -> {
        String n = name.getText().toString().trim();
        String a = address.getText().toString().trim();
        if (n.isEmpty() || a.isEmpty()) { toast("Enter a name and address."); return; }
        String kind = a.contains("@") ? "xmpp" : "sms";
        ChatRoomStore.save(this, n, kind, a);
        refresh();
      }).show();
  }

  private void open(ChatRoomStore.Room room) {
    if ("xmpp".equals(room.kind)) {
      toast("Open the XMPP tab, sign in, then join " + room.address);
      return;
    }
    try {
      Recipients recipients = RecipientFactory.getRecipientsFromString(this, room.address, true);
      long threadId = DatabaseFactory.getThreadDatabase(this).getThreadIdFor(recipients);
      Intent intent = new Intent(this, ConversationActivity.class);
      intent.putExtra(ConversationActivity.RECIPIENTS_EXTRA, recipients.getIds());
      intent.putExtra(ConversationActivity.THREAD_ID_EXTRA, threadId);
      intent.putExtra(ConversationActivity.DISTRIBUTION_TYPE_EXTRA, ThreadDatabase.DistributionTypes.DEFAULT);
      startActivity(intent);
    } catch (Exception e) {
      toast("Could not open that SMS room.");
    }
  }

  private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
  private TextView label(String s) {
    TextView t = new TextView(this); t.setText(s); t.setTextColor(0xfff2efe6); t.setPadding(0, dp(8), 0, dp(8)); return t;
  }
  private TextView button(String s) {
    TextView t = label(s); t.setTextColor(Color.BLACK); t.setGravity(Gravity.CENTER);
    t.setPadding(dp(14), dp(12), dp(14), dp(12));
    GradientDrawable d = new GradientDrawable(); d.setColor(0xffffce2d); d.setCornerRadius(dp(20));
    t.setBackground(d);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(8); t.setLayoutParams(lp);
    return t;
  }
  private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

  @Override public boolean onSupportNavigateUp() { finish(); return true; }
}
