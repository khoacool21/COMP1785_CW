package com.example.comp1786_main;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class ExpenseListActivity extends AppCompatActivity
        implements ExpenseAdapter.OnExpenseClickListener {

    public static final String EXTRA_PROJECT_ID   = "projectId";
    public static final String EXTRA_PROJECT_NAME = "projectName";
    public static final String EXTRA_PROJECT_CODE = "projectCode";
    public static final String EXTRA_BUDGET       = "budget";

    private ExpenseAdapter adapter;
    private DatabaseHelper  db;
    private long            projectId;
    private String          projectCode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_expense_list);

        db = new DatabaseHelper(this);

        // Resolve the CURRENT local project id from the stable project_code.
        // project_code never changes across syncs; the local row id can change.
        projectCode = getIntent().getStringExtra(EXTRA_PROJECT_CODE);
        String projectName = getIntent().getStringExtra(EXTRA_PROJECT_NAME);
        String budgetStr  = getIntent().getStringExtra(EXTRA_BUDGET);
        if (projectCode != null) {
            projectId = db.getProjectIdByCode(projectCode);
        } else {
            // Fallback for intents that only carry the old id
            projectId = getIntent().getLongExtra(EXTRA_PROJECT_ID, -1);
        }

        // Back to project detail
        Button btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        // Header
        ((TextView) findViewById(R.id.tvProjectName)).setText(projectName);

        // Setup RecyclerView
        RecyclerView recycler = findViewById(R.id.recyclerExpenses);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ExpenseAdapter(null, this);
        recycler.setAdapter(adapter);

        loadExpenses();

        // Add expense button
        Button btnAdd = findViewById(R.id.btnAddExpense);
        btnAdd.setOnClickListener(v -> {
            Intent intent = new Intent(this, AddExpenseActivity.class);
            intent.putExtra(AddExpenseActivity.EXTRA_PROJECT_ID,   projectId);
            intent.putExtra(AddExpenseActivity.EXTRA_PROJECT_NAME, projectName);
            intent.putExtra(AddExpenseActivity.EXTRA_PROJECT_CODE, projectCode);
            startActivity(intent);
        });
    }

    private void loadExpenses() {
        // Always query by project_code, NOT by local row id.
        // After a project syncs, its local SQLite row id changes (negative → positive cloud id).
        // Querying by project_code always resolves the correct current row id.
        List<String[]> expenses = (projectCode != null)
                ? db.getExpensesForProjectByCode(projectCode)
                : db.getExpensesForProject(projectId);
        adapter.updateList(expenses);

        TextView tvEmpty = findViewById(R.id.tvEmpty);
        tvEmpty.setVisibility(expenses.isEmpty() ? View.VISIBLE : View.GONE);

        double total = db.getTotalExpensesForProject(projectId);
        String budgetStr = getIntent().getStringExtra(EXTRA_BUDGET);
        String budgetDisplay = "";
        if (budgetStr != null) {
            try {
                double budget = Double.parseDouble(budgetStr);
                budgetDisplay = String.format("  |  Budget: \u00A3%.2f", budget);
            } catch (NumberFormatException ignored) {}
        }
        ((TextView) findViewById(R.id.tvTotal))
                .setText(String.format("Total Expenses: \u00A3%.2f%s", total, budgetDisplay));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Re-resolve the project id on every resume in case sync changed it
        if (projectCode != null) {
            projectId = db.getProjectIdByCode(projectCode);
        }
        loadExpenses();
    }

    @Override
    public void onItemClick(String[] expenseRow) {
        Intent intent = new Intent(this, EditExpenseActivity.class);
        intent.putExtra(EditExpenseActivity.EXTRA_EXPENSE_ID,
                Long.parseLong(expenseRow[DatabaseHelper.IDX_EXP_ID]));
        intent.putExtra(EditExpenseActivity.EXTRA_PROJECT_ID,   projectId);
        intent.putExtra(EditExpenseActivity.EXTRA_PROJECT_NAME,
                getIntent().getStringExtra(EXTRA_PROJECT_NAME));
        intent.putExtra(EditExpenseActivity.EXTRA_PROJECT_CODE,
                projectCode);
        startActivity(intent);
    }
}