package com.carrot.heartbeatmusic;

import org.json.JSONObject;

public class MenuListItem {
    public final String id;
    public final String title;
    public final String subtitle;
    public final String avatar;
    public final String description;
    public final String type;
    public final String url;
    public final int songCount;

    public MenuListItem(JSONObject json) {
        id = json.optString("id");
        title = json.optString("title");
        subtitle = json.optString("subtitle");
        avatar = json.optString("avatar");
        description = json.optString("description");
        type = json.optString("type");
        url = json.optString("url");
        songCount = json.optInt("song_count", 0);
    }
}
