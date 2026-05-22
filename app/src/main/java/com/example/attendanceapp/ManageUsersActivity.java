package com.example.attendanceapp;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;

public class ManageUsersActivity extends AppCompatActivity {

    private RecyclerView rvUsers;
    private DatabaseReference mDatabase;
    private List<User> userList = new ArrayList<>();
    private UserAdapter adapter;
    private String roleToManage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_users);

        roleToManage = getIntent().getStringExtra("ROLE");
        if (roleToManage == null) roleToManage = "Student";

        Toolbar toolbar = findViewById(R.id.toolbarManageUsers);
        setSupportActionBar(toolbar);
        toolbar.setTitle("Manage " + roleToManage + "s");
        toolbar.setNavigationOnClickListener(v -> finish());

        rvUsers = findViewById(R.id.rvUsers);
        rvUsers.setLayoutManager(new LinearLayoutManager(this));
        adapter = new UserAdapter(userList);
        rvUsers.setAdapter(adapter);

        mDatabase = FirebaseDatabase.getInstance("https://attendanceapp-ca2cd-default-rtdb.firebaseio.com/").getReference();
        fetchUsers();
    }

    private void fetchUsers() {
        mDatabase.child("users").orderByChild("role").equalTo(roleToManage).addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                userList.clear();
                for (DataSnapshot snap : snapshot.getChildren()) {
                    User user = snap.getValue(User.class);
                    if (user != null) {
                        user.uid = snap.getKey();
                        userList.add(user);
                    }
                }
                adapter.notifyDataSetChanged();
                if (userList.isEmpty()) {
                    Toast.makeText(ManageUsersActivity.this, "No " + roleToManage + "s found", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void deleteUser(User user) {
        new AlertDialog.Builder(this)
                .setTitle("Delete User")
                .setMessage("Are you sure you want to delete " + user.firstName + "? This will not delete their Auth account, only their database record.")
                .setPositiveButton("Delete", (dialog, which) -> {
                    mDatabase.child("users").child(user.uid).removeValue()
                            .addOnSuccessListener(aVoid -> Toast.makeText(this, "User deleted", Toast.LENGTH_SHORT).show());
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static class User {
        public String uid, firstName, lastName, email, role;
        public User() {}
    }

    private class UserAdapter extends RecyclerView.Adapter<UserAdapter.ViewHolder> {
        private List<User> users;
        UserAdapter(List<User> users) { this.users = users; }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_user, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            User user = users.get(position);
            holder.tvName.setText(user.firstName + " " + user.lastName);
            holder.tvEmail.setText(user.email);
            holder.btnDelete.setOnClickListener(v -> deleteUser(user));
        }

        @Override
        public int getItemCount() { return users.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvEmail;
            ImageView btnDelete;
            ViewHolder(View v) {
                super(v);
                tvName = v.findViewById(R.id.tvUserName);
                tvEmail = v.findViewById(R.id.tvUserEmail);
                btnDelete = v.findViewById(R.id.btnDeleteUser);
            }
        }
    }
}