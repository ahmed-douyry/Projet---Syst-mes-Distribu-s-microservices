# eBank implementation progress

## LOT 1 — opening workflow
- Initial increment committed as `abe1cc4`: request entity, status/type enums, idempotency key, own-request list/cancel, adviser decision endpoint, post-approval account creation, fictitious `DEMO-MA-*` account number, numeric balance migration, legacy direct POST disabled.
- Existing `ebank-service` test suite passed after this increment (2 tests).
- Follow-up: database uniqueness constraint for one pending request per subject added locally.
- Remaining: profile/KYC checks (no KYC fields or subject-to-customer identity binding exists in current customer-service schema), full Moroccan fictitious RIB/IBAN generation, account-owner read API, integration/concurrency tests, event outbox, audit history entity, full request and account tests.

## LOTS 2–6
- Not started. Need role/Keycloak mapping review, durable events/notifications, Angular request and adviser UI, light-theme verification, test suite and safe GitHub Actions CD.
- No push or Azure deployment has been performed.
