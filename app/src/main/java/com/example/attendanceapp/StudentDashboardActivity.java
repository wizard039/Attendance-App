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

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import android.Manifest;
import android.content.pm.PackageManager;
import androidx.core.app.ActivityCompat;
import android.location.Location;
import android.location.LocationManager;
import android.provider.Settings;

public class StudentDashboardActivity extends AppCompatActivity {

    private TextView studentNameText, studentEmailHeader, tvExpectedGPS, tvSessionTime, tvStudentDeviceId;
    private TextView tvLiveLocation, tvDistanceStatus;
    private TextView tvSessionStatus, tvSessionCourse, tvSessionLecturer, tvSessionVenue, tvAttendanceStatusText;
    private Button btnMyCourses, btnReports, btnLogout, btnMarkAttendance;
    private androidx.recyclerview.widget.RecyclerView rvEnrolledCourses;
    private FirebaseAuth mAuth;
    private DatabaseReference mDatabase;
    private String userId;
    private double expectedLat, expectedLon, expectedRadius;
    private String sessionStartTime, sessionEndTime;
    private java.util.List<String> enrolledCourseIds = new java.util.ArrayList<>();
    private java.util.List<CoursesActivity.Course> enrolledCourseList = new java.util.ArrayList<>();
    private EnrolledCourseAdapter enrolledAdapter;
    private android.location.LocationListener locationListener;
    private boolean isWithinRange = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_student_dashboard);

        mAuth = FirebaseAuth.getInstance();
        mDatabase = FirebaseDatabase.getInstance("https://attendanceapp-ca2cd-default-rtdb.firebaseio.com/").getReference();
        
        if (mAuth.getCurrentUser() != null) {
            userId = mAuth.getCurrentUser().getUid();
        } else {
            startActivity(new Intent(StudentDashboardActivity.this, MainActivity.class));
            finish();
            return;
        }

        studentNameText = findViewById(R.id.studentNameText);
        studentEmailHeader = findViewById(R.id.studentEmailHeader);
        tvExpectedGPS = findViewById(R.id.tvExpectedGPS);
        tvSessionTime = findViewById(R.id.tvSessionTime);
        tvStudentDeviceId = findViewById(R.id.tvStudentDeviceId);
        tvLiveLocation = findViewById(R.id.tvLiveLocation);
        tvDistanceStatus = findViewById(R.id.tvDistanceStatus);
        tvSessionStatus = findViewById(R.id.tvSessionStatus);
        tvSessionCourse = findViewById(R.id.tvSessionCourse);
        tvSessionLecturer = findViewById(R.id.tvSessionLecturer);
        tvSessionVenue = findViewById(R.id.tvSessionVenue);
        tvAttendanceStatusText = findViewById(R.id.tvAttendanceStatusText);
        btnMyCourses = findViewById(R.id.btnMyCourses);
        btnReports = findViewById(R.id.btnReports);
        btnLogout = findViewById(R.id.btnLogoutStudent);
        btnMarkAttendance = findViewById(R.id.btnMarkAttendance);
        rvEnrolledCourses = findViewById(R.id.rvEnrolledCourses);

        rvEnrolledCourses.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));
        enrolledAdapter = new EnrolledCourseAdapter(enrolledCourseList);
        rvEnrolledCourses.setAdapter(enrolledAdapter);

        studentEmailHeader.setText(mAuth.getCurrentUser().getEmail());

        fetchStudentName();
        fetchLocationSettings();
        fetchSessionDetails();
        fetchEnrolledCourses();
        fetchAttendanceStatus();
        checkDeviceSecurity();
        startLiveLocationUpdates();

        btnMyCourses.setOnClickListener(v -> {
            Intent intent = new Intent(StudentDashboardActivity.this, CoursesActivity.class);
            startActivity(intent);
        });

        btnReports.setOnClickListener(v -> {
            Intent intent = new Intent(StudentDashboardActivity.this, ReportsActivity.class);
            startActivity(intent);
        });
        
        btnMarkAttendance.setOnClickListener(v -> markAttendance());

        btnLogout.setOnClickListener(v -> {
            mAuth.signOut();
            startActivity(new Intent(StudentDashboardActivity.this, MainActivity.class));
            finish();
        });
    }

    private void fetchStudentName() {
        mDatabase.child("users").child(userId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    String firstName = snapshot.child("firstName").getValue(String.class);
                    String lastName = snapshot.child("lastName").getValue(String.class);
                    studentNameText.setText(firstName + " " + lastName);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(StudentDashboardActivity.this, "Error fetching name", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void startLiveLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 101);
            return;
        }

        LocationManager locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        locationListener = new android.location.LocationListener() {
            @Override
            public void onLocationChanged(@NonNull Location location) {
                updateLiveLocationUI(location);
            }
            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) {}
            @Override
            public void onProviderEnabled(@NonNull String provider) {}
            @Override
            public void onProviderDisabled(@NonNull String provider) {}
        };

        locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 5000, 5, locationListener);
        locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000, 5, locationListener);
    }

    private void updateLiveLocationUI(Location location) {
        currentLat = location.getLatitude();
        currentLon = location.getLongitude();
        tvLiveLocation.setText(String.format(Locale.getDefault(), "Current GPS: %.6f, %.6f", currentLat, currentLon));

        if (expectedLat != 0) {
            float[] results = new float[1];
            Location.distanceBetween(currentLat, currentLon, expectedLat, expectedLon, results);
            float distance = results[0];
            
            if (distance <= expectedRadius) {
                isWithinRange = true;
                tvDistanceStatus.setText("Status: WITHIN RANGE (" + (int)distance + "m)");
                tvDistanceStatus.setTextColor(android.graphics.Color.parseColor("#2e7d32")); // Green
                if (btnMarkAttendance.isEnabled() && !btnMarkAttendance.getText().toString().contains("Blocked")) {
                    btnMarkAttendance.setAlpha(1.0f);
                }
            } else {
                isWithinRange = false;
                tvDistanceStatus.setText("Status: TOO FAR (" + (int)distance + "m away)");
                tvDistanceStatus.setTextColor(android.graphics.Color.parseColor("#d32f2f")); // Red
                btnMarkAttendance.setAlpha(0.5f);
            }
        }
    }

    private double currentLat, currentLon;

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (locationListener != null) {
            LocationManager locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
            locationManager.removeUpdates(locationListener);
        }
    }

    private void checkDeviceSecurity() {
        String currentDeviceId = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
        mDatabase.child("users").child(userId).child("deviceId").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                String storedDeviceId = snapshot.getValue(String.class);
                if (storedDeviceId != null && !storedDeviceId.equals(currentDeviceId)) {
                    tvStudentDeviceId.setText("This is not your device");
                    tvStudentDeviceId.setTextColor(android.graphics.Color.RED);
                    btnMarkAttendance.setEnabled(false);
                    btnMarkAttendance.setText("Access Blocked");
                    flagUserSuspicious(currentDeviceId, storedDeviceId);
                } else {
                    tvStudentDeviceId.setText("Device ID: " + currentDeviceId);
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void flagUserSuspicious(String current, String stored) {
        String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date());
        java.util.Map<String, Object> flagData = new java.util.HashMap<>();
        flagData.put("userId", userId);
        flagData.put("timestamp", timestamp);
        flagData.put("currentDevice", current);
        flagData.put("registeredDevice", stored);
        flagData.put("email", mAuth.getCurrentUser().getEmail());

        mDatabase.child("red_flags").push().setValue(flagData);
        Toast.makeText(this, "Security Warning: This device is not registered. Your account has been flagged.", Toast.LENGTH_LONG).show();
    }

    private void fetchLocationSettings() {
        mDatabase.child("current_session").child("location").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    expectedLat = snapshot.child("latitude").getValue(Double.class);
                    expectedLon = snapshot.child("longitude").getValue(Double.class);
                    expectedRadius = snapshot.child("radius").getValue(Double.class);
                    String venueName = snapshot.child("venueName").getValue(String.class);
                    
                    tvExpectedGPS.setText("Expected GPS: " + expectedLat + ", " + expectedLon + " (Range: " + expectedRadius + "m)");
                    if (venueName != null) {
                        tvSessionVenue.setText("Venue: " + venueName);
                    }
                } else {
                    tvExpectedGPS.setText("Expected GPS: Not set by Lecturer");
                    tvSessionVenue.setText("Venue: --");
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void fetchSessionDetails() {
        mDatabase.child("current_session").child("details").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    sessionStartTime = snapshot.child("startTime").getValue(String.class);
                    sessionEndTime = snapshot.child("endTime").getValue(String.class);
                    String status = snapshot.child("status").getValue(String.class);
                    String course = snapshot.child("courseName").getValue(String.class);
                    String lecturer = snapshot.child("lecturerName").getValue(String.class);

                    tvSessionTime.setText("Time: " + sessionStartTime + " - " + sessionEndTime);
                    tvSessionStatus.setText("Status: " + status);
                    tvSessionStatus.setTextColor(android.graphics.Color.parseColor("#2E7D32")); // Green
                    tvSessionCourse.setText("Course: " + course);
                    tvSessionLecturer.setText("Lecturer: " + lecturer);
                } else {
                    tvSessionTime.setText("No Active Session");
                    tvSessionStatus.setText("Status: OFFLINE");
                    tvSessionStatus.setTextColor(android.graphics.Color.GRAY);
                    tvSessionCourse.setText("Course: No Active Session");
                    tvSessionLecturer.setText("Lecturer: --");
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void fetchAttendanceStatus() {
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
        mDatabase.child("attendance").child(date).child(userId).addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    tvAttendanceStatusText.setText("Attendance detected as: MARKED");
                    tvAttendanceStatusText.setTextColor(android.graphics.Color.parseColor("#2E7D32")); // Green
                    btnMarkAttendance.setEnabled(false);
                    btnMarkAttendance.setText("ATTENDANCE RECORDED");
                    btnMarkAttendance.setAlpha(0.5f);
                } else {
                    tvAttendanceStatusText.setText("Attendance detected as: NOT MARKED");
                    tvAttendanceStatusText.setTextColor(android.graphics.Color.parseColor("#E53935")); // Red
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void fetchEnrolledCourses() {
        mDatabase.child("users").child(userId).child("enrolled_courses").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                enrolledCourseIds.clear();
                for (DataSnapshot snap : snapshot.getChildren()) {
                    enrolledCourseIds.add(snap.getKey());
                }
                loadEnrolledCourseDetails();
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void loadEnrolledCourseDetails() {
        mDatabase.child("courses").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                enrolledCourseList.clear();
                for (DataSnapshot postSnapshot : snapshot.getChildren()) {
                    CoursesActivity.Course course = postSnapshot.getValue(CoursesActivity.Course.class);
                    if (course != null && enrolledCourseIds.contains(course.id)) {
                        enrolledCourseList.add(course);
                    }
                }
                enrolledAdapter.notifyDataSetChanged();
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private class EnrolledCourseAdapter extends androidx.recyclerview.widget.RecyclerView.Adapter<EnrolledCourseAdapter.ViewHolder> {
        private java.util.List<CoursesActivity.Course> courses;
        EnrolledCourseAdapter(java.util.List<CoursesActivity.Course> courses) { this.courses = courses; }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull android.view.ViewGroup parent, int viewType) {
            android.view.View v = android.view.LayoutInflater.from(parent.getContext()).inflate(R.layout.item_enrolled_course, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            CoursesActivity.Course c = courses.get(position);
            holder.tvName.setText(c.name);
            holder.tvCode.setText(c.code);
        }

        @Override
        public int getItemCount() { return courses.size(); }

        class ViewHolder extends androidx.recyclerview.widget.RecyclerView.ViewHolder {
            TextView tvName, tvCode;
            ViewHolder(android.view.View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tvCourseName);
                tvCode = itemView.findViewById(R.id.tvCourseCode);
            }
        }
    }

    private void markAttendance() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 101);
            return;
        }

        if (expectedLat == 0) {
            Toast.makeText(this, "Session location not yet loaded. Please wait.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!isWithinRange) {
            Toast.makeText(this, "Attendance blocked: You are too far from the classroom.", Toast.LENGTH_LONG).show();
            return;
        }

        saveAttendanceToDatabase();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 101) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                markAttendance();
            } else {
                Toast.makeText(this, "Location permission is required to mark attendance.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void saveAttendanceToDatabase() {
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
        mDatabase.child("attendance").child(date).child(userId).setValue("Present")
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Toast.makeText(StudentDashboardActivity.this, "Attendance marked successfully!", Toast.LENGTH_LONG).show();
                        btnMarkAttendance.setEnabled(false);
                        btnMarkAttendance.setText("Attendance Marked");
                    } else {
                        Toast.makeText(StudentDashboardActivity.this, "Failed to mark attendance", Toast.LENGTH_SHORT).show();
                    }
                });
    }
}