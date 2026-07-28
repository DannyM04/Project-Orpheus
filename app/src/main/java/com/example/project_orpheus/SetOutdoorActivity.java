package com.example.project_orpheus;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.Toast;

import java.util.ArrayList;

public class SetOutdoorActivity extends AppCompatActivity {

    ListView playlistList;
    ArrayList<String> playlistNames = new ArrayList<>();
    ArrayList<LocalStore.Playlist> playlistItems = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_set_outdoor);

        playlistList = findViewById(R.id.outdoorPlaylistList);
        Button returnBtn = findViewById(R.id.outdoorReturn_btn);

        loadPlaylists();

        returnBtn.setOnClickListener(v -> finish());

        playlistList.setOnItemClickListener((parent, view, position, id) -> {

            LocalStore.Playlist playlist = playlistItems.get(position);

            String playlistName = playlist.name;
            String playlistID = playlist.id;
            ArrayList<String> tracks = playlist.tracks;

            new AlertDialog.Builder(this)
                    .setTitle("Set Outdoor Playlist?")
                    .setMessage("Replace your current outdoor playlist with \"" + playlistName + "\"?")
                    .setPositiveButton("Set", (dialog, which) -> {
                        saveOutdoorPlaylist(playlistID, playlistName, tracks);
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });

    }

    // Loads all stored playlists into the list
    private void loadPlaylists() {
        playlistNames.clear();
        playlistItems.clear();

        for (LocalStore.Playlist p : LocalStore.getPlaylists(this)) {
            playlistNames.add(p.name);
            playlistItems.add(p);
        }

        playlistList.setAdapter(new ArrayAdapter<>(
                SetOutdoorActivity.this,
                android.R.layout.simple_list_item_1,
                playlistNames
        ));
    }

    // Stores the chosen playlist as the outdoor fallback
    private void saveOutdoorPlaylist(String id, String name, ArrayList<String> tracks) {
        LocalStore.setOutdoor(this, id, name, tracks);
        Toast.makeText(this, "Outdoor playlist set!", Toast.LENGTH_SHORT).show();
    }
}
