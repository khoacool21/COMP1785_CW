package com.example.comp1786_main;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Wraps the Supabase Auth REST API plus the profiles table helpers used by the admin app.
 * All calls run off the main thread; results are dispatched via SupabaseCallback.
 */
public class AuthClient {

    private static final String TAG = "AuthClient";
    private static final String ANON_KEY =
            "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImN2bGJqdXZiYWxhbmhsdWtoYmZzIiwicm9sZSI6ImFub24iLCJpYXQiOjE3NzYwNDQ0MzIsImV4cCI6MjA5MTYyMDQzMn0.NcObQ7bD4cLOyeV26rcsC3S1oWMT5g6e5aroEXvg60A";

    private static AuthClient instance;
    private final OkHttpClient httpClient;
    private final ExecutorService executor;
    private final Handler mainHandler;
    private String baseUrl;

    private AuthClient() {
        httpClient = new OkHttpClient.Builder()
                .callTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
                .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .build();
        executor = Executors.newSingleThreadExecutor();
        mainHandler = new Handler(Looper.getMainLooper());
    }

    public static synchronized AuthClient getInstance() {
        if (instance == null) {
            instance = new AuthClient();
        }
        return instance;
    }

    /**
     * Must be called once with the same BASE_URL as SupabaseClient.java.
     * Reads the URL directly from SupabaseClient to ensure consistency.
     */
    public void init(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getBaseUrl() {
        if (baseUrl == null) {
            baseUrl = "https://cvlbjuvbalanhlukhbfs.supabase.co";
        }
        return baseUrl;
    }

    private String normalizeRole(String role) {
        if ("admin".equals(role) || "user".equals(role)) {
            return role;
        }
        return null;
    }

    private String extractProfileRole(JSONObject user) {
        if (user == null) {
            return null;
        }

        JSONObject appMetadata = user.optJSONObject("app_metadata");
        if (appMetadata != null) {
            String role = normalizeRole(appMetadata.optString("role", null));
            if (role != null) {
                return role;
            }
        }

        JSONObject userMetadata = user.optJSONObject("user_metadata");
        if (userMetadata != null) {
            String role = normalizeRole(userMetadata.optString("role", null));
            if (role != null) {
                return role;
            }
        }

        return null;
    }

    public void signIn(String email, String password,
                       SupabaseCallback<AuthResult> callback) {
        try {
            JSONObject body = new JSONObject();
            body.put("email", email);
            body.put("password", password);

            Request request = new Request.Builder()
                    .url(getBaseUrl() + "/auth/v1/token?grant_type=password")
                    .header("apikey", ANON_KEY)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .post(RequestBody.create(body.toString(),
                            MediaType.parse("application/json")))
                    .build();

            httpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    Log.e(TAG, "signIn FAILED", e);
                    postFailure(callback, e);
                }

                @Override
                public void onResponse(Call call, Response response) {
                    int code = response.code();
                    String bodyStr = bodyString(response);
                    Log.d(TAG, "signIn -> HTTP " + code + " body: " + bodyStr);

                    if (code >= 400) {
                        postFailure(callback, new IOException("Invalid email or password (HTTP " + code + ")"));
                        return;
                    }

                    try {
                        JSONObject json = new JSONObject(bodyStr);
                        String accessToken = json.getString("access_token");
                        JSONObject user = json.getJSONObject("user");
                        String userId = user.getString("id");
                        String userEmail = user.getString("email");
                        String profileRole = extractProfileRole(user);
                        postSuccess(callback, new AuthResult(accessToken, userId, userEmail, profileRole));
                    } catch (Exception e) {
                        Log.e(TAG, "signIn parse error", e);
                        postFailure(callback, e);
                    }
                }
            });
        } catch (Exception e) {
            postFailure(callback, e);
        }
    }

    public void getCurrentUser(String accessToken, SupabaseCallback<JSONObject> callback) {
        Request request = new Request.Builder()
                .url(getBaseUrl() + "/auth/v1/user")
                .header("apikey", ANON_KEY)
                .header("Authorization", "Bearer " + accessToken)
                .header("Accept", "application/json")
                .get()
                .build();

        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                postFailure(callback, e);
            }

            @Override
            public void onResponse(Call call, Response response) {
                String bodyStr = bodyString(response);
                if (response.code() >= 400) {
                    postFailure(callback, new IOException("HTTP " + response.code()));
                    return;
                }
                try {
                    postSuccess(callback, new JSONObject(bodyStr));
                } catch (Exception e) {
                    postFailure(callback, e);
                }
            }
        });
    }

    public void getMyProfileRole(String accessToken, String userId,
                                 SupabaseCallback<String> callback) {
        Request request = new Request.Builder()
                .url(getBaseUrl() + "/rest/v1/profiles?id=eq." + userId + "&select=role")
                .header("apikey", ANON_KEY)
                .header("Authorization", "Bearer " + accessToken)
                .header("Accept", "application/json")
                .get()
                .build();

        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                postFailure(callback, e);
            }

            @Override
            public void onResponse(Call call, Response response) {
                String bodyStr = bodyString(response);
                if (response.code() >= 400) {
                    postFailure(callback, new IOException("HTTP " + response.code() + ": " + bodyStr));
                    return;
                }
                try {
                    JSONArray arr = new JSONArray(bodyStr);
                    if (arr.length() == 0) {
                        postFailure(callback, new IOException("Profile not found"));
                        return;
                    }
                    String role = arr.getJSONObject(0).getString("role");
                    postSuccess(callback, role);
                } catch (Exception e) {
                    postFailure(callback, e);
                }
            }
        });
    }

    public void ensureOwnProfile(String accessToken, String userId, String email,
                                 String role, SupabaseCallback<Boolean> callback) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("id", userId);
            payload.put("email", email != null ? email : "");
            payload.put("full_name", "");
            payload.put("role", role != null ? role : "user");

            Request request = new Request.Builder()
                    .url(getBaseUrl() + "/rest/v1/profiles?on_conflict=id")
                    .header("apikey", ANON_KEY)
                    .header("Authorization", "Bearer " + accessToken)
                    .header("Content-Type", "application/json")
                    .header("Prefer", "resolution=ignore-duplicates,return=minimal")
                    .header("Accept", "application/json")
                    .post(RequestBody.create(payload.toString(),
                            MediaType.parse("application/json")))
                    .build();

            httpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    postFailure(callback, e);
                }

                @Override
                public void onResponse(Call call, Response response) {
                    String bodyStr = bodyString(response);
                    if (response.code() >= 400) {
                        postFailure(callback, new IOException(
                                "HTTP " + response.code() + ": " + bodyStr));
                        return;
                    }
                    postSuccess(callback, true);
                }
            });
        } catch (Exception e) {
            postFailure(callback, e);
        }
    }

    private <T> void postSuccess(SupabaseCallback<T> cb, T result) {
        mainHandler.post(() -> cb.onSuccess(result));
    }

    private <T> void postFailure(SupabaseCallback<T> cb, Exception e) {
        mainHandler.post(() -> cb.onFailure(e));
    }

    private String bodyString(Response response) {
        try (ResponseBody b = response.body()) {
            return b != null ? b.string() : "(empty)";
        } catch (Exception e) {
            return "(error reading body)";
        }
    }

    public static class AuthResult {
        public final String accessToken;
        public final String userId;
        public final String email;
        public final String role;

        public AuthResult(String accessToken, String userId, String email, String role) {
            this.accessToken = accessToken;
            this.userId = userId;
            this.email = email;
            this.role = role;
        }
    }
}
