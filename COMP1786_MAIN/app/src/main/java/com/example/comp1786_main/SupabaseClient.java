package com.example.comp1786_main;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * Singleton REST client for Supabase — pure Java, uses OkHttp.
 *
 * Supabase project:  cvlbjuvbalanhlukhbfs
 * API URL:          https://cvlbjuvbalanuteursupabase.supabase.co
 *
 * All network calls run off the main thread. Supply a SupabaseCallback
 * to get results on the main thread.
 */
public class SupabaseClient {

    private static final String TAG = "SupabaseClient";
    private static final String BASE_URL = "https://cvlbjuvbalanhlukhbfs.supabase.co";
    private static final String ANON_KEY =
            "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImN2bGJqdXZiYWxhbmhsdWtoYmZzIiwicm9sZSI6ImFub24iLCJpYXQiOjE3NzYwNDQ0MzIsImV4cCI6MjA5MTYyMDQzMn0.NcObQ7bD4cLOyeV26rcsC3S1oWMT5g6e5aroEXvg60A";

    private static SupabaseClient instance;
    private final OkHttpClient    httpClient;
    private final ExecutorService executor;
    private final Handler         mainHandler;
    private DatabaseHelper          db;  // lazily initialised; used for FK lookups during expense sync

    private SupabaseClient() {
        httpClient   = new OkHttpClient.Builder()
                .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build();
        executor     = Executors.newSingleThreadExecutor();
        mainHandler  = new Handler(Looper.getMainLooper());
    }

    public static synchronized SupabaseClient getInstance() {
        if (instance == null) instance = new SupabaseClient();
        return instance;
    }

    /**
     * Initialise the DatabaseHelper. Call this once from your Application class
     * or from the first Activity that holds a valid Context.
     * Safe to call multiple times — only the first call has any effect.
     */
    public synchronized void init(Context context) {
        if (db == null) {
            db = new DatabaseHelper(context.getApplicationContext());
        }
    }

    /**
     * Returns the shared DatabaseHelper, initialising it lazily from the
     * application context if init() was never called.
     */
    private DatabaseHelper getDb() {
        if (db == null) {
            // Fall back to a minimal context — only safe if init() was already called
            // from SyncActivity before this method is reached.
            throw new IllegalStateException(
                    "SupabaseClient.init(context) must be called before any sync operation. "
                    + "Call it from SyncActivity.onCreate() before startSync().");
        }
        return db;
    }

    // ════════════════════════════════════════════════════════════════════
    // INTERNAL HTTP HELPERS
    // ════════════════════════════════════════════════════════════════════

    private Request.Builder baseBuilder(String path) {
        return new Request.Builder()
                .url(BASE_URL + "/rest/v1/" + path)
                .header("apikey",          ANON_KEY)
                .header("Authorization",  "Bearer " + ANON_KEY);
    }

    /**
     * Async GET — response JSON array is returned as List<Map>.
     */
    public void getAsync(String path, SupabaseCallback<List<Map<String, Object>>> callback) {
        Request request = baseBuilder(path)
                .header("Accept", "application/json")
                .get()
                .build();
        httpClient.newCall(request).enqueue(new Callback() {
            @Override public void onFailure(Call call, IOException e) {
                Log.e(TAG, "GET failed: " + path, e);
                postFailure(callback, e);
            }
            @Override public void onResponse(Call call, Response response) {
                int code = response.code();
                String body = "";
                try (ResponseBody body2 = response.body()) {
                    body = (body2 != null) ? body2.string() : "(empty)";
                } catch (Exception ignored) {}
                Log.d(TAG, "GET " + path + " → HTTP " + code + " body: " + body);
                if (code >= 400) {
                    postFailure(callback, new IOException("HTTP " + code + ": " + body));
                    return;
                }
                try {
                    postSuccess(callback, parseJsonArray(body));
                } catch (Exception e) {
                    postFailure(callback, e);
                }
            }
        });
    }

    /**
     * Async POST (insert) — sends payload, returns inserted rows.
     */
    public void postAsync(String table, Map<String, Object> payload,
                          SupabaseCallback<List<Map<String, Object>>> callback) {
        try {
            RequestBody body = RequestBody.create(
                    mapToJson(payload).toString(),
                    MediaType.parse("application/json"));
            Request request = baseBuilder(table)
                    .header("Content-Type", "application/json")
                    .header("Prefer",        "return=representation")
                    .header("Accept",        "application/json")
                    .post(body)
                    .build();
            httpClient.newCall(request).enqueue(new Callback() {
                @Override public void onFailure(Call call, IOException e) {
                    Log.e(TAG, "POST failed: " + table, e);
                    postFailure(callback, e);
                }
                @Override public void onResponse(Call call, Response response) {
                    int code = response.code();
                    String body = "";
                    try (ResponseBody resBody = response.body()) {
                        body = (resBody != null) ? resBody.string() : "(empty)";
                    } catch (Exception ignored) {}

                    if (code >= 400) {
                        // HTTP error — log at ERROR level so it is visible in production logs.
                        // This is the PRIMARY visibility point for Supabase rejection reasons
                        // (foreign key violations, type errors, NOT NULL constraint, etc.)
                        Log.e(TAG, "POST " + table + " → HTTP " + code
                                + " *** SUPABASE REJECTION ***\n  Payload: "
                                + mapToJsonPayloadForLogging(payload)
                                + "\n  Body: " + body);
                        postFailure(callback, new IOException("HTTP " + code + ": " + body));
                        return;
                    }

                    Log.d(TAG, "POST " + table + " → HTTP " + code + " body: " + body);
                    try {
                        postSuccess(callback, parseJsonArray(body));
                    } catch (Exception e) {
                        postFailure(callback, e);
                    }
                }
            });
        } catch (JSONException e) {
            postFailure(callback, e);
        }
    }

    /**
     * Async PATCH (update) - sends payload, returns updated rows when
     * Prefer:return=representation is honored by Supabase.
     */
    public void patchAsync(String path, Map<String, Object> payload,
                           SupabaseCallback<List<Map<String, Object>>> callback) {
        try {
            RequestBody body = RequestBody.create(
                    mapToJson(payload).toString(),
                    MediaType.parse("application/json"));
            Request request = baseBuilder(path)
                    .header("Content-Type", "application/json")
                    .header("Prefer",        "return=representation")
                    .header("Accept",        "application/json")
                    .patch(body)
                    .build();
            httpClient.newCall(request).enqueue(new Callback() {
                @Override public void onFailure(Call call, IOException e) {
                    Log.e(TAG, "PATCH failed: " + path, e);
                    postFailure(callback, e);
                }
                @Override public void onResponse(Call call, Response response) {
                    int code = response.code();
                    String body = "";
                    try (ResponseBody resBody = response.body()) {
                        body = (resBody != null) ? resBody.string() : "";
                    } catch (Exception ignored) {}

                    if (code >= 400) {
                        Log.e(TAG, "PATCH " + path + " → HTTP " + code
                                + " *** SUPABASE REJECTION ***\n  Payload: "
                                + mapToJsonPayloadForLogging(payload)
                                + "\n  Body: " + body);
                        postFailure(callback, new IOException("HTTP " + code + ": " + body));
                        return;
                    }

                    Log.d(TAG, "PATCH " + path + " → HTTP " + code + " body: " + body);
                    try {
                        if (body == null || body.trim().isEmpty()) {
                            postSuccess(callback, new ArrayList<>());
                        } else {
                            postSuccess(callback, parseJsonArray(body));
                        }
                    } catch (Exception e) {
                        postFailure(callback, e);
                    }
                }
            });
        } catch (JSONException e) {
            postFailure(callback, e);
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // SYNC — called by SyncActivity
    // ════════════════════════════════════════════════════════════════════

    /**
     * Push a single project row (from SQLite) to Supabase.
     * Callback receives the Supabase cloud row id on success.
     */
    public void syncProjectToCloud(String[] row, SupabaseCallback<Long> callback) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("project_code",    row[DatabaseHelper.IDX_CODE]);
        map.put("project_name",    row[DatabaseHelper.IDX_NAME]);
        map.put("description",     row[DatabaseHelper.IDX_DESC]);
        map.put("start_date",      row[DatabaseHelper.IDX_START]);
        map.put("end_date",        row[DatabaseHelper.IDX_END]);
        map.put("manager",         row[DatabaseHelper.IDX_MGR]);
        map.put("status",          row[DatabaseHelper.IDX_STATUS]);
        map.put("budget",          Double.parseDouble(row[DatabaseHelper.IDX_BUDGET]));
        map.put("special_req",     row[DatabaseHelper.IDX_SPEC]);
        map.put("client_info",     row[DatabaseHelper.IDX_CLIENT]);
        map.put("sync_status",     "synced");  // Mark as synced in Supabase after successful push

        Log.d(TAG, "syncProjectToCloud → POST projects payload: " + map);
        postAsync("projects", map, new SupabaseCallback<List<Map<String, Object>>>() {
            @Override public void onSuccess(List<Map<String, Object>> result) {
                Log.d(TAG, "Project synced to Supabase: " + row[DatabaseHelper.IDX_NAME]
                        + " → response rows: " + result.size());
                // Supabase returns the inserted row with its auto-generated id
                long cloudId = -1;
                if (!result.isEmpty()) {
                    try {
                        cloudId = ((Number) result.get(0).get("id")).longValue();
                        Log.d(TAG, "  Cloud ID assigned: " + cloudId);
                    } catch (Exception ex) {
                        Log.e(TAG, "  Failed to parse cloud ID from response", ex);
                    }
                } else {
                    Log.w(TAG, "  Response was empty — assuming success but no ID returned");
                }
                postSuccess(callback, cloudId);
            }
            @Override public void onFailure(Exception e) {
                Log.e(TAG, "Failed to sync project: " + row[DatabaseHelper.IDX_NAME], e);
                postFailure(callback, e);
            }
        });
    }

    /**
     * Push a single expense row from SQLite to Supabase.
     * New local-only expenses (negative ids) use POST and receive a cloud id.
     * Existing cloud-backed expenses (positive ids) use PATCH by id.
     *
     * Cloud project id resolution (mirrors projects):
     *  1. cloud_project_id already stored on the expense row (index 1)
     *  2. pre-resolved cloudId parameter passed from SyncActivity
     *  3. Last resort — look up the local project's cloud_id in SQLite.
     *     Will return -1 if the parent project has not yet been pushed.
     *
     * @param row     expense row String[] (13 elements, indices 0-12)
     * @param cloudId pre-resolved Supabase project id (pass -1 to ignore)
     * @param callback returns the cloud expense id on success
     */
    public void syncExpenseToCloud(String[] row, long cloudId, SupabaseCallback<Long> callback) {
        // Index layout (v9 — no cloud_expense_id):
        //   [0]=id, [1]=cloud_project_id, [2]=project_id (local), [3]=date,
        //   [4]=amount, [5]=currency, [6]=type, [7]=payment_method,
        //   [8]=claimant, [9]=payment_status, [10]=description, [11]=location,
        //   [12]=sync_status
        long resolvedCloudProjectId = -1;

        // Step 1: cloud_project_id already stored on the expense row
        String cloudProjFromRow = row[DatabaseHelper.IDX_EXP_CLOUD_PROJ];
        try {
            if (cloudProjFromRow != null && !cloudProjFromRow.trim().isEmpty()) {
                resolvedCloudProjectId = Long.parseLong(cloudProjFromRow.trim());
                Log.d(TAG, "syncExpenseToCloud Step-1: cloud_project_id from row = " + resolvedCloudProjectId);
            }
        } catch (NumberFormatException e) {
            Log.w(TAG, "syncExpenseToCloud Step-1: cloud_project_id '" + cloudProjFromRow + "' unparseable");
        }

        // Step 2: pre-resolved cloudId from SyncActivity
        if (resolvedCloudProjectId < 0 && cloudId > 0) {
            resolvedCloudProjectId = cloudId;
            Log.d(TAG, "syncExpenseToCloud Step-2: using pre-resolved cloudId = " + cloudId);
        }

        // Step 3: look up local project's cloud_id in SQLite
        if (resolvedCloudProjectId < 0) {
            try {
                long localRowId = Long.parseLong(row[DatabaseHelper.IDX_EXP_PROJ]);
                resolvedCloudProjectId = getDb().getProjectCloudId(localRowId);
                Log.d(TAG, "syncExpenseToCloud Step-3: local project_id=" + localRowId
                        + " → resolved cloud project id=" + resolvedCloudProjectId);
            } catch (Exception e) {
                Log.e(TAG, "syncExpenseToCloud Step-3: local project_id unparseable: "
                        + row[DatabaseHelper.IDX_EXP_PROJ]);
            }
        }

        // Abort if no valid cloud project id found
        if (resolvedCloudProjectId < 0) {
            Log.e(TAG, "syncExpenseToCloud ABORT — no valid cloud project_id found."
                    + "  expense id=" + row[DatabaseHelper.IDX_EXP_ID]
                    + "  local project_id=" + row[DatabaseHelper.IDX_EXP_PROJ]
                    + "  cloud_project_id='" + row[DatabaseHelper.IDX_EXP_CLOUD_PROJ]
                    + "'. The parent project must be synced to Supabase first.");
            postFailure(callback, new IOException(
                    "Expense project has not been synced to Supabase yet. Sync the project first."));
            return;
        }

        long localExpenseId = -1;
        try {
            localExpenseId = Long.parseLong(row[DatabaseHelper.IDX_EXP_ID]);
        } catch (Exception e) {
            Log.e(TAG, "syncExpenseToCloud: expense id unparseable: " + row[DatabaseHelper.IDX_EXP_ID], e);
        }

        final boolean patchExistingExpense = localExpenseId > 0;

        Log.d(TAG, "syncExpenseToCloud: expense id=" + row[DatabaseHelper.IDX_EXP_ID]
                + " → cloud project_id=" + resolvedCloudProjectId
                + " → mode=" + (patchExistingExpense ? "PATCH existing row" : "POST new row"));

        final long cloudProjectIdToUse = resolvedCloudProjectId;
        final long cloudExpenseIdToUse = localExpenseId;

        // Build payload. For PATCH we target the cloud row by id in the URL.
        // For POST the local negative id is intentionally excluded so Supabase BIGSERIAL
        // can create a fresh cloud expense id.
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("project_id",       cloudProjectIdToUse);
        map.put("expense_code",     row[DatabaseHelper.IDX_EXP_CODE]);
        map.put("expense_date",     row[DatabaseHelper.IDX_EXP_DATE]);
        map.put("amount",          Double.parseDouble(row[DatabaseHelper.IDX_EXP_AMOUNT]));
        map.put("currency",        row[DatabaseHelper.IDX_EXP_CURR]);
        map.put("expense_type",     row[DatabaseHelper.IDX_EXP_TYPE]);
        map.put("payment_method",  row[DatabaseHelper.IDX_EXP_PAYM]);
        map.put("claimant",        row[DatabaseHelper.IDX_EXP_CLAIM]);
        map.put("payment_status",  row[DatabaseHelper.IDX_EXP_STATUS]);
        map.put("description",     row[DatabaseHelper.IDX_EXP_DESC]);
        map.put("location",        row[DatabaseHelper.IDX_EXP_LOC]);

        if (patchExistingExpense) {
            Log.d(TAG, "syncExpenseToCloud → PATCH expenses?id=eq." + cloudExpenseIdToUse
                    + " payload: " + mapToJsonPayloadForLogging(map));

            patchAsync("expenses?id=eq." + cloudExpenseIdToUse, map,
                    new SupabaseCallback<List<Map<String, Object>>>() {
                        @Override public void onSuccess(List<Map<String, Object>> result) {
                            long parsedCloudExpenseId = cloudExpenseIdToUse;
                            if (!result.isEmpty()) {
                                try {
                                    parsedCloudExpenseId = ((Number) result.get(0).get("id")).longValue();
                                } catch (Exception ex) {
                                    Log.e(TAG, "Failed to parse cloud expense id from PATCH response", ex);
                                }
                            }
                            Log.d(TAG, "Expense PATCH succeeded: cloud expense id="
                                    + parsedCloudExpenseId + " (project_id=" + cloudProjectIdToUse + ")");
                            postSuccess(callback, parsedCloudExpenseId);
                        }
                        @Override public void onFailure(Exception e) {
                            Log.e(TAG, "syncExpenseToCloud PATCH FAILED for expense id="
                                    + row[DatabaseHelper.IDX_EXP_ID]
                                    + " (cloud project_id=" + cloudProjectIdToUse + ")", e);
                            postFailure(callback, e);
                        }
                    });
            return;
        }

        Log.d(TAG, "syncExpenseToCloud → POST expenses payload: " + mapToJsonPayloadForLogging(map));

        postAsync("expenses", map, new SupabaseCallback<List<Map<String, Object>>>() {
            @Override public void onSuccess(List<Map<String, Object>> result) {
                long cloudExpenseId = -1;
                if (!result.isEmpty()) {
                    try {
                        cloudExpenseId = ((Number) result.get(0).get("id")).longValue();
                    } catch (Exception ex) {
                        Log.e(TAG, "Failed to parse cloud expense id from POST response", ex);
                    }
                }
                Log.d(TAG, "Expense POST succeeded: "
                        + row[DatabaseHelper.IDX_EXP_TYPE] + " "
                        + row[DatabaseHelper.IDX_EXP_CURR]
                        + row[DatabaseHelper.IDX_EXP_AMOUNT]
                        + " → cloud expense id=" + cloudExpenseId
                        + " (project_id=" + cloudProjectIdToUse + ")");
                postSuccess(callback, cloudExpenseId);
            }
            @Override public void onFailure(Exception e) {
                Log.e(TAG, "syncExpenseToCloud POST FAILED for expense id="
                        + row[DatabaseHelper.IDX_EXP_ID]
                        + " (cloud project_id=" + cloudProjectIdToUse + ")", e);
                postFailure(callback, e);
            }
        });
    }

    /**
     * Fetch all projects from Supabase and return as List of maps.
     */
    public void fetchProjectsFromCloud(SupabaseCallback<List<Map<String, Object>>> callback) {
        getAsync("projects?select=*&order=id.asc", callback);
    }

    /**
     * Fetch all expenses from Supabase and return as List of maps.
     */
    public void fetchExpensesFromCloud(SupabaseCallback<List<Map<String, Object>>> callback) {
        getAsync("expenses?select=*&order=id.asc", callback);
    }

    /**
     * Fetch id + project_code for all projects from Supabase.
     * Used during expense sync to resolve cloud project IDs → local row IDs.
     */
    public void getCloudProjectsForSync(SupabaseCallback<List<Map<String, Object>>> callback) {
        getAsync("projects?select=id,project_code&order=id.asc", callback);
    }

    /**
     * Lightweight health-check: fetches the project count from Supabase.
     * Use this before a full sync to confirm the connection is working.
     * Reports HTTP status and raw body in logs so failures are easy to diagnose.
     */
    public void checkConnection(SupabaseCallback<String> callback) {
        Request request = baseBuilder("projects?select=id")
                .header("Accept", "application/json")
                .get()
                .build();
        httpClient.newCall(request).enqueue(new Callback() {
            @Override public void onFailure(Call call, IOException e) {
                Log.e(TAG, "Connection check FAILED", e);
                postFailure(callback, e);
            }
            @Override public void onResponse(Call call, Response response) {
                int code = response.code();
                String body = "";
                try (ResponseBody resBody = response.body()) {
                    body = (resBody != null) ? resBody.string() : "(empty)";
                } catch (Exception ignored) {}
                Log.d(TAG, "Connection check → HTTP " + code + " body: " + body);
                if (code >= 400) {
                    postFailure(callback, new IOException("HTTP " + code + ": " + body));
                } else {
                    postSuccess(callback, "OK (HTTP " + code + " — " + body + ")");
                }
            }
        });
    }

    // ════════════════════════════════════════════════════════════════════
    // ASYNC RESULT DISPATCH
    // ════════════════════════════════════════════════════════════════════

    private <T> void postSuccess(SupabaseCallback<T> cb, T result) {
        mainHandler.post(() -> cb.onSuccess(result));
    }

    private <T> void postFailure(SupabaseCallback<T> cb, Exception e) {
        mainHandler.post(() -> cb.onFailure(e));
    }

    // ════════════════════════════════════════════════════════════════════
    // JSON UTILITIES
    // ════════════════════════════════════════════════════════════════════

    private List<Map<String, Object>> parseJsonArray(String json) throws JSONException {
        List<Map<String, Object>> list = new ArrayList<>();
        JSONArray arr = new JSONArray(json);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.getJSONObject(i);
            list.add(jsonToMap(obj));
        }
        return list;
    }

    private Map<String, Object> jsonToMap(JSONObject obj) throws JSONException {
        Map<String, Object> map = new LinkedHashMap<>();
        Iterator<String> keys = obj.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            map.put(key, obj.isNull(key) ? null : obj.get(key));
        }
        return map;
    }

    private JSONObject mapToJson(Map<String, Object> map) throws JSONException {
        JSONObject obj = new JSONObject();
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (e.getValue() != null) obj.put(e.getKey(), e.getValue());
        }
        return obj;
    }

    /**
     * Serialises a Map to a human-readable JSON string for error-logging.
     * Shows the exact payload that was sent to Supabase — including any
     * negative local IDs that might be causing the rejection.
     * Uses toString() directly (not JSON) so null fields are visible as "null".
     */
    private String mapToJsonPayloadForLogging(Map<String, Object> map) {
        StringBuilder sb = new StringBuilder("{ ");
        boolean first = true;
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (!first) sb.append(", ");
            first = false;
            sb.append("\"").append(e.getKey()).append("\": ");
            Object v = e.getValue();
            if (v instanceof String) {
                sb.append("\"").append(v).append("\"");
            } else {
                sb.append(v);   // shows null, numbers, booleans as their toString()
            }
        }
        sb.append(" }");
        return sb.toString();
    }
}
