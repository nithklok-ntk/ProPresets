# Installation and update

Download the signed APK from [GitHub Release v1.0.0](https://github.com/nithklok-ntk/ProPresets/releases/tag/v1.0.0). Verify SHA-256:

~~~text
CB5524997A6F388A46A8F0374C797CC113B036F057A4EEB1B771A4313A7ECE8C
~~~

The release requires Android 12/API 31 or later. Package: com.propresets.camera; version 1.0.0, code 90. Certificate SHA-256: 734E46DBDDE6F068AA6DCED006F214B5962E548270FD2EBB203530E448D2E4C5.

Android may ask permission to install apps from the selected browser or file manager. Keep Google Play Protect enabled and review any warning.

## Floating panel

The optional floating panel requires Android's special “Display over other apps” permission. The app asks for it only when the user chooses to open the panel. Pro Presets does not ask for Accessibility access.

## Updates

Android requires the installed package ID and signing certificate to match. Keep the existing app and data if Android reports a signature conflict; do not uninstall or clear data to bypass it.

The permanent 1.0.0 certificate differs from the unrecovered historical E822 certificate, so an E822-signed installation cannot be upgraded in place. An explicit custom-profile JSON export can preserve custom profiles and their images, but does not include factory-profile favorites, general preferences, panel settings, or the full database.
