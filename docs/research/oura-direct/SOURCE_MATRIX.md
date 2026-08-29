# Oura Direct — Source Matrix (W7A)

Pinned reference repositories for W7 direct Ring BLE work. **No source code from these
repositories has been copied into Aura-Cracker as of this audit.** All incorporation
must pass license review and be recorded here before merge.

| Repository | Pinned SHA | License (GitHub / repo) | Files inspected | Claims relied upon | Use in Aura-Cracker |
| --- | --- | --- | --- | --- | --- |
| [Defying/oura-ring4-ble](https://github.com/Defying/oura-ring4-ble) | `1ab8784580acb2ea424461dfc94ed2f0380903f9` | **None declared** on GitHub | `src/oura_ring4_ble/protocol.py`, `tests/test_protocol.py` (fixture vectors) | Ring 4 GATT UUIDs, packet framing tags, safe read request opcodes, auth nonce/authenticate framing | **Reference only** — clean-room Kotlin protocol layer |
| [Th0rgal/open_oura](https://github.com/Th0rgal/open_oura) | `c5106bd5674dd98f07954b96dff9e16c8fe26f06` | **None declared** on GitHub; README states proprietary PyTorch models are not included | `README.md`, `docs/architecture.md`, `docs/data-recovery-map.md`, `docs/algorithms/README.md`, `docs/sync-orchestration.md` (titles only) | BLE layering (protocol/link/store/analysis), history event tags, ring vs phone vs cloud split, algorithm port status table | **Reference only** until a SPDX license is confirmed |
| [ManiForoughi2/mellow](https://github.com/ManiForoughi2/mellow) | `cdc939e9b2c4df1851392fb4f2194743f1016d02` | **GPL-3.0** | `README.md`, `RESEARCH.md` (title) | Ring 4 pairing lock behavior (`0x03`), stored HR decoder validation notes, SpO₂ ratio formula mention | **Reference only** — GPL code must not be adapted verbatim |
| [EIrno/Cracked-Oura](https://github.com/EIrno/Cracked-Oura) | `db254b2790bef4035c4f6534ec6bac76e16ed9d1` | **None declared** on GitHub | Repo layout (`backend/`, `frontend/`, `oura_dashboard.json`) | Historical Oura ZIP model, FastAPI/SQLite patterns, dashboard expectations | **Ancestry reference** — Aura-Cracker inherits this lineage locally |

## Contradictions noted

| Topic | Source A | Source B | Aura-Cracker stance |
| --- | --- | --- | --- |
| Where 0–100 scores are computed | open_oura `docs/algorithms/README.md`: on-phone ecore, cloud stores | Older open_oura prose (superseded in same repo) implied cloud-only | Treat scores as **versioned derived metrics** with fidelity labels; validate against Oura ZIP imports |
| Sleep staging origin | open_oura: ring firmware + optional SleepNet model | mellow README: "sleep stages not on the wire" | Prefer **ring-supplied staging when present** in decoded history events; mark model-dependent features UNAVAILABLE without lawful artifacts |
| Ring 4 auth after official app use | mellow: account lock / status `0x03` | open_oura: auth flow documented generically | **Read-only** physical testing; no factory reset without explicit user authorization |

## Audit rules (W7)

1. Record every SHA change in this file before relying on new upstream commits.
2. Classify each metric `EXACT_PORT | RECONSTRUCTED | APPROXIMATION | UNAVAILABLE`.
3. Do not commit BLE auth keys, MAC addresses, captures, or decrypted model files.
4. Add capture paths to `.gitignore` before physical QA.
