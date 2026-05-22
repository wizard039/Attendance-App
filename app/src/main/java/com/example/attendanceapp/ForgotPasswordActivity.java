package com.example.attendanceapp;

import android.app.ProgressDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

public class ForgotPasswordActivity extends AppCompatActivity {

    private EditText emailField;
    private Button btnReset;
    private TextView backToLogin;
    private FirebaseAuth mAuth;
    private ProgressDialog loadingBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        mAuth = FirebaseAuth.getInstance();
        loadingBar = new ProgressDialog(this);

        emailField = findViewById(R.id.forgotEmailField);
        btnReset = findViewById(R.id.btnResetPassword);
        backToLogin = findViewById(R.id.backToLoginForgot);

        btnReset.setOnClickListener(v -> resetPassword());

        backToLogin.setOnClickListener(v -> finish());
    }

    private void resetPassword() {
        String email = emailField.getText().toString().trim();

        if (TextUtils.isEmpty(email)) {
            emailField.setError("Please enter your registered email");
            return;
        }

        loadingBar.setTitle("Reset Password");
        loadingBar.setMessage("Sending reset link to your email...");
        loadingBar.setCanceledOnTouchOutside(false);
        loadingBar.show();

        mAuth.sendPasswordResetEmail(email)
                .addOnCompleteListener(task -> {
                    loadingBar.dismiss();
                    if (task.isSuccessful()) {
                        Toast.makeText(ForgotPasswordActivity.this, "Reset link sent! Please check your email.", Toast.LENGTH_LONG).show();
                        finish();
                    } else {
                        String message = task.getException() != null ? task.getException().getMessage() : "Failed to send reset email";
                        Toast.makeText(ForgotPasswordActivity.this, "Error: " + message, Toast.LENGTH_SHORT).show();
                    }
                });
    }
}