# Phone API

`openapi.yaml` is the contract between this Android app and the `tee-time-bot` process on the home PC.

The phone calls it over Tailscale. The club password stays in the PC's `.env`. The bearer token is a separate shared secret (`TEE_TIME_API_TOKEN`).

Copy this file to `docs/phone-api.yaml` in `tee-time-bot` when that repo is open for a change. That copy is the one the PC implements. This copy is the one the phone is built against. Keep them the same.

`GET /api/tee-times` is the body the phone stores and reads back for "when are we playing?". `POST /api/tee-times/refresh` is the slow call that logs into the club.
