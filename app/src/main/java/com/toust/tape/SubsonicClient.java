package com.toust.tape;

import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SubsonicClient {
    private static final String API_VERSION = "1.16.1";
    private static final String CLIENT_NAME = "ToustTape";

    private final SessionManager session;
    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private final ExecutorService thumbExecutor = Executors.newFixedThreadPool(2);
    private final java.util.concurrent.ConcurrentHashMap<String, JSONObject> resolveCache =
        new java.util.concurrent.ConcurrentHashMap<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final SecureRandom random = new SecureRandom();

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(String message);
    }

    public SubsonicClient(SessionManager session) {
        this.session = session;
    }

    private String cleanBaseUrl(String url) {
        String cleanUrl = url.trim();
        while (cleanUrl.endsWith("/")) cleanUrl = cleanUrl.substring(0, cleanUrl.length() - 1);
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            cleanUrl = "http://" + cleanUrl;
        }
        return cleanUrl;
    }

    private String generateSalt() {
        byte[] bytes = new byte[6];
        random.nextBytes(bytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private String md5(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private String buildSubsonicAuthQuery() {
        String user = session.getUsername();
        String salt = session.getSubsonicSalt();
        String token = session.getSubsonicToken();
        if (salt.isEmpty() || token.isEmpty()) {
            salt = generateSalt();
            token = md5(session.getPassword() + salt);
        }
        try {
            return "u=" + URLEncoder.encode(user, "UTF-8")
                + "&t=" + URLEncoder.encode(token, "UTF-8")
                + "&s=" + URLEncoder.encode(salt, "UTF-8")
                + "&v=" + API_VERSION
                + "&c=" + CLIENT_NAME;
        } catch (Exception e) {
            return "u=" + user + "&t=" + token + "&s=" + salt + "&v=" + API_VERSION + "&c=" + CLIENT_NAME;
        }
    }

    public String getCoverArtUrl(String coverArtId, int size) {
        if (coverArtId == null || coverArtId.isEmpty()) return null;
        if (coverArtId.startsWith("http://") || coverArtId.startsWith("https://")) {
            return coverArtId;
        }
        try {
            return session.getServerUrl() + "/rest/getCoverArt.view?"
                + buildSubsonicAuthQuery()
                + "&id=" + URLEncoder.encode(coverArtId, "UTF-8")
                + "&size=" + size;
        } catch (Exception e) {
            return null;
        }
    }

    public String getDiscoveryStreamUrl(String videoId) {
        try {
            return session.getServerUrl() + "/discovery/stream/" + URLEncoder.encode(videoId, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    public void resolveOnlineTrack(String query, Callback<JSONObject> cb) {
        String key = query.trim().toLowerCase();
        JSONObject cached = resolveCache.get(key);
        if (cached != null) {
            mainHandler.post(() -> cb.onSuccess(cached));
            return;
        }
        executor.execute(() -> {
            try {
                String path = "/discovery/resolve?q=" + URLEncoder.encode(query.trim(), "UTF-8");
                String raw = fetchPublicRaw(path);
                JSONObject obj = new JSONObject(raw);
                resolveCache.put(key, obj);
                mainHandler.post(() -> cb.onSuccess(obj));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError(e.getMessage() != null ? e.getMessage() : "No se encontró el audio"));
            }
        });
    }

    public String getCachedThumbnail(String query) {
        if (query == null) return null;
        JSONObject cached = resolveCache.get(query.trim().toLowerCase());
        if (cached == null) return null;
        String thumb = cached.optString("thumbnail", "");
        return thumb.isEmpty() ? null : thumb;
    }

    public void resolveThumbnailAsync(String query, Callback<String> cb) {
        String key = query.trim().toLowerCase();
        JSONObject cached = resolveCache.get(key);
        if (cached != null) {
            String thumb = cached.optString("thumbnail", "");
            if (!thumb.isEmpty()) {
                mainHandler.post(() -> cb.onSuccess(thumb));
            }
            return;
        }
        thumbExecutor.execute(() -> {
            try {
                JSONObject again = resolveCache.get(key);
                if (again != null) {
                    String thumb = again.optString("thumbnail", "");
                    if (!thumb.isEmpty()) mainHandler.post(() -> cb.onSuccess(thumb));
                    return;
                }
                String path = "/discovery/resolve?q=" + URLEncoder.encode(query.trim(), "UTF-8");
                String raw = fetchPublicRaw(path);
                JSONObject obj = new JSONObject(raw);
                resolveCache.put(key, obj);
                String thumb = obj.optString("thumbnail", "");
                if (!thumb.isEmpty()) {
                    mainHandler.post(() -> cb.onSuccess(thumb));
                }
            } catch (Exception ignored) {
            }
        });
    }

    private String fetchPublicRaw(String pathAndQuery) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(session.getServerUrl() + pathAndQuery).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(25000);
        conn.setRequestMethod("GET");
        int code = conn.getResponseCode();
        if (code != 200) {
            conn.disconnect();
            throw new Exception("HTTP " + code + " en " + pathAndQuery);
        }
        BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close();
        conn.disconnect();
        return sb.toString();
    }

    public String getStreamUrl(String songId) {
        try {
            return session.getServerUrl() + "/rest/stream.view?"
                + buildSubsonicAuthQuery()
                + "&id=" + URLEncoder.encode(songId, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private JSONObject loginBlocking(String baseUrl, String user, String pass) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(baseUrl + "/auth/login").openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(12000);
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");

        JSONObject body = new JSONObject();
        body.put("username", user.trim());
        body.put("password", pass);

        OutputStream os = conn.getOutputStream();
        os.write(body.toString().getBytes(StandardCharsets.UTF_8));
        os.close();

        int code = conn.getResponseCode();
        if (code != 200) {
            throw new Exception(code == 401 ? "Usuario o contraseña incorrectos" : "HTTP " + code);
        }
        BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close();
        conn.disconnect();

        JSONObject json = new JSONObject(sb.toString());
        session.saveTokens(
            json.optString("token", ""),
            json.optString("subsonicToken", ""),
            json.optString("subsonicSalt", "")
        );
        return json;
    }

    private String ensureJwt() throws Exception {
        String token = session.getJwtToken();
        if (token.isEmpty()) {
            JSONObject res = loginBlocking(session.getServerUrl(), session.getUsername(), session.getPassword());
            token = res.optString("token", "");
        }
        return token;
    }

    private String fetchApiRaw(String pathAndQuery, boolean allowRetry) throws Exception {
        String token = ensureJwt();
        HttpURLConnection conn = (HttpURLConnection) new URL(session.getServerUrl() + pathAndQuery).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(15000);
        conn.setRequestMethod("GET");
        conn.setRequestProperty("X-ND-Authorization", "Bearer " + token);

        int code = conn.getResponseCode();
        if (code == 401 && allowRetry) {
            conn.disconnect();
            loginBlocking(session.getServerUrl(), session.getUsername(), session.getPassword());
            return fetchApiRaw(pathAndQuery, false);
        }
        if (code != 200) {
            conn.disconnect();
            throw new Exception("HTTP " + code + " en " + pathAndQuery);
        }
        BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) sb.append(line);
        br.close();
        conn.disconnect();
        return sb.toString();
    }

    private JSONArray fetchApiArray(String pathAndQuery) throws Exception {
        String raw = fetchApiRaw(pathAndQuery, true);
        return new JSONArray(raw);
    }

    public void testLogin(String serverUrl, String user, String pass, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                String base = cleanBaseUrl(serverUrl);
                loginBlocking(base, user, pass);
                mainHandler.post(() -> cb.onSuccess(true));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError(e.getMessage() != null ? e.getMessage() : "No se pudo conectar"));
            }
        });
    }

    public void getAlbumList(String type, int size, Callback<List<Models.Album>> cb) {
        executor.execute(() -> {
            try {
                String sort = "name";
                String order = "ASC";
                if ("recent".equals(type)) {
                    sort = "play_date";
                    order = "DESC";
                } else if ("newest".equals(type)) {
                    sort = "recently_added";
                    order = "DESC";
                } else if ("random".equals(type)) {
                    sort = "random";
                    order = "ASC";
                }
                JSONArray arr = fetchApiArray("/api/album?_start=0&_end=" + size + "&_sort=" + sort + "&_order=" + order);
                List<Models.Album> list = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    list.add(parseAlbum(arr.getJSONObject(i)));
                }
                mainHandler.post(() -> cb.onSuccess(list));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError("Álbumes (" + type + "): " + (e.getMessage() != null ? e.getMessage() : "Error")));
            }
        });
    }

    public void getAlbumSongs(String albumId, Callback<List<Models.Song>> cb) {
        executor.execute(() -> {
            try {
                String q = "/api/song?_start=0&_end=300&_sort=trackNumber&_order=ASC&album_id=" + URLEncoder.encode(albumId, "UTF-8");
                JSONArray arr = fetchApiArray(q);
                List<Models.Song> songs = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    songs.add(parseSong(arr.getJSONObject(i)));
                }
                mainHandler.post(() -> cb.onSuccess(songs));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError("Canciones del álbum: " + (e.getMessage() != null ? e.getMessage() : "Error")));
            }
        });
    }

    public void getRandomSongs(int size, Callback<List<Models.Song>> cb) {
        executor.execute(() -> {
            try {
                JSONArray arr = fetchApiArray("/api/song?_start=0&_end=" + size + "&_sort=random&_order=ASC");
                List<Models.Song> songs = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    songs.add(parseSong(arr.getJSONObject(i)));
                }
                mainHandler.post(() -> cb.onSuccess(songs));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError("Mix rápido: " + (e.getMessage() != null ? e.getMessage() : "Error")));
            }
        });
    }

    public void getPlaylists(Callback<List<Models.Playlist>> cb) {
        executor.execute(() -> {
            try {
                JSONArray arr = fetchApiArray("/api/playlist?_start=0&_end=200&_sort=name&_order=ASC");
                List<Models.Playlist> list = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    String id = o.optString("id");
                    list.add(new Models.Playlist(
                        id,
                        o.optString("name", "Playlist"),
                        o.optInt("songCount", 0),
                        "pl-" + id
                    ));
                }
                mainHandler.post(() -> cb.onSuccess(list));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError("Playlists: " + (e.getMessage() != null ? e.getMessage() : "Error")));
            }
        });
    }

    public void getPlaylistSongs(String playlistId, Callback<List<Models.Song>> cb) {
        executor.execute(() -> {
            try {
                String q = "/api/playlist/" + URLEncoder.encode(playlistId, "UTF-8") + "/tracks?_start=0&_end=1000&_sort=id&_order=ASC";
                JSONArray arr = fetchApiArray(q);
                List<Models.Song> songs = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    songs.add(parseSong(arr.getJSONObject(i)));
                }
                mainHandler.post(() -> cb.onSuccess(songs));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError("Canciones de playlist: " + (e.getMessage() != null ? e.getMessage() : "Error")));
            }
        });
    }

    public void search(String query, Callback<Models.SearchResult> cb) {
        executor.execute(() -> {
            try {
                String enc = URLEncoder.encode(query, "UTF-8");
                List<Models.Album> albums = new ArrayList<>();
                List<Models.Song> songs = new ArrayList<>();

                // Search online discovery first (returns real thumbnails + playable video IDs)
                try {
                    String rawDisc = fetchPublicRaw("/discovery/search?q=" + enc + "&limit=15");
                    JSONObject discObj = new JSONObject(rawDisc);
                    JSONArray resArr = discObj.optJSONArray("results");
                    if (resArr != null) {
                        for (int i = 0; i < resArr.length(); i++) {
                            JSONObject o = resArr.getJSONObject(i);
                            songs.add(new Models.Song(
                                "yt:" + o.optString("id"),
                                o.optString("title", "Sin título"),
                                o.optString("artist", "Artista desconocido"),
                                "Streaming",
                                o.optString("thumbnail", ""),
                                o.optInt("duration", 0),
                                0
                            ));
                        }
                    }
                } catch (Exception ignored) {
                }

                // Also fetch matching albums from Navidrome
                try {
                    JSONArray alArr = fetchApiArray("/api/album?_start=0&_end=15&_sort=name&_order=ASC&name=" + enc);
                    for (int i = 0; i < alArr.length(); i++) albums.add(parseAlbum(alArr.getJSONObject(i)));
                } catch (Exception ignored) {
                }

                mainHandler.post(() -> cb.onSuccess(new Models.SearchResult(albums, songs)));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError("Búsqueda: " + (e.getMessage() != null ? e.getMessage() : "Error")));
            }
        });
    }

    public void fetchRawDiagnostics(String samplePlaylistId, Callback<String> cb) {
        executor.execute(() -> {
            StringBuilder out = new StringBuilder();
            String[] tests = new String[] {
                "/api/album?_start=0&_end=2&_sort=name&_order=ASC",
                "/api/song?_start=0&_end=2&_sort=title&_order=ASC",
                "/api/playlist?_start=0&_end=2&_sort=name&_order=ASC"
            };
            for (String path : tests) {
                try {
                    String raw = fetchApiRaw(path, true);
                    if (raw.length() > 350) raw = raw.substring(0, 350) + "...";
                    out.append("=== ").append(path).append(" ===\n").append(raw).append("\n\n");
                } catch (Exception e) {
                    out.append("=== ").append(path).append(" ERROR ===\n").append(e.getMessage()).append("\n\n");
                }
            }
            if (samplePlaylistId != null && !samplePlaylistId.isEmpty()) {
                try {
                    String path = "/api/playlist/" + URLEncoder.encode(samplePlaylistId, "UTF-8") + "/tracks?_start=0&_end=2&_sort=id&_order=ASC";
                    String raw = fetchApiRaw(path, true);
                    if (raw.length() > 400) raw = raw.substring(0, 400) + "...";
                    out.append("=== playlist tracks ===\n").append(raw).append("\n");
                } catch (Exception e) {
                    out.append("=== playlist tracks ERROR ===\n").append(e.getMessage()).append("\n");
                }
            }
            mainHandler.post(() -> cb.onSuccess(out.toString()));
        });
    }

    private Models.Album parseAlbum(JSONObject o) {
        String id = o.optString("id");
        String artist = o.optString("albumArtist", "");
        if (artist.isEmpty()) artist = o.optString("artist", "Artista desconocido");
        int year = o.optInt("maxYear", o.optInt("minYear", 0));
        return new Models.Album(
            id,
            o.optString("name", "Álbum"),
            artist,
            id.isEmpty() ? "" : "al-" + id,
            year,
            o.optInt("songCount", 0)
        );
    }

    private Models.Song parseSong(JSONObject o) {
        String id = o.optString("mediaFileId", "");
        if (id.isEmpty()) id = o.optString("id");
        String albumId = o.optString("albumId", "");
        String cover = albumId.isEmpty() ? id : "al-" + albumId;
        int dur = (int) Math.round(o.optDouble("duration", 0));
        return new Models.Song(
            id,
            o.optString("title", "Sin título"),
            o.optString("artist", "Artista desconocido"),
            o.optString("album", ""),
            cover,
            dur,
            o.optInt("trackNumber", 0)
        );
    }
}
