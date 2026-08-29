# Oura vendor reference — OpenAPI specification

## Purpose

Retained copy of the **official Oura OpenAPI** document for a **future optional**
Oura Cloud ingestion adapter (`OuraCloudAdapter`). This is **not** used in W7 runtime
behavior (no OAuth, no Oura API client in W7).

## File disposition (W7A)

| Item | Value |
| --- | --- |
| Original filename | `openapi-1.37.json` |
| Intended path | `docs/vendor/oura/openapi-1.37.json` |
| API/spec version | 1.37 (from filename; verify against spec `info.version` when present) |
| Date added | 2026-08-28 (user-restored at repo root during W6R) |
| SHA-256 | **Not computed — file not present in repository at W7A audit** |

## Redistribution

**Before committing the JSON:** inspect Oura's redistribution / license terms for the
OpenAPI document. If committing is not clearly permitted:

- keep the file **local only** (user workspace),
- add a gitignore rule for the local copy,
- commit this README with source instructions and SHA-256 recorded here after local hash.

## Future use

When implemented (post-W7):

- Optional ingestion source alongside Ring BLE, Oura ZIP, Health Connect
- Must not become a runtime dependency for app-free Ring operation
- All imported cloud values tagged `OURA_CLOUD_API` provenance

## Local instructions

If you have the file locally:

```bash
sha256sum openapi-1.37.json
# Move when permitted:
mkdir -p docs/vendor/oura
mv openapi-1.37.json docs/vendor/oura/
```

Record the hash in the table above in the W7A commit that adds vendor docs.
