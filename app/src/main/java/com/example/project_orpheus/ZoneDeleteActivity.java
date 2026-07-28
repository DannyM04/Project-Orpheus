package com.example.project_orpheus;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.Toast;

import java.util.ArrayList;

public class ZoneDeleteActivity extends AppCompatActivity {

    ListView ZoneList;
    ArrayList<String> zoneName = new ArrayList<>();
    ArrayList<String> zoneID = new ArrayList<>();
    ArrayAdapter<String> adapter;
    String selectedZoneID = null;
    String selectedZoneName = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_zone_delete);
        Button Return = findViewById(R.id.zoneDeleteReturn);
        Button Delete = findViewById(R.id.zoneDeleteBtn);
        ZoneList = findViewById(R.id.zoneDel_View);

        LoadZones();

        Return.setOnClickListener(v -> {
            startActivity(new Intent(ZoneDeleteActivity.this, ZoneMenuActivity.class));
        });

        // Handles zone selection
        ZoneList.setOnItemClickListener((adapterView, view, index, id) -> {
            selectedZoneID = zoneID.get(index);
            selectedZoneName = zoneName.get(index);
            Toast.makeText(this, "Selected: " + selectedZoneName, Toast.LENGTH_SHORT).show();
        });

        // Deletes the selected zone
        Delete.setOnClickListener(v -> {
            if (selectedZoneID == null) {
                Toast.makeText(this, "Please select a zone first", Toast.LENGTH_SHORT).show();
                return;
            }
            ConfirmDelete(selectedZoneID, selectedZoneName);
        });
    }

    // Loads all saved zones into the list
    private void LoadZones() {
        zoneName.clear();
        zoneID.clear();

        for (LocalStore.ZoneRecord z : LocalStore.getZones(this)) {
            zoneName.add(z.name);
            zoneID.add(z.id);
        }

        adapter = new ArrayAdapter<>(ZoneDeleteActivity.this,
                android.R.layout.simple_list_item_1,
                zoneName);

        ZoneList.setAdapter(adapter);
    }

    // Confirms and deletes the chosen zone
    private void ConfirmDelete(String zoneID, String zoneName) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Zone?")
                .setMessage("Delete \"" + zoneName + "\" permanently?")
                .setPositiveButton("Delete", (dialog, i) -> {

                    LocalStore.deleteZone(this, zoneID);
                    Toast.makeText(ZoneDeleteActivity.this, "Zone deleted", Toast.LENGTH_SHORT).show();
                    selectedZoneID = null;
                    selectedZoneName = null;
                    LoadZones();

                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
