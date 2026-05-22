package com.example.attendanceapp;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.Locale;

public class LecturerDashboardActivity extends AppCompatActivity {

    private TextView lecturerNameText, lecturerEmailHeader;
    private Button btnMyClasses, btnViewReports, btnLogout, btnStartSession, btnGenerateQR, btnLocationPage, btnAddCourse;
    private Button btnStartTime, btnEndTime;
    private android.widget.Spinner spinnerCourses;
    private FirebaseAuth mAuth;
    private DatabaseReference mDatabase;
    private String userId, lecturerFullName;
    private String startTime = "00:00", endTime = "00:00";
    private java.util.List<String> courseNames = new java.util.ArrayList<>();
    private java.util.List<CoursesActivity.Course> courseObjects = new java.util.ArrayList<>();
    private android.widget.ArrayAdapter<String> courseAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lecturer_dashboard);

        mAuth = FirebaseAuth.getInstance();
        mDatabase = FirebaseDatabase.getInstance("https://attendanceapp-ca2cd-default-rtdb.firebaseio.com/").getReference();
        
        if (mAuth.getCurrentUser() != null) {
            userId = mAuth.getCurrentUser().getUid();
        } else {
            startActivity(new Intent(LecturerDashboardActivity.this, MainActivity.class));
            finish();
            return;
        }

        lecturerNameText = findViewById(R.id.lecturerNameText);
        lecturerEmailHeader = findViewById(R.id.lecturerEmailHeader);
        btnMyClasses = findViewById(R.id.btnMyClasses);
        btnViewReports = findViewById(R.id.btnViewReports);
        btnLogout = findViewById(R.id.btnLogoutLecturer);
        btnStartSession = findViewById(R.id.btnStartSession);
        btnGenerateQR = findViewById(R.id.btnGenerateQR);
        btnLocationPage = findViewById(R.id.btnLocationPage);
        btnStartTime = findViewById(R.id.btnStartTime);
        btnEndTime = findViewById(R.id.btnEndTime);
        btnAddCourse = findViewById(R.id.btnAddCourseLecturer);
        spinnerCourses = findViewById(R.id.spinnerLecturerCourses);

        lecturerEmailHeader.setText(mAuth.getCurrentUser().getEmail());

        fetchLecturerName();
        setupCourseSpinner();

        btnMyClasses.setOnClickListener(v -> {
            Intent intent = new Intent(LecturerDashboardActivity.this, CoursesActivity.class);
            startActivity(intent);
        });

        btnViewReports.setOnClickListener(v -> {
            Intent intent = new Intent(LecturerDashboardActivity.this, ReportsActivity.class);
            startActivity(intent);
        });

        btnAddCourse.setOnClickListener(v -> showAddCourseDialog());
        btnLocationPage.setOnClickListener(v -> startActivity(new Intent(this, LocationSettingsActivity.class)));
        
        btnStartTime.setOnClickListener(v -> showTimePicker(true));
        btnEndTime.setOnClickListener(v -> showTimePicker(false));

        btnStartSession.setOnClickListener(v -> startAttendanceSession());
        btnGenerateQR.setOnClickListener(v -> Toast.makeText(this, "QR Code generated", Toast.LENGTH_SHORT).show());

        btnLogout.setOnClickListener(v -> {
            mAuth.signOut();
            startActivity(new Intent(LecturerDashboardActivity.this, MainActivity.class));
            finish();
        });
    }

    private void fetchLecturerName() {
        mDatabase.child("users").child(userId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    String firstName = snapshot.child("firstName").getValue(String.class);
                    String lastName = snapshot.child("lastName").getValue(String.class);
                    lecturerFullName = firstName + " " + lastName;
                    lecturerNameText.setText(lecturerFullName);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(LecturerDashboardActivity.this, "Error fetching name", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupCourseSpinner() {
        courseAdapter = new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_item, courseNames);
        courseAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCourses.setAdapter(courseAdapter);

        mDatabase.child("courses").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                courseNames.clear();
                courseObjects.clear();
                courseNames.add("Select Course...");
                for (DataSnapshot snap : snapshot.getChildren()) {
                    CoursesActivity.Course c = snap.getValue(CoursesActivity.Course.class);
                    if (c != null) {
                        courseNames.add(c.name + " (" + c.code + ")");
                        courseObjects.add(c);
                    }
                }
                courseAdapter.notifyDataSetChanged();
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void showTimePicker(boolean isStartTime) {
        android.app.TimePickerDialog timePickerDialog = new android.app.TimePickerDialog(this,
                (view, hourOfDay, minute) -> {
                    String formattedTime = String.format(Locale.getDefault(), "%02d:%02d", hourOfDay, minute);
                    if (isStartTime) {
                        startTime = formattedTime;
                        btnStartTime.setText("Starts: " + startTime);
                    } else {
                        endTime = formattedTime;
                        btnEndTime.setText("Ends: " + endTime);
                    }
                }, 12, 0, true);
        timePickerDialog.show();
    }

    private void startAttendanceSession() {
        int pos = spinnerCourses.getSelectedItemPosition();
        if (pos <= 0) {
            Toast.makeText(this, "Please select a course first", Toast.LENGTH_SHORT).show();
            return;
        }

        CoursesActivity.Course selectedCourse = courseObjects.get(pos - 1);

        java.util.Map<String, Object> sessionData = new java.util.HashMap<>();
        sessionData.put("startTime", startTime);
        sessionData.put("endTime", endTime);
        sessionData.put("status", "LIVE");
        sessionData.put("courseName", selectedCourse.name);
        sessionData.put("courseCode", selectedCourse.code);
        sessionData.put("lecturerName", lecturerFullName);

        mDatabase.child("current_session").child("details").setValue(sessionData)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Toast.makeText(this, "Session started for " + selectedCourse.name, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void showAddCourseDialog() {
        androidx.appcompat.app.AlertDialog.Builder builder = new androidx.appcompat.app.AlertDialog.Builder(this);
        builder.setTitle("Add New Course");

        android.view.View view = getLayoutInflater().inflate(R.layout.dialog_add_course, null);
        android.widget.EditText etName = view.findViewById(R.id.etDialogCourseName);
        android.widget.EditText etCode = view.findViewById(R.id.etDialogCourseCode);

        builder.setView(view);
        builder.setPositiveButton("Add", (dialog, which) -> {
            String name = etName.getText().toString().trim();
            String code = etCode.getText().toString().trim();
            if (!name.isEmpty() && !code.isEmpty()) {
                addCourseToDb(name, code);
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void addCourseToDb(String name, String code) {
        String id = mDatabase.child("courses").push().getKey();
        if (id != null) {
            java.util.Map<String, Object> course = new java.util.HashMap<>();
            course.put("id", id);
            course.put("name", name);
            course.put("code", code);
            course.put("lecturerId", userId);
            mDatabase.child("courses").child(id).setValue(course)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(this, "Course added: " + name, Toast.LENGTH_SHORT).show();
                        }
                    });
        }
    }
}