package com.example.project_orpheus;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import com.google.android.gms.location.*;
import com.google.android.gms.maps.*;
import com.google.android.gms.maps.model.*;


public class StartActivity extends AppCompatActivity implements OnMapReadyCallback {

    public static final String ACTION_ZONE_UPDATE = "com.example.project_orpheus.ZONE_UPDATE";

    // UI
    TextView zoneNameTxt, playlistTxt;
    Button stopBtn;

    // Maps
    GoogleMap mMap;
    Marker userMarker;

    // Location
    FusedLocationProviderClient locationClient;

    // Broadcast receiver
    BroadcastReceiver zoneReceiver;

    // Prevent double-start
    boolean serviceStarted = false;

    // Starts the service once location and audio permissions are granted
    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    permissions -> {

                        boolean locGranted =
                                permissions.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);

                        boolean audioGranted =
                                permissions.getOrDefault(Manifest.permission.READ_MEDIA_AUDIO, false)
                                        || permissions.getOrDefault(Manifest.permission.READ_EXTERNAL_STORAGE, false);

                        if (!locGranted) {
                            Toast.makeText(this, "Location permission required", Toast.LENGTH_LONG).show();
                            return;
                        }

                        if (!audioGranted) {
                            Toast.makeText(this, "Audio permission required to play local music", Toast.LENGTH_LONG).show();
                            return;
                        }

                        startZoneServiceOnce();
                        enableLocationOnMap();
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_start);

        zoneNameTxt = findViewById(R.id.currentZoneName_txt);
        playlistTxt = findViewById(R.id.currentPlaylist_txt);
        stopBtn = findViewById(R.id.zoneStop_btn);

        locationClient = LocationServices.getFusedLocationProviderClient(this);

        // Load map
        SupportMapFragment mapFragment =
                (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.activeZoneMap);
        if (mapFragment != null) mapFragment.getMapAsync(this);

        // Stop button
        stopBtn.setOnClickListener(v -> {
            stopService(new Intent(this, ZoneService.class));
            serviceStarted = false;
            finish();
        });

        // Receiver for zone updates
        zoneReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent i) {
                String zone = i.getStringExtra("zoneName");
                String playlist = i.getStringExtra("playlistName");

                zoneNameTxt.setText(
                        (zone == null || zone.isEmpty()) ? "Outside Zones" : zone
                );

                playlistTxt.setText("Playlist: " + playlist);
            }
        };
    }

    @Override
    protected void onStart() {
        super.onStart();

        IntentFilter filter = new IntentFilter(ACTION_ZONE_UPDATE);
        LocalBroadcastManager.getInstance(this).registerReceiver(zoneReceiver, filter);

        requestPermissions();
    }

    @Override
    protected void onStop() {
        super.onStop();
        try {
            LocalBroadcastManager.getInstance(this).unregisterReceiver(zoneReceiver);
        } catch (Exception ignored) {}
    }

    // Requests location and audio permissions, starting the service if already granted
    private void requestPermissions() {

        boolean locOK = ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        boolean audioOK =
                Build.VERSION.SDK_INT >= 33
                        ? ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
                        : ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;

        if (locOK && audioOK) {
            startZoneServiceOnce();
            enableLocationOnMap();
            return;
        }

        permissionLauncher.launch(
                Build.VERSION.SDK_INT >= 33
                        ? new String[]{ Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.READ_MEDIA_AUDIO }
                        : new String[]{ Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.READ_EXTERNAL_STORAGE }
        );
    }

    // Starts the zone service once
    private void startZoneServiceOnce() {
        if (serviceStarted) return;
        serviceStarted = true;

        Intent svc = new Intent(this, ZoneService.class);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            startForegroundService(svc);
        else
            startService(svc);
    }

    // Sets up the map once it is ready
    @Override
    public void onMapReady(GoogleMap googleMap) {
        mMap = googleMap;
        enableLocationOnMap();
        drawZones();
    }

    @SuppressLint("MissingPermission")
    private void enableLocationOnMap() {
        if (mMap == null) return;

        if (ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {

            mMap.setMyLocationEnabled(true);

            locationClient.getLastLocation().addOnSuccessListener(loc -> {
                if (loc != null) updateUserMarker(loc);
            });
        }
    }

    // Draws every stored zone as a marker and circle on the map
    private void drawZones() {
        if (mMap == null) return;

        for (LocalStore.ZoneRecord z : LocalStore.getZones(this)) {

            LatLng pos = new LatLng(z.lat, z.lng);

            mMap.addMarker(new MarkerOptions()
                    .position(pos)
                    .title(z.name));

            mMap.addCircle(new CircleOptions()
                    .center(pos)
                    .radius(z.radius)
                    .strokeColor(0xAA0F6DB3)
                    .fillColor(0x330F6DB3));
        }
    }

    private void updateUserMarker(Location loc) {
        if (mMap == null) return;

        LatLng pos = new LatLng(loc.getLatitude(), loc.getLongitude());

        if (userMarker == null) {
            userMarker = mMap.addMarker(new MarkerOptions().position(pos).title("You"));
            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(pos, 16));
        } else {
            userMarker.setPosition(pos);
        }
    }
}
