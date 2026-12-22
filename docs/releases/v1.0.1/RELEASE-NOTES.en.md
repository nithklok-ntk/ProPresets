# Pro Presets 1.0.1

Pro Presets 1.0.1 retains Pro Presets’ manual, local, offline operation. This release improves native-camera launch and the optional floating-panel experience, and updates the photography catalog.

## Changes

- Improved selection among public camera-launch routes and added a manual fallback when Android cannot open the camera automatically. Physical validation for this version used a Redmi Note 11 and Samsung Galaxy A16; this does not establish universal physical compatibility.
- “Display over other apps” remains optional. Users can enable it, continue without the panel, or cancel. After the user grants the permission, Pro Presets checks the actual permission state and resumes the pending operation.
- Improved the minimized-panel and camera-launch continuity flow. Permission grant-and-return checks include automated evidence on Samsung and manual physical evidence on Redmi.
- Improved catalog search by normalizing accents, capitalization, and spaces, and ranking matches by relevance.
- Includes the updated canonical catalog of 348 profiles, with recommendations and alternatives conditioned on device capabilities.

## Compatibility and limitations

- Android 12 or later (API 31+); target SDK 36.
- Pro Presets does not capture images, automatically change camera controls, or include an AccessibilityService.
- Camera launch and the floating panel depend on Android and manufacturer capabilities and restrictions. Honor and other manufacturers not physically tested are not claimed as validated.
- The historical QA-AUDIT-V1 suite remains 29/36. Focused automated checks and manual physical validation for this version are reported separately.
- The owner manually confirmed data retention and Google Play Protect checks as successful. These are not official certifications or universal results.

## Distribution

The official APK retains the signing certificate used by Pro Presets 1.0.0. Verify the checksum published alongside the APK and keep Google Play Protect enabled. The owner reported successful individual data-retention and manual Google Play Protect checks; these are not an official certification and do not extend to untested devices.

The source retains some internal classes inherited from F6V research that were already present in the public 1.0.0 source. The manual variant declares no AccessibilityService and does not automatically apply camera settings; an informational compatibility/adaptation section remains visible in profile details. See `docs/MAINT-V1.0.1-COMPONENT-REVIEW.md` for the distinction between code present, compiled, and accessible.
