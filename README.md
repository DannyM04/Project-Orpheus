# Project Orpheus

A location-aware Android music player. It plays a chosen playlist when the device enters a circular geofence zone on the map, and falls back to an outdoor playlist whenever the device is outside every zone.

## Features

- Draws circular zones on a Google map and stores each with its own playlist
- Switches playback automatically as the device enters and leaves zones
- Plays a fallback outdoor playlist when outside all zones
- Runs playback and location tracking in a foreground service so music continues in the background
- Exposes lock-screen and notification controls through a media session
- Builds local playlists from audio files picked on the device
- Offers a blue and a pink theme

## Tech stack

- Java, minSdk 29, target and compile SDK 34
- On-device storage via a small `LocalStore` (SharedPreferences serialised as JSON), no backend
- Google Maps SDK for drawing and displaying zones
- `FusedLocationProviderClient` for location updates
- `MediaPlayer` for audio playback
- `MediaSessionCompat` for the media notification and lock-screen controls
- `LocalBroadcastManager` for in-process updates from the service to the UI

## Storage

The app runs as a single user with no sign-in and no backend. All data lives on-device in a single SharedPreferences file (`orpheus_store`), serialised as JSON through the `LocalStore` class, with a generated UUID id per record.

| Record | Purpose | Fields |
| --- | --- | --- |
| Zone | One circular zone | `id`, `name`, `lat`, `lng`, `radius`, `playlistID`, `playlistType` |
| Playlist | A local playlist | `id`, `name`, `tracks` (array of content URI strings) |
| Outdoor | The fallback playlist | `id`, `name`, `tracks` |

A zone references its playlist by `playlistID`, which matches a playlist `id`. The theme choice is stored in the same preferences. Zones are circles by design, and the app runs manual distance checks against each zone rather than using the geofencing API.

## Architecture

- `HubActivity` is the launcher and routes to the main screens
- `ZoneService` is the foreground service that owns all playback and location work
- `StartActivity` shows the live map, starts the service, and displays the current zone and playlist
- Zone management lives in `ZoneMenuActivity`, `ZoneCreateActivity`, `ZoneCreatePlaylistsActivity`, and `ZoneDeleteActivity`
- Playlist management lives in `LocalPlayMenuActivity`, `PlaylistCreateActivity`, and `PlaylistEditActivity`
- `SetOutdoorActivity` chooses the outdoor fallback playlist
- `SettingsActivity` and `ThemeManager` handle theming

### Playback safety

All `MediaPlayer` access is guarded by `playerLock`. The `fadeSession` counter supersedes stale fade threads when the device crosses zones while a fade is still running, so an outgoing fade cannot disturb the track that replaced it.

## Permissions

- `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION` for zone detection
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, and `FOREGROUND_SERVICE_MEDIA_PLAYBACK` for the service
- `READ_MEDIA_AUDIO` on Android 13 and above, `READ_EXTERNAL_STORAGE` up to Android 12 for local audio
- `POST_NOTIFICATIONS` for the media notification

## Setup

1. Clone the repository and open it in Android Studio.
2. Add your Google Maps API key to `local.properties` in the project root. This file is ignored by version control, which keeps the key out of the repository.

   ```properties
   MAPS_API_KEY=your_key_here
   ```

   Gradle reads the key and injects it into the manifest as `${MAPS_API_KEY}`, so no key is committed. The map will not render without it.
3. Build and run from Android Studio.

## Notes

- The Maps API key should be restricted to this application's package name and signing certificate in the Google Cloud console.
- Playback uses `MediaPlayer` rather than Media3 or ExoPlayer.
