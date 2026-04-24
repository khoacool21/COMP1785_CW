package com.example.comp1786_main;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import java.util.Calendar;

public class AddProjectActivity extends AppCompatActivity {

    // Declare all views
    private EditText etProjectId, etProjectName, etDescription;
    private EditText etStartDate, etEndDate, etManager, etBudget;
    private EditText etSpecial, etClient;
    private Spinner  spinnerStatus;
    private Button   btnSubmit;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_project);

        // Link views to XML ids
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

        // Back to project list
        Button btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        // Set up the Status spinner with options
        ArrayAdapter<String> statusAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                new String[]{ "Active", "Completed", "On Hold" }
        );
        statusAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerStatus.setAdapter(statusAdapter);

        // Date pickers — tap field to open calendar dialog
        etStartDate.setOnClickListener(v -> showDatePicker(etStartDate));
        etEndDate.setOnClickListener(v   -> showDatePicker(etEndDate));

        // Submit button
        btnSubmit.setOnClickListener(v -> validateAndProceed());
    }

    /**
     * Opens a DatePickerDialog and puts the chosen date into the target field.
     * Format stored: DD/MM/YYYY
     */
    private void showDatePicker(EditText targetField) {
        Calendar cal = Calendar.getInstance();
        new DatePickerDialog(this, (view, year, month, day) -> {
            // month is 0-indexed, so add 1
            String date = String.format("%02d/%02d/%04d", day, month + 1, year);
            targetField.setText(date);
        },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    /**
     * Checks every required field.
     * If anything is empty, show an error on that field and stop.
     * If everything is filled, pass the data to ProjectDetailActivity.
     */
    private void validateAndProceed() {
        String projectId   = etProjectId.getText().toString().trim();
        String projectName = etProjectName.getText().toString().trim();
        String description = etDescription.getText().toString().trim();
        String startDate   = etStartDate.getText().toString().trim();
        String endDate     = etEndDate.getText().toString().trim();
        String manager    = etManager.getText().toString().trim();
        String status     = spinnerStatus.getSelectedItem().toString();
        String budget     = etBudget.getText().toString().trim();

        // Optional fields (no validation needed)
        String special = etSpecial.getText().toString().trim();
        String client  = etClient.getText().toString().trim();

        // --- Validate required fields ---
        if (projectId.isEmpty()) {
            etProjectId.setError("Please enter a Project ID");
            etProjectId.requestFocus();
            return;
        }
        if (projectName.isEmpty()) {
            etProjectName.setError("Please enter the project name");
            etProjectName.requestFocus();
            return;
        }
        if (description.isEmpty()) {
            etDescription.setError("Please enter a description");
            etDescription.requestFocus();
            return;
        }
        if (startDate.isEmpty()) {
            etStartDate.setError("Please select a start date");
            etStartDate.requestFocus();
            return;
        }
        if (endDate.isEmpty()) {
            etEndDate.setError("Please select an end date");
            etEndDate.requestFocus();
            return;
        }
        if (manager.isEmpty()) {
            etManager.setError("Please enter the project manager");
            etManager.requestFocus();
            return;
        }
        if (budget.isEmpty()) {
            etBudget.setError("Please enter the budget");
            etBudget.requestFocus();
            return;
        }

        // --- All good — send data to the review screen ---
        Intent intent = new Intent(this, ProjectDetailActivity.class);
        intent.putExtra("projectId",   projectId);
        intent.putExtra("projectName", projectName);
        intent.putExtra("description", description);
        intent.putExtra("startDate",   startDate);
        intent.putExtra("endDate",     endDate);
        intent.putExtra("manager",     manager);
        intent.putExtra("status",      status);
        intent.putExtra("budget",      budget);
        intent.putExtra("special",     special);
        intent.putExtra("client",      client);
        intent.putExtra(ProjectDetailActivity.KEY_IS_NEW, true);  // marks as new project
        startActivity(intent);
    }
}