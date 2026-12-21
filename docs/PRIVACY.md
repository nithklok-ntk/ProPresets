# Privacy

Pro Presets 1.0.0 is designed to work locally and offline.

- The catalog and bundled illustrative images are packaged with the app.
- Profiles, favorites, history, and preferences are stored in private app storage.
- The app does not request CAMERA or INTERNET permission and does not capture images or audio.
- Opening the native camera uses an Android intent; the camera app handles capture.
- The optional floating panel uses Android overlay access only after the user chooses to enable it.
- Import and export use Android's file picker. An exported custom-profile JSON may contain information entered by the user; the user chooses where to save or share it.
- Profile data is not sent to a Pro Presets server.

This notice describes the reviewed manual release. Behavior can vary across Android versions and manufacturer camera apps.
