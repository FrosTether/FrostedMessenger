package org.smssecure.smssecure;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.support.v7.app.AlertDialog;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.util.Arrays;
import org.smssecure.smssecure.crypto.*;
import org.smssecure.smssecure.crypto.storage.SilencePqStore;
import org.smssecure.smssecure.facebook.PurpleFacebookBridge;

/** Unified Frosted Messenger shell: Phone, Meta, and XMPP tabs in one install. */
final class FrostHome {
  private static final int OPEN=0x3E10, SAVE=0x3E11, AUDIO=0x3E12;
  private static final int GOLD=0xffffcc1a, GOLD2=0xffffce2d, BG=0xff090909, CARD=0xff131312, LINE=0xff514321;
  private static final String HOST="appassets.androidplatform.net";
  private final ConversationListActivity a;
  private final MasterSecret master;
  private final int sub;
  private final LinearLayout root, top, phoneChrome, online, tabs;
  private final FrameLayout phone;
  private final EditText search;
  private final TextView transportChip;
  private WebView web;
  private byte[] pending;
  private int selected;
  private boolean unlocked,closed,busy;

  FrostHome(ConversationListActivity activity, MasterSecret secret, int subscription) {
    a=activity; master=secret; sub=subscription;
    root=column(); root.setBackgroundColor(BG);
    top=column(); top.setPadding(dp(16), dp(10), dp(16), dp(8));
    TextView brand=pill("Frosted Messenger");
    brand.setTypeface(Typeface.SERIF, Typeface.BOLD);
    brand.setTextSize(20);
    top.addView(brand, wrap());
    search=new EditText(a);
    search.setHint("Search conversations");
    search.setHintTextColor(0xffb9ae8d);
    search.setTextColor(0xfffaf4df);
    search.setSingleLine(true);
    search.setPadding(dp(16), dp(10), dp(16), dp(10));
    search.setBackground(round(CARD, LINE, 28));
    LinearLayout.LayoutParams searchLp=new LinearLayout.LayoutParams(-1, -2);
    searchLp.topMargin=dp(10);
    top.addView(search, searchLp);
    search.addTextChangedListener(new android.text.TextWatcher() {
      public void beforeTextChanged(CharSequence s,int a1,int b,int c){}
      public void onTextChanged(CharSequence s,int a1,int b,int c){
        if(selected==0 && a.fragment()!=null) a.fragment().setQueryFilter(s.toString());
      }
      public void afterTextChanged(android.text.Editable s){}
    });

    phoneChrome=column();
    phone=new FrameLayout(a); phone.setId(R.id.frozen_phone);
    phoneChrome.addView(phone, new LinearLayout.LayoutParams(-1,0,1));
    transportChip=label("Transport");
    transportChip.setGravity(Gravity.CENTER);
    transportChip.setOnClickListener(v->a.startActivity(new Intent(a, FrostMeAccountActivity.class)));
    LinearLayout.LayoutParams transportLp=new LinearLayout.LayoutParams(-1, dp(44));
    transportLp.setMargins(dp(16), dp(4), dp(16), dp(0));
    phoneChrome.addView(transportChip, transportLp);
    TextView rooms=actionChip("Chat rooms");
    rooms.setOnClickListener(v->a.startActivity(new Intent(a, ChatRoomsActivity.class)));
    LinearLayout.LayoutParams roomsLp=new LinearLayout.LayoutParams(-1, dp(44));
    roomsLp.setMargins(dp(16), dp(4), dp(16), dp(8));
    phoneChrome.addView(rooms, roomsLp);

    online=column(); online.setBackgroundColor(BG);
    tabs=column(); tabs.setOrientation(LinearLayout.HORIZONTAL);
    tabs.setPadding(dp(8), dp(6), dp(8), dp(8));
    tabs.setBackgroundColor(0xff10100e);
    String[] names={"Phone","Meta","XMPP"};
    for(int i=0;i<names.length;i++){
      final int index=i;
      TextView tab=label(names[i]); tab.setGravity(Gravity.CENTER); tab.setPadding(0,0,0,0);
      tab.setOnClickListener(v->select(index));
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0, dp(48), 1);
      lp.setMargins(dp(4),0,dp(4),0);
      tabs.addView(tab, lp);
    }
    root.addView(top,-1,-2);
    FrameLayout body=new FrameLayout(a);
    body.addView(phoneChrome, new FrameLayout.LayoutParams(-1,-1));
    body.addView(online, new FrameLayout.LayoutParams(-1,-1));
    root.addView(body, new LinearLayout.LayoutParams(-1,0,1));
    root.addView(tabs, new LinearLayout.LayoutParams(-1, dp(64)));
    a.setContentView(root); select(0); refreshTransportChip();
  }

  void refreshTransportChip(){
    if(closed||transportChip==null)return;
    org.smssecure.smssecure.frostme.FrostMeAccount account=org.smssecure.smssecure.frostme.FrostMeStore.load(a);
    String note=org.smssecure.smssecure.frostme.FrostMeTransport.statusNote(account.effectiveMode(), false);
    if(account.toggleVisible()){
      transportChip.setText(note+"  ·  tap to switch Data or SMS");
      transportChip.setTextColor(account.effectiveMode()==org.smssecure.smssecure.frostme.FrostMeAccount.Mode.DATA?0xff15130c:GOLD);
      transportChip.setBackground(round(account.effectiveMode()==org.smssecure.smssecure.frostme.FrostMeAccount.Mode.DATA?GOLD2:CARD,
          account.effectiveMode()==org.smssecure.smssecure.frostme.FrostMeAccount.Mode.DATA?GOLD2:LINE, 22));
    }else{
      transportChip.setText(account.hasIdentity()||account.hasPhone()
          ?"Link .frost.me and phone number to choose Data or SMS"
          :"Register .frost.me identity and phone number");
      transportChip.setTextColor(GOLD);
      transportChip.setBackground(round(CARD, LINE, 22));
    }
  }

  ConversationListFragment unused(){return null;}
  private int dp(int n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
  private LinearLayout column(){ LinearLayout l=new LinearLayout(a); l.setOrientation(LinearLayout.VERTICAL); return l; }
  private LinearLayout.LayoutParams wrap(){return new LinearLayout.LayoutParams(-2,-2);}
  private GradientDrawable round(int fill, int stroke, int radius){
    GradientDrawable d=new GradientDrawable(); d.setColor(fill); d.setCornerRadius(dp(radius));
    d.setStroke(dp(1), stroke); return d;
  }
  private TextView pill(String s){
    TextView t=label(s); t.setTextColor(GOLD); t.setPadding(dp(16), dp(8), dp(16), dp(8));
    t.setBackground(round(0x00000000, GOLD, 24)); return t;
  }
  private TextView label(String s){TextView t=new TextView(a); t.setText(s); t.setTextSize(16); t.setTextColor(0xfff2efe6); t.setPadding(dp(16),dp(12),dp(16),dp(12));return t;}
  private TextView actionChip(String title){
    TextView t=label(title); t.setTextColor(0xff15130c); t.setGravity(Gravity.CENTER);
    t.setBackground(round(GOLD2, GOLD2, 22)); t.setTypeface(Typeface.DEFAULT_BOLD); return t;
  }
  private void action(LinearLayout box,String title,View.OnClickListener listener){
    TextView t=label(title); t.setTextColor(GOLD); t.setMinHeight(dp(52)); t.setOnClickListener(listener);
    t.setBackground(round(CARD, LINE, 18));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.setMargins(0, dp(8), 0, 0);
    t.setFocusable(true); box.addView(t, lp);
  }
  private void note(String s){if(!closed)Toast.makeText(a,s,Toast.LENGTH_LONG).show();}
  boolean back(){if(selected==0)return false; select(0); return true;}
  boolean phoneVisible(){return selected==0;}
  void close(){closed=true; unlocked=false; pending=null; removeWeb();}
  private void removeWeb(){
    online.removeAllViews();
    if(web!=null){web.stopLoading();web.destroy();web=null;}
  }
  private void select(int index){
    if(closed)return;
    selected=index; removeWeb();
    phoneChrome.setVisibility(index==0?View.VISIBLE:View.GONE);
    online.setVisibility(index==0?View.GONE:View.VISIBLE);
    search.setVisibility(index==0?View.VISIBLE:View.GONE);
    for(int i=0;i<3;i++){
      TextView t=(TextView)tabs.getChildAt(i);
      boolean on=i==index;
      t.setBackground(round(on?GOLD:CARD, on?GOLD:LINE, 22));
      t.setTextColor(on?Color.BLACK:0xffeee6d3);
    }
    a.invalidateOptionsMenu();
    refreshTransportChip();
    if(index==0)return;
    ScrollView scroll=new ScrollView(a); LinearLayout box=column();
    box.setPadding(dp(16), dp(8), dp(16), dp(16));
    scroll.addView(box); online.addView(scroll,-1,-1);
    if(!unlocked){
      box.addView(label("Frozen Off the Record\n\nChoose your linked Frost.me WAV and enter its 25 words. You can also use your encrypted Frosted backup and passphrase."));
      action(box,"Choose private WAV",v->pick());
      action(box,"Open Frost.me key studio",v->studio());
      action(box,"Link a Frost.me key or save a backup",v->a.openFrostIdentity(sub));
      return;
    }
    if(index==1){
      PurpleFacebookBridge.Status fb=PurpleFacebookBridge.status();
      box.addView(label("Meta · Messenger\n\nFacebook Purple is wired as a native protocol bridge. Live Facebook login stays unavailable until libpurple and purple-facebook are built for this device. Messenger and a trusted XMPP gateway remain available."));
      box.addView(label("Facebook Purple: "+fb.summary));
      action(box,"Check Facebook Purple",v->facebook());
      action(box,"Open Messenger in app",v->messenger());
      action(box,"Open Messenger in browser",v->{
        try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.messenger.com/")));}
        catch(Exception e){note("No browser or Messenger app found.");}
      });
      action(box,"Open gateway contact",v->prompt(false));
    }else{
      org.smssecure.smssecure.frostme.FrostMeAccount account=org.smssecure.smssecure.frostme.FrostMeStore.load(a);
      String frost=account.hasIdentity()?org.smssecure.smssecure.frostme.FrostMeIdentity.display(account.identity()):"not registered";
      String phone=account.hasPhone()?account.phone():"not registered";
      box.addView(label("XMPP providers\n\nA .frost.me identity is an XMPP address. Sign in with your provider’s address. Chat rooms use XMPP multi-user chat after you connect.\n\n.frost.me: "+frost+"\nPhone: "+phone+"\nTransport: "+org.smssecure.smssecure.frostme.FrostMeTransport.statusNote(account.effectiveMode(), false)));
      action(box,"Account, phone link, and Data vs SMS",v->a.startActivity(new Intent(a, FrostMeAccountActivity.class)));
      if(account.toggleVisible()){
        action(box, account.effectiveMode()==org.smssecure.smssecure.frostme.FrostMeAccount.Mode.DATA
            ?"Switch to SMS":"Switch to Data · frost.me", v->{
          org.smssecure.smssecure.frostme.FrostMeStore.setMode(a,
              account.effectiveMode()==org.smssecure.smssecure.frostme.FrostMeAccount.Mode.DATA
                  ?org.smssecure.smssecure.frostme.FrostMeAccount.Mode.SMS
                  :org.smssecure.smssecure.frostme.FrostMeAccount.Mode.DATA);
          select(selected);
        });
      }
      action(box,"Open XMPP chat",v->chat(null, false));
      action(box,"Browse XMPP chat rooms",v->chat(null, true));
      action(box,"Find by username",v->prompt(false));
      action(box,"Export public Frost.me contact card",v->prompt(true));
      action(box,"Host public key as audio",v->audioKeys());
    }
    action(box,"Open Frost.me key studio",v->studio());
    action(box,"Lock online tabs",v->{unlocked=false;select(selected);});
  }

  private void facebook(){
    PurpleFacebookBridge.Status s=PurpleFacebookBridge.status();
    new AlertDialog.Builder(a).setTitle("Facebook Purple")
      .setMessage(s.detail)
      .setPositiveButton(android.R.string.ok,null).show();
  }

  private void audioKeys(){
    final EditText field=new EditText(a); field.setSingleLine(true);
    field.setHint("https://drive.google.com/... or SoundCloud / direct WAV");
    field.setText(AudioKeyDirectory.ownUrl(a));
    new AlertDialog.Builder(a).setTitle("External audio key URL")
      .setMessage("Paste a SoundCloud, Google Drive, or direct URL that hosts your public Frosted WAV. Handshake can point at this file.")
      .setView(field).setNegativeButton(android.R.string.cancel,null)
      .setNeutralButton("Export WAV",(d,w)->exportOwnWav())
      .setPositiveButton("Save",(d,w)->{
        try{AudioKeyDirectory.setOwnUrl(a, field.getText().toString()); note("Audio key URL saved.");}
        catch(Exception e){note(e.getMessage());}
      }).show();
  }

  private void exportOwnWav(){
    try{
      byte[] pub=IdentityKeyUtil.getIdentityKey(a, sub).serialize();
      pending=AudioCipher.encode(AudioCipher.KIND_KEY, pub);
      a.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE).setType("audio/wav")
        .putExtra(Intent.EXTRA_TITLE,"Frosted-public-key.wav"), AUDIO);
    }catch(Exception e){note("Could not export the public key WAV.");}
  }

  private void pick(){
    if(busy)return;
    try{a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"),OPEN);}
    catch(Exception e){note("No document picker available.");}
  }
  private void prompt(boolean card){
    EditText field=new EditText(a);field.setSingleLine(true);
    field.setHint(card?"yourname.frost.me":"user@provider.example");
    new AlertDialog.Builder(a).setTitle(card?"Public identity name":(selected==1?"Gateway contact JID":"Full XMPP username"))
      .setMessage(card?"This public card contains a self-asserted name and public keys only. It contains no phone number. A name alone does not prove ownership.":(selected==1?"Use a gateway configured with your XMPP provider.":"Enter their full address, including the server."))
      .setView(field).setNegativeButton(android.R.string.cancel,null)
      .setPositiveButton(android.R.string.ok,(d,w)->{
        String s=field.getText().toString().trim();
        if(card)exportCard(s);
        else if(s.matches("[a-zA-Z0-9._+=-]{1,128}@[a-zA-Z0-9.-]{1,190}"))chat(s, false);
        else note("Enter a full XMPP address.");
      }).show();
  }
  private void exportCard(String name){
    if(!unlocked||busy)return;
    busy=true;
    new Thread(()->{
      byte[] seed=null;
      try{
        seed=new SilencePqStore(a,master,sub).loadOwnPqIdentitySeed();
        byte[] file=FrozenMe.issue(name,IdentityKeyUtil.getIdentityKey(a,sub).serialize(),seed);
        a.runOnUiThread(()->{
          if(closed||!unlocked)return;
          pending=file;
          try{a.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream")
            .putExtra(Intent.EXTRA_TITLE,name+".card"),SAVE);}
          catch(Exception e){pending=null;note("No document picker available.");}
        });
      }catch(Exception e){a.runOnUiThread(()->note("Check the lowercase .frost.me name and local identity."));}
      finally{wipe(seed);a.runOnUiThread(()->busy=false);}
    }).start();
  }
  private static void wipe(byte[] value){if(value!=null)Arrays.fill(value,(byte)0);}
  boolean result(int request,int result,Intent data){
    if(request!=OPEN&&request!=SAVE&&request!=AUDIO)return false;
    byte[] file=pending;pending=null;
    if(result!=Activity.RESULT_OK||data==null||data.getData()==null)return true;
    Uri uri=data.getData();
    if(!"content".equals(uri.getScheme()))return true;
    if(request==SAVE||request==AUDIO){
      if(file==null){note("Please export again.");return true;}
      final byte[] outBytes=file;
      new Thread(()->{
        try(OutputStream out=a.getContentResolver().openOutputStream(uri,"wt")){
          out.write(outBytes);out.flush();
        }catch(Exception e){a.runOnUiThread(()->note("Export failed."));return;}
        a.runOnUiThread(()->note(request==AUDIO?"Public key WAV saved. Upload the original file to Drive, SoundCloud, or any host.":"Public contact card saved locally."));
      }).start();return true;
    }
    EditText field=new EditText(a);
    field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
    if(Build.VERSION.SDK_INT>=26)field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
    new AlertDialog.Builder(a).setTitle("25 words or backup passphrase").setView(field)
      .setNegativeButton(android.R.string.cancel,null).setPositiveButton("Unlock",(d,w)->{
        char[] pass=new char[field.length()];field.getText().getChars(0,pass.length,pass,0);field.getText().clear();
        busy=true;
        new Thread(()->{
          boolean match=false;
          try(InputStream in=a.getContentResolver().openInputStream(uri)){
            match=FotrKeyFlow.matchesLocal(a,master,sub,in,pass);
          }catch(Exception ignored){}
          finally{Arrays.fill(pass,'\0');}
          final boolean ok=match;
          a.runOnUiThread(()->{busy=false;if(closed)return;if(!ok){note("WAV, passphrase or active SIM identity did not match.");return;}unlocked=true;select(selected);});
        }).start();
      }).show();
    return true;
  }
  private WebResourceResponse resource(String url){
    Uri uri=Uri.parse(url);
    if(!HOST.equals(uri.getHost()))return "https".equals(uri.getScheme())?null:empty();
    String path=uri.getPath();
    if(path==null||!path.matches("/[a-zA-Z0-9_./-]+")||path.contains(".."))return empty();
    String type=path.endsWith(".js")?"application/javascript":path.endsWith(".css")?"text/css":
        path.endsWith(".wasm")?"application/wasm":path.endsWith(".json")?"application/json":
        path.endsWith(".html")?"text/html":path.endsWith(".ttf")?"font/ttf":"image/png";
    try{return new WebResourceResponse(type,null,a.getAssets().open("frosted"+path));}
    catch(IOException e){return empty();}
  }
  private WebResourceResponse empty(){return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));}

  private void studio(){
    removeWeb();
    web=new WebView(a);
    WebSettings settings=web.getSettings();
    settings.setAllowFileAccess(false); settings.setAllowContentAccess(true);
    settings.setJavaScriptEnabled(true);
    settings.setDomStorageEnabled(false);
    web.setWebViewClient(new WebViewClient(){
      @Override public WebResourceResponse shouldInterceptRequest(WebView v,String url){return resource(url);}
      @Override public boolean shouldOverrideUrlLoading(WebView v,String url){return true;}
    });
    if(selected==0){
      online.setVisibility(View.VISIBLE);
      phoneChrome.setVisibility(View.GONE);
    }
    online.addView(web,new LinearLayout.LayoutParams(-1,-1));
    web.loadUrl("https://"+HOST+"/Frost.me.html");
  }

  private void messenger(){
    if(!unlocked)return;
    if(Build.VERSION.SDK_INT<21){note("In-app Messenger needs a newer Android WebView.");return;}
    removeWeb();
    web=new WebView(a);
    WebSettings settings=web.getSettings();
    settings.setAllowFileAccess(false); settings.setAllowContentAccess(false);
    settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    settings.setDomStorageEnabled(true); settings.setJavaScriptEnabled(true);
    web.setWebViewClient(new WebViewClient(){
      @Override public boolean shouldOverrideUrlLoading(WebView v,String url){
        Uri u=Uri.parse(url);
        String host=u.getHost()==null?"":u.getHost();
        return !(host.endsWith("messenger.com")||host.endsWith("facebook.com")||host.endsWith("fbcdn.net"));
      }
    });
    online.addView(label("Messenger web · Meta can read these messages."));
    online.addView(web,new LinearLayout.LayoutParams(-1,0,1));
    web.loadUrl("https://www.messenger.com/");
  }

  private void chat(String gateway, boolean rooms){
    if(!unlocked)return;
    if(Build.VERSION.SDK_INT<28){note("Online chat requires Android 9 or newer.");return;}
    removeWeb();
    if(gateway!=null && selected==1)online.addView(label("Gateway · Messages may be readable by the bridge."));
    web=new WebView(a);
    WebSettings settings=web.getSettings();
    settings.setAllowFileAccess(false); settings.setAllowContentAccess(false);
    settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    settings.setDomStorageEnabled(true);settings.setJavaScriptEnabled(true);
    web.setWebViewClient(new WebViewClient(){
      @Override public WebResourceResponse shouldInterceptRequest(WebView v,String url){return resource(url);}
      @Override public boolean shouldOverrideUrlLoading(WebView v,String url){return true;}
    });
    online.addView(web,new LinearLayout.LayoutParams(-1,0,1));
    String url="https://"+HOST+"/index.html";
    String q="";
    org.smssecure.smssecure.frostme.FrostMeAccount account=org.smssecure.smssecure.frostme.FrostMeStore.load(a);
    if(gateway!=null) q="?gateway="+Uri.encode(gateway);
    else if(rooms) q="?rooms=1";
    if(account.hasIdentity()){
      q+=(q.isEmpty()?"?":"&")+"jid="+Uri.encode(account.identity());
      if(account.effectiveMode()==org.smssecure.smssecure.frostme.FrostMeAccount.Mode.DATA) q+="&mode=data";
    }
    web.loadUrl(url+q);
  }
}
