# NewsCraft AI – Flat 2D Storyboard Upgrade

## What changed
- Added `Flat2DSceneRenderer`: lightweight, vector-only 2D documentary scenes.
- Auto-generated storyboard scenes now use the `_FLAT2D` renderer path.
- Scene variations include maps/borders, aircraft/radar, business/technology, medical/rescue, learning/infographics, village/nature and people scenes.
- Subtle motion (cloud drift, radar sweep, moving aircraft, character bobbing) is drawn at render time.
- Added Bangla and English motivation-related keywords to the informative-style detector so motivational scripts use the informative visual grammar.

## Important
This is a vector-animation style system inspired by the visual language of the supplied reference videos (flat 2D illustration, infographic scenes, animated people and simple moving props). It does not reproduce their exact copyrighted frames or guarantee a perfect semantic match for every script. It generates scenes offline from the current keyword/theme matching engine; arbitrary scripts may still need manual review and media replacement.

The four reference MP4 files are not bundled in this project ZIP.

## Build verification
The Gradle wrapper attempted to download Gradle 9.3.1, but the build environment had no network access (`UnknownHostException: services.gradle.org`). Therefore compilation and APK generation could not be verified here. Open the project in Android Studio with network access, sync Gradle, then run `:app:assembleDebug`.
