package com.example.comp1786_main;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Wraps SharedPreferences for storing the authenticated session.
 * Stores: access_token, user_id, user_email, user_role
 */
public class SessionManager {

    private static final String PREF_NAME   = "comp1786_admin_session";
    private static final String KEY_TOKEN   = "access_token";
    private static final String KEY_UID     = "user_id";
    private static final String KEY_EMAIL   = "user_email";
    private static final String KEY_ROLE    = "user_role";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void saveSession(String accessToken, String userId, String email, String role) {
        prefs.edit()
                .putString(KEY_TOKEN,  accessToken)
                .putString(KEY_UID,    userId)
                .putString(KEY_EMAIL,  email)
                .putString(KEY_ROLE,   role)
                .commit();
    }

    public String getAccessToken() {
        return prefs.getString(KEY_TOKEN, null);
    }

    public String getUserId() {
        return prefs.getString(KEY_UID, null);
    }

    public String getUserEmail() {
        return prefs.getString(KEY_EMAIL, null);
    }

    public String getUserRole() {
        return prefs.getString(KEY_ROLE, null);
    }

    public boolean isAdmin() {
        return "admin".equals(getUserRole());
    }

    public boolean isLoggedIn() {
        return getAccessToken() != null;
    }

    public void clearSession() {
        prefs.edit().clear().apply();
    }
}
