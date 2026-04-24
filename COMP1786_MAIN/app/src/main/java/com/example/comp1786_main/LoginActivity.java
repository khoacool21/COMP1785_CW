package com.example.comp1786_main;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Admin-only login screen.
 * 1. Signs in via Supabase Auth.
 * 2. Fetches profile role.
 * 3. If role == 'admin' → start ProjectListActivity.
 * 4. If role != 'admin' → show error "Admin account required."
 * 5. On failure → show error inline.
 *
 * No register link — admins are created in Supabase dashboard
 * Admin accounts are created in the Supabase dashboard.
 */
public class LoginActivity extends AppCompatActivity {

    private static final String TAG = "LoginActivity";
    private static final String SUPABASE_URL = "https://cvlbjuvbalanhlukhbfs.supabase.co";
    private static final long AUTH_TIMEOUT_MS = 20_000L;

    private EditText    etEmail;
    private EditText    etPassword;
    private Button      btnLogin;
    private ProgressBar progressBar;
    private TextView    tvError;

    private SessionManager sessionManager;
    private final Handler authHandler = new Handler(Looper.getMainLooper());
    private Runnable authTimeoutRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);

        // Initialize AuthClient with the correct Supabase URL from SupabaseClient
        AuthClient.getInstance().init(SUPABASE_URL);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.cardLogin), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        sessionManager = new SessionManager(this);

        // Check if already logged in as admin
        if (sessionManager.isAdmin()) {
            navigateToProjectList();
            return;
        }

        bindViews();
        setupListeners();
    }

    private void bindViews() {
        etEmail     = findViewById(R.id.etEmail);
        etPassword  = findViewById(R.id.etPassword);
        btnLogin    = findViewById(R.id.btnLogin);
        progressBar = findViewById(R.id.progressBar);
        tvError     = findViewById(R.id.tvError);

        // Clear error when user types
        TextWatcher errorClearer = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                tvError.setVisibility(View.GONE);
            }
            @Override public void afterTextChanged(Editable s) {}
        };
        etEmail.addTextChangedListener(errorClearer);
        etPassword.addTextChangedListener(errorClearer);
    }

    private void setupListeners() {
        btnLogin.setOnClickListener(v -> attemptLogin());
    }

    private void attemptLogin() {
        String email    = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

        if (email.isEmpty()) {
            showError("Please enter your email.");
            return;
        }
        if (password.isEmpty()) {
            showError("Please enter your password.");
            return;
        }

        setLoading(true);
        tvError.setVisibility(View.GONE);
        startAuthTimeout("sign in");
        Log.d(TAG, "attemptLogin: starting sign-in for " + email);

        AuthClient.getInstance().signIn(email, password,
                new SupabaseCallback<AuthClient.AuthResult>() {
                    @Override
                    public void onSuccess(AuthClient.AuthResult result) {
                        Log.d(TAG, "attemptLogin: sign-in succeeded for userId=" + result.userId);
                        verifyAdminAccess(result);
                    }

                    @Override
                    public void onFailure(Exception e) {
                        runOnUiThread(() -> {
                            clearAuthTimeout();
                            setLoading(false);
                            Log.e(TAG, "attemptLogin: sign-in failed", e);
                            showError(e.getMessage() != null
                                    && !e.getMessage().trim().isEmpty()
                                    ? e.getMessage()
                                    : "Invalid email or password.");
                        });
                    }
                }
        );
    }

    private void verifyAdminAccess(AuthClient.AuthResult result) {
        startAuthTimeout("verify admin access");
        Log.d(TAG, "verifyAdminAccess: ensuring profile for userId=" + result.userId);
        AuthClient.getInstance().ensureOwnProfile(
                result.accessToken,
                result.userId,
                result.email,
                result.role,
                new SupabaseCallback<Boolean>() {
                    @Override
                    public void onSuccess(Boolean ignored) {
                        Log.d(TAG, "verifyAdminAccess: ensureOwnProfile succeeded");
                        fetchProfileRole(result);
                    }

                    @Override
                    public void onFailure(Exception e) {
                        Log.w(TAG, "verifyAdminAccess: ensureOwnProfile failed, continuing to role fetch", e);
                        fetchProfileRole(result);
                    }
                }
        );
    }

    private void fetchProfileRole(AuthClient.AuthResult result) {
        startAuthTimeout("fetch profile role");
        Log.d(TAG, "fetchProfileRole: requesting role for userId=" + result.userId);
        AuthClient.getInstance().getMyProfileRole(
                result.accessToken,
                result.userId,
                new SupabaseCallback<String>() {
                    @Override
                    public void onSuccess(String role) {
                        runOnUiThread(() -> {
                            clearAuthTimeout();
                            setLoading(false);
                            Log.d(TAG, "fetchProfileRole: received role=" + role);
                            handleVerifiedRole(result, role);
                        });
                    }

                    @Override
                    public void onFailure(Exception e) {
                        runOnUiThread(() -> {
                            clearAuthTimeout();
                            setLoading(false);
                            Log.e(TAG, "fetchProfileRole: failed", e);
                            if (result.role != null) {
                                handleVerifiedRole(result, result.role);
                            } else if (e.getMessage() != null
                                    && e.getMessage().contains("infinite recursion detected in policy")) {
                                showError("Supabase profiles RLS policy is broken. Run the profiles policy fix SQL, then try again.");
                            } else {
                                showError("No readable admin profile found. Check public.profiles for this user and verify the RLS policies are fixed.");
                            }
                        });
                    }
                }
        );
    }

    private void handleVerifiedRole(AuthClient.AuthResult result, String role) {
        String normalizedRole = role == null ? null : role.trim().toLowerCase(java.util.Locale.ROOT);
        Log.d(TAG, "handleVerifiedRole: normalizedRole=" + normalizedRole);
        if ("admin".equals(normalizedRole)) {
            sessionManager.saveSession(
                    result.accessToken,
                    result.userId,
                    result.email,
                    normalizedRole
            );
            navigateToProjectList();
        } else {
            showError("Admin account required.");
        }
    }

    private void setLoading(boolean loading) {
        runOnUiThread(() -> {
            btnLogin.setEnabled(!loading);
            etEmail.setEnabled(!loading);
            etPassword.setEnabled(!loading);
            progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        });
    }

    private void showError(String message) {
        tvError.setText(message);
        tvError.setVisibility(View.VISIBLE);
    }

    private void startAuthTimeout(String stage) {
        clearAuthTimeout();
        authTimeoutRunnable = () -> {
            Log.e(TAG, "Authentication timed out during stage: " + stage);
            setLoading(false);
            showError("Login timed out while trying to " + stage + ". Please try again.");
        };
        authHandler.postDelayed(authTimeoutRunnable, AUTH_TIMEOUT_MS);
    }

    private void clearAuthTimeout() {
        if (authTimeoutRunnable != null) {
            authHandler.removeCallbacks(authTimeoutRunnable);
            authTimeoutRunnable = null;
        }
    }

    private void navigateToProjectList() {
        clearAuthTimeout();
        Log.d(TAG, "navigateToProjectList: opening project list");
        Intent intent = new Intent(this, ProjectListActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        clearAuthTimeout();
        super.onDestroy();
    }
}
