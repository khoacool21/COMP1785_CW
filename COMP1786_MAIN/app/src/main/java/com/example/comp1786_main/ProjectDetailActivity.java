package com.example.comp1786_main;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class ProjectDetailActivity extends AppCompatActivity {

    public static final String KEY_DB_ID = "dbId";
    public static final String KEY_IS_NEW = "isNew";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_project_detail);

        Intent intent = getIntent();
        String projectId = intent.getStringExtra("projectId");
        String name = intent.getStringExtra("projectName");
        String desc = intent.getStringExtra("description");
        String startDate = intent.getStringExtra("startDate");
        String endDate = intent.getStringExtra("endDate");
        String manager = intent.getStringExtra("manager");
        String status = intent.getStringExtra("status");
        String budget = intent.getStringExtra("budget");
        String special = intent.getStringExtra("special");
        String client = intent.getStringExtra("client");
        long dbId = intent.getLongExtra(KEY_DB_ID, -1);
        boolean isNew = intent.getBooleanExtra(KEY_IS_NEW, false);

        String details =
                "Project ID:    " + projectId + "\n" +
                "Name:          " + name + "\n" +
                "Description:   " + desc + "\n" +
                "Start Date:    " + startDate + "\n" +
                "End Date:      " + endDate + "\n" +
                "Manager:       " + manager + "\n" +
                "Status:        " + status + "\n" +
                "Budget:        \u00A3" + budget + "\n" +
                "Special Req:   " + (special == null || special.isEmpty() ? "None" : special) + "\n" +
                "Client Info:   " + (client == null || client.isEmpty() ? "None" : client);

        ((TextView) findViewById(R.id.tvDetails)).setText(details);

        Button btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> {
            Intent listIntent = new Intent(this, ProjectListActivity.class);
            listIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(listIntent);
        });

        Button btnViewExpenses = findViewById(R.id.btnViewExpenses);
        Button btnEditProject = findViewById(R.id.btnEditProject);
        Button btnConfirm = findViewById(R.id.btnConfirm);
        Button btnGoBack = findViewById(R.id.btnGoBack);

        if (isNew) {
            btnViewExpenses.setVisibility(View.GONE);
            btnEditProject.setVisibility(View.GONE);

            btnGoBack.setVisibility(View.VISIBLE);
            btnGoBack.setOnClickListener(v -> finish());

            btnConfirm.setVisibility(View.VISIBLE);
            btnConfirm.setOnClickListener(v -> {
                btnConfirm.setEnabled(false);

                double budgetValue;
                try {
                    budgetValue = Double.parseDouble(budget);
                } catch (NumberFormatException e) {
                    btnConfirm.setEnabled(true);
                    Toast.makeText(this, "Invalid budget value", Toast.LENGTH_SHORT).show();
                    return;
                }

                DatabaseHelper dbHelper = new DatabaseHelper(this);
                if (dbHelper.getProjectIdByCode(projectId) != -1) {
                    btnConfirm.setEnabled(true);
                    Toast.makeText(this, "This project is already saved.", Toast.LENGTH_SHORT).show();
                    return;
                }

                long result = dbHelper.insertProject(
                        projectId, name, desc,
                        startDate, endDate, manager,
                        status, budgetValue,
                        special, client
                );

                if (result != -1) {
                    Toast.makeText(this, "Project saved locally!", Toast.LENGTH_SHORT).show();
                    Intent listIntent = new Intent(this, ProjectListActivity.class);
                    listIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(listIntent);
                    finish();
                } else {
                    btnConfirm.setEnabled(true);
                    Toast.makeText(this, "Save failed - try again", Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            btnConfirm.setVisibility(View.GONE);
            btnGoBack.setVisibility(View.GONE);

            btnViewExpenses.setVisibility(View.VISIBLE);
            btnViewExpenses.setOnClickListener(v -> {
                Intent expIntent = new Intent(this, ExpenseListActivity.class);
                expIntent.putExtra(ExpenseListActivity.EXTRA_PROJECT_ID, dbId);
                expIntent.putExtra(ExpenseListActivity.EXTRA_PROJECT_NAME, name);
                expIntent.putExtra(ExpenseListActivity.EXTRA_PROJECT_CODE, projectId);
                expIntent.putExtra(ExpenseListActivity.EXTRA_BUDGET, budget);
                startActivity(expIntent);
            });

            btnEditProject.setVisibility(View.VISIBLE);
            btnEditProject.setOnClickListener(v -> {
                Intent editIntent = new Intent(this, EditProjectActivity.class);
                editIntent.putExtra(EditProjectActivity.EXTRA_DB_ID, dbId);
                editIntent.putExtra("projectId", projectId);
                editIntent.putExtra("projectName", name);
                editIntent.putExtra("description", desc);
                editIntent.putExtra("startDate", startDate);
                editIntent.putExtra("endDate", endDate);
                editIntent.putExtra("manager", manager);
                editIntent.putExtra("status", status);
                editIntent.putExtra("budget", budget);
                editIntent.putExtra("special", special);
                editIntent.putExtra("client", client);
                startActivity(editIntent);
            });
        }
    }
}
