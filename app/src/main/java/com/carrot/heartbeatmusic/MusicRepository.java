package com.carrot.heartbeatmusic;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.CookieHandler;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URLEncoder;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class MusicRepository {
    private static final int HOME_PAGE_LIMIT = 12;
    private static final int MENU_PAGE_LIMIT = 20;
    private static final int MUSIC_LIST_LIMIT = 24;
    private static final long SONG_LIST_TTL_MS = 24L * 60L * 60L * 1000L;
    private static final long LANGUAGE_TTL_MS = 7L * 24L * 60L * 60L * 1000L;
    private final SharedPreferences cache;
    private final Set<String> requestsInFlight = ConcurrentHashMap.newKeySet();

    public MusicRepository(Context context) {
        cache = context.getSharedPreferences("heartbeat_music_cache", Context.MODE_PRIVATE);
        if (CookieHandler.getDefault() == null) {
            CookieHandler.setDefault(new CookieManager(null, CookiePolicy.ACCEPT_ALL));
        }
    }

    public interface Callback {
        void onSongs(List<Song> songs);
        void onError(String message);

        default void onCachedSongs(List<Song> songs, boolean refreshing) {
            onSongs(songs);
        }

        default void onCacheRefreshFailed(String message) {
        }
    }

    public interface SongCallback {
        void onSong(Song song);
        void onError(String message);
    }

    public interface LanguageCallback {
        void onLanguages(List<MusicLanguage> languages);
        void onError(String message);
    }

    public interface UiLabelCallback {
        void onLabels(String language, String revision, JSONObject labelsByDefault);
        void onError(String message);
    }

    public interface MenuItemCallback {
        void onItems(List<MenuListItem> items, boolean hasMore);
        void onError(String message);
    }

    public interface ArtistCallback {
        void onArtist(Artist artist, List<Song> songs);
        void onError(String message);
    }

    public interface AccountCallback {
        void onAccount(String name, String email);
        void onError(String message);
    }

    public interface CloudPlaylistCallback {
        void onPlaylists(List<CloudPlaylist> playlists);
        void onSessionExpired();
        void onError(String message);
    }

    public void loadHome(String lang, Callback callback) {
        loadHome(lang, false, callback);
    }

    public void loadHome(String lang, boolean forceRefresh, Callback callback) {
        loadHome(lang, 0, forceRefresh, callback);
    }

    public void loadHome(String lang, int offset, boolean forceRefresh, Callback callback) {
        String normalizedLang = lang == null || lang.isEmpty() ? "en" : lang;
        String url = BuildConfig.MUSIC_API_BASE + "?action=home&compact=1&limit=" + HOME_PAGE_LIMIT + "&offset=" + Math.max(0, offset) + "&lang=" + encode(normalizedLang);
        String cacheKey = offset == 0 ? "songs_home_v2_limit" + HOME_PAGE_LIMIT + "_" + normalizedLang : "";
        load(url, "songs", cacheKey, offset == 0 ? SONG_LIST_TTL_MS : 0,
                offset == 0, forceRefresh, callback);
    }

    public void loadMonthlyRank(String lang, Callback callback) {
        loadMonthlyRank(lang, false, callback);
    }

    public void loadMonthlyRank(String lang, boolean forceRefresh, Callback callback) {
        loadMonthlyRank(lang, 0, forceRefresh, callback);
    }

    public void loadMonthlyRank(String lang, int offset, boolean forceRefresh, Callback callback) {
        String month = new SimpleDateFormat("yyyy-MM", Locale.US).format(new Date());
        String normalizedLang = lang == null || lang.isEmpty() ? "en" : lang;
        String url = BuildConfig.MUSIC_API_BASE + "?action=rank&compact=1&limit=" + HOME_PAGE_LIMIT + "&offset=" + Math.max(0, offset) + "&month=" + encode(month) + "&lang=" + encode(normalizedLang);
        String cacheKey = offset == 0 ? "songs_monthly_rank_v1_limit" + HOME_PAGE_LIMIT + "_" + normalizedLang + "_" + month : "";
        load(url, "songs", cacheKey, offset == 0 ? SONG_LIST_TTL_MS : 0,
                offset == 0, forceRefresh, callback);
    }

    public void loadRandom(String lang, String seed, int offset, Callback callback) {
        String normalizedLang = lang == null || lang.isEmpty() ? "en" : lang;
        String url = BuildConfig.MUSIC_API_BASE + "?action=random&limit=" + HOME_PAGE_LIMIT + "&offset=" + Math.max(0, offset) + "&seed=" + encode(seed) + "&lang=" + encode(normalizedLang)
                + "&_=" + System.currentTimeMillis();
        load(url, "songs", "", 0, callback);
    }

    public void loadSong(String songId, SongCallback callback) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(BuildConfig.MUSIC_API_BASE
                        + "?action=song&id=" + encode(songId)).openConnection();
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(16000);
                connection.setRequestProperty("Accept", "application/json");
                int code = connection.getResponseCode();
                InputStream stream = code >= 200 && code < 300
                        ? connection.getInputStream()
                        : connection.getErrorStream();
                JSONObject root = new JSONObject(readAll(stream));
                if (!root.optBoolean("ok", false) || root.optJSONObject("song") == null) {
                    callback.onError(root.optString("error", "Can not load song"));
                    return;
                }
                callback.onSong(new Song(root.getJSONObject("song")));
            } catch (Exception e) {
                callback.onError(e.getMessage() == null ? "Can not load song" : e.getMessage());
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }).start();
    }

    public void search(String query, String lang, Callback callback) {
        load(BuildConfig.MUSIC_API_BASE + "?action=search&limit=" + MUSIC_LIST_LIMIT + "&q=" + encode(query) + "&lang=" + encode(lang), "songs", "", 0, callback);
    }

    public void loadFilteredSongs(String action, String value, String lang, Callback callback) {
        String normalizedLang = lang == null || lang.isEmpty() ? "en" : lang;
        String url = BuildConfig.MUSIC_API_BASE + "?action=" + encode(action) + "&limit=" + MUSIC_LIST_LIMIT + "&id=" + encode(value) + "&lang=" + encode(normalizedLang);
        load(url, "songs", "songs_filter_v1_limit" + MUSIC_LIST_LIMIT + "_" + action + "_" + normalizedLang + "_" + value, SONG_LIST_TTL_MS, callback);
    }

    public void loadMenuItems(String action, String lang, boolean forceRefresh, int offset, long seed, MenuItemCallback callback) {
        boolean paged = "artists".equals(action) || "genres".equals(action);
        String normalizedLang = lang == null || lang.isEmpty() ? "en" : lang;
        String cacheKey = "menu_items_v2_" + action + "_" + normalizedLang;
        if (forceRefresh) {
            cache.edit()
                    .remove(cacheKey + "_saved_at")
                    .remove(cacheKey + "_body")
                    .apply();
        }
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                String pageQuery = paged ? "&limit=" + MENU_PAGE_LIMIT + "&offset=" + offset : "&limit=60";
                String randomQuery = "artists".equals(action) ? "&random=1&seed=" + seed : "";
                String refreshQuery = forceRefresh || "artists".equals(action) ? "&_=" + System.currentTimeMillis() : "";
                connection = (HttpURLConnection) new URL(BuildConfig.MUSIC_API_BASE + "?action=" + encode(action) + pageQuery + "&lang=" + encode(normalizedLang) + randomQuery + refreshQuery).openConnection();
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(16000);
                connection.setRequestProperty("Accept", "application/json");
                if (forceRefresh) {
                    connection.setUseCaches(false);
                    connection.setRequestProperty("Cache-Control", "no-cache, no-store");
                    connection.setRequestProperty("Pragma", "no-cache");
                }
                JSONObject root = new JSONObject(readAll(connection.getInputStream()));
                List<MenuListItem> items = parseMenuItems(root);
                callback.onItems(items, paged && !items.isEmpty() && root.optBoolean("has_more", false));
            } catch (Exception e) {
                callback.onError(e.getMessage() == null ? "Can not load menu" : e.getMessage());
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }).start();
    }

    public void loadArtist(String artistId, ArtistCallback callback) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(BuildConfig.MUSIC_API_BASE + "?action=artist&id=" + encode(artistId) + "&limit=" + MUSIC_LIST_LIMIT).openConnection();
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(16000);
                connection.setRequestProperty("Accept", "application/json");
                int code = connection.getResponseCode();
                InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
                String body = readAll(stream);
                JSONObject root = new JSONObject(body);
                if (!root.optBoolean("ok", false)) {
                    callback.onError(root.optString("error", "Can not load artist"));
                    return;
                }
                callback.onArtist(new Artist(root.optJSONObject("artist") == null ? new JSONObject() : root.optJSONObject("artist")), parseSongs(body, "songs"));
            } catch (Exception e) {
                callback.onError(e.getMessage() == null ? "Can not load artist" : e.getMessage());
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }).start();
    }

    public void loadLanguages(LanguageCallback callback) {
        String cached = getCachedBody("languages_v2", LANGUAGE_TTL_MS);
        if (cached != null) {
            try {
                callback.onLanguages(parseLanguages(cached));
                return;
            } catch (Exception ignored) {
            }
        }

        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(BuildConfig.MUSIC_API_BASE + "?action=languages").openConnection();
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(16000);
                connection.setRequestProperty("Accept", "application/json");
                String body = readAll(connection.getInputStream());
                List<MusicLanguage> languages = parseLanguages(body);
                saveCachedBody("languages_v2", body);
                callback.onLanguages(languages);
            } catch (Exception e) {
                callback.onError(e.getMessage() == null ? "Can not load languages" : e.getMessage());
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }).start();
    }

    public void loadUiLabels(String lang, UiLabelCallback callback) {
        String normalizedLang = lang == null || lang.isEmpty() ? "en" : lang;
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(BuildConfig.MUSIC_API_BASE
                        + "?action=app_labels&lang=" + encode(normalizedLang)).openConnection();
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(16000);
                connection.setRequestProperty("Accept", "application/json");
                int code = connection.getResponseCode();
                InputStream stream = code >= 200 && code < 300
                        ? connection.getInputStream()
                        : connection.getErrorStream();
                String body = readAll(stream);
                JSONObject root = new JSONObject(body);
                if (!root.optBoolean("ok", false)) {
                    callback.onError(root.optString("error", "Can not load app language labels"));
                    return;
                }
                JSONObject labels = root.optJSONObject("labels_by_default");
                callback.onLabels(
                        root.optString("lang", normalizedLang),
                        root.optString("revision", ""),
                        labels == null ? new JSONObject() : labels
                );
            } catch (Exception e) {
                callback.onError(e.getMessage() == null ? "Can not load app language labels" : e.getMessage());
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }).start();
    }

    public void login(String email, String password, AccountCallback callback) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                byte[] payload = ("email=" + encode(email) + "&password=" + encode(password)).getBytes(StandardCharsets.UTF_8);
                connection = (HttpURLConnection) new URL(siteUrl("login-email.php")).openConnection();
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(16000);
                connection.setRequestMethod("POST");
                connection.setDoOutput(true);
                connection.setRequestProperty("Accept", "application/json");
                connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(payload);
                }
                int code = connection.getResponseCode();
                saveSessionCookie(connection);
                InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
                JSONObject root = new JSONObject(readAll(stream));
                if (!root.optBoolean("ok", false)) {
                    callback.onError(root.optString("message", "Sign in failed."));
                    return;
                }
                JSONObject user = root.optJSONObject("user");
                callback.onAccount(user == null ? "" : user.optString("name"), user == null ? email : user.optString("email", email));
            } catch (Exception e) {
                callback.onError(e.getMessage() == null ? "Sign in failed." : e.getMessage());
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }).start();
    }

    public void register(String name, String email, String password, String confirmPassword, AccountCallback callback) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                byte[] payload = ("action=register&name=" + encode(name)
                        + "&email=" + encode(email)
                        + "&password=" + encode(password)
                        + "&password_confirm=" + encode(confirmPassword)).getBytes(StandardCharsets.UTF_8);
                connection = (HttpURLConnection) new URL(BuildConfig.MUSIC_API_BASE).openConnection();
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(16000);
                connection.setRequestMethod("POST");
                connection.setDoOutput(true);
                connection.setRequestProperty("Accept", "application/json");
                connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(payload);
                }
                int code = connection.getResponseCode();
                saveSessionCookie(connection);
                InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
                JSONObject root = new JSONObject(readAll(stream));
                if (!root.optBoolean("ok", false)) {
                    callback.onError(root.optString("error", "Registration failed."));
                    return;
                }
                JSONObject user = root.optJSONObject("user");
                callback.onAccount(user == null ? name : user.optString("name", name), user == null ? email : user.optString("email", email));
            } catch (Exception e) {
                callback.onError(e.getMessage() == null ? "Registration failed." : e.getMessage());
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }).start();
    }

    public interface SessionCallback {
        void complete(JSONObject result, boolean expired, String error);
    }

    public void requestProfile(Map<String, String> fields, SessionCallback callback) {
        StringBuilder payload = new StringBuilder(fields == null ? "action=profile" : "action=update_profile");
        if (fields != null) {
            for (Map.Entry<String, String> entry : fields.entrySet()) {
                payload.append('&').append(encode(entry.getKey())).append('=').append(encode(entry.getValue()));
            }
        }
        postSession(BuildConfig.MUSIC_API_BASE, payload.toString(), callback);
    }

    public void createCloudPlaylist(String name, SessionCallback callback) {
        postSession(siteUrl("playlist.php"), "action=create&name=" + encode(name), callback);
    }

    public void renameCloudPlaylist(int id, String name, SessionCallback callback) {
        postSession(siteUrl("playlist.php"), "action=rename&playlist_id=" + id + "&name=" + encode(name), callback);
    }

    public void deleteCloudPlaylist(int id, SessionCallback callback) {
        postSession(siteUrl("playlist.php"), "action=delete&playlist_id=" + id, callback);
    }

    public void moveCloudSong(CloudPlaylist playlist, int first, SessionCallback callback) {
        List<Song> songs = playlist.tracks.playlistItems();
        Song a = songs.get(first);
        Song b = songs.get(first + 1);
        String aPath = playlist.legacyPaths.get(a.id);
        String bPath = playlist.legacyPaths.get(b.id);
        postSession(siteUrl("playlist.php"), "action=move_song&playlist_id=" + playlist.id
                + (aPath == null ? "&song_id=" + encode(a.id) : "&mp3=" + encode(aPath))
                + (bPath == null ? "&next_id=" + encode(b.id) : "&next_mp3=" + encode(bPath)), callback);
    }

    public void removeCloudSong(CloudPlaylist playlist, Song song, SessionCallback callback) {
        String path = playlist.legacyPaths.get(song.id);
        String identity = path == null ? "&song_id=" + encode(song.id) : "&mp3=" + encode(path);
        postSession(siteUrl("playlist.php"), "action=remove_song&playlist_id=" + playlist.id + identity, callback);
    }

    public void saveCloudSong(int playlistId, Song song, SessionCallback callback) {
        postSession(siteUrl("playlist.php"), "action=add_song&playlist_id=" + playlistId
                + "&song_id=" + encode(song.id) + "&name=" + encode(song.name)
                + "&artist=" + encode(song.artist) + "&mp3=" + encode(song.mp3)
                + "&avatar=" + encode(song.avatar), callback);
    }

    private void postSession(String url, String payload, SessionCallback callback) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(url).openConnection();
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(16000);
                connection.setInstanceFollowRedirects(false);
                connection.setRequestMethod("POST");
                connection.setDoOutput(true);
                connection.setRequestProperty("Accept", "application/json");
                connection.setRequestProperty("X-Heartbeat-App", "android");
                connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
                applySessionCookie(connection);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(payload.getBytes(StandardCharsets.UTF_8));
                }
                int code = connection.getResponseCode();
                if (code == HttpURLConnection.HTTP_UNAUTHORIZED) {
                    callback.complete(null, true, "");
                    return;
                }
                boolean success = code >= 200 && code < 300;
                JSONObject response = new JSONObject(readAll(success ? connection.getInputStream() : connection.getErrorStream()));
                if (success && response.optBoolean("ok")) {
                    callback.complete(response, false, "");
                } else {
                    callback.complete(null, false, response.optString("error", response.optString("message")));
                }
            } catch (Exception e) {
                callback.complete(null, false, "");
            } finally {
                if (connection != null) connection.disconnect();
            }
        }).start();
    }

    public void loadCloudPlaylists(CloudPlaylistCallback callback) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(siteUrl("playlist.php?action=list")).openConnection();
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(16000);
                connection.setRequestProperty("Accept", "application/json");
                applySessionCookie(connection);
                int code = connection.getResponseCode();
                if (code == HttpURLConnection.HTTP_UNAUTHORIZED) {
                    callback.onSessionExpired();
                    return;
                }
                InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
                JSONObject root = new JSONObject(readAll(stream));
                if (!root.optBoolean("ok", false)) {
                    callback.onError(root.optString("message", "Could not load cloud playlists."));
                    return;
                }
                JSONArray items = root.optJSONArray("playlists");
                List<CloudPlaylist> playlists = new ArrayList<>();
                if (items != null) {
                    for (int i = 0; i < items.length(); i++) {
                        playlists.add(new CloudPlaylist(items.getJSONObject(i)));
                    }
                }
                callback.onPlaylists(playlists);
            } catch (Exception e) {
                callback.onError(e.getMessage() == null ? "Could not load cloud playlists." : e.getMessage());
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }).start();
    }

    public void clearSession() {
        cache.edit().remove("session_cookie").apply();
    }

    private String encode(String value) {
        String encoded;
        try {
            encoded = URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            encoded = value == null ? "" : value;
        }
        return encoded;
    }

    private String siteUrl(String path) {
        String base = BuildConfig.MUSIC_API_BASE;
        int slash = base.lastIndexOf('/');
        String root = slash >= 0 ? base.substring(0, slash + 1) : base;
        return root + path;
    }

    private void saveSessionCookie(HttpURLConnection connection) {
        Map<String, List<String>> headers = connection.getHeaderFields();
        if (headers == null) {
            return;
        }
        for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
            if (entry.getKey() != null && "Set-Cookie".equalsIgnoreCase(entry.getKey()) && entry.getValue() != null) {
                for (String cookie : entry.getValue()) {
                    if (cookie != null && cookie.toLowerCase(Locale.US).contains("phpsessid")) {
                        cache.edit().putString("session_cookie", cookie.split(";", 2)[0]).apply();
                        return;
                    }
                }
            }
        }
    }

    private void applySessionCookie(HttpURLConnection connection) {
        String cookie = cache.getString("session_cookie", "");
        if (cookie != null && !cookie.isEmpty()) {
            connection.setRequestProperty("Cookie", cookie);
        }
    }

    private void load(String url, String arrayKey, String cacheKey, long ttlMs, Callback callback) {
        load(url, arrayKey, cacheKey, ttlMs, false, false, callback);
    }

    private void load(String url, String arrayKey, String cacheKey, long ttlMs,
                      boolean allowStaleCache, Callback callback) {
        load(url, arrayKey, cacheKey, ttlMs, allowStaleCache, false, callback);
    }

    private void load(String url, String arrayKey, String cacheKey, long ttlMs,
                      boolean allowStaleCache, boolean forceRefresh, Callback callback) {
        if (!forceRefresh) {
            String cached = getCachedBody(cacheKey, ttlMs);
            if (cached != null) {
                try {
                    callback.onCachedSongs(parseSongs(cached, arrayKey), false);
                    return;
                } catch (Exception ignored) {
                }
            }
        }

        boolean staleDelivered = false;
        if (allowStaleCache) {
            String stale = getCachedBody(cacheKey);
            if (stale != null) {
                try {
                    callback.onCachedSongs(parseSongs(stale, arrayKey), true);
                    staleDelivered = true;
                } catch (Exception ignored) {
                }
            }
        }
        boolean hasFallback = staleDelivered;
        if (!requestsInFlight.add(url)) {
            return;
        }

        new Thread(() -> {
            try {
                Exception lastError = null;
                for (int attempt = 0; attempt < 2; attempt++) {
                    HttpURLConnection connection = null;
                    try {
                        connection = (HttpURLConnection) new URL(url).openConnection();
                        connection.setConnectTimeout(12000);
                        connection.setReadTimeout(16000);
                        connection.setRequestProperty("Accept", "application/json");
                        int code = connection.getResponseCode();
                        if (code >= 500) {
                            throw new RetryableHttpException("Server unavailable (HTTP " + code + ")");
                        }
                        InputStream stream = code >= 200 && code < 300
                                ? connection.getInputStream()
                                : connection.getErrorStream();
                        String body = readAll(stream);
                        JSONObject root = new JSONObject(body);
                        if (!root.optBoolean("ok", false)) {
                            String message = root.optString("error", "Can not load music");
                            if (hasFallback) {
                                callback.onCacheRefreshFailed(message);
                            } else {
                                callback.onError(message);
                            }
                            return;
                        }
                        if (cacheKey != null && !cacheKey.isEmpty() && ttlMs > 0) {
                            saveCachedBody(cacheKey, body);
                        }
                        callback.onSongs(parseSongs(body, arrayKey));
                        return;
                    } catch (Exception error) {
                        lastError = error;
                        boolean retryable = error instanceof SocketTimeoutException
                                || error instanceof RetryableHttpException;
                        if (!retryable || attempt == 1) {
                            break;
                        }
                        try {
                            Thread.sleep(600L * (attempt + 1L));
                        } catch (InterruptedException interrupted) {
                            Thread.currentThread().interrupt();
                            lastError = interrupted;
                            break;
                        }
                    } finally {
                        if (connection != null) {
                            connection.disconnect();
                        }
                    }
                }
                String message = lastError == null || lastError.getMessage() == null
                        ? "Can not load music"
                        : lastError.getMessage();
                if (hasFallback) {
                    callback.onCacheRefreshFailed(message);
                } else {
                    callback.onError(message);
                }
            } finally {
                requestsInFlight.remove(url);
            }
        }).start();
    }

    private static class RetryableHttpException extends IOException {
        RetryableHttpException(String message) {
            super(message);
        }
    }

    private List<Song> parseSongs(String body, String arrayKey) throws Exception {
        JSONObject root = new JSONObject(body);
        if (!root.optBoolean("ok", false)) {
            throw new IllegalStateException(root.optString("error", "Can not load music"));
        }
        JSONArray items = root.optJSONArray(arrayKey);
        if (items == null) {
            items = new JSONArray();
        }
        List<Song> songs = new ArrayList<>();
        for (int i = 0; i < items.length(); i++) {
            Song song = new Song(items.getJSONObject(i));
            if (song.canPlay()) {
                songs.add(song);
            }
        }
        return songs;
    }

    private List<MusicLanguage> parseLanguages(String body) throws Exception {
        JSONObject root = new JSONObject(body);
        if (!root.optBoolean("ok", false)) {
            throw new IllegalStateException(root.optString("error", "Can not load languages"));
        }
        JSONArray items = root.optJSONArray("languages");
        List<MusicLanguage> languages = new ArrayList<>();
        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                MusicLanguage language = new MusicLanguage(items.getJSONObject(i));
                if (language.lang != null && !language.lang.trim().isEmpty()) {
                    languages.add(language);
                }
            }
        }
        return languages;
    }

    private List<MenuListItem> parseMenuItems(JSONObject root) throws Exception {
        if (!root.optBoolean("ok", false)) {
            throw new IllegalStateException(root.optString("error", "Can not load menu"));
        }
        JSONArray items = root.optJSONArray("items");
        List<MenuListItem> menuItems = new ArrayList<>();
        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                menuItems.add(new MenuListItem(items.getJSONObject(i)));
            }
        }
        return menuItems;
    }

    private String getCachedBody(String key, long ttlMs) {
        if (key == null || key.isEmpty() || ttlMs <= 0) {
            return null;
        }
        long savedAt = cache.getLong(key + "_saved_at", 0L);
        String body = cache.getString(key + "_body", null);
        if (body == null || savedAt <= 0L || System.currentTimeMillis() - savedAt > ttlMs) {
            return null;
        }
        return body;
    }

    private String getCachedBody(String key) {
        if (key == null || key.isEmpty()) {
            return null;
        }
        return cache.getString(key + "_body", null);
    }

    private void saveCachedBody(String key, String body) {
        if (key == null || key.isEmpty() || body == null || body.isEmpty()) {
            return;
        }
        cache.edit()
                .putLong(key + "_saved_at", System.currentTimeMillis())
                .putString(key + "_body", body)
                .apply();
    }

    private String readAll(InputStream inputStream) throws Exception {
        if (inputStream == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line);
            }
        }
        return builder.toString();
    }
}
