import converse from './converse/converse.min.js';
const status = document.getElementById('status');
const params = new URLSearchParams(location.search);
const gateway = params.get('gateway');
const rooms = params.get('rooms') === '1';
const ownJid = params.get('jid');
const to = params.get('to');
const body = params.get('body');
const dataMode = params.get('mode') === 'data' || !!to;
const client = window.converse || converse;
const jidOk = /^[a-zA-Z0-9._+=-]{1,128}@[a-zA-Z0-9.-]{1,190}$/;

function show(text) {
  status.hidden = false;
  status.textContent = text;
}

if (dataMode) {
  show('Data · frost.me · XMPP over internet data. Sign in to send.');
}

client.plugins.add('frosted-data-route', {
  initialize() {
    const api = this._converse.api;
    api.listen.on('rosterInitialized', async () => {
      const target = to || gateway;
      if (!target || !jidOk.test(target)) return;
      try {
        await api.chats.open(target);
        if (body) {
          const box = this._converse.chatboxes.get(target);
          if (box && typeof box.sendMessage === 'function') {
            box.sendMessage({ body: body });
            show('Sent via Data · frost.me');
            setTimeout(() => { status.hidden = true; }, 4000);
          } else {
            show('Opened Data · frost.me chat. Send from the XMPP composer.');
          }
        } else if (dataMode) {
          show('Data · frost.me · this chat uses XMPP over internet data.');
          setTimeout(() => { status.hidden = true; }, 5000);
        }
      } catch {
        show('Open your .frost.me contact from the roster.');
      }
    });
  }
});

try {
  const options = {
    assets_path:'./converse/', view_mode:'fullscreen', theme:'frosted', dark_theme:'frosted',
    i18n:'en', omemo_default:true, allow_registration:true, discover_connection_methods:true,
    show_connection_url_input:true, show_client_info:false, allow_url_history_change:false,
    allow_non_roster_messaging:true, persistent_store:'IndexedDB', play_sounds:false,
    auto_reconnect:true, loglevel:'warn', muc_show_logs:true, allow_muc:true,
    whitelisted_plugins: ['frosted-data-route']
  };
  if (ownJid && jidOk.test(ownJid)) options.jid = ownJid;
  await client.initialize(options);
  if (!dataMode) status.hidden = true;
  if (rooms) {
    show('Signed in? Open Chat rooms from the Converse menu to browse and join MUC rooms.');
    setTimeout(() => { status.hidden = true; }, 6000);
  }
} catch {
  status.textContent = 'Unable to start XMPP. Check your Android System WebView version.';
}
