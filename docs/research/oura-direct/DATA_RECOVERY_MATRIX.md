# Oura Direct — Data Recovery Matrix (W7A)

What Aura-Cracker can defensibly recover **without** the official Oura app, Oura Cloud,
OAuth, or Oura API. Status reflects W7A research + existing ZIP import — not physical
Ring 4 verification yet (W7B–W7J).

| Data domain | Ring BLE (target) | Oura ZIP import (today) | Local engine (target) | Fidelity (initial) |
| --- | --- | --- | --- | --- |
| Device info / firmware | W7B | — | — | UNAVAILABLE until physical |
| Battery | W7B | — | — | UNAVAILABLE until physical |
| Live HR / IBI | W7C | — | IBI→BPM (Tier 1) | RECONSTRUCTED (open_oura HRV path) |
| Latest SpO₂ | W7C | partial in ZIP | SpO₂ summary Tier 1 | RECONSTRUCTED / device-dependent |
| History raw events | W7D | — | lossless Room store | UNAVAILABLE until physical |
| HR / IBI samples | W7D | ZIP timeseries | avg/resting HR Tier 1 | ZIP: imported; BLE: TBD |
| HRV / RMSSD | W7D | ZIP | Tier 1 engine | RECONSTRUCTED from IBI series |
| Temperature | W7D | ZIP | nightly summary Tier 1 | RECONSTRUCTED |
| Motion / activity MET | W7D | ZIP activity | MET summaries Tier 1 | Ring bins if decoded; else UNAVAILABLE |
| Steps | W7D | ZIP | where ring emits | APPROXIMATION if derived |
| Sleep intervals / stages | W7D | ZIP sleep | durations Tier 1 | Prefer ring staging events; ZIP for validation |
| Sleep / Readiness / Activity scores | — | ZIP official values | Tier 3 local engines | ZIP: imported; local: RECONSTRUCTED with disclosure |
| Workout auto-tagging | — | — | — | **UNAVAILABLE** (cloud ML in open_oura map) |
| Proprietary SleepNet staging | — | ZIP stages | — | **UNAVAILABLE** without lawful model artifacts |

## Provenance labels (required at persistence)

`RING_BLE_RAW`, `RING_BLE_DECODED`, `OURA_ZIP_IMPORTED`, `AURA_DERIVED`, `MANUAL`,
`HEALTH_CONNECT`, reserved `OURA_CLOUD_API`.

## Retention (server)

| Tier | Content | Policy |
| --- | --- | --- |
| Permanent | Daily derived documents, baselines, engine runs | canonical SQLite |
| Long | Decoded observations | default retain; configurable later |
| Short / archive | High-rate raw PPG | explicit retention tier before bulk ingest |
