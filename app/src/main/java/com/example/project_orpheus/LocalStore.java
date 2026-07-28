package com.example.project_orpheus;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// On-device store replacing Firestore, backed by SharedPreferences and JSON
public class LocalStore {

    private static final String PREFS = "orpheus_store";
    private static final String KEY_PLAYLISTS = "playlists";
    private static final String KEY_ZONES = "zones";
    private static final String KEY_OUTDOOR = "outdoor";
    private static final String TAG = "LocalStore";

    // Holds a local playlist with its generated id, name and track URIs
    public static class Playlist {
        public String id;
        public String name;
        public ArrayList<String> tracks = new ArrayList<>();
    }

    // Holds a geofence zone and the playlist it triggers
    public static class ZoneRecord {
        public String id;
        public String name;
        public double lat;
        public double lng;
        public int radius;
        public String playlistID;
        public String playlistType;
    }

    // Holds the fallback outdoor playlist selection
    public static class Outdoor {
        public String id;
        public String name;
        public ArrayList<String> tracks = new ArrayList<>();
    }

    // Returns the shared preferences file backing the store
    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // Reads all stored playlists
    public static ArrayList<Playlist> getPlaylists(Context ctx) {
        ArrayList<Playlist> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs(ctx).getString(KEY_PLAYLISTS, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                out.add(playlistFromJson(arr.getJSONObject(i)));
            }
        } catch (JSONException e) {
            Log.e(TAG, "getPlaylists failed", e);
        }
        return out;
    }

    // Reads a single playlist by id, or null when absent
    public static Playlist getPlaylist(Context ctx, String id) {
        if (id == null) return null;
        for (Playlist p : getPlaylists(ctx)) {
            if (id.equals(p.id)) return p;
        }
        return null;
    }

    // Adds a playlist and returns its generated id
    public static String addPlaylist(Context ctx, String name, List<String> tracks) {
        ArrayList<Playlist> all = getPlaylists(ctx);
        Playlist p = new Playlist();
        p.id = UUID.randomUUID().toString();
        p.name = name;
        p.tracks = new ArrayList<>(tracks);
        all.add(p);
        savePlaylists(ctx, all);
        return p.id;
    }

    // Replaces the track list of every playlist matching the given name
    public static void updatePlaylistTracksByName(Context ctx, String name, List<String> tracks) {
        ArrayList<Playlist> all = getPlaylists(ctx);
        for (Playlist p : all) {
            if (p.name != null && p.name.equals(name)) {
                p.tracks = new ArrayList<>(tracks);
            }
        }
        savePlaylists(ctx, all);
    }

    // Deletes every playlist matching the given name
    public static void deletePlaylistByName(Context ctx, String name) {
        ArrayList<Playlist> kept = new ArrayList<>();
        for (Playlist p : getPlaylists(ctx)) {
            if (p.name == null || !p.name.equals(name)) kept.add(p);
        }
        savePlaylists(ctx, kept);
    }

    // Serialises the playlist list back to storage
    private static void savePlaylists(Context ctx, List<Playlist> all) {
        JSONArray arr = new JSONArray();
        try {
            for (Playlist p : all) arr.put(playlistToJson(p));
        } catch (JSONException e) {
            Log.e(TAG, "savePlaylists failed", e);
        }
        prefs(ctx).edit().putString(KEY_PLAYLISTS, arr.toString()).apply();
    }

    // Reads all stored zones
    public static ArrayList<ZoneRecord> getZones(Context ctx) {
        ArrayList<ZoneRecord> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs(ctx).getString(KEY_ZONES, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                out.add(zoneFromJson(arr.getJSONObject(i)));
            }
        } catch (JSONException e) {
            Log.e(TAG, "getZones failed", e);
        }
        return out;
    }

    // Adds a zone and returns its generated id
    public static String addZone(Context ctx, String name, double lat, double lng,
                                 int radius, String playlistID, String playlistType) {
        ArrayList<ZoneRecord> all = getZones(ctx);
        ZoneRecord z = new ZoneRecord();
        z.id = UUID.randomUUID().toString();
        z.name = name;
        z.lat = lat;
        z.lng = lng;
        z.radius = radius;
        z.playlistID = playlistID;
        z.playlistType = playlistType;
        all.add(z);
        saveZones(ctx, all);
        return z.id;
    }

    // Deletes the zone with the given id
    public static void deleteZone(Context ctx, String id) {
        ArrayList<ZoneRecord> kept = new ArrayList<>();
        for (ZoneRecord z : getZones(ctx)) {
            if (z.id == null || !z.id.equals(id)) kept.add(z);
        }
        saveZones(ctx, kept);
    }

    // Serialises the zone list back to storage
    private static void saveZones(Context ctx, List<ZoneRecord> all) {
        JSONArray arr = new JSONArray();
        try {
            for (ZoneRecord z : all) arr.put(zoneToJson(z));
        } catch (JSONException e) {
            Log.e(TAG, "saveZones failed", e);
        }
        prefs(ctx).edit().putString(KEY_ZONES, arr.toString()).apply();
    }

    // Reads the outdoor playlist selection, or null when none is set
    public static Outdoor getOutdoor(Context ctx) {
        String raw = prefs(ctx).getString(KEY_OUTDOOR, null);
        if (raw == null) return null;
        try {
            JSONObject o = new JSONObject(raw);
            Outdoor out = new Outdoor();
            out.id = o.optString("id", null);
            out.name = o.optString("name", null);
            out.tracks = jsonToList(o.optJSONArray("tracks"));
            return out;
        } catch (JSONException e) {
            Log.e(TAG, "getOutdoor failed", e);
            return null;
        }
    }

    // Stores the outdoor playlist selection, overwriting any previous one
    public static void setOutdoor(Context ctx, String id, String name, List<String> tracks) {
        try {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("name", name);
            o.put("tracks", listToJson(tracks));
            prefs(ctx).edit().putString(KEY_OUTDOOR, o.toString()).apply();
        } catch (JSONException e) {
            Log.e(TAG, "setOutdoor failed", e);
        }
    }

    // Builds a playlist from its JSON representation
    private static Playlist playlistFromJson(JSONObject o) {
        Playlist p = new Playlist();
        p.id = o.optString("id", null);
        p.name = o.optString("name", null);
        p.tracks = jsonToList(o.optJSONArray("tracks"));
        return p;
    }

    // Builds the JSON representation of a playlist
    private static JSONObject playlistToJson(Playlist p) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", p.id);
        o.put("name", p.name);
        o.put("tracks", listToJson(p.tracks));
        return o;
    }

    // Builds a zone from its JSON representation
    private static ZoneRecord zoneFromJson(JSONObject o) {
        ZoneRecord z = new ZoneRecord();
        z.id = o.optString("id", null);
        z.name = o.optString("name", null);
        z.lat = o.optDouble("lat", 0);
        z.lng = o.optDouble("lng", 0);
        z.radius = o.optInt("radius", 100);
        z.playlistID = o.optString("playlistID", null);
        z.playlistType = o.optString("playlistType", "local");
        return z;
    }

    // Builds the JSON representation of a zone
    private static JSONObject zoneToJson(ZoneRecord z) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", z.id);
        o.put("name", z.name);
        o.put("lat", z.lat);
        o.put("lng", z.lng);
        o.put("radius", z.radius);
        o.put("playlistID", z.playlistID);
        o.put("playlistType", z.playlistType);
        return o;
    }

    // Converts a JSON array of strings into a list
    private static ArrayList<String> jsonToList(JSONArray arr) {
        ArrayList<String> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, null);
            if (s != null) out.add(s);
        }
        return out;
    }

    // Converts a list of strings into a JSON array
    private static JSONArray listToJson(List<String> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (String s : list) arr.put(s);
        }
        return arr;
    }
}
