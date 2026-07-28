package com.example.project_orpheus;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.Circle;
import com.google.android.gms.maps.model.CircleOptions;
import com.google.android.gms.maps.model.LatLng;

public class ZoneCreateActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final int LOCATION_PERMISSION_REQUEST = 1001;

    GoogleMap mMap;
    Circle zoneCircle;
    LatLng usrLocation;

    SeekBar radiusSeek;
    TextView radiusLabel;
    int currentRadius = 100;

    FusedLocationProviderClient locationClient;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_zone_create);

        radiusSeek   = findViewById(R.id.zoneCreateRadius_seek);
        radiusLabel  = findViewById(R.id.zoneRadius_txt);
        Button Next  = findViewById(R.id.zoneNext_btn);
        Button Return = findViewById(R.id.zoneReturn_btn);

        Return.setOnClickListener(v ->
                startActivity(new Intent(ZoneCreateActivity.this, ZoneMenuActivity.class)));

        locationClient = LocationServices.getFusedLocationProviderClient(this);

        SupportMapFragment mapFragment = SupportMapFragment.newInstance();
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.zoneCreateMap, mapFragment).commit();
        mapFragment.getMapAsync(this);

        radiusSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @SuppressLint("SetTextI18n")
            @Override public void onProgressChanged(SeekBar seekBar, int i, boolean fromUser) {
                if (i < 50) i = 50;
                currentRadius = i;
                radiusLabel.setText("Radius: " + i + "m");
                if (zoneCircle != null) zoneCircle.setRadius(i);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        Next.setOnClickListener(v -> {
            if (usrLocation == null) return;
            Intent i = new Intent(ZoneCreateActivity.this, ZoneCreatePlaylistsActivity.class);
            i.putExtra("lat", usrLocation.latitude);
            i.putExtra("lng", usrLocation.longitude);
            i.putExtra("radius", currentRadius);
            startActivity(i);
        });
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        mMap = googleMap;
        mMap.getUiSettings().setZoomControlsEnabled(true);
        requestLocationPopup();
    }

    private void requestLocationPopup() {

        if (ActivityCompat.checkSelfPermission(this,
                android.Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            loadUsrLocation();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Location Required")
                .setMessage("We need your location to place your zone on the map.")
                .setPositiveButton("Allow", (d, w) ->
                        ActivityCompat.requestPermissions(
                                ZoneCreateActivity.this,
                                new String[]{
                                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                                        android.Manifest.permission.ACCESS_COARSE_LOCATION
                                },
                                LOCATION_PERMISSION_REQUEST))
                .setNegativeButton("Cancel", null)
                .show();
    }

    @SuppressLint("MissingPermission")
    private void loadUsrLocation() {

        locationClient.getLastLocation().addOnSuccessListener(location -> {
            if (location == null) {
                Toast.makeText(this, "Unable to get location", Toast.LENGTH_SHORT).show();
                return;
            }

            usrLocation = new LatLng(location.getLatitude(), location.getLongitude());
            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(usrLocation, 16));

            zoneCircle = mMap.addCircle(new CircleOptions()
                    .center(usrLocation)
                    .radius(currentRadius)
                    .strokeWidth(4)
                    .strokeColor(0xFF0066FF)
                    .fillColor(0x220066FF));

            attachCameraListener();
        });
    }

    // Keeps the circle centred on the map as it moves
    private void attachCameraListener() {
        mMap.setOnCameraIdleListener(() -> {
            LatLng center = mMap.getCameraPosition().target;
            usrLocation = center;
            if (zoneCircle != null) zoneCircle.setCenter(center);
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] perms,
                                           @NonNull int[] results) {

        super.onRequestPermissionsResult(requestCode, perms, results);
        if (requestCode == LOCATION_PERMISSION_REQUEST) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
                loadUsrLocation();
            } else {

                boolean showRationale =
                        ActivityCompat.shouldShowRequestPermissionRationale(
                                this,
                                Manifest.permission.ACCESS_FINE_LOCATION);

                if (!showRationale) {
                    new AlertDialog.Builder(this)
                            .setTitle("Permission Required")
                            .setMessage("Location permission permanently denied. Open settings to enable it.")
                            .setPositiveButton("Open Settings", (d, w) -> {
                                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                                intent.setData(Uri.fromParts("package", getPackageName(), null));
                                startActivity(intent);
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                } else {
                    Toast.makeText(this, "Location permission required.", Toast.LENGTH_LONG).show();
                }
            }
        }
    }
}
