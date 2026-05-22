package com.example.attendanceapp;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;

public class CoursesActivity extends AppCompatActivity {

    private RecyclerView rvCourses;
    private DatabaseReference mDatabase;
    private List<Course> courseList;
    private CourseAdapter adapter;
    private String userId, userRole;
    private List<String> enrolledCourseIds = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_courses);

        Toolbar toolbar = findViewById(R.id.toolbarCourses);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        userId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        mDatabase = FirebaseDatabase.getInstance("https://attendanceapp-ca2cd-default-rtdb.firebaseio.com/").getReference();

        rvCourses = findViewById(R.id.rvCourses);
        rvCourses.setLayoutManager(new LinearLayoutManager(this));
        
        courseList = new ArrayList<>();
        adapter = new CourseAdapter(courseList);
        rvCourses.setAdapter(adapter);

        com.google.android.material.floatingactionbutton.FloatingActionButton fab = findViewById(R.id.fabAddCourse);
        
        mDatabase.child("users").child(userId).child("role").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                userRole = snapshot.getValue(String.class);
                if ("Admin".equals(userRole)) {
                    fab.setVisibility(View.VISIBLE);
                }
                if ("Student".equals(userRole)) {
                    fetchEnrollments();
                } else {
                    fetchCourses();
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });

        fab.setOnClickListener(v -> showAddCourseDialog());
    }

    private void fetchEnrollments() {
        mDatabase.child("users").child(userId).child("enrolled_courses").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                enrolledCourseIds.clear();
                for (DataSnapshot snap : snapshot.getChildren()) {
                    enrolledCourseIds.add(snap.getKey());
                }
                fetchCourses();
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void showAddCourseDialog() {
        androidx.appcompat.app.AlertDialog.Builder builder = new androidx.appcompat.app.AlertDialog.Builder(this);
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
            Course course = new Course();
            course.id = id;
            course.name = name;
            course.code = code;
            mDatabase.child("courses").child(id).setValue(course);
        }
    }

    private void fetchCourses() {
        mDatabase.child("courses").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                courseList.clear();
                for (DataSnapshot postSnapshot : snapshot.getChildren()) {
                    Course course = postSnapshot.getValue(Course.class);
                    if (course != null) {
                        courseList.add(course);
                    }
                }
                adapter.notifyDataSetChanged();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(CoursesActivity.this, "Error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void enrollInCourse(Course course) {
        mDatabase.child("courses").child(course.id).child("students").child(userId).setValue(true);
        mDatabase.child("users").child(userId).child("enrolled_courses").child(course.id).setValue(true)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Toast.makeText(this, "Enrolled in " + course.name, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void deleteCourse(Course course) {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Delete Course")
                .setMessage("Are you sure you want to delete " + course.name + "?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    mDatabase.child("courses").child(course.id).removeValue()
                            .addOnSuccessListener(aVoid -> Toast.makeText(this, "Course deleted", Toast.LENGTH_SHORT).show());
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static class Course {
        public String id, name, code, lecturerId;
        public Course() {}
    }

    private class CourseAdapter extends RecyclerView.Adapter<CourseAdapter.ViewHolder> {
        private List<Course> courses;

        CourseAdapter(List<Course> courses) {
            this.courses = courses;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_course, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Course course = courses.get(position);
            holder.tvName.setText(course.name);
            holder.tvCode.setText(course.code);

            if ("Student".equals(userRole)) {
                holder.btnAction.setVisibility(View.VISIBLE);
                holder.btnDelete.setVisibility(View.GONE);
                if (enrolledCourseIds.contains(course.id)) {
                    holder.btnAction.setText("Enrolled");
                    holder.btnAction.setEnabled(false);
                } else {
                    holder.btnAction.setText("Enroll");
                    holder.btnAction.setEnabled(true);
                    holder.btnAction.setOnClickListener(v -> enrollInCourse(course));
                }
            } else if ("Admin".equals(userRole)) {
                holder.btnAction.setVisibility(View.GONE);
                holder.btnDelete.setVisibility(View.VISIBLE);
                holder.btnDelete.setOnClickListener(v -> deleteCourse(course));
            } else {
                holder.btnAction.setVisibility(View.GONE);
                holder.btnDelete.setVisibility(View.GONE);
            }
        }

        @Override
        public int getItemCount() {
            return courses.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvCode;
            android.widget.Button btnAction;
            android.widget.ImageView btnDelete;
            ViewHolder(View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tvCourseName);
                tvCode = itemView.findViewById(R.id.tvCourseCode);
                btnAction = itemView.findViewById(R.id.btnAction);
                btnDelete = itemView.findViewById(R.id.btnDeleteCourse);
            }
        }
    }
}