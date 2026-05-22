package com.example.attendanceapp;

import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;
import java.util.Map;

public class RegisterActivity extends AppCompatActivity {

    private EditText firstNameField, lastNameField, emailField, passwordField, confirmPasswordField;
    private Spinner roleSpinner;
    private FirebaseAuth mAuth;
    private DatabaseReference mDatabase;
    private ProgressDialog loadingBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register1);

        mAuth = FirebaseAuth.getInstance();
        mDatabase = FirebaseDatabase.getInstance("https://attendanceapp-ca2cd-default-rtdb.firebaseio.com/").getReference();
        
        loadingBar = new ProgressDialog(this);

        firstNameField = findViewById(R.id.register_first_name);
        lastNameField = findViewById(R.id.register_last_name);
        emailField = findViewById(R.id.register_email);
        passwordField = findViewById(R.id.register_password);
        confirmPasswordField = findViewById(R.id.register_confirm_password);
        roleSpinner = findViewById(R.id.register_role);
        Button registerButton = findViewById(R.id.registerButton);
        TextView backToLogin = findViewById(R.id.backToLogin);

        registerButton.setOnClickListener(v -> registerUser());

        backToLogin.setOnClickListener(v -> {
            Intent intent = new Intent(RegisterActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
        });
    }

    private void registerUser() {
        String firstName = firstNameField.getText().toString().trim();
        String lastName = lastNameField.getText().toString().trim();
        String email = emailField.getText().toString().trim();
        String password = passwordField.getText().toString().trim();
        String confirmPassword = confirmPasswordField.getText().toString().trim();
        String role = roleSpinner.getSelectedItem().toString();

        if (TextUtils.isEmpty(firstName)) {
            firstNameField.setError("First name is required");
            return;
        }
        if (TextUtils.isEmpty(lastName)) {
            lastNameField.setError("Last name is required");
            return;
        }
        if (TextUtils.isEmpty(email)) {
            emailField.setError("Email is required");
            return;
        }
        if (TextUtils.isEmpty(password)) {
            passwordField.setError("Password is required");
            return;
        }
        if (password.length() < 6) {
            passwordField.setError("Password must be at least 6 characters");
            return;
        }
        if (!password.equals(confirmPassword)) {
            confirmPasswordField.setError("Passwords do not match");
            return;
        }

        loadingBar.setTitle("Creating Account");
        loadingBar.setMessage("Please wait, we are registering your data...");
        loadingBar.setCanceledOnTouchOutside(false);
        loadingBar.show();

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        if (mAuth.getCurrentUser() != null) {
                            String userId = mAuth.getCurrentUser().getUid();
                            saveUserToDatabase(userId, firstName, lastName, email, role);
                        }
                    } else {
                        loadingBar.dismiss();
                        String error = task.getException() != null ? task.getException().getMessage() : "Unknown error";
                        Toast.makeText(RegisterActivity.this, "Auth Failed: " + error, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void saveUserToDatabase(String userId, String firstName, String lastName, String email, String role) {
        String deviceId = android.provider.Settings.Secure.getString(getContentResolver(), android.provider.Settings.Secure.ANDROID_ID);
        Map<String, Object> userMap = new HashMap<>();
        userMap.put("firstName", firstName);
        userMap.put("lastName", lastName);
        userMap.put("email", email);
        userMap.put("role", role);
        userMap.put("deviceId", deviceId);

        Log.d("REGISTER", "Attempting to save user to database: " + userId + ", role: " + role + ", deviceId: " + deviceId);
        mDatabase.child("users").child(userId).setValue(userMap)
                .addOnCompleteListener(task -> {
                    loadingBar.dismiss();
                    if (task.isSuccessful()) {
                        Log.d("REGISTER", "User data successfully saved to database for UID: " + userId);
                        Toast.makeText(RegisterActivity.this, "Registered successfully as " + role, Toast.LENGTH_SHORT).show();
                        
                        Intent intent = new Intent(RegisterActivity.this, MainActivity.class);
                        startActivity(intent);
                        finish();
                    } else {
                        String error = task.getException() != null ? task.getException().getMessage() : "Unknown database error";
                        Log.e("REGISTER", "Database Write Failed: " + error);
                        Toast.makeText(RegisterActivity.this, "Database Error: " + error, Toast.LENGTH_LONG).show();
                    }
                });
    }
}