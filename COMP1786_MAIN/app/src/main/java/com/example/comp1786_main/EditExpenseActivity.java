package com.example.comp1786_main;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.Calendar;

public class EditExpenseActivity extends AppCompatActivity {

    public static final String EXTRA_EXPENSE_ID  = "expenseId";
    public static final String EXTRA_PROJECT_ID  = "projectId";
    public static final String EXTRA_PROJECT_NAME = "projectName";
    public static final String EXTRA_PROJECT_CODE = "projectCode";

    private EditText etExpenseCode, etDate, etAmount, etClaimant, etDescription, etLocation;
    private Spinner  spinnerCurrency, spinnerType, spinnerPaymentMethod, spinnerStatus;
    private DatabaseHelper db;
    private long     expenseId, projectId;
    private int      selYear, selMonth, selDay;

    // Cached values loaded from the expense row so setupSpinners() can
    // set correct selections after adapters are attached
    private String loadedCurrency, loadedType, loadedPaymentMethod, loadedStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_expense);

        expenseId  = getIntent().getLongExtra(EXTRA_EXPENSE_ID, -1);
        String projName = getIntent().getStringExtra(EXTRA_PROJECT_NAME);
        String projectCode = getIntent().getStringExtra(EXTRA_PROJECT_CODE);

        db = new DatabaseHelper(this);

        // Resolve the CURRENT local project id from the stable project_code.
        // project_code never changes across syncs; the local row id can change.
        projectId = getIntent().getLongExtra(EXTRA_PROJECT_ID, -1);
        if (projectCode != null) {
            long resolved = db.getProjectIdByCode(projectCode);
            if (resolved != -1) projectId = resolved;
        }

        // Back button
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        ((TextView) findViewById(R.id.tvProjectName)).setText(projName);

        etExpenseCode        = findViewById(R.id.etExpenseCode);
        etDate               = findViewById(R.id.etDate);
        etAmount             = findViewById(R.id.etAmount);
        etClaimant           = findViewById(R.id.etClaimant);
        etDescription        = findViewById(R.id.etDescription);
        etLocation           = findViewById(R.id.etLocation);
        spinnerCurrency      = findViewById(R.id.spinnerCurrency);
        spinnerType          = findViewById(R.id.spinnerType);
        spinnerPaymentMethod = findViewById(R.id.spinnerPaymentMethod);
        spinnerStatus        = findViewById(R.id.spinnerStatus);

        setupDatePicker();
        loadExpense();  // loads data first, including spinner selections
        setupSpinners(); // setupSpinners() sets correct initial selections from loaded data

        findViewById(R.id.btnUpdate).setOnClickListener(v -> validateAndUpdate());
        findViewById(R.id.btnDelete).setOnClickListener(v -> confirmDelete());
    }

    private void setupSpinners() {
        String[] typeOptions = Expense.typeOptionsFor(loadedType);
        String[] paymentMethodOptions = Expense.paymentMethodOptionsFor(loadedPaymentMethod);
        String[] statusOptions = Expense.statusOptionsFor(loadedStatus);

        spinnerCurrency.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, Expense.CURRENCIES));
        spinnerType.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, typeOptions));
        spinnerPaymentMethod.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, paymentMethodOptions));
        spinnerStatus.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, statusOptions));

        // Restore saved selections after adapters are attached
        if (loadedCurrency != null)
            spinnerCurrency.setSelection(Expense.currencyIndex(loadedCurrency));
        if (loadedType != null)
            spinnerType.setSelection(Expense.indexOfValue(typeOptions, loadedType));
        if (loadedPaymentMethod != null)
            spinnerPaymentMethod.setSelection(Expense.indexOfValue(paymentMethodOptions, loadedPaymentMethod));
        if (loadedStatus != null)
            spinnerStatus.setSelection(Expense.indexOfValue(statusOptions, loadedStatus));
    }

    private void setupDatePicker() {
        etDate.setOnClickListener(v -> new DatePickerDialog(this,
                (view, year, month, dayOfMonth) -> {
                    selYear = year; selMonth = month; selDay = dayOfMonth;
                    updateDateDisplay();
                }, selYear, selMonth, selDay).show());
    }

    private void updateDateDisplay() {
        etDate.setText(String.format("%02d/%02d/%04d", selDay, selMonth + 1, selYear));
    }

    private void loadExpense() {
        String[] row = db.getExpenseById(expenseId);
        if (row == null) {
            Toast.makeText(this, "Expense not found", Toast.LENGTH_SHORT).show();
            finish(); return;
        }
        String date = row[DatabaseHelper.IDX_EXP_DATE];
        String[] parts = date.split("/");
        selDay   = Integer.parseInt(parts[0]);
        selMonth = Integer.parseInt(parts[1]) - 1;
        selYear  = Integer.parseInt(parts[2]);
        updateDateDisplay();

        etExpenseCode.setText(row[DatabaseHelper.IDX_EXP_CODE]);
        etAmount.setText(row[DatabaseHelper.IDX_EXP_AMOUNT]);
        etClaimant.setText(row[DatabaseHelper.IDX_EXP_CLAIM]);
        etDescription.setText(row[DatabaseHelper.IDX_EXP_DESC]);
        etLocation.setText(row[DatabaseHelper.IDX_EXP_LOC]);

        // Cache values so setupSpinners() can set correct selections after adapters attach
        loadedCurrency       = row[DatabaseHelper.IDX_EXP_CURR];
        loadedType           = row[DatabaseHelper.IDX_EXP_TYPE];
        loadedPaymentMethod  = row[DatabaseHelper.IDX_EXP_PAYM];
        loadedStatus         = row[DatabaseHelper.IDX_EXP_STATUS];
    }

    private String getFormattedDate() {
        return String.format("%02d/%02d/%04d", selDay, selMonth + 1, selYear);
    }

    private void validateAndUpdate() {
        String expenseCode = Expense.normalizeExpenseCode(etExpenseCode.getText().toString());
        if (expenseCode.isEmpty()) {
            etExpenseCode.setError("Expense ID is required");
            etExpenseCode.requestFocus();
            return;
        }
        if (db.expenseCodeExists(expenseCode, expenseId)) {
            etExpenseCode.setError("Expense ID already exists");
            etExpenseCode.requestFocus();
            return;
        }
        if (etDate.getText().toString().trim().isEmpty()) {
            etDate.setError("Date is required"); etDate.requestFocus(); return;
        }
        String amountStr = etAmount.getText().toString().trim();
        if (amountStr.isEmpty()) {
            etAmount.setError("Amount is required"); etAmount.requestFocus(); return;
        }
        double amount;
        try {
            amount = Double.parseDouble(amountStr);
            if (amount <= 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            etAmount.setError("Enter a valid positive amount"); etAmount.requestFocus(); return;
        }
        String claimant = etClaimant.getText().toString().trim();
        if (claimant.isEmpty()) {
            etClaimant.setError("Claimant name is required"); etClaimant.requestFocus(); return;
        }
        if (projectId == -1 || projectId == 0) {
            Toast.makeText(this, "Project could not be resolved. Please reopen the project and try again.", Toast.LENGTH_SHORT).show();
            return;
        }

        int rows = db.updateExpense(
                expenseId, projectId, expenseCode,
                getFormattedDate(),
                amount,
                String.valueOf(spinnerCurrency.getSelectedItem()),
                String.valueOf(spinnerType.getSelectedItem()),
                String.valueOf(spinnerPaymentMethod.getSelectedItem()),
                claimant,
                String.valueOf(spinnerStatus.getSelectedItem()),
                etDescription.getText().toString().trim(),
                etLocation.getText().toString().trim()
        );

        if (rows > 0) {
            // Data saved to local SQLite only — offline-first.
            // updateExpense() already set sync_status = "pending".
            Toast.makeText(this, "Expense updated locally!", Toast.LENGTH_SHORT).show();
            finish();
        } else {
            Toast.makeText(this, "Update failed", Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle("Delete Expense")
                .setMessage("Are you sure you want to delete this expense?")
                .setPositiveButton("Delete", (d, w) -> {
                    db.deleteExpense(expenseId);
                    // Deletion is local only — offline-first.
                    // SyncActivity will sync remaining data.
                    Toast.makeText(EditExpenseActivity.this,
                            "Expense deleted locally!", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
