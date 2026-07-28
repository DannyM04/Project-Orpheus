package com.example.project_orpheus;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.location.Location;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.provider.OpenableColumns;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

import java.util.ArrayList;
import java.util.Collections;

import android.support.v4.media.MediaMetadataCompat;
import android.support.v4.media.session.MediaSessionCompat;
import android.support.v4.media.session.PlaybackStateCompat;

public class ZoneService extends Service {

    // Notification channel ID and ID used to manage the foreground notification
    private static final String CHANNEL_ID = "orpheus_zone_channel";
    private static final int NOTIFICATION_ID = 1;
    private static final String TAG = "ZoneService";

    // Milliseconds the user must dwell inside a zone before it activates
    private static final long ENTER_DELAY_MS = 15_000;

    // Minimum time between zone switches to prevent border flicker
    private static final long SWITCH_LOCK_MS = 120_000;

    // Duration of fade in and fade out transitions
    private static final int FADE_DURATION_MS = 800;

    // Action strings used by the media notification and MediaSession
    private static final String ACTION_PLAY  = "com.example.project_orpheus.ACTION_PLAY";
    private static final String ACTION_PAUSE = "com.example.project_orpheus.ACTION_PAUSE";
    private static final String ACTION_NEXT  = "com.example.project_orpheus.ACTION_NEXT";
    private static final String ACTION_PREV  = "com.example.project_orpheus.ACTION_PREV";
    private static final String ACTION_STOP  = "com.example.project_orpheus.ACTION_STOP";

    private boolean outdoorLoaded = false;

    private FusedLocationProviderClient locationClient;
    private LocationCallback locationCallback;
    private LocationRequest locationRequest;

    // Represents a geofence zone loaded from Firestore
    static class Zone {
        String id;
        String name;
        double lat;
        double lng;
        int radius;
        String playlistID;
    }

    // Zone state tracking
    private final ArrayList<Zone> zones = new ArrayList<>();
    private Zone activeZone = null;
    private long activeZoneStartTime = 0;
    private Zone pendingZone = null;
    private long pendingEnterTime = 0;

    // Outdoor playlist data loaded from Firestore
    private ArrayList<String> outdoorTracks = new ArrayList<>();
    private String outdoorName = "Outdoor Default";

    // Media playback state
    private MediaPlayer mediaPlayer;
    private ArrayList<String> currentTrackUris = new ArrayList<>();
    private ArrayList<Integer> shuffleOrder = new ArrayList<>();
    private int playIndex = 0;
    private float currentVolume = 1f;
    private boolean isPlaying = false;

    // Guards all MediaPlayer access and serialises playlist switches across threads
    private final Object playerLock = new Object();

    // Incremented on every new fade operation to supersede background fade threads
    private int fadeSession = 0;

    // Incremented on every playlist load to supersede slow Firestore results
    private int loadSession = 0;

    private int consecutiveErrors = 0;

    // Strings used to update the notification and broadcast zone info to the UI
    private String currentZoneName = "";
    private String currentPlaylistName = "";
    private String currentTrackTitle = "";

    private MediaSessionCompat mediaSession;

    // Convenience log helpers
    private void logd(String msg) {
        Log.d(TAG, msg);
    }
    private void loge(String msg) {
        Log.e(TAG, msg);
    }
    private void loge(String msg, Throwable t) {
        Log.e(TAG, msg, t);
    }


    // Sets up the notification, media session, location, and starts playback
    @Override
    public void onCreate() {
        super.onCreate();
        logd("onCreate()");

        createNotificationChannel();
        initMediaSession();
        startForeground(NOTIFICATION_ID, buildNotification());

        locationClient = LocationServices.getFusedLocationProviderClient(this);

        setupLocationCallback();
        loadOutdoorPlaylist();
        loadZones();
        startLocationUpdates();
    }

    // Handles media control actions sent from the notification or MediaSession
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || intent.getAction() == null) return START_STICKY;

        switch (intent.getAction()) {
            case ACTION_PLAY:  handlePlayAction();  break;
            case ACTION_PAUSE: handlePauseAction(); break;
            case ACTION_NEXT:  handleNextAction();  break;
            case ACTION_PREV:  handlePrevAction();  break;
            case ACTION_STOP:
                handlePauseAction();
                stopSelf();
                break;
        }
        return START_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }

    // Releases the media player, stops location updates, and cleans up the media session
    @Override
    public void onDestroy() {
        super.onDestroy();
        logd("onDestroy()");

        synchronized (playerLock) { stopPlaybackLocked(); }

        if (locationClient != null && locationCallback != null)
            locationClient.removeLocationUpdates(locationCallback);

        if (mediaSession != null) {
            mediaSession.setActive(false);
            mediaSession.release();
            mediaSession = null;
        }
    }


    // Loads all geofence zones from the local store
    private void loadZones() {
        zones.clear();

        for (LocalStore.ZoneRecord d : LocalStore.getZones(this)) {
            Zone z = new Zone();
            z.id = d.id;
            z.name = d.name;
            z.lat = d.lat;
            z.lng = d.lng;
            z.radius = d.radius;
            z.playlistID = d.playlistID;
            zones.add(z);
        }

        logd("Zones loaded: " + zones.size());

        if (!outdoorLoaded) return;

        if (zones.isEmpty()) {
            startOutdoorPlaylist();
            sendUpdate("", outdoorName);
            return;
        }

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            locationClient.getLastLocation().addOnSuccessListener(loc -> {
                        if (loc != null) evaluateLocation(loc);
                    });
        }
    }

    // Loads the selected outdoor playlist from the local store
    private void loadOutdoorPlaylist() {
        outdoorLoaded = false;
        loadSession++;

        LocalStore.Outdoor outdoor = LocalStore.getOutdoor(this);

        if (outdoor != null) {
            outdoorName = outdoor.name;
            outdoorTracks = outdoor.tracks;
            logd("Outdoor loaded: " + outdoorName);
        } else {
            outdoorTracks = new ArrayList<>();
            logd("No outdoor playlist found.");
        }

        outdoorLoaded = true;

        if (zones.isEmpty()) {
            startOutdoorPlaylist();
            sendUpdate("", outdoorName);
        }
    }


    // Configures the location request parameters and defines the location update callback
    private void setupLocationCallback() {
        locationRequest = new LocationRequest.Builder(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY, 25_000)
                .setMinUpdateIntervalMillis(15_000)
                .build();

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult result) {
                if (result == null) return;
                for (Location loc : result.getLocations())
                    evaluateLocation(loc);
            }
        };
    }

    // Starts receiving GPS location updates
    private void startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            loge("Missing location permission, cannot start updates");
            return;
        }
        locationClient.requestLocationUpdates(locationRequest, locationCallback, null);
    }


    // Checks the current location against all zones and triggers playlist changes accordingly
    private void evaluateLocation(Location loc) {
        // Discard fixes too inaccurate to trust for zone boundaries
        if (loc.getAccuracy() > 50f) return;

        if (zones.isEmpty()) return;

        long now = System.currentTimeMillis();
        Zone inside = findZoneContaining(loc);

        if (inside == null) {
            pendingZone = null;

            if (activeZone != null) {
                logd("Exited zone: " + activeZone.name);
                activeZone = null;
                switchToOutdoor();
            }
            return;
        }

        if (activeZone == null) {
            if (pendingZone != inside) {
                pendingZone = inside;
                pendingEnterTime = now;
            } else if (now - pendingEnterTime >= ENTER_DELAY_MS) {
                activateZone(inside);
            }
            return;
        }

        if (!inside.id.equals(activeZone.id)) {
            if (now - activeZoneStartTime < SWITCH_LOCK_MS) {
                logd("Switch lock active, ignoring zone change");
                return;
            }

            if (pendingZone != inside) {
                pendingZone = inside;
                pendingEnterTime = now;
            } else if (now - pendingEnterTime >= ENTER_DELAY_MS) {
                activateZone(inside);
            }
        }
    }

    // Returns the first zone whose radius contains the given location, or null if outside all zones
    private Zone findZoneContaining(Location loc) {
        float[] dist = new float[1];

        for (Zone z : zones) {
            Location.distanceBetween(loc.getLatitude(), loc.getLongitude(), z.lat, z.lng, dist);
            if (dist[0] <= z.radius) return z;
        }

        return null;
    }

    // Marks the given zone as active and begins loading its playlist
    private void activateZone(Zone z) {
        logd("Activating zone: " + z.name);
        pendingZone = null;
        activeZone = z;
        activeZoneStartTime = System.currentTimeMillis();
        loadZonePlaylist(z);
    }


    // Fades out the current track and starts the outdoor playlist once the fade completes
    private void switchToOutdoor() {
        sendUpdate("", outdoorName);

        synchronized (playerLock) {
            if (mediaPlayer == null) {
                startOutdoorPlaylist();
                return;
            }
            fadeOutThen(this::startOutdoorPlaylist);
        }
    }

    // Loads the playlist assigned to the given zone and starts playback
    private void loadZonePlaylist(Zone z) {
        loadSession++;

        LocalStore.Playlist playlist = LocalStore.getPlaylist(this, z.playlistID);

        if (playlist == null) {
            loge("Zone playlist not found: " + z.playlistID);
            return;
        }

        ArrayList<String> tracks = playlist.tracks;

        if (tracks == null || tracks.isEmpty()) {
            loge("Zone playlist is empty: " + z.playlistID);
            return;
        }

        currentPlaylistName = playlist.name;
        currentZoneName = z.name;
        sendUpdate(z.name, currentPlaylistName);

        final ArrayList<String> finalTracks = new ArrayList<>(tracks);

        synchronized (playerLock) {
            if (mediaPlayer == null)
                playFromTracks(finalTracks);
            else
                fadeOutThen(() -> playFromTracks(finalTracks));
        }
    }

    // Starts playing the outdoor playlist, stopping any current track first
    private void startOutdoorPlaylist() {
        currentZoneName = "";
        currentPlaylistName = outdoorName;

        if (outdoorTracks == null || outdoorTracks.isEmpty()) {
            loge("Outdoor playlist is empty, nothing to play");
            updatePlaybackState(PlaybackStateCompat.STATE_STOPPED);
            return;
        }

        playFromTracks(new ArrayList<>(outdoorTracks));
    }

    // Sets up the track list, builds a shuffle order, and plays the first track
    private void playFromTracks(ArrayList<String> tracks) {
        currentTrackUris = tracks;
        consecutiveErrors = 0;
        buildShuffle();
        playIndex = 0;
        fadeInAndPlay(currentTrackUris.get(shuffleOrder.get(playIndex)));
    }


    // Builds a new shuffled index order for the current track list
    private void buildShuffle() {
        shuffleOrder.clear();
        for (int i = 0; i < currentTrackUris.size(); i++) shuffleOrder.add(i);
        Collections.shuffle(shuffleOrder);
    }

    // Advances to the next track in the shuffle order, reshuffling when the list is exhausted
    private void playNextTrack() {
        synchronized (playerLock) {
            if (currentTrackUris.isEmpty()) return;

            playIndex++;
            if (playIndex >= shuffleOrder.size()) {
                buildShuffle();
                playIndex = 0;
            }

            fadeInAndPlay(currentTrackUris.get(shuffleOrder.get(playIndex)));
        }
    }

    // Steps back to the previous track in the shuffle order
    private void playPreviousTrack() {
        synchronized (playerLock) {
            if (currentTrackUris.isEmpty()) return;
            playIndex = (playIndex <= 0) ? shuffleOrder.size() - 1 : playIndex - 1;
            fadeInAndPlay(currentTrackUris.get(shuffleOrder.get(playIndex)));
        }
    }


    // Releases any current player, creates a new one, and fades the volume in on prepare
    private void fadeInAndPlay(String uriStr) {
        synchronized (playerLock) {
            fadeSession++;
            stopPlaybackLocked();

            try {
                mediaPlayer = new MediaPlayer();
                mediaPlayer.setDataSource(this, Uri.parse(uriStr));

                final int capturedSession = fadeSession;

                mediaPlayer.setOnPreparedListener(mp -> {
                    synchronized (playerLock) {
                        if (fadeSession != capturedSession) {
                            mp.release();
                            return;
                        }
                        currentTrackTitle = getDisplayNameFromUri(uriStr);
                        updateMetadata(uriStr);

                        currentVolume = 0f;
                        mp.setVolume(0f, 0f);
                        mp.start();
                        isPlaying = true;
                        updatePlaybackState(PlaybackStateCompat.STATE_PLAYING);
                        startFadeIn(FADE_DURATION_MS, capturedSession);
                    }
                });

                mediaPlayer.setOnCompletionListener(mp -> {
                    isPlaying = false;
                    updatePlaybackState(PlaybackStateCompat.STATE_PAUSED);
                    playNextTrack();
                });

                mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                    loge("MediaPlayer error what=" + what + " extra=" + extra);
                    consecutiveErrors++;

                    if (!currentTrackUris.isEmpty() && consecutiveErrors > currentTrackUris.size()) {
                        loge("Too many consecutive errors, stopping");
                        synchronized (playerLock) {
                            isPlaying = false;
                            updatePlaybackState(PlaybackStateCompat.STATE_ERROR);
                            stopPlaybackLocked();
                        }
                        return true;
                    }

                    playNextTrack();
                    return true;
                });

                mediaPlayer.prepareAsync();

            } catch (Exception e) {
                loge("fadeInAndPlay() failed for: " + uriStr, e);
                consecutiveErrors++;

                if (!currentTrackUris.isEmpty() && consecutiveErrors <= currentTrackUris.size())
                    playNextTrack();
                else {
                    isPlaying = false;
                    updatePlaybackState(PlaybackStateCompat.STATE_ERROR);
                }
            }
        }
    }

    // Gradually increases the player volume from 0 to 1 over the given duration
    private void startFadeIn(int durationMs, int session) {
        final int steps = 20;
        final int delay = durationMs / steps;
        final float delta = 1f / steps;

        new Thread(() -> {
            float v = 0f;
            for (int i = 0; i < steps; i++) {
                synchronized (playerLock) {
                    if (mediaPlayer == null || fadeSession != session) return;
                    v = Math.min(v + delta, 1f);
                    currentVolume = v;
                    mediaPlayer.setVolume(v, v);
                }
                try { Thread.sleep(delay); } catch (InterruptedException ignored) {}
            }
        }).start();
    }

    // Fades out the current player and runs onComplete after it has fully stopped
    // This prevents the race condition where a new player starts before the old one finishes fading
    private void fadeOutThen(Runnable onComplete) {
        if (mediaPlayer == null) {
            onComplete.run();
            return;
        }

        final int mySession = ++fadeSession;
        final float startVol = currentVolume;
        final int steps = 20;
        final int delay = FADE_DURATION_MS / steps;

        new Thread(() -> {
            float v = startVol;
            for (int i = 0; i < steps; i++) {
                synchronized (playerLock) {
                    if (fadeSession != mySession) {
                        return;
                    }
                    v = Math.max(v - (startVol / steps), 0f);
                    currentVolume = v;
                    if (mediaPlayer != null) mediaPlayer.setVolume(v, v);
                }
                try { Thread.sleep(delay); } catch (InterruptedException ignored) {}
            }

            synchronized (playerLock) {
                stopPlaybackLocked();
            }

            onComplete.run();
        }).start();
    }

    // Stops, resets, and releases the current MediaPlayer
    private void stopPlaybackLocked() {
        if (mediaPlayer != null) {
            try { mediaPlayer.stop();    } catch (Exception ignored) {}
            try { mediaPlayer.reset();   } catch (Exception ignored) {}
            try { mediaPlayer.release(); } catch (Exception ignored) {}
            mediaPlayer = null;
        }
        currentVolume = 1f;
        isPlaying = false;
        updatePlaybackState(PlaybackStateCompat.STATE_STOPPED);
    }


    // Initialises the MediaSession and registers callbacks for media button events
    private void initMediaSession() {
        mediaSession = new MediaSessionCompat(this, "OrpheusMediaSession");
        mediaSession.setActive(true);

        mediaSession.setCallback(new MediaSessionCompat.Callback() {
            @Override public void onPlay()           { handlePlayAction();  }
            @Override public void onPause()          { handlePauseAction(); }
            @Override public void onSkipToNext()     { handleNextAction();  }
            @Override public void onSkipToPrevious() { handlePrevAction();  }
            @Override public void onStop()           { handlePauseAction(); stopSelf(); }
        });

        updatePlaybackState(PlaybackStateCompat.STATE_STOPPED);
        updateMetadata(null);
    }

    // Updates the MediaSession playback state and refreshes the notification
    private void updatePlaybackState(int state) {
        if (mediaSession == null) return;

        long actions = PlaybackStateCompat.ACTION_PLAY | PlaybackStateCompat.ACTION_PAUSE | PlaybackStateCompat.ACTION_PLAY_PAUSE | PlaybackStateCompat.ACTION_SKIP_TO_NEXT
                | PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS | PlaybackStateCompat.ACTION_STOP;

        mediaSession.setPlaybackState(new PlaybackStateCompat.Builder().setActions(actions)
                .setState(state, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 1.0f).build());

        mediaSession.setActive(state == PlaybackStateCompat.STATE_PLAYING || state == PlaybackStateCompat.STATE_PAUSED);

        updateNotification();
    }

    // Updates the MediaSession metadata with the current track, playlist, and zone name
    private void updateMetadata(@Nullable String uriString) {
        if (mediaSession == null) return;

        if (uriString != null)
            currentTrackTitle = getDisplayNameFromUri(uriString);

        String title = (currentTrackTitle == null || currentTrackTitle.isEmpty()) ? "Unknown track" : currentTrackTitle;
        String album = (currentPlaylistName == null || currentPlaylistName.isEmpty()) ? outdoorName : currentPlaylistName;
        String artist = (currentZoneName == null || currentZoneName.isEmpty()) ? "Outside Zones" : currentZoneName;

        mediaSession.setMetadata(new MediaMetadataCompat.Builder().putString(MediaMetadataCompat.METADATA_KEY_TITLE,  title)
                .putString(MediaMetadataCompat.METADATA_KEY_ALBUM,  album).putString(MediaMetadataCompat.METADATA_KEY_ARTIST, artist).build());
    }


    // Creates the notification channel required for foreground services on Android O and above
    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Zone Tracking", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(ch);
        }
    }

    // Builds the media-style notification showing the current zone, track, and playback controls
    private Notification buildNotification() {
        int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE : PendingIntent.FLAG_UPDATE_CURRENT;

        PendingIntent prevPending = PendingIntent.getService(this, 1,
                new Intent(this, ZoneService.class).setAction(ACTION_PREV), flags);
        PendingIntent playPending = PendingIntent.getService(this, 2,
                new Intent(this, ZoneService.class)
                        .setAction(isPlaying ? ACTION_PAUSE : ACTION_PLAY), flags);
        PendingIntent nextPending = PendingIntent.getService(this, 3,
                new Intent(this, ZoneService.class).setAction(ACTION_NEXT), flags);
        PendingIntent openPending = PendingIntent.getActivity(this, 10,
                new Intent(this, StartActivity.class), flags);

        String line1 = (currentZoneName == null || currentZoneName.isEmpty()) ? "Outside zones" : "Zone: " + currentZoneName;

        String line2;
        if (currentTrackTitle != null && !currentTrackTitle.isEmpty()) {
            String playlist = (currentPlaylistName == null || currentPlaylistName.isEmpty()) ? outdoorName : currentPlaylistName;
            line2 = currentTrackTitle + " • " + playlist;
        } else {
            line2 = "Playlist: " + ((currentPlaylistName == null || currentPlaylistName.isEmpty()) ? outdoorName : currentPlaylistName);
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID).setContentTitle(line1).setContentText(line2)
                .setSmallIcon(R.mipmap.ic_launcher).setContentIntent(openPending).setOngoing(true).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .addAction(android.R.drawable.ic_media_previous, "Prev", prevPending)
                .addAction(isPlaying ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play, isPlaying ? "Pause" : "Play",
                        playPending).addAction(android.R.drawable.ic_media_next, "Next", nextPending);

        if (mediaSession != null) {
            builder.setStyle(new androidx.media.app.NotificationCompat.MediaStyle().setMediaSession(mediaSession.getSessionToken()).setShowActionsInCompactView(0, 1, 2));
        }
        return builder.build();
    }

    // Posts an updated notification to the system
    private void updateNotification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) nm.notify(NOTIFICATION_ID, buildNotification());
    }


    // Resumes playback if paused, or starts the current track fresh if stopped
    private void handlePlayAction() {
        synchronized (playerLock) {
            if (mediaPlayer != null && !isPlaying) {
                try {
                    mediaPlayer.start();
                    isPlaying = true;
                    updatePlaybackState(PlaybackStateCompat.STATE_PLAYING);
                    return;
                } catch (Exception e) {
                    loge("Resume failed, restarting track", e);
                }
            }

            if (currentTrackUris != null && !currentTrackUris.isEmpty())
                fadeInAndPlay(currentTrackUris.get(shuffleOrder.get(playIndex)));
            else
                startOutdoorPlaylist();
        }
    }

    // Pauses the current track
    private void handlePauseAction() {
        synchronized (playerLock) {
            if (mediaPlayer == null || !isPlaying) return;
            try {
                mediaPlayer.pause();
                isPlaying = false;
                updatePlaybackState(PlaybackStateCompat.STATE_PAUSED);
            } catch (Exception e) {
                loge("Pause failed", e);
            }
        }
    }

    private void handleNextAction() {
        playNextTrack();
    }
    private void handlePrevAction() {
        playPreviousTrack();
    }


    // Broadcasts the current zone and playlist name to the start activity for display
    private void sendUpdate(String zoneName, String playlistName) {
        currentZoneName = (zoneName == null) ? "" : zoneName;
        currentPlaylistName = (playlistName == null) ? "" : playlistName;

        Intent i = new Intent(StartActivity.ACTION_ZONE_UPDATE);
        i.putExtra("zoneName",     currentZoneName);
        i.putExtra("playlistName", currentPlaylistName);
        LocalBroadcastManager.getInstance(this).sendBroadcast(i);

        updateMetadata(null);
        updateNotification();
    }

    // Resolves a content URI to a human-readable filename for display in the notification
    private String getDisplayNameFromUri(String uriString) {
        try {
            Uri uri = Uri.parse(uriString);
            Cursor c = getContentResolver().query(uri, null, null, null, null);

            if (c != null) {
                try {
                    int index = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (index != -1 && c.moveToFirst()) return c.getString(index);
                } finally {
                    c.close();
                }
            }
        } catch (Exception e) {
            loge("getDisplayNameFromUri() failed for " + uriString, e);
        }
        return uriString;
    }
}