package com.example.project_orpheus;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;

public class PlaylistEditActivity extends AppCompatActivity {

    LinearLayout playlistContainer;
    ArrayList<String> playlistNames = new ArrayList<>();
    HashMap<String, ArrayList<String>> playlistTracks = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_playlist_edit);

        Button Return = findViewById(R.id.returnEditPlay_btn);
        playlistContainer = findViewById(R.id.playlistEditContainer);

        loadPlaylists();

        Return.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent i = new Intent(PlaylistEditActivity.this, LocalPlayMenuActivity.class);
                startActivity(i);
            }
        });
    }


    // Loads the playlist
    public void loadPlaylists() {

        playlistContainer.removeAllViews();
        playlistNames.clear();
        playlistTracks.clear();

        for (LocalStore.Playlist p : LocalStore.getPlaylists(this)) {
            playlistNames.add(p.name);
            playlistTracks.put(p.name, p.tracks);
        }

        buildUI();
    }



    // Builds the drop-down UI
    public void buildUI() {

        for (int i = 0; i < playlistNames.size(); i++) {

            String playlistName = playlistNames.get(i);
            ArrayList<String> tracks = playlistTracks.get(playlistName);

            // Create playlist header (name + arrow + delete button)
            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.HORIZONTAL);

            TextView nameTxt = new TextView(this);
            nameTxt.setText(playlistName);
            nameTxt.setTextSize(22);
            nameTxt.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

            TextView arrow = new TextView(this);
            arrow.setText("►");
            arrow.setTextSize(22);

            Button deletePlaylist = new Button(this);
            deletePlaylist.setText("Delete");

            // Songs container (initially hidden)
            LinearLayout songSection = new LinearLayout(this);
            songSection.setOrientation(LinearLayout.VERTICAL);
            songSection.setVisibility(View.GONE);

            // Add songs to section
            for (int t = 0; t < tracks.size(); t++) {

                String songUri = tracks.get(t);

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);

                TextView songTxt = new TextView(this);
                songTxt.setText(songUri);
                songTxt.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

                Button removeSong = new Button(this);
                removeSong.setText("Remove");

                final int groupIndex = i;
                final int songIndex = t;

                removeSong.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {

                        playlistTracks.get(playlistName).remove(songUri);
                        songSection.removeView(row);

                        updateSongList(playlistName);

                        Toast.makeText(PlaylistEditActivity.this, "Song removed", Toast.LENGTH_SHORT).show();
                    }
                });

                row.addView(songTxt);
                row.addView(removeSong);

                songSection.addView(row);
            }

            // Toggle dropdown
            header.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {

                    if (songSection.getVisibility() == View.GONE) {
                        songSection.setVisibility(View.VISIBLE);
                        arrow.setText("▼");
                    } else {
                        songSection.setVisibility(View.GONE);
                        arrow.setText("►");
                    }
                }
            });

            // Delete playlist logic
            deletePlaylist.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {

                    new AlertDialog.Builder(PlaylistEditActivity.this)
                            .setTitle("Delete Playlist?")
                            .setMessage("Are you sure you want to delete " + playlistName + "?")
                            .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface dialogInterface, int which) {
                                    deletePlaylist(playlistName);
                                }
                            }).setNegativeButton("Cancel", null).show();
                }
            });

            // Add components to screen
            header.addView(nameTxt);
            header.addView(arrow);
            header.addView(deletePlaylist);

            playlistContainer.addView(header);
            playlistContainer.addView(songSection);
        }
    }


    // Persists the current track list for the named playlist
    public void updateSongList(String playlistName) {
        LocalStore.updatePlaylistTracksByName(this, playlistName, playlistTracks.get(playlistName));
    }


    // Removes the named playlist from the store
    public void deletePlaylist(String playlistName) {
        LocalStore.deletePlaylistByName(this, playlistName);
        Toast.makeText(PlaylistEditActivity.this, "Playlist deleted", Toast.LENGTH_SHORT).show();
        loadPlaylists();
    }
}
