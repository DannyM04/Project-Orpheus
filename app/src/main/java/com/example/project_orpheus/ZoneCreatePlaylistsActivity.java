package com.example.project_orpheus;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import java.util.ArrayList;

public class ZoneCreatePlaylistsActivity extends AppCompatActivity {

    Spinner LocalSpin;
    EditText zoneNameField;

    double lat, lng;
    int radius;
    ArrayList<String> localNames = new ArrayList<>();
    ArrayList<String> localIDs = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_zone_create_playlists);
        LocalSpin = findViewById(R.id.createLocal_spin);

        Button Save = findViewById(R.id.zonePlaylistSubmit_btn);
        Button Return = findViewById(R.id.zonePlaylistReturn_btn);
        zoneNameField = findViewById(R.id.zoneName_field);

        lat = getIntent().getDoubleExtra("lat", 0);
        lng = getIntent().getDoubleExtra("lng", 0);
        radius = getIntent().getIntExtra("radius", 100);

        loadLocalPlaylists();

        Save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                saveZone();
            }
        });

        Return.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent i = new Intent(ZoneCreatePlaylistsActivity.this, ZoneMenuActivity.class);
                startActivity(i);
            }
        });

    }
    // Loads local playlist names into the spinner
    public void loadLocalPlaylists() {

        localNames.clear();
        localIDs.clear();

        for (LocalStore.Playlist p : LocalStore.getPlaylists(this)) {
            localNames.add(p.name);
            localIDs.add(p.id);
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(ZoneCreatePlaylistsActivity.this, android.R.layout.simple_spinner_dropdown_item, localNames);

        LocalSpin.setAdapter(adapter);
    }

    public void saveZone() {
        String zoneName = zoneNameField.getText().toString().trim();
        if (zoneName.isEmpty()) {
            Toast.makeText(this, "Enter a name for the zone", Toast.LENGTH_SHORT).show();
            return;
        }
        if (localNames.isEmpty()) {
            Toast.makeText(this, "No local playlists found", Toast.LENGTH_SHORT).show();
            return;
        }
        int index = LocalSpin.getSelectedItemPosition();
        String playlistID = localIDs.get(index);

        LocalStore.addZone(this, zoneName, lat, lng, radius, playlistID, "local");
        Toast.makeText(this, "Zone created!", Toast.LENGTH_SHORT).show();
        finish();
    }
}