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

public class ReportsActivity extends AppCompatActivity {

    private RecyclerView rvReports;
    private DatabaseReference mDatabase;
    private List<Report> reportList;
    private ReportAdapter adapter;
    private String userId, userRole;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reports);

        Toolbar toolbar = findViewById(R.id.toolbarReports);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        rvReports = findViewById(R.id.rvReports);
        rvReports.setLayoutManager(new LinearLayoutManager(this));
        
        reportList = new ArrayList<>();
        adapter = new ReportAdapter(reportList);
        rvReports.setAdapter(adapter);

        mDatabase = FirebaseDatabase.getInstance("https://attendanceapp-ca2cd-default-rtdb.firebaseio.com/").getReference();
        userId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        fetchUserRoleAndReports();
    }

    private void fetchUserRoleAndReports() {
        mDatabase.child("users").child(userId).child("role").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                userRole = snapshot.getValue(String.class);
                fetchReports();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void fetchReports() {
        if ("Student".equals(userRole)) {
            fetchStudentReports();
        } else {
            fetchAllReports();
        }
    }

    private void fetchStudentReports() {
        mDatabase.child("attendance").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                reportList.clear();
                for (DataSnapshot dateSnapshot : snapshot.getChildren()) {
                    String date = dateSnapshot.getKey();
                    if (dateSnapshot.hasChild(userId)) {
                        reportList.add(new Report(date, "Mobile App Development", "Present"));
                    }
                }
                adapter.notifyDataSetChanged();
                if (reportList.isEmpty()) {
                    Toast.makeText(ReportsActivity.this, "No attendance records found", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void fetchAllReports() {
        mDatabase.child("attendance").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                reportList.clear();
                for (DataSnapshot dateSnapshot : snapshot.getChildren()) {
                    String date = dateSnapshot.getKey();
                    long count = dateSnapshot.getChildrenCount();
                    reportList.add(new Report(date, count + " Students present", "Summary"));
                }
                adapter.notifyDataSetChanged();
                if (reportList.isEmpty()) {
                    Toast.makeText(ReportsActivity.this, "System has no attendance data yet", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    public static class Report {
        public String date, detail, status;
        public Report(String date, String detail, String status) {
            this.date = date;
            this.detail = detail;
            this.status = status;
        }
    }

    private class ReportAdapter extends RecyclerView.Adapter<ReportAdapter.ViewHolder> {
        private List<Report> reports;

        ReportAdapter(List<Report> reports) {
            this.reports = reports;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_report, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Report report = reports.get(position);
            holder.tvDate.setText(report.date);
            holder.tvDetail.setText(report.detail);
            holder.tvStatus.setText(report.status);
        }

        @Override
        public int getItemCount() {
            return reports.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvDate, tvDetail, tvStatus;
            ViewHolder(View itemView) {
                super(itemView);
                tvDate = itemView.findViewById(R.id.tvReportDate);
                tvDetail = itemView.findViewById(R.id.tvReportDetail);
                tvStatus = itemView.findViewById(R.id.tvReportStatus);
            }
        }
    }
}