# RIO RISE Agriculture Specification

## Purpose
Documents confirmed agricultural mechanics, interface elements, and unknowns for RIO RISE to guide the RIO Agent autonomous agriculture implementation. Confirmed information is separated from hypotheses. No mechanics are fabricated.

---

## 1. Confirmed Agricultural Activities
| Activity | Status | Evidence |
|----------|--------|----------|
| Field identification | Unconfirmed | No public gameplay source reviewed yet |
| Land preparation / plowing | Unconfirmed | — |
| Seeding / planting | Unconfirmed | — |
| Crop growth monitoring | Unconfirmed | — |
| Harvesting | Unconfirmed | — |
| Agricultural transportation | Unconfirmed | — |
| Equipment / vehicle management | Unconfirmed | — |

> **Note:** RIO RISE is a Roblox experience. Public documentation of its specific agricultural mechanics, UI layout, vehicle types, and field states is not available in this environment. All activities above are investigation targets from the product vision, not confirmed mechanics.

---

## 2. Game Interface Elements (Hypotheses)
The following are *hypotheses* to be validated via the calibration mechanism:

- Field selection menu (list of owned/available fields)
- Action buttons: Plow, Plant, Harvest, Fertilize, Irrigate
- Progress bars for crop growth and operation completion
- Vehicle/equipment status panel
- Warning/toast messages (e.g., "Insufficient resources", "Vehicle unavailable")
- Crop state indicators (seedling, growing, ready)

---

## 3. Vehicle Types (Hypotheses)
- Tractor (plowing, planting, harvesting with implements)
- Harvester (crop harvesting)
- Transport trailer (agricultural transportation)

---

## 4. Equipment Types (Hypotheses)
- Plow
- Seeder / planter
- Harvester header
- Fertilizer spreader

---

## 5. Field States (Hypotheses)
- Empty / untilled
- Plowed / prepared
- Planted (crop growing)
- Ready for harvest
- Harvested (post-harvest)

---

## 6. Crop States (Hypotheses)
- Seedling
- Growing (intermediate stages)
- Mature / harvest-ready

---

## 7. Controls (Hypotheses)
- On-screen action buttons for agricultural operations
- Vehicle movement controls (steering, throttle)
- Implement attach/detach

---

## 8. Task Requirements & Completion Indicators (Hypotheses)
- Each operation requires the correct vehicle + attached implement
- Completion indicated by field state change + UI confirmation message
- Failure indicated by warning dialog (insufficient resources, vehicle unavailable)

---

## 9. Unknown Mechanics
- Exact UI element layout, colors, and text labels
- Whether field boundaries are visually rendered
- Whether crop growth stage is visually distinguishable
- Whether vehicles show on-screen or only in a menu
- Exact action button labels and positions
- Whether transportation is a separate activity or part of harvesting

---

## 10. Calibration & Data Collection Mechanism
Since confirmed game information is unavailable, RIO Agent includes a calibration infrastructure:

1. **Screenshot capture**: MediaProjection captures real gameplay frames.
2. **Labeling tool**: Dashboard lets the user label captured screenshots with field boundaries, crop states, button locations, and vehicle positions.
3. **Dataset**: Verified screenshots with expected detection results are stored under `assets/calibration/`.
4. **Detector tuning**: HSV thresholds, contour area minima, and UI button heuristics are tuned against the labeled dataset.
5. **Validation requirement**: No detector is considered "verified" until tested against labeled real-game captures.

---

## 11. Validation Requirements (per detector)
| Detector | Validation Requirement |
|----------|------------------------|
| Field Detection | Labeled field boundaries on real captures; IoU > 0.5 |
| Crop Detection | Labeled crop regions + growth stages; precision/recall logged |
| Equipment Detection | Labeled vehicles/implements; confidence distribution logged |
| Interface Detection | Labeled buttons; click-target accuracy logged |
| OCR | Labeled text regions; character error rate logged |

---

## 12. Separation of Confirmed vs Hypothesis
- **Confirmed:** Nothing yet (no public RIO RISE agriculture source available).
- **Hypothesis:** All UI, vehicle, field, crop, and control descriptions above.

The implementation must not treat hypotheses as fact. All game-specific behavior is gated behind calibration results.
