package org.smssecure.smssecure.database;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class ChatRoomStore {
  public static final class Room {
    public final String name, kind, address;
    Room(String name, String kind, String address) {
      this.name = name; this.kind = kind; this.address = address;
    }
  }

  private ChatRoomStore() {}

  private static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences("frosted_chat_rooms", 0);
  }

  public static List<Room> list(Context c) {
    List<Room> out = new ArrayList<Room>();
    try {
      JSONArray arr = new JSONArray(prefs(c).getString("rooms", "[]"));
      for (int i = 0; i < arr.length(); i++) {
        JSONObject o = arr.getJSONObject(i);
        out.add(new Room(o.optString("name"), o.optString("kind"), o.optString("address")));
      }
    } catch (Exception ignored) {}
    return out;
  }

  public static void save(Context c, String name, String kind, String address) {
    try {
      JSONArray arr = new JSONArray(prefs(c).getString("rooms", "[]"));
      JSONObject o = new JSONObject();
      o.put("name", name); o.put("kind", kind); o.put("address", address);
      arr.put(o);
      prefs(c).edit().putString("rooms", arr.toString()).apply();
    } catch (Exception ignored) {}
  }
}
