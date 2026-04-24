package com.example.comp1786_main;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.textfield.TextInputEditText;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
public class ProjectListActivity extends AppCompatActivity
        implements ProjectAdapter.OnProjectActionListener {

    private ProjectAdapter  adapter;
    private DatabaseHelper   db;
    private final Handler    debounceHandler = new Handler(Looper.getMainLooper());
    private Runnable         debounceRunnable;

    // Views
    private EditText           etSearch;
    private TextInputEditText  etManagerFilter;
    private TextInputEditText  etDateFrom;
    private TextInputEditText  etDateTo;
    private AutoCompleteTextView spinnerStatus;  // replaces Spinner
    private LinearLayout        advancedPanel;
    private TextView           tvResultsInfo;
    private ImageButton         btnClearFilters;
    private ImageButton         btnAdvancedToggle;

    // Status options — matches AddProjectActivity exactly
    private static final String[] STATUS_OPTIONS = {
            "All Statuses", "Active", "On Hold", "Completed"
    };

    private boolean isAdvancedOpen = false;

    private boolean hasActiveFilters() {
        return !isTextEmpty(etSearch)
                || !isTextEmpty(etManagerFilter)
                || !isTextEmpty(etDateFrom)
                || !isTextEmpty(etDateTo)
                || (spinnerStatus.getText().toString().length() > 0
                    && !STATUS_OPTIONS[0].equals(spinnerStatus.getText().toString()));
    }

    private boolean isTextEmpty(EditText et) {
        return et.getText() == null || et.getText().toString().trim().isEmpty();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_project_list);

        // ── Auth guard ──────────────────────────────────────────────────────────
        SessionManager sessionManager = new SessionManager(this);
        if (!sessionManager.isAdmin()) {
            // Not logged in as admin → redirect to login
            Intent loginIntent = new Intent(this, LoginActivity.class);
            loginIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(loginIntent);
            finish();
            return;
        }
        // ── Auth guard end ─────────────────────────────────────────────────────

        db = new DatabaseHelper(this);

        bindViews();
        setupRecyclerView();
        setupBasicSearch();
        setupAdvancedPanel();
        setupTopButtons();
    }

    // ── Bind views ──────────────────────────────────────────────────────────────
    private void bindViews() {
        etSearch          = findViewById(R.id.etSearch);
        etManagerFilter   = findViewById(R.id.etManagerFilter);
        etDateFrom        = findViewById(R.id.etDateFrom);
        etDateTo          = findViewById(R.id.etDateTo);
        spinnerStatus     = findViewById(R.id.spinnerStatus);
        advancedPanel     = findViewById(R.id.advancedPanel);
        tvResultsInfo     = findViewById(R.id.tvResultsInfo);
        btnClearFilters   = findViewById(R.id.btnClearFilters);
        btnAdvancedToggle = findViewById(R.id.btnAdvancedToggle);

        // Material 3 exposed dropdown for status — matches the layout style
        ArrayAdapter<String> spinAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, STATUS_OPTIONS);
        spinnerStatus.setAdapter(spinAdapter);
        spinnerStatus.setText(STATUS_OPTIONS[0], false);

        // Auto-trigger search when status changes
        spinnerStatus.setOnItemClickListener((parent, v, pos, id) -> runQuery());
    }

    // ── RecyclerView ───────────────────────────────────────────────────────────
    private void setupRecyclerView() {
        RecyclerView recycler = findViewById(R.id.recyclerProjects);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProjectAdapter(db.getAllProjects(), this);
        recycler.setAdapter(adapter);
    }

    // ── Basic search (debounced, on every keystroke) ───────────────────────────
    private void setupBasicSearch() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void afterTextChanged(Editable s) {
                debounceHandler.removeCallbacks(debounceRunnable);
                debounceRunnable = () -> {
                    runQuery();
                    updateClearButtonVisibility();
                };
                debounceHandler.postDelayed(debounceRunnable, 300);
            }
        });

        btnClearFilters.setOnClickListener(v -> clearAllFilters());
    }

    // ── Advanced panel ──────────────────────────────────────────────────────────
    private void setupAdvancedPanel() {
        // Toggle filter panel
        btnAdvancedToggle.setOnClickListener(v -> {
            isAdvancedOpen = !isAdvancedOpen;
            advancedPanel.setVisibility(isAdvancedOpen ? View.VISIBLE : View.GONE);
        });

        // Manager filter: debounce + auto-search on change
        etManagerFilter.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void afterTextChanged(Editable s) {
                debounceHandler.removeCallbacks(debounceRunnable);
                debounceRunnable = () -> {
                    runQuery();
                    updateClearButtonVisibility();
                };
                debounceHandler.postDelayed(debounceRunnable, 300);
            }
        });

        // Date pickers — DD/MM/YYYY
        etDateFrom.setOnClickListener(v -> showDatePicker(etDateFrom));
        etDateTo  .setOnClickListener(v -> showDatePicker(etDateTo));

        // Clear advanced filters
        Button btnClearAdvanced = findViewById(R.id.btnClearAdvanced);
        btnClearAdvanced.setOnClickListener(v -> {
            etManagerFilter.setText("");
            etDateFrom.setText("");
            etDateTo.setText("");
            spinnerStatus.setText(STATUS_OPTIONS[0], false);
            runQuery();
            updateClearButtonVisibility();
        });
    }

    // ── Top buttons ─────────────────────────────────────────────────────────────
    private void setupTopButtons() {
        Button btnAdd = findViewById(R.id.btnAddNew);
        btnAdd.setOnClickListener(v ->
                startActivity(new Intent(this, AddProjectActivity.class)));

        Button btnSync = findViewById(R.id.btnSyncCloud);
        btnSync.setOnClickListener(v ->
                startActivity(new Intent(this, SyncActivity.class)));

        Button btnReset = findViewById(R.id.btnResetDb);
        btnReset.setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Reset Database")
                        .setMessage("This will delete ALL local projects and expenses. Are you sure?")
                        .setPositiveButton("Delete All", (d, w) -> {
                            db.resetDatabase();
                            clearAllFilters();
                            adapter.updateList(db.getAllProjects());
                        })
                        .setNegativeButton("Cancel", null)
                        .show());
    }

    // ── Date picker ─────────────────────────────────────────────────────────────
    private void showDatePicker(TextInputEditText target) {
        Calendar cal = Calendar.getInstance();
        new DatePickerDialog(this,
                (view, year, month, day) -> {
                    String date = String.format(Locale.UK, "%02d/%02d/%04d", day, month + 1, year);
                    target.setText(date);
                    debounceHandler.removeCallbacks(debounceRunnable);
                    debounceRunnable = () -> {
                        runQuery();
                        updateClearButtonVisibility();
                    };
                    debounceHandler.postDelayed(debounceRunnable, 300);
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        ).show();
    }

    // ── Core query runner ───────────────────────────────────────────────────────
    private void runQuery() {
        List<String[]> results;

        String textQuery = isTextEmpty(etSearch) ? null : etSearch.getText().toString().trim();

        // Check if any filter is active
        boolean hasFilters = !isTextEmpty(etManagerFilter)
                || !isTextEmpty(etDateFrom)
                || !isTextEmpty(etDateTo)
                || spinnerStatus.getText().toString().length() > 0;

        if (textQuery == null && !hasFilters) {
            // No filters at all — show everything
            results = db.getAllProjects();
            tvResultsInfo.setVisibility(View.GONE);
        } else {
            String manager   = isTextEmpty(etManagerFilter) ? null
                    : etManagerFilter.getText().toString().trim();
            String dateFrom  = isTextEmpty(etDateFrom) ? null
                    : etDateFrom.getText().toString().trim();
            String dateTo    = isTextEmpty(etDateTo) ? null
                    : etDateTo.getText().toString().trim();
            String selectedStatus = spinnerStatus.getText().toString();
            String status = (selectedStatus != null && !selectedStatus.isEmpty()
                    && !STATUS_OPTIONS[0].equals(selectedStatus)) ? selectedStatus : null;

            results = db.advancedSearchProjects(textQuery, status, manager, dateFrom, dateTo);

            // Results info
            tvResultsInfo.setText(String.format(Locale.getDefault(),
                    "%d project%s found", results.size(), results.size() == 1 ? "" : "s"));
            tvResultsInfo.setVisibility(View.VISIBLE);
        }

        adapter.updateList(results);

        if (results.isEmpty() && (textQuery != null || hasFilters)) {
            Toast.makeText(this, R.string.search_no_results, Toast.LENGTH_SHORT).show();
        }
    }

    // ── Clear all filters ───────────────────────────────────────────────────────
    private void clearAllFilters() {
        etSearch.setText("");
        etManagerFilter.setText("");
        etDateFrom.setText("");
        etDateTo.setText("");
        spinnerStatus.setText(STATUS_OPTIONS[0], false);
        if (isAdvancedOpen) {
            isAdvancedOpen = false;
            advancedPanel.setVisibility(View.GONE);
        }
        adapter.updateList(db.getAllProjects());
        tvResultsInfo.setVisibility(View.GONE);
        updateClearButtonVisibility();
    }

    private void updateClearButtonVisibility() {
        btnClearFilters.setVisibility(hasActiveFilters() ? View.VISIBLE : View.GONE);
    }

    // ── Delete project ──────────────────────────────────────────────────────────
    @Override
    public void onDelete(int position, long projectDbId) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Project")
                .setMessage("Delete this project and all its expenses?")
                .setPositiveButton("Delete", (d, w) -> {
                    db.deleteProject(projectDbId);
                    adapter.removeItem(position);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ── Item click ─────────────────────────────────────────────────────────────
    @Override
    public void onItemClick(String[] p) {
        Intent intent = new Intent(this, ProjectDetailActivity.class);
        intent.putExtra("projectId",   p[DatabaseHelper.IDX_CODE]);
        intent.putExtra("projectName", p[DatabaseHelper.IDX_NAME]);
        intent.putExtra("description", p[DatabaseHelper.IDX_DESC]);
        intent.putExtra("startDate",   p[DatabaseHelper.IDX_START]);
        intent.putExtra("endDate",     p[DatabaseHelper.IDX_END]);
        intent.putExtra("manager",     p[DatabaseHelper.IDX_MGR]);
        intent.putExtra("status",      p[DatabaseHelper.IDX_STATUS]);
        intent.putExtra("budget",      p[DatabaseHelper.IDX_BUDGET]);
        intent.putExtra("special",     p[DatabaseHelper.IDX_SPEC]);
        intent.putExtra("client",      p[DatabaseHelper.IDX_CLIENT]);
        intent.putExtra(ProjectDetailActivity.KEY_DB_ID,
                Long.parseLong(p[DatabaseHelper.IDX_ID]));
        intent.putExtra(ProjectDetailActivity.KEY_IS_NEW, false);
        startActivity(intent);
    }

    // ── Resume ──────────────────────────────────────────────────────────────────
    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null) runQuery();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        debounceHandler.removeCallbacksAndMessages(null);
    }

    // ── Toolbar menu ─────────────────────────────────────────────────────────────
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_project_list, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_logout) {
            new SessionManager(this).clearSession();
            Intent loginIntent = new Intent(this, LoginActivity.class);
            loginIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(loginIntent);
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
