package com.example.attendanceapp;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class LocationSettingsActivity extends AppCompatActivity {

    private TextView tvLatDisplay, tvLonDisplay;
    private EditText etVenueName, etVenueCode, etRadius;
    private Button btnAddVenue;
    private RecyclerView rvSavedLocations;
    private DatabaseReference mDatabase;
    private List<Venue> venueList = new ArrayList<>();
    private VenueAdapter adapter;
    private double currentLat = 0.0, currentLon = 0.0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_location_settings);

        Toolbar toolbar = findViewById(R.id.toolbarLocation);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        mDatabase = FirebaseDatabase.getInstance("https://attendanceapp-ca2cd-default-rtdb.firebaseio.com/").getReference();

        tvLatDisplay = findViewById(R.id.tvLatDisplay);
        tvLonDisplay = findViewById(R.id.tvLonDisplay);
        etVenueName = findViewById(R.id.etVenueNameSettings);
        etVenueCode = findViewById(R.id.etVenueCodeSettings);
        etRadius = findViewById(R.id.etRadiusSettings);
        btnAddVenue = findViewById(R.id.btnAddGpsVenue);
        rvSavedLocations = findViewById(R.id.rvSavedLocations);

        rvSavedLocations.setLayoutManager(new LinearLayoutManager(this));
        adapter = new VenueAdapter(venueList);
        rvSavedLocations.setAdapter(adapter);

        btnAddVenue.setOnClickListener(v -> saveVenue());

        checkPermissionAndGetLocation();
        fetchVenues();
    }

    private void checkPermissionAndGetLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 102);
            return;
        }
        updateCurrentLocation();
    }

    private void updateCurrentLocation() {
        LocationManager locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        Location location = null;
        try {
            location = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            if (location == null) {
                location = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            }
        } catch (SecurityException e) {
            e.printStackTrace();
        }

        if (location != null) {
            currentLat = location.getLatitude();
            currentLon = location.getLongitude();
            tvLatDisplay.setText(String.format("Lat: %.6f", currentLat));
            tvLonDisplay.setText(String.format("Lon: %.6f", currentLon));
        } else {
            Toast.makeText(this, "Could not get current GPS. Turn on location services.", Toast.LENGTH_SHORT).show();
        }
    }

    private void fetchVenues() {
        mDatabase.child("venues").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                venueList.clear();
                for (DataSnapshot snap : snapshot.getChildren()) {
                    Venue venue = snap.getValue(Venue.class);
                    if (venue != null) venueList.add(venue);
                }
                adapter.notifyDataSetChanged();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void saveVenue() {
        String name = etVenueName.getText().toString().trim();
        String code = etVenueCode.getText().toString().trim();
        String rad = etRadius.getText().toString().trim();

        if (name.isEmpty() || code.isEmpty() || rad.isEmpty()) {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        String id = mDatabase.child("venues").push().getKey();
        Venue venue = new Venue(id, name, code, currentLat, currentLon, Double.parseDouble(rad));

        if (id != null) {
            mDatabase.child("venues").child(id).setValue(venue).addOnCompleteListener(task -> {
                if (task.isSuccessful()) {
                    Toast.makeText(this, "Venue added successfully", Toast.LENGTH_SHORT).show();
                    etVenueName.setText("");
                    etVenueCode.setText("");
                    etRadius.setText("");
                }
            });
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 102 && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            updateCurrentLocation();
        }
    }

    public static class Venue {
        public String id, name, code;
        public double latitude, longitude, radius;
        public Venue() {}
        public Venue(String id, String name, String code, double latitude, double longitude, double radius) {
            this.id = id;
            this.name = name;
            this.code = code;
            this.latitude = latitude;
            this.longitude = longitude;
            this.radius = radius;
        }
    }

    private class VenueAdapter extends RecyclerView.Adapter<VenueAdapter.ViewHolder> {
        private List<Venue> venues;
        VenueAdapter(List<Venue> venues) { this.venues = venues; }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_saved_location, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Venue v = venues.get(position);
            holder.tvName.setText(v.name + " (" + v.code + ")");
            holder.tvCoords.setText(String.format("%.4f, %.4f | Radius: %.0fm", v.latitude, v.longitude, v.radius));
            holder.btnUse.setOnClickListener(view -> setAsActiveSessionLocation(v));
        }

        @Override
        public int getItemCount() { return venues.size(); }

        private void setAsActiveSessionLocation(Venue v) {
            Map<String, Object> locationData = new HashMap<>();
            locationData.put("latitude", v.latitude);
            locationData.put("longitude", v.longitude);
            locationData.put("radius", v.radius);
            locationData.put("venueName", v.name);
            mDatabase.child("current_session").child("location").setValue(locationData).addOnCompleteListener(task -> {
                if (task.isSuccessful()) {
                    Toast.makeText(LocationSettingsActivity.this, "Active session location set to " + v.name, Toast.LENGTH_SHORT).show();
                }
            });
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvCoords;
            Button btnUse;
            ViewHolder(View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tvLocationName);
                tvCoords = itemView.findViewById(R.id.tvLocationCoords);
                btnUse = itemView.findViewById(R.id.btnSetActive);
            }
        }
    }
}