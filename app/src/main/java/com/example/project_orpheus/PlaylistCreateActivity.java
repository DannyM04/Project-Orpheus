package com.example.project_orpheus;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.util.Log;
import android.view.ViewGroup;
import android.widget.*;
import android.view.View;

import java.util.ArrayList;

public class PlaylistCreateActivity extends AppCompatActivity {

    private static final int REQ_PICK_AUDIO = 100;
    private static final String TAG = "PlaylistCreateActivity";

    private LinearLayout trackContainer;
    private final ArrayList<String> trackList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_playlist_create);

        Button returnBtn   = findViewById(R.id.createPlaylistReturn_btn);
        Button addSongsBtn = findViewById(R.id.addsongs_btn);
        Button submitBtn   = findViewById(R.id.createPlaylistSubmit_btn);
        EditText nameField = findViewById(R.id.playlistName_field);

        // Resolves the track list container, swapping in a LinearLayout if needed
        View container = findViewById(R.id.createTrackList_view);

        if (container instanceof LinearLayout) {
            trackContainer = (LinearLayout) container;
        } else {
            Log.w(TAG, "createTrackList_view was not a LinearLayout. Replacing dynamically.");

            LinearLayout newLayout = new LinearLayout(this);
            newLayout.setOrientation(LinearLayout.VERTICAL);
            newLayout.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            ));
            newLayout.setPadding(16, 16, 16, 16);

            ViewGroup parent = (ViewGroup) container.getParent();
            int index = parent.indexOfChild(container);

            parent.removeViewAt(index);
            parent.addView(newLayout, index);

            trackContainer = newLayout;
        }

        // Opens the audio picker
        addSongsBtn.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("audio/*");
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);


            startActivityForResult(i, REQ_PICK_AUDIO);
        });

        // Returns to the local play menu
        returnBtn.setOnClickListener(v -> {
            startActivity(new Intent(PlaylistCreateActivity.this, LocalPlayMenuActivity.class));
            finish();
        });

        // Saves the playlist to Firestore
        submitBtn.setOnClickListener(v -> {
            String name = nameField.getText().toString().trim();

            if (name.isEmpty()) {
                Toast.makeText(this, "Enter a playlist name", Toast.LENGTH_SHORT).show();
                return;
            }
            if (trackList.isEmpty()) {
                Toast.makeText(this, "Add at least one song", Toast.LENGTH_SHORT).show();
                return;
            }

            LocalStore.addPlaylist(this, name, trackList);
            Toast.makeText(this, "Playlist saved", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(PlaylistCreateActivity.this, LocalPlayMenuActivity.class));
            finish();
        });
    }

    // Handles the result from the audio picker
    @Override
    protected void onActivityResult(int req, int res, @Nullable Intent data) {
        super.onActivityResult(req, res, data);

        if (req != REQ_PICK_AUDIO || res != RESULT_OK || data == null) {
            return;
        }

        if (data.getClipData() != null) {
            int count = data.getClipData().getItemCount();
            for (int i = 0; i < count; i++) {
                Uri uri = data.getClipData().getItemAt(i).getUri();
                handlePickedUri(uri, data);
            }
        } else if (data.getData() != null) {
            handlePickedUri(data.getData(), data);
        }
    }

    // Persists read permission then adds the picked track
    private void handlePickedUri(Uri uri, Intent intent) {
        if (uri == null) return;

        try {
            getContentResolver().takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
            );
        } catch (SecurityException se) {
            Log.w(TAG, "Read persistable permission already granted or not allowed.", se);
        }

        addTrack(uri.toString());
    }

    // Adds a track row to the list
    private void addTrack(String uri) {
        if (trackList.contains(uri)) {
            Toast.makeText(this, "Track already added", Toast.LENGTH_SHORT).show();
            return;
        }

        trackList.add(uri);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 8, 0, 8);

        TextView tv = new TextView(this);
        tv.setText(getDisplayName(uri));
        tv.setTextSize(15f);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button remove = new Button(this);
        remove.setText("Remove");
        remove.setOnClickListener(v -> {
            trackList.remove(uri);
            trackContainer.removeView(row);
        });

        row.addView(tv);
        row.addView(remove);
        trackContainer.addView(row);
    }

    // Resolves a display filename from a content URI
    private String getDisplayName(String uriString) {
        try {
            Uri uri = Uri.parse(uriString);
            Cursor c = getContentResolver().query(uri, null, null, null, null);

            if (c != null) {
                try {
                    int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (idx != -1 && c.moveToFirst()) {
                        return c.getString(idx);
                    }
                } finally {
                    c.close();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "getDisplayName failed", e);
        }
        return uriString;
    }
}
