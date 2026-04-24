package com.example.comp1786_main;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Calendar;

public class AddExpenseActivity extends AppCompatActivity {

    public static final String EXTRA_PROJECT_ID   = "projectId";
    public static final String EXTRA_PROJECT_NAME = "projectName";
    public static final String EXTRA_PROJECT_CODE = "projectCode";

    private EditText etExpenseCode, etDate, etAmount, etClaimant, etDescription, etLocation;
    private Spinner   spinnerCurrency, spinnerType, spinnerPaymentMethod, spinnerStatus;
    private DatabaseHelper db;
    private long     projectId;
    private int      selYear, selMonth, selDay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_expense);

        projectId   = getIntent().getLongExtra(EXTRA_PROJECT_ID, -1);
        String projName = getIntent().getStringExtra(EXTRA_PROJECT_NAME);
        String projectCode = getIntent().getStringExtra(EXTRA_PROJECT_CODE);
        db = new DatabaseHelper(this);

        // Resolve the CURRENT local project id from the stable project_code.
        // project_code never changes across syncs; the local row id can change.
        if (projectCode != null) {
            long resolved = db.getProjectIdByCode(projectCode);
            if (resolved != -1) projectId = resolved;
        }

        // Back button
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        ((TextView) findViewById(R.id.tvProjectName)).setText(projName);

        etExpenseCode      = findViewById(R.id.etExpenseCode);
        etDate             = findViewById(R.id.etDate);
        etAmount           = findViewById(R.id.etAmount);
        etClaimant         = findViewById(R.id.etClaimant);
        etDescription      = findViewById(R.id.etDescription);
        etLocation         = findViewById(R.id.etLocation);
        spinnerCurrency    = findViewById(R.id.spinnerCurrency);
        spinnerType        = findViewById(R.id.spinnerType);
        spinnerPaymentMethod = findViewById(R.id.spinnerPaymentMethod);
        spinnerStatus      = findViewById(R.id.spinnerStatus);

        setupSpinners();
        setupDatePicker();

        findViewById(R.id.btnSave).setOnClickListener(v -> validateAndSave());
    }

    private void setupSpinners() {
        spinnerCurrency.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, Expense.CURRENCIES));
        spinnerType.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, Expense.EXPENSE_TYPES));
        spinnerPaymentMethod.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, Expense.PAYMENT_METHODS));
        spinnerStatus.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, Expense.PAYMENT_STATUSES));
        spinnerStatus.setSelection(Expense.indexOfValue(Expense.PAYMENT_STATUSES, "Pending"));
    }

    private void setupDatePicker() {
        Calendar cal = Calendar.getInstance();
        selYear  = cal.get(Calendar.YEAR);
        selMonth = cal.get(Calendar.MONTH);
        selDay   = cal.get(Calendar.DAY_OF_MONTH);
        updateDateDisplay();

        etDate.setOnClickListener(v -> new DatePickerDialog(this,
                (view, year, month, dayOfMonth) -> {
                    selYear = year; selMonth = month; selDay = dayOfMonth;
                    updateDateDisplay();
                }, selYear, selMonth, selDay).show());
    }

    private void updateDateDisplay() {
        etDate.setText(String.format("%02d/%02d/%04d", selDay, selMonth + 1, selYear));
    }

    private String getFormattedDate() {
        return String.format("%02d/%02d/%04d", selDay, selMonth + 1, selYear);
    }

    private void validateAndSave() {
        String expenseCode = Expense.normalizeExpenseCode(etExpenseCode.getText().toString());
        if (expenseCode.isEmpty()) {
            etExpenseCode.setError("Expense ID is required");
            etExpenseCode.requestFocus();
            return;
        }
        if (db.expenseCodeExists(expenseCode, -1)) {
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

        // 1. Save to local SQLite first
        long localId = db.insertExpense(
                projectId,
                expenseCode,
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

        if (localId == -1) {
            Toast.makeText(this, "Save failed — try again", Toast.LENGTH_SHORT).show();
            return;
        }

        // Data saved to local SQLite only — offline-first.
        // Cloud sync happens manually via SyncActivity.

        Toast.makeText(this, "Expense saved locally!", Toast.LENGTH_SHORT).show();
        finish();  // returns to ExpenseListActivity
    }
}
