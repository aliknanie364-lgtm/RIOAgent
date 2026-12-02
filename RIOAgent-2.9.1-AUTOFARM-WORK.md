# RIOAgent 2.9.1 — Auto Farm engineering work

This update keeps package/version identity at 2.9.1 / versionCode 26.

## Implemented in source
- Added `FarmActionPlanner`: maps only explicit, high-confidence game OCR cues to candidate actions. Plant color never authorizes an action. All actions require a verified target plot, foreground game, calibrated controls and explicit auto-enable.
- Added `FarmPlotMap`: builds five screen-space candidate slots only from exactly five temporally stable tracks; rejects close duplicate centers; supports persistence only after an independent in-game confirmation. Color candidates alone cannot be marked verified.
- Added `FarmRoutePlanner`: computes a bounded waypoint steering/throttle vector and five-slot cyclic ordering. It is intentionally not connected to joystick injection because screen coordinates are not a calibrated world-space navigation model.
- Added `FarmControlCalibration`: validates and persists normalized joystick/interaction coordinates, invalidates on aspect-ratio changes, and only then marks control calibration valid.
- Integrated candidate map/action status into `FarmAutomationService`; the status distinguishes candidate tracks from verified plant identities.
- Kept automatic input disabled by default. No arbitrary coordinates or color-based plant actions are injected.

## Verification
- `tools/test-farm-state-classifier.sh` — PASS (7 checks)
- `tools/test-plant-track-manager.sh` — PASS (temporal association and state stability)
- `tools/test-farm-planners.sh` — PASS (cue mapping, action gates, waypoint vector and five-slot cycle)

These are focused Java tests, not a full Android build or an in-game test.

## Still required before unattended farming can be enabled
- A validated visual model/anchor for the five actual plot interaction points (the current color-component detector also sees foliage/soil/background and is not a plant detector).
- A game-specific way to determine player world position and project each plot waypoint to joystick direction; screen-space distance alone is not valid for a perspective 3D game.
- A verified interaction calibration flow and actual button coordinates for the current farm UI.
- Per-plot state/result evidence from the game, so global OCR prompts are not incorrectly assigned to individual plants.
- Full Android build and live gameplay validation on the target device.

Do not set `AgentConfig.autoEnabled=true` or bypass `FarmActionPlanner.mayAct` to work around these missing validations. Doing so would cause blind or misdirected gestures.


### Temporal tracking refinement
- Plant candidate association now predicts one frame of bounded image-space motion before matching detections. This reduces identity swaps when the camera/player moves, while retaining the 3-frame state confirmation and stale-track expiry. It does not establish world coordinates or confirm that a visual region is one of the five assigned farm plots.
- Tracking regression test now includes a moving-target identity check.

### On-device control calibration UI
- Added a three-point calibration flow to the live capture preview in `MainActivity`: joystick center, joystick edge (radius), and visible interaction-button reference.
- Preview touch coordinates are mapped through the `FIT_CENTER` letterbox geometry into normalized game-frame coordinates; taps outside the displayed frame are rejected.
- Calibration is persisted through `FarmControlCalibration`, validated against the current display aspect ratio, and applied to the movement joystick. Saving calibration explicitly leaves `autoEnabled=false`; the interaction point is retained as a reference, not treated as a verified action target.
- Capture service now starts before the farm workflow service after the user grants screen capture, avoiding a workflow state machine starting ahead of the projection request.
- This is a calibration UI implementation, not evidence that movement or plot navigation has been calibrated against live gameplay.
