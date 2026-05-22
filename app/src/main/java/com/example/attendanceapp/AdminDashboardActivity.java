package com.example.attendanceapp;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import androidx.core.app.ActivityCompat;
import java.util.Locale;

public class AdminDashboardActivity extends AppCompatActivity {

    private TextView tvCountStudents, tvCountAdmins, tvCountLecturers, tvCountCourses, tvCountGPS, adminNameText, tvLiveLocation;
    private Button btnAddStudent, btnAddLecturer, btnAddAdmin, btnAddCourse, btnLogout, btnAddVenue, btnManageUsers;
    private FirebaseAuth mAuth;
    private DatabaseReference mDatabase;
    private String userId;
    private android.location.LocationListener locationListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        mAuth = FirebaseAuth.getInstance();
        mDatabase = FirebaseDatabase.getInstance("https://attendanceapp-ca2cd-default-rtdb.firebaseio.com/").getReference();
        
        if (mAuth.getCurrentUser() != null) {
            userId = mAuth.getCurrentUser().getUid();
        } else {
            startActivity(new Intent(AdminDashboardActivity.this, MainActivity.class));
            finish();
            return;
        }

        adminNameText = findViewById(R.id.adminNameText);
        tvCountStudents = findViewById(R.id.tvCountStudents);
        tvCountAdmins = findViewById(R.id.tvCountAdmins);
        tvCountLecturers = findViewById(R.id.tvCountLecturers);
        tvCountCourses = findViewById(R.id.tvCountCourses);
        tvCountGPS = findViewById(R.id.tvCountGPS);
        tvLiveLocation = findViewById(R.id.tvAdminLiveLocation);
        
        btnAddStudent = findViewById(R.id.btnAddStudent);
        btnAddLecturer = findViewById(R.id.btnAddLecturer);
        btnAddAdmin = findViewById(R.id.btnAddAdmin);
        btnAddCourse = findViewById(R.id.btnAddCourse);
        btnAddVenue = findViewById(R.id.btnAddVenue);
        btnManageUsers = findViewById(R.id.btnManageAllUsers);
        btnLogout = findViewById(R.id.btnLogoutAdmin);

        fetchAdminName();
        fetchStats();
        startLiveLocationUpdates();

        findViewById(R.id.cardStudents).setOnClickListener(v -> openManageUsers("Student"));
        findViewById(R.id.cardLecturers).setOnClickListener(v -> openManageUsers("Lecturer"));
        findViewById(R.id.cardAdmins).setOnClickListener(v -> openManageUsers("Admin"));
        findViewById(R.id.cardCourses).setOnClickListener(v -> {
            Intent intent = new Intent(AdminDashboardActivity.this, CoursesActivity.class);
            startActivity(intent);
        });
        findViewById(R.id.cardGPS).setOnClickListener(v -> {
            Intent intent = new Intent(AdminDashboardActivity.this, LocationSettingsActivity.class);
            startActivity(intent);
        });

        btnAddStudent.setOnClickListener(v -> showAddUserDialog("Student"));
        btnAddLecturer.setOnClickListener(v -> showAddUserDialog("Lecturer"));
        btnAddAdmin.setOnClickListener(v -> showAddUserDialog("Admin"));
        btnAddCourse.setOnClickListener(v -> showAddCourseDialog());
        btnAddVenue.setOnClickListener(v -> showAddVenueDialog());
        btnManageUsers.setOnClickListener(v -> showManageChoiceDialog());

        btnLogout.setOnClickListener(v -> {
            mAuth.signOut();
            startActivity(new Intent(AdminDashboardActivity.this, MainActivity.class));
            finish();
        });
    }

    private void openManageUsers(String role) {
        Intent intent = new Intent(this, ManageUsersActivity.class);
        intent.putExtra("ROLE", role);
        startActivity(intent);
    }

    private void showManageChoiceDialog() {
        String[] options = {"Students", "Lecturers", "Admins"};
        new AlertDialog.Builder(this)
                .setTitle("Select Role to Manage")
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0: openManageUsers("Student"); break;
                        case 1: openManageUsers("Lecturer"); break;
                        case 2: openManageUsers("Admin"); break;
                    }
                })
                .show();
    }

    private void fetchAdminName() {
        mDatabase.child("users").child(userId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    String firstName = snapshot.child("firstName").getValue(String.class);
                    String lastName = snapshot.child("lastName").getValue(String.class);
                    adminNameText.setText(firstName + " " + lastName);
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void fetchStats() {
        mDatabase.child("users").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                int students = 0, lecturers = 0, admins = 0;
                for (DataSnapshot userSnap : snapshot.getChildren()) {
                    String role = userSnap.child("role").getValue(String.class);
                    if ("Student".equals(role)) students++;
                    else if ("Lecturer".equals(role)) lecturers++;
                    else if ("Admin".equals(role)) admins++;
                }
                tvCountStudents.setText(String.valueOf(students));
                tvCountLecturers.setText(String.valueOf(lecturers));
                tvCountAdmins.setText(String.valueOf(admins));
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });

        mDatabase.child("courses").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                tvCountCourses.setText(String.valueOf(snapshot.getChildrenCount()));
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });

        mDatabase.child("venues").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                tvCountGPS.setText(String.valueOf(snapshot.getChildrenCount()));
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void showAddUserDialog(String role) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add New " + role);

        View view = getLayoutInflater().inflate(R.layout.dialog_add_user, null);
        TextView title = view.findViewById(R.id.tvUserRoleTitle);
        title.setText("Authorize New " + role);
        
        android.widget.EditText etFirst = view.findViewById(R.id.etUserFirstName);
        android.widget.EditText etLast = view.findViewById(R.id.etUserLastName);
        android.widget.EditText etEmail = view.findViewById(R.id.etUserEmail);

        builder.setView(view);
        builder.setPositiveButton("Authorize", (dialog, which) -> {
            String first = etFirst.getText().toString().trim();
            String last = etLast.getText().toString().trim();
            String email = etEmail.getText().toString().trim();
            if (!first.isEmpty() && !last.isEmpty() && !email.isEmpty()) {
                authorizeUser(first, last, email, role);
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void authorizeUser(String first, String last, String email, String role) {
        String safeEmail = email.replace(".", ",");
        java.util.Map<String, Object> userData = new java.util.HashMap<>();
        userData.put("firstName", first);
        userData.put("lastName", last);
        userData.put("email", email);
        userData.put("role", role);

        mDatabase.child("authorized_users").child(safeEmail).setValue(userData)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Toast.makeText(this, role + " authorized: " + email, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void showAddCourseDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add New Course");

        View view = getLayoutInflater().inflate(R.layout.dialog_add_course, null);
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
            mDatabase.child("courses").child(id).setValue(course)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Toast.makeText(this, "Course added: " + name, Toast.LENGTH_SHORT).show();
                    }
                });
        }
    }

    private void showAddVenueDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add New Venue");

        View view = getLayoutInflater().inflate(R.layout.dialog_add_venue, null);
        android.widget.EditText etName = view.findViewById(R.id.etVenueName);
        android.widget.EditText etLat = view.findViewById(R.id.etVenueLat);
        android.widget.EditText etLon = view.findViewById(R.id.etVenueLon);

        builder.setView(view);
        builder.setPositiveButton("Add", (dialog, which) -> {
            String name = etName.getText().toString().trim();
            String lat = etLat.getText().toString().trim();
            String lon = etLon.getText().toString().trim();
            if (!name.isEmpty() && !lat.isEmpty() && !lon.isEmpty()) {
                addVenueToDb(name, Double.parseDouble(lat), Double.parseDouble(lon));
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void addVenueToDb(String name, double lat, double lon) {
        String id = mDatabase.child("venues").push().getKey();
        if (id != null) {
            java.util.Map<String, Object> venue = new java.util.HashMap<>();
            venue.put("name", name);
            venue.put("latitude", lat);
            venue.put("longitude", lon);
            mDatabase.child("venues").child(id).setValue(venue)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Toast.makeText(this, "Venue added: " + name, Toast.LENGTH_SHORT).show();
                    }
                });
        }
    }

    private void startLiveLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 103);
            return;
        }

        LocationManager locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        locationListener = new android.location.LocationListener() {
            @Override
            public void onLocationChanged(@NonNull Location location) {
                tvLiveLocation.setText(String.format(Locale.getDefault(), "Current GPS: %.6f, %.6f", location.getLatitude(), location.getLongitude()));
            }
            @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
            @Override public void onProviderEnabled(@NonNull String provider) {}
            @Override public void onProviderDisabled(@NonNull String provider) {}
        };

        locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 5000, 5, locationListener);
        locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000, 5, locationListener);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 103 && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startLiveLocationUpdates();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (locationListener != null) {
            LocationManager locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
            locationManager.removeUpdates(locationListener);
        }
    }
}