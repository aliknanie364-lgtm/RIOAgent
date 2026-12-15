# RIO Agent — Project Notes

## How to build
- SDK: `/root/Android` (platform-tools, build-tools 34.0.0, platform android-34)
- `export JAVA_HOME=/usr/lib/jvm/java-17-openjdk`
- `export ANDROID_HOME=/root/Android`
- `./gradlew assembleRelease` (wrapper downloads Gradle 8.4 automatically)
- Install APK: `adb install app/build/outputs/apk/release/app-release.apk`

## Build environment note (Alpine Linux)
- `grsecurity/PaX` prevents Java VM from marking memory pages as executable
- Workaround: use `-Xint` JVM flag (added to `gradle.properties`)
- Build may be killed by OOM at `mergeExtDexRelease` due to limited memory
- Recommended: build on Ubuntu 24.04 with ≥8 GB RAM using GitHub Actions workflow
- Workflow: `.github/workflows/release-build.yml`

## Key architectural decisions
- 15 Gradle modules: app, capture, vision, ocr, tracking, worldmodel, agriculture, taskplanner, navigation, decision, interaction, memory, recovery, diagnostics, testing.
- `AgentService` is the sole owner of the Agent lifecycle (START/PAUSE/RESUME/EMERGENCY STOP).
- `SharedAgentState` is a singleton shared across all components (MainActivity, AgentService, OverlayService, DashboardViewModel).
- `SupervisorJob` + `stopAgentLoopSafely()` (suspend, cancel+join) ensures AgentLoop stops before engines.
- Screen capture via Android MediaProjection + VirtualDisplay + ImageReader.
- Vision uses OpenCV contour/color detection; real game-specific detection requires calibration.
- Room database (`rio_agent_agriculture.db`) persists fields, task history, crop states.
- `AgriculturalAccessibilityService` observes game UI changes.
- Foreground service (`AgentService`) runs with mediaProjection type.
- `OverlayService` provides floating control buttons with dataSync type.
- Decision loop: observe → classify state → plan → act → verify → log.

## Known build considerations
- `org.opencv:opencv-android-sdk` may not resolve from Maven Central; vision module degrades gracefully.
- Google Maven extras (m2repository) were unreachable via sdkmanager; androidx libs resolve via Gradle's google() repo.
- Tests run on Robolectric-free JVM; instrumentation tests require a device/emulator.
- `gradlew` was fixed (was recursive, now downloads Gradle 8.4 distribution automatically).
- `gradle.properties` includes `-Xint` for PaX compatibility in Alpine.

## Unverified functionality
- Real-game detection (no RIO RISE access in this environment).
- End-to-end autonomous loop on actual gameplay.
- AccessibilityService click automation on the real game UI.
- Release APK build (blocked by Alpine PaX + OOM in current environment).

## Files modified in this session (merge + fixes)
- `app/src/main/java/com/rioagent/app/AgentService.kt` — SupervisorJob, stopAgentLoopSafely, CLEAR_EMERGENCY_STOP, AUTO_FARM commands, engine failure handling
- `app/src/main/java/com/rioagent/app/SharedAgentState.kt` — Added `package com.rioagent.app`, `isAgentPaused()`, clearEmergencyStop doesn't auto-restart
- `app/src/main/java/com/rioagent/app/MainActivity.kt` — Fixed onCreate, languageTag, explicit lambda types
- `app/src/main/java/com/rioagent/app/DashboardViewModel.kt` — No AgentController/loop, delegates to SharedAgentState
- `app/src/main/java/com/rioagent/app/OverlayService.kt` — Added `package com.rioagent.app`, btnAutoFarm → "AUTO_FARM", BadTokenException import
- `app/src/main/java/com/rioagent/app/PermissionManager.kt` — Identical to .base (no change needed)
- `capture/src/main/java/com/rioagent/capture/ScreenCaptureManager.kt` — Fixed authorize() callback shadowing, removed mediaProjection?.stop(), fixed startCapture() overlay check
- `app/src/main/AndroidManifest.xml` — Added OverlayService, correct foregroundServiceType
- `app/src/main/res/values/strings.xml` — Fixed &amp;, renamed duplicate overlay button resources
- `app/src/main/res/layout/overlay_mod_menu.xml` — Updated string references
- `app/src/main/res/drawable/ic_expand_arrow.xml` — Created missing drawable resource
- `gradlew` — Fixed to download Gradle 8.4 distribution (was recursive)
- `gradle.properties` — Added -Xint JVM flag
- `.github/workflows/release-build.yml` — Created Release build workflow for Ubuntu 24.04

## Files from .base (GitHub 2.9.7) that were already present or not needed
- `PermissionManager.kt` — Identical in both versions
- `AgriculturalAccessibilityService.kt` — Identical in both versions
- `accessibility_service_config.xml` — Identical in both versions
- `interaction/build.gradle` — Identical in both versions
- `interaction/AndroidManifest.xml` — Identical in both versions
- `interaction/strings.xml` — Identical in both versions
- `colors.xml` — Identical in both versions
- `themes.xml` — Current version has more styles (superset)
- `activity_main.xml` — Current version has richer UI (superset)
- `strings.xml` — Current version has more strings (superset)

## Backups
- `/workspace/RIO_Agent_BACKUP_20261215_151924` — Backup of fixed version (87.3 MB)
- `/workspace/RIO_BASE_BACKUP_20261215_154548` — Backup of original .base version (786 KB)
