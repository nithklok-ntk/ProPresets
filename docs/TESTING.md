# Validation record

This document separates local automated results from owner-reported physical checks. It does not claim a complete automated pass.

## Local automated checks

The last documented cut reports 196/196 JVM tests passing, with manual QA lint and assembly passing. Release compilation was checked locally; a build from source produces an unsigned APK, not the official signed artifact.

## Physical checks

The owner approved the overall manual V1 behavior and confirmed the signed 1.0.0 installation and device-security checks on a physical Android device.

The historical integrated QA-AUDIT-V1 suite remains 29/36. Seven cases were not conclusively classified; this is not reported as 36/36 automated. Focused overlay results and owner manual checks are separate evidence.

The owner-confirmed code90-to-code91 upgrade test preserved a custom profile and its local image. Other preferences were not individually demonstrated in that test. Temporary code91 data removal during restoration to code90 was expected and expressly authorized.

These results do not guarantee identical camera behavior or installation prompts on every Android device.
