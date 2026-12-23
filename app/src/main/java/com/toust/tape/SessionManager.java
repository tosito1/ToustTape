package com.toust.tape;

import android.content.Context;
import android.content.SharedPreferences;

public class SessionManager {
    private static final String PREFS = "tousttape_prefs";
    private static final String KEY_URL = "server_url";
    private static final String KEY_USER = "username";
    private static final String KEY_PASS = "password";
    private static final String KEY_TOKEN = "jwt_token";
    private static final String KEY_SUB_TOKEN = "subsonic_token";
    private static final String KEY_SUB_SALT = "subsonic_salt";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isLoggedIn() {
        return !getServerUrl().isEmpty() && !getUsername().isEmpty() && !getPassword().isEmpty();
    }

    public void saveSession(String url, String username, String password) {
        String cleanUrl = url.trim();
        while (cleanUrl.endsWith("/")) {
            cleanUrl = cleanUrl.substring(0, cleanUrl.length() - 1);
        }
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            cleanUrl = "http://" + cleanUrl;
        }
        prefs.edit()
            .putString(KEY_URL, cleanUrl)
            .putString(KEY_USER, username.trim())
            .putString(KEY_PASS, password)
            .apply();
    }

    public void saveTokens(String jwtToken, String subsonicToken, String subsonicSalt) {
        prefs.edit()
            .putString(KEY_TOKEN, jwtToken != null ? jwtToken : "")
            .putString(KEY_SUB_TOKEN, subsonicToken != null ? subsonicToken : "")
            .putString(KEY_SUB_SALT, subsonicSalt != null ? subsonicSalt : "")
            .apply();
    }

    public void clear() {
        prefs.edit().clear().apply();
    }

    public String getServerUrl() {
        return prefs.getString(KEY_URL, "");
    }

    public String getUsername() {
        return prefs.getString(KEY_USER, "");
    }

    public String getPassword() {
        return prefs.getString(KEY_PASS, "");
    }

    public String getJwtToken() {
        return prefs.getString(KEY_TOKEN, "");
    }

    public String getSubsonicToken() {
        return prefs.getString(KEY_SUB_TOKEN, "");
    }

    public String getSubsonicSalt() {
        return prefs.getString(KEY_SUB_SALT, "");
    }
}
