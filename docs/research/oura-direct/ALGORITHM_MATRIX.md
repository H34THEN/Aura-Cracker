# Oura Direct — Algorithm Fidelity Matrix (W7A)

Initial classification for W7 metric engines. Implementations must persist:
`engine`, `version`, `fidelity`, `source_reference_sha`, `input_completeness`.

Reference SHA for formulas: `open_oura` @ `c5106bd5674dd98f07954b96dff9e16c8fe26f06`
(`docs/algorithms/README.md` status table).

## Tier 1 (W7F target)

| Metric | Fidelity | Reference | Notes |
| --- | --- | --- | --- |
| IBI → BPM | RECONSTRUCTED | open_oura HRV module | `60000 / ibi_ms` with validity gates |
| RMSSD / HRV summaries | RECONSTRUCTED | open_oura `@ 0x1e7984` claim | Fixture tests with tolerance |
| Sleep start/end, time in bed | RECONSTRUCTED | open_oura sleep summary events | From ring staging/summary when available |
| Stage durations | RECONSTRUCTED | ring sleep_phase / summary tags | Do not assume SleepNet |
| Sleep efficiency | RECONSTRUCTED | durations | `asleep / in_bed` |
| Activity duration / MET bins | RECONSTRUCTED | open_oura activity events | APPROXIMATION where tables incomplete |
| Steps | APPROXIMATION | ring activity summary | Mark UNAVAILABLE if not emitted |
| Nightly temperature | RECONSTRUCTED | open_oura temperature | Median/window rules from docs |
| SpO₂ summary | RECONSTRUCTED | open_oura spo2 simple | Per-device calibration may differ |
| Resting / lowest HR | RECONSTRUCTED | percentile over night IBI/HR | |

## Tier 2 (W7G–W7H)

| Metric | Fidelity | Reference | Notes |
| --- | --- | --- | --- |
| Baselines (HR, HRV, temp, sleep, activity) | RECONSTRUCTED | open_oura baseline EMA | Versioned baseline state required |
| Sleep debt | RECONSTRUCTED | open_oura `@ 0x215658` claim | Test vectors from reference where permitted |
| Score contributors (partial) | RECONSTRUCTED | open_oura combiner docs | Tables may be incomplete → APPROXIMATION |

## Tier 3 (W7H — disclosed local scores)

| Metric | Fidelity | UI policy |
| --- | --- | --- |
| Sleep score | RECONSTRUCTED / APPROXIMATION | Label "Local Engine vX" |
| Readiness score | RECONSTRUCTED / APPROXIMATION | Never "Official Oura Score" |
| Activity score | RECONSTRUCTED / APPROXIMATION | Compare to ZIP in QA tooling |
| Stress / recovery composites | UNAVAILABLE or APPROXIMATION | Until evidence-backed |

## Explicitly UNAVAILABLE for W7

- Proprietary SleepNet / encrypted `.pt` models (no redistribution)
- Oura Cloud workout auto-classification
- Bit-for-bit Oura score parity without calibration corpus

## Validation

Use overlapping **Oura ZIP import** dates to produce comparison reports:
`date | metric | zip_value | local_value | delta | engine_version | completeness`.

Do not tune constants to force agreement on a single day.
