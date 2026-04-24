package com.example.comp1786_main;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.Calendar;

/**
 * Edit an existing saved project.
 * Receives all field values via Intent extras and pre-fills the form.
 */
public class EditProjectActivity extends AppCompatActivity {

    public static final String EXTRA_DB_ID = "dbId";

    private EditText etProjectId, etProjectName, etDescription;
    private EditText etStartDate, etEndDate, etManager, etBudget;
    private EditText etSpecial, etClient;
    private Spinner  spinnerStatus;
    private Button   btnSubmit;

    private long     dbId;
    private String[] originalRow;   // original data in case user cancels

    private int selStartYear, selStartMonth, selStartDay;
    private int selEndYear,   selEndMonth,   selEndDay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_project);

        // Load incoming data
        dbId = getIntent().getLongExtra(EXTRA_DB_ID, -1);
        originalRow = new String[]{
                getIntent().getStringExtra("projectId"),
                getIntent().getStringExtra("projectName"),
                getIntent().getStringExtra("description"),
                getIntent().getStringExtra("startDate"),
                getIntent().getStringExtra("endDate"),
                getIntent().getStringExtra("manager"),
                getIntent().getStringExtra("status"),
                getIntent().getStringExtra("budget"),
                getIntent().getStringExtra("special"),
                getIntent().getStringExtra("client")
        };

        // Back button
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        // Wire views
        etProjectId   = findViewById(R.id.etProjectId);
        etProjectName = findViewById(R.id.etProjectName);
        etDescription = findViewById(R.id.etDescription);
        etStartDate   = findViewById(R.id.etStartDate);
        etEndDate     = findViewById(R.id.etEndDate);
        etManager     = findViewById(R.id.etManager);
        spinnerStatus = findViewById(R.id.spinnerStatus);
        etBudget      = findViewById(R.id.etBudget);
        etSpecial     = findViewById(R.id.etSpecial);
        etClient      = findViewById(R.id.etClient);
        btnSubmit     = findViewById(R.id.btnSubmit);

        // Pre-fill all fields
        etProjectId.setText(originalRow[0]);
        etProjectName.setText(originalRow[1]);
        etDescription.setText(originalRow[2]);
        etStartDate.setText(originalRow[3]);
        etEndDate.setText(originalRow[4]);
        etManager.setText(originalRow[5]);
        etBudget.setText(originalRow[7]);
        etSpecial.setText(originalRow[8]);
        etClient.setText(originalRow[9]);

        // Parse and set status spinner
        ArrayAdapter<String> statusAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                new String[]{ "Active", "Completed", "On Hold" }
        );
        statusAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerStatus.setAdapter(statusAdapter);
        String currentStatus = originalRow[6];
        for (int i = 0; i < statusAdapter.getCount(); i++) {
            if (statusAdapter.getItem(i).equals(currentStatus)) {
                spinnerStatus.setSelection(i);
                break;
            }
        }

        // Parse date fields for DatePicker defaults
        parseDate(originalRow[3], (y, m, d) -> {
            selStartYear = y; selStartMonth = m; selStartDay = d;
        });
        parseDate(originalRow[4], (y, m, d) -> {
            selEndYear = y; selEndMonth = m; selEndDay = d;
        });

        // Date pickers
        etStartDate.setOnClickListener(v -> showDatePicker(etStartDate,
                selStartYear, selStartMonth, selStartDay,
                (y, m, d) -> { selStartYear = y; selStartMonth = m; selStartDay = d; }));
        etEndDate.setOnClickListener(v -> showDatePicker(etEndDate,
                selEndYear, selEndMonth, selEndDay,
                (y, m, d) -> { selEndYear = y; selEndMonth = m; selEndDay = d; }));

        // Update button
        btnSubmit.setOnClickListener(v -> validateAndUpdate());
    }

    private void parseDate(String dateStr, DateConsumer consumer) {
        try {
            String[] parts = dateStr.split("/");
            int d = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]) - 1;
            int y = Integer.parseInt(parts[2]);
            consumer.accept(y, m, d);
        } catch (Exception e) {
            Calendar cal = Calendar.getInstance();
            consumer.accept(
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
            );
        }
    }

    private interface DateConsumer { void accept(int year, int month, int day); }

    private void showDatePicker(EditText target, int defYear, int defMonth, int defDay,
                                DateConsumer consumer) {
        new DatePickerDialog(this, (view, year, month, day) -> {
            String date = String.format("%02d/%02d/%04d", day, month + 1, year);
            target.setText(date);
            consumer.accept(year, month, day);
        }, defYear, defMonth, defDay).show();
    }

    private void validateAndUpdate() {
        String projectId   = etProjectId.getText().toString().trim();
        String projectName = etProjectName.getText().toString().trim();
        String description  = etDescription.getText().toString().trim();
        String startDate   = etStartDate.getText().toString().trim();
        String endDate     = etEndDate.getText().toString().trim();
        String manager     = etManager.getText().toString().trim();
        String status      = spinnerStatus.getSelectedItem().toString();
        String budget      = etBudget.getText().toString().trim();

        if (projectId.isEmpty())   { etProjectId.setError("Required");   etProjectId.requestFocus();   return; }
        if (projectName.isEmpty()) { etProjectName.setError("Required");   etProjectName.requestFocus(); return; }
        if (description.isEmpty()) { etDescription.setError("Required");   etDescription.requestFocus(); return; }
        if (startDate.isEmpty())   { etStartDate.setError("Required");     etStartDate.requestFocus();   return; }
        if (endDate.isEmpty())      { etEndDate.setError("Required");       etEndDate.requestFocus();     return; }
        if (manager.isEmpty())     { etManager.setError("Required");       etManager.requestFocus();    return; }
        if (budget.isEmpty())      { etBudget.setError("Required");        etBudget.requestFocus();    return; }

        double budgetValue;
        try { budgetValue = Double.parseDouble(budget); }
        catch (NumberFormatException e) {
            etBudget.setError("Invalid number"); etBudget.requestFocus(); return;
        }

        DatabaseHelper db = new DatabaseHelper(this);
        int rows = db.updateProject(
                dbId,
                projectId, projectName, description,
                startDate, endDate, manager,
                status, budgetValue,
                etSpecial.getText().toString().trim(),
                etClient.getText().toString().trim()
        );

        if (rows > 0) {
            Toast.makeText(this, "Project updated locally!", Toast.LENGTH_SHORT).show();
            finish();   // back to ProjectDetailActivity
        } else {
            Toast.makeText(this, "Update failed", Toast.LENGTH_SHORT).show();
        }
    }
}