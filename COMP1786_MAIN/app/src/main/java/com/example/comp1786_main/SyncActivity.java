package com.example.comp1786_main;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;
import java.util.Map;

/**
 * Manual cloud sync screen.
 * Shows counts of synced vs pending records for both projects and expenses.
 * User taps "Sync to Cloud" to push all pending local data to Supabase.
 */
public class SyncActivity extends AppCompatActivity {

    private TextView tvProjectsSynced, tvProjectsPending, tvProjectsTotal;
    private TextView tvExpensesSynced, tvExpensesPending, tvExpensesTotal;
    private TextView tvStatus, tvResultTitle, tvResultDetail;
    private View     cardResult;
    private Button   btnSync, btnBack;
    private ProgressBar progressBar;

    private DatabaseHelper db;
    private boolean isSyncing = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sync);

        db = new DatabaseHelper(this);

        // Wire views
        tvProjectsSynced   = findViewById(R.id.tvProjectsSynced);
        tvProjectsPending   = findViewById(R.id.tvProjectsPending);
        tvProjectsTotal     = findViewById(R.id.tvProjectsTotal);
        tvExpensesSynced   = findViewById(R.id.tvExpensesSynced);
        tvExpensesPending  = findViewById(R.id.tvExpensesPending);
        tvExpensesTotal    = findViewById(R.id.tvExpensesTotal);
        tvStatus           = findViewById(R.id.tvStatus);
        tvResultTitle      = findViewById(R.id.tvResultTitle);
        tvResultDetail     = findViewById(R.id.tvResultDetail);
        cardResult         = findViewById(R.id.cardResult);
        btnSync            = findViewById(R.id.btnSync);
        btnBack            = findViewById(R.id.btnBack);
        progressBar        = findViewById(R.id.progressBar);

        // Load counts
        refreshCounts();

        // Sync button
        btnSync.setOnClickListener(v -> {
            if (isSyncing) return;
            startSync();
        });

        // Back button
        btnBack.setOnClickListener(v -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshCounts();
    }

    private void refreshCounts() {
        // Projects
        int projSynced  = db.getSyncedProjectCount();
        int projPending = db.getUnsyncedProjectCount();
        tvProjectsSynced.setText(String.valueOf(projSynced));
        tvProjectsPending.setText(String.valueOf(projPending));
        tvProjectsTotal.setText(String.valueOf(projSynced + projPending));

        // Expenses
        int expSynced  = db.getSyncedExpenseCount();
        int expPending = db.getUnsyncedExpenseCount();
        tvExpensesSynced.setText(String.valueOf(expSynced));
        tvExpensesPending.setText(String.valueOf(expPending));
        tvExpensesTotal.setText(String.valueOf(expSynced + expPending));
    }

    private void startSync() {
        // Hide previous result
        cardResult.setVisibility(View.GONE);
        tvStatus.setText("");
        tvResultDetail.setText("");

        // Show progress
        isSyncing = true;
        btnSync.setEnabled(false);
        btnSync.setText("Checking connection...");
        progressBar.setVisibility(View.VISIBLE);

        // 1. Lightweight connection health-check before attempting any sync
        SupabaseClient.getInstance().init(this);  // ensure DatabaseHelper is ready for FK lookups
        SupabaseClient.getInstance().checkConnection(
                new SupabaseCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        runOnUiThread(() -> btnSync.setText("Syncing..."));
                        // Connection OK — proceed with push-first cycle.
                        // STRICT ORDER: always push before pull so pending local data
                        // is sent to cloud before it can be overwritten by pull logic.
                        syncProjects(() -> {
                            // 2. Push pending local projects to Supabase first.
                            //    This populates cloud_id on local project rows, which
                            //    allows expense FKs (project_id) to resolve correctly.
                            syncExpenses(() -> {
                                // 3. Push pending local expenses BEFORE pullExpensesFromCloud.
                                //    This sends local-only data to cloud while it still exists
                                //    locally, before any pull logic can touch it.
                                pullProjectsFromCloud(() -> {
                                    // 4. Pull expenses from cloud last.
                                    //    Cloud-sourced rows are now marked synced so they will
                                    //    NOT be overwritten by the pull logic.
                                    pullExpensesFromCloud(() -> {
                                        runOnUiThread(() -> {
                                            isSyncing = false;
                                            btnSync.setEnabled(true);
                                            btnSync.setText("Sync to Cloud");
                                            progressBar.setVisibility(View.GONE);

                                            // Show result
                                            int projSynced = db.getSyncedProjectCount();
                                            int expSynced  = db.getSyncedExpenseCount();
                                            tvStatus.setText("Done!");

                                            tvResultDetail.setText(
                                                    "Projects synced: " + projSynced
                                                    + "\nExpenses synced: " + expSynced);
                                            tvResultTitle.setText("Sync Complete!");
                                            cardResult.setVisibility(View.VISIBLE);

                                            // Refresh counts
                                            refreshCounts();
                                        });
                                    });
                                });
                            });
                        });
                    }

                    @Override
                    public void onFailure(Exception e) {
                        runOnUiThread(() -> {
                            isSyncing = false;
                            btnSync.setEnabled(true);
                            btnSync.setText("Sync to Cloud");
                            progressBar.setVisibility(View.GONE);
                            tvStatus.setText("Connection failed");
                            tvResultTitle.setText("Sync Failed!");
                            tvResultDetail.setText(
                                    "Could not reach Supabase.\n\n"
                                    + "Check:\n"
                                    + "1. Is your device online?\n"
                                    + "2. Is the Supabase project still active?\n"
                                    + "3. Is the ANON_KEY valid?\n\n"
                                    + "Error: " + e.getMessage());
                            cardResult.setVisibility(View.VISIBLE);
                        });
                    }
                });
    }

    private void syncProjects(Runnable onDone) {
        List<String[]> pendingProjects = db.getUnsyncedProjects();
        if (pendingProjects.isEmpty()) {
            onDone.run();
            return;
        }

        syncProjectsRecursive(pendingProjects, 0, onDone);
    }

    private void syncProjectsRecursive(List<String[]> projects, int index, Runnable onDone) {
        if (index >= projects.size()) {
            onDone.run();
            return;
        }
        String[] row = projects.get(index);
        long localId = Long.parseLong(row[DatabaseHelper.IDX_ID]);

        SupabaseClient.getInstance().syncProjectToCloud(row,
                new SupabaseCallback<Long>() {
                    @Override public void onSuccess(Long cloudId) {
                        try {
                            if (cloudId > 0) {
                                // Update local row: replace local id with cloud id, cascade expenses
                                db.updateProjectCloudId(localId, cloudId);
                            } else {
                                db.markProjectSynced(localId);
                            }
                        } catch (Exception e) {
                            Log.e("SyncActivity", "syncProjectsRecursive: failed to apply cloud id="
                                    + cloudId + " to local project id=" + localId, e);
                            db.markProjectSyncFailed(localId);
                        }
                        final int i = index;
                        final int total = projects.size();
                        runOnUiThread(() ->
                                tvStatus.setText("Syncing projects... "
                                        + (i + 1) + "/" + total));
                        syncProjectsRecursive(projects, index + 1, onDone);
                    }
                    @Override public void onFailure(Exception e) {
                        db.markProjectSyncFailed(localId);
                        syncProjectsRecursive(projects, index + 1, onDone);
                    }
                });
    }

    private void syncExpenses(Runnable onDone) {
        List<String[]> pendingExpenses = db.getUnsyncedExpenses();
        Log.d("SyncActivity", "syncExpenses: found " + pendingExpenses.size() + " pending expenses");
        for (String[] exp : pendingExpenses) {
            Log.d("SyncActivity", "  PENDING EXPENSE: localId=" + exp[DatabaseHelper.IDX_EXP_ID]
                    + "  cloud_project_id='" + exp[DatabaseHelper.IDX_EXP_CLOUD_PROJ] + "'"
                    + "  local project_id=" + exp[DatabaseHelper.IDX_EXP_PROJ]
                    + "  amount=" + exp[DatabaseHelper.IDX_EXP_AMOUNT]
                    + "  type=" + exp[DatabaseHelper.IDX_EXP_TYPE]
                    + "  status=" + exp[DatabaseHelper.IDX_EXP_SYNC]);
        }
        if (pendingExpenses.isEmpty()) {
            onDone.run();
            return;
        }
        syncExpensesRecursive(pendingExpenses, 0, onDone);
    }

    private void syncExpensesRecursive(List<String[]> expenses, int index, Runnable onDone) {
        if (index >= expenses.size()) {
            Log.d("SyncActivity", "syncExpensesRecursive: DONE — all " + expenses.size() + " expenses processed");
            onDone.run();
            return;
        }

        String[] row = expenses.get(index);
        long localId = Long.parseLong(row[DatabaseHelper.IDX_EXP_ID]);

        // Resolve Supabase project id for this expense.
        // Priority: cloud_project_id on expense row > getProjectCloudId lookup.
        long cloudProjectId = -1;
        String storedCloudProj = row[DatabaseHelper.IDX_EXP_CLOUD_PROJ];
        if (storedCloudProj != null && !storedCloudProj.trim().isEmpty()) {
            try { cloudProjectId = Long.parseLong(storedCloudProj.trim()); } catch (Exception ignored) {}
        }
        if (cloudProjectId < 0) {
            try {
                long localProjId = Long.parseLong(row[DatabaseHelper.IDX_EXP_PROJ]);
                cloudProjectId = db.getProjectCloudId(localProjId);
            } catch (Exception ignored) {}
        }

        // Validate: reject the push if cloud_project_id cannot be resolved.
        // Supabase will reject with a FK violation if project_id is null or invalid.
        if (cloudProjectId < 0) {
            Log.w("SyncActivity", "syncExpensesRecursive: SKIP expense id=" + localId
                    + " — cloud_project_id could not be resolved."
                    + "  cloud_project_id field='" + storedCloudProj
                    + "'  local project_id=" + row[DatabaseHelper.IDX_EXP_PROJ]
                    + "  (parent project may not be synced yet)");
            db.markExpenseSyncFailed(localId);
            syncExpensesRecursive(expenses, index + 1, onDone);
            return;
        }

        final long resolvedCloudId = cloudProjectId;

        Log.d("SyncActivity", "syncExpensesRecursive: pushing expense id=" + localId
                + " → cloud project_id=" + resolvedCloudId);

        runOnUiThread(() -> tvStatus.setText("Syncing expenses... "
                + (index + 1) + "/" + expenses.size()));

        // Existing synced expenses keep their positive cloud id locally, so edits
        // must PATCH that cloud row. Only negative local ids should POST a new row.
        SupabaseClient.getInstance().syncExpenseToCloud(row, resolvedCloudId,
                new SupabaseCallback<Long>() {
                    @Override public void onSuccess(Long cloudExpenseId) {
                        Log.d("SyncActivity", "syncExpenseToCloud SUCCESS: localId=" + localId
                                + " → cloudExpenseId=" + cloudExpenseId);
                        if (localId > 0) {
                            // This row already represents a real cloud expense.
                            // PATCH updated the existing row, so only clear the dirty flag.
                            db.markExpenseSynced(localId);
                        } else if (cloudExpenseId > 0) {
                            db.updateExpenseCloudId(localId, cloudExpenseId);
                        } else {
                            Log.w("SyncActivity", "  cloudExpenseId was " + cloudExpenseId
                                    + " — Supabase did not return an id. Falling back to markExpenseSynced.");
                            db.markExpenseSynced(localId);
                        }
                        syncExpensesRecursive(expenses, index + 1, onDone);
                    }
                    @Override public void onFailure(Exception e) {
                        Log.e("SyncActivity", "syncExpenseToCloud FAILED: localId=" + localId
                                + " → marking failed. Error: " + e.getMessage());
                        db.markExpenseSyncFailed(localId);
                        syncExpensesRecursive(expenses, index + 1, onDone);
                    }
                });
    }

    // ════════════════════════════════════════════════════════════════════════
    // PULL FROM SUPABASE
    // ════════════════════════════════════════════════════════════════════════

    private List<Map<String, Object>> lastCloudProjects;

    private void pullProjectsFromCloud(Runnable onDone) {
        runOnUiThread(() -> tvStatus.setText("Fetching projects from Supabase..."));

        SupabaseClient.getInstance().fetchProjectsFromCloud(
                new SupabaseCallback<List<Map<String, Object>>>() {
                    @Override
                    public void onSuccess(List<Map<String, Object>> projects) {
                        int newCount = 0;
                        int updatedCount = 0;
                        int failedCount = 0;
                        for (Map<String, Object> row : projects) {
                            try {
                                boolean wasNew = db.upsertProjectFromCloud(row);
                                if (wasNew) newCount++;
                                else updatedCount++;
                            } catch (Exception e) {
                                failedCount++;
                                Log.e("SyncActivity", "pullProjectsFromCloud: failed for code="
                                        + row.get("project_code") + " id=" + row.get("id"), e);
                            }
                        }
                        final int fNew = newCount;
                        final int fUpdated = updatedCount;
                        final int fFailed = failedCount;
                        // Store for use when inserting expenses
                        lastCloudProjects = projects;
                        runOnUiThread(() -> {
                            String detail = tvResultDetail.getText().toString();
                            tvResultDetail.setText(detail
                                    + "\nProjects pulled: " + fNew + " new, "
                                    + fUpdated + " updated"
                                    + (fFailed > 0 ? ", " + fFailed + " failed" : ""));
                            refreshCounts();
                            onDone.run();
                        });
                    }

                    @Override
                    public void onFailure(Exception e) {
                        lastCloudProjects = null;
                        runOnUiThread(() -> {
                            String detail = tvResultDetail.getText().toString();
                            tvResultDetail.setText(detail
                                    + "\nProjects pull failed: " + e.getMessage());
                            refreshCounts();
                            onDone.run();
                        });
                    }
                });
    }

    private void pullExpensesFromCloud(Runnable onDone) {
        runOnUiThread(() -> tvStatus.setText("Fetching expenses from Supabase..."));

        SupabaseClient.getInstance().fetchExpensesFromCloud(
                new SupabaseCallback<List<Map<String, Object>>>() {
                    @Override
                    public void onSuccess(List<Map<String, Object>> expenses) {
                        int newCount = 0;
                        int updatedCount = 0;
                        int skippedCount = 0;

                        Log.d("SyncActivity", "pullExpensesFromCloud: received " + expenses.size()
                                + " expenses from Supabase. local projects available: "
                                + (lastCloudProjects != null ? lastCloudProjects.size() : "null"));

                        for (Map<String, Object> row : expenses) {
                            // Resolve cloud project id → local project id using project_code
                            long cloudProjectId;
                            try {
                                cloudProjectId = ((Number) row.get("project_id")).longValue();
                            } catch (Exception e) {
                                cloudProjectId = -1;
                            }
                            long localProjectId = db.getLocalProjectIdByCloudIdFromMap(
                                    cloudProjectId, lastCloudProjects);

                            Log.d("SyncActivity", "  expense id=" + row.get("id")
                                    + " cloud project_id=" + cloudProjectId
                                    + " → resolved local project_id=" + localProjectId);

                            boolean wasNew = db.upsertExpenseFromCloud(row, localProjectId);
                            if (localProjectId < 0) {
                                skippedCount++;
                            } else if (wasNew) {
                                newCount++;
                            } else {
                                updatedCount++;
                            }
                        }
                        final int fNew = newCount;
                        final int fUpdated = updatedCount;
                        final int fSkipped = skippedCount;
                        runOnUiThread(() -> {
                            String detail = tvResultDetail.getText().toString();
                            String skipMsg = fSkipped > 0 ? " (" + fSkipped + " skipped — no matching project)" : "";
                            tvResultDetail.setText(detail
                                    + "\nExpenses pulled: " + fNew + " new, "
                                    + fUpdated + " updated" + skipMsg);
                            refreshCounts();
                            onDone.run();
                        });
                    }

                    @Override
                    public void onFailure(Exception e) {
                        Log.e("SyncActivity", "pullExpensesFromCloud FAILED", e);
                        runOnUiThread(() -> {
                            String detail = tvResultDetail.getText().toString();
                            tvResultDetail.setText(detail
                                    + "\nExpenses pull failed: " + e.getMessage());
                            refreshCounts();
                            onDone.run();
                        });
                    }
                });
    }
}
