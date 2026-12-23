package com.toust.tape;

import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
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
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final SecureRandom random = new SecureRandom();

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(String message);
    }

    public SubsonicClient(SessionManager session) {
        this.session = session;
    }

    private String generateSalt() {
        byte[] bytes = new byte[6];
        random.nextBytes(bytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private String md5(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private String buildAuthQuery(String serverUrl, String user, String pass) {
        String salt = generateSalt();
        String token = md5(pass + salt);
        try {
            return "u=" + URLEncoder.encode(user, "UTF-8")
                + "&t=" + token
                + "&s=" + salt
                + "&v=" + API_VERSION
                + "&c=" + CLIENT_NAME
                + "&f=json";
        } catch (Exception e) {
            return "u=" + user + "&t=" + token + "&s=" + salt + "&v=" + API_VERSION + "&c=" + CLIENT_NAME + "&f=json";
        }
    }

    private String buildUrl(String endpoint, String extraQuery) {
        String base = session.getServerUrl();
        String auth = buildAuthQuery(base, session.getUsername(), session.getPassword());
        return base + "/rest/" + endpoint + "?" + auth + (extraQuery != null && !extraQuery.isEmpty() ? "&" + extraQuery : "");
    }

    public String getCoverArtUrl(String coverArtId, int size) {
        if (coverArtId == null || coverArtId.isEmpty()) return null;
        try {
            return buildUrl("getCoverArt", "id=" + URLEncoder.encode(coverArtId, "UTF-8") + "&size=" + size);
        } catch (Exception e) {
            return null;
        }
    }

    public String getStreamUrl(String songId) {
        try {
            return buildUrl("stream", "id=" + URLEncoder.encode(songId, "UTF-8"));
        } catch (Exception e) {
            return "";
        }
    }

    private JSONObject fetchJson(String fullUrl) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(fullUrl).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(12000);
        conn.setRequestMethod("GET");
        int code = conn.getResponseCode();
        if (code != 200) {
            throw new Exception("HTTP " + code);
        }
        BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) {
            sb.append(line);
        }
        br.close();
        conn.disconnect();

        JSONObject root = new JSONObject(sb.toString());
        JSONObject resp = root.getJSONObject("subsonic-response");
        String status = resp.optString("status", "failed");
        if (!"ok".equalsIgnoreCase(status)) {
            JSONObject err = resp.optJSONObject("error");
            String msg = err != null ? err.optString("message", "Error de autenticación") : "Error del servidor";
            throw new Exception(msg);
        }
        return resp;
    }

    public void testLogin(String serverUrl, String user, String pass, Callback<Boolean> cb) {
        executor.execute(() -> {
            try {
                String cleanUrl = serverUrl.trim();
                while (cleanUrl.endsWith("/")) cleanUrl = cleanUrl.substring(0, cleanUrl.length() - 1);
                if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
                    cleanUrl = "http://" + cleanUrl;
                }
                String url = cleanUrl + "/rest/ping?" + buildAuthQuery(cleanUrl, user.trim(), pass);
                fetchJson(url);
                mainHandler.post(() -> cb.onSuccess(true));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError(e.getMessage() != null ? e.getMessage() : "No se pudo conectar"));
            }
        });
    }

    public void getAlbumList(String type, int size, Callback<List<Models.Album>> cb) {
        executor.execute(() -> {
            try {
                JSONObject resp = fetchJson(buildUrl("getAlbumList2", "type=" + type + "&size=" + size));
                List<Models.Album> list = new ArrayList<>();
                JSONObject albumList = resp.optJSONObject("albumList2");
                if (albumList != null) {
                    JSONArray arr = albumList.optJSONArray("album");
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            list.add(parseAlbum(arr.getJSONObject(i)));
                        }
                    }
                }
                mainHandler.post(() -> cb.onSuccess(list));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError(e.getMessage() != null ? e.getMessage() : "Error al cargar álbumes"));
            }
        });
    }

    public void getAlbumSongs(String albumId, Callback<List<Models.Song>> cb) {
        executor.execute(() -> {
            try {
                JSONObject resp = fetchJson(buildUrl("getAlbum", "id=" + URLEncoder.encode(albumId, "UTF-8")));
                List<Models.Song> songs = new ArrayList<>();
                JSONObject album = resp.optJSONObject("album");
                if (album != null) {
                    JSONArray arr = album.optJSONArray("song");
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            songs.add(parseSong(arr.getJSONObject(i)));
                        }
                    }
                }
                mainHandler.post(() -> cb.onSuccess(songs));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError(e.getMessage() != null ? e.getMessage() : "Error al cargar canciones"));
            }
        });
    }

    public void getRandomSongs(int size, Callback<List<Models.Song>> cb) {
        executor.execute(() -> {
            try {
                JSONObject resp = fetchJson(buildUrl("getRandomSongs", "size=" + size));
                List<Models.Song> songs = new ArrayList<>();
                JSONObject randomSongs = resp.optJSONObject("randomSongs");
                if (randomSongs != null) {
                    JSONArray arr = randomSongs.optJSONArray("song");
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            songs.add(parseSong(arr.getJSONObject(i)));
                        }
                    }
                }
                mainHandler.post(() -> cb.onSuccess(songs));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError(e.getMessage() != null ? e.getMessage() : "Error al cargar canciones"));
            }
        });
    }

    public void getPlaylists(Callback<List<Models.Playlist>> cb) {
        executor.execute(() -> {
            try {
                JSONObject resp = fetchJson(buildUrl("getPlaylists", ""));
                List<Models.Playlist> list = new ArrayList<>();
                JSONObject playlists = resp.optJSONObject("playlists");
                if (playlists != null) {
                    JSONArray arr = playlists.optJSONArray("playlist");
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.getJSONObject(i);
                            list.add(new Models.Playlist(
                                o.optString("id"),
                                o.optString("name", "Playlist"),
                                o.optInt("songCount", 0),
                                o.optString("coverArt", "")
                            ));
                        }
                    }
                }
                mainHandler.post(() -> cb.onSuccess(list));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError(e.getMessage() != null ? e.getMessage() : "Error al cargar playlists"));
            }
        });
    }

    public void getPlaylistSongs(String playlistId, Callback<List<Models.Song>> cb) {
        executor.execute(() -> {
            try {
                JSONObject resp = fetchJson(buildUrl("getPlaylist", "id=" + URLEncoder.encode(playlistId, "UTF-8")));
                List<Models.Song> songs = new ArrayList<>();
                JSONObject playlist = resp.optJSONObject("playlist");
                if (playlist != null) {
                    JSONArray arr = playlist.optJSONArray("entry");
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            songs.add(parseSong(arr.getJSONObject(i)));
                        }
                    }
                }
                mainHandler.post(() -> cb.onSuccess(songs));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError(e.getMessage() != null ? e.getMessage() : "Error al cargar playlist"));
            }
        });
    }

    public void search(String query, Callback<Models.SearchResult> cb) {
        executor.execute(() -> {
            try {
                String q = "query=" + URLEncoder.encode(query, "UTF-8") + "&artistCount=5&albumCount=10&songCount=25";
                JSONObject resp = fetchJson(buildUrl("search3", q));
                List<Models.Album> albums = new ArrayList<>();
                List<Models.Song> songs = new ArrayList<>();
                JSONObject res = resp.optJSONObject("searchResult3");
                if (res != null) {
                    JSONArray al = res.optJSONArray("album");
                    if (al != null) {
                        for (int i = 0; i < al.length(); i++) albums.add(parseAlbum(al.getJSONObject(i)));
                    }
                    JSONArray sg = res.optJSONArray("song");
                    if (sg != null) {
                        for (int i = 0; i < sg.length(); i++) songs.add(parseSong(sg.getJSONObject(i)));
                    }
                }
                mainHandler.post(() -> cb.onSuccess(new Models.SearchResult(albums, songs)));
            } catch (Exception e) {
                mainHandler.post(() -> cb.onError(e.getMessage() != null ? e.getMessage() : "Error en la búsqueda"));
            }
        });
    }

    private Models.Album parseAlbum(JSONObject o) {
        return new Models.Album(
            o.optString("id"),
            o.optString("name", "Álbum"),
            o.optString("artist", "Artista desconocido"),
            o.optString("coverArt", ""),
            o.optInt("year", 0),
            o.optInt("songCount", 0)
        );
    }

    private Models.Song parseSong(JSONObject o) {
        return new Models.Song(
            o.optString("id"),
            o.optString("title", "Sin título"),
            o.optString("artist", "Artista desconocido"),
            o.optString("album", ""),
            o.optString("coverArt", ""),
            o.optInt("duration", 0),
            o.optInt("track", 0)
        );
    }
}
