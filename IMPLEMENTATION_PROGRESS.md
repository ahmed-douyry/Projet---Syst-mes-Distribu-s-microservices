# eBank implementation progress

## LOT 1 — opening workflow
- Initial increment committed as `abe1cc4`: request entity, status/type enums, idempotency key, own-request list/cancel, adviser decision endpoint, post-approval account creation, fictitious `DEMO-MA-*` account number, numeric balance migration, legacy direct POST disabled.
- Existing `ebank-service` test suite passed after this increment (2 tests).
- Follow-up commits: `69bbb11` adds a partial unique index to prevent concurrent pending requests for one subject.
- Moroccan demo RIB/IBAN generation and a checksum/uniqueness unit test are now being added; light mode default and Angular account request API client are also underway.
- Remaining: profile/KYC checks (no KYC fields or subject-to-customer identity binding exists in current customer-service schema), account-owner read API, integration/concurrency tests, event outbox, audit history entity, full request and account tests.

## LOTS 2–6
- Not started. Need role/Keycloak mapping review, durable events/notifications, Angular request and adviser UI, light-theme verification, test suite and safe GitHub Actions CD.
- No push or Azure deployment has been performed.
