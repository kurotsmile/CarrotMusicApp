package com.carrot.heartbeatmusic;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

public class CloudPlaylist {
    public final int id;
    public String name;
    public final String description;
    public final int songCount;
    // Legacy entries without a song ID use the original, possibly relative, MP3 path.
    final Map<String, String> legacyPaths = new HashMap<>();
    public final PlaylistManager tracks = new PlaylistManager();

    public CloudPlaylist(JSONObject json) {
        id = json.optInt("id", 0);
        name = json.optString("name");
        description = json.optString("description");
        JSONArray songs = json.optJSONArray("songs");
        songCount = songs == null ? 0 : songs.length();
        for (int i = 0; i < songCount; i++) {
            JSONObject item = songs.optJSONObject(i);
            if (item == null) continue;
            try {
                java.net.URL base = new java.net.URL(BuildConfig.MUSIC_API_BASE);
                java.net.URL audio = new java.net.URL(base, item.optString("mp3"));
                if (item.optString("mp3").trim().isEmpty()
                        || !("https".equals(audio.getProtocol()) || "http".equals(audio.getProtocol()))) continue;
                String avatar = item.optString("avatar");
                if (!avatar.isEmpty()) avatar = new java.net.URL(base, avatar).toString();
                String songId = item.optString("id").trim();
                Song song = new Song(songId.isEmpty() ? audio.toString() : songId,
                        item.optString("name"), item.optString("artist"), "", avatar, audio.toString());
                if (tracks.add(song) && songId.isEmpty()) legacyPaths.put(song.id, item.optString("mp3"));
            } catch (java.net.MalformedURLException ignored) {
                // Skip invalid links without losing the rest of the playlist.
            }
        }
    }
}
