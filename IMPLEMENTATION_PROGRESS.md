# eBank implementation progress

## Checklist
- [x] Add account request/decision endpoints and persistence foundation.
- [x] Add fictional Moroccan RIB/IBAN checksum generation and dedicated test.
- [x] Add customer Keycloak subject profile and KYC persistence/API foundation.
- [ ] Finish KYC unit/controller/security tests and account workflow tests.
- [ ] Add transactional outbox, decision history, consumer idempotence and notifications.
- [ ] Complete account owner APIs and Angular customer/adviser/admin workflows.
- [x] Set light theme as first-visit default in Angular and Keycloak login.
- [ ] Complete responsive/accessibility/UI validation and E2E tests.
- [ ] Verify and harden automatic Azure CD workflow and documentation.
- [x] Add initial adviser KYC and bank-opening review actions.
- [x] Add client account details, balance masking, copy RIB/IBAN and PDF controls.
- [x] Add an initial admin account supervision screen and admin-only account-status API.
- [x] Add local-only Keycloak CLIENT_1, CLIENT_2, CONSEILLER and ADMIN demo identities with environment-injected passwords.

## LOT 1 — opening workflow
- Initial increment committed as `abe1cc4`: request entity, status/type enums, idempotency key, own-request list/cancel, adviser decision endpoint, post-approval account creation, fictitious `DEMO-MA-*` account number, numeric balance migration, legacy direct POST disabled.
- Existing `ebank-service` test suite passed after this increment (2 tests).
- Follow-up commits: `69bbb11` adds a partial unique index to prevent concurrent pending requests for one subject.
- Commits `311fba7` and `eeaf907` add syntactically structured fictional Moroccan RIB/IBAN values (checksum validated) and a 1,000-identifier uniqueness/checksum unit test. `ebank-service` suite: 2 tests passed; dedicated identifier test passed after fixing the checksum mapping.
- Also changed Angular `AccountsApi` with request/list/cancel methods, made new Angular visits default to light mode, set Keycloak login theme default to light, and added an automatic deploy trigger after successful GHCR publish. These are preliminary changes, not full lots.
- Remaining: account-owner read API, integration/concurrency tests, event outbox, audit history entity, full request and account tests.

## Customer profile and KYC continuation
- Added non-destructive V2 customer migration with Keycloak subject, personal/contact fields, document/KYC fields, timestamps, version and unique indexes.
- Added profile creation keyed only by JWT `sub`, `/profile/me` get/update, KYC submission and adviser decision/pending endpoints. Sensitive document number is JSON-hidden; client DTOs do not expose KYC status mutation.
- Account opening now checks profile completeness and `VERIFIED` KYC through the subject-bound customer eligibility endpoint on create and approval.
- Customer service tests: 1 test passed (context load). No PostgreSQL concurrency integration test yet.
- Added client-owned account list/detail and a generated PDF download for fictitious RIB values. Added an Angular profile/KYC/opening-request page and linked it in client navigation; Angular production build passes with budget warnings only.
- Identity fields changing after KYC now reset status and clear stored document data. Customer email is deliberately not unique so an old profile with the same email is never silently reused or can block Keycloak-subject onboarding.
- Backend packages compile after these additions. Workflow YAML parses locally. Frontend tests first failed because the accounts API URL changed while its fixture expected the old URL. After aligning the fixture, rerun passed 23/23 tests across 11 files. Angular build also passes with existing CSS and initial-bundle budget warnings.
- eBank and customer Maven test suites pass locally using H2 context tests; PostgreSQL Testcontainers/concurrency tests are not present yet.
- Remaining within Lot A: persistent KYC/account decision history, outbox dispatcher/retries/notification integration, bank-request concurrency DB tests, account API tests, OpenAPI docs and interservice auth tests.
- Initial advisor UI now includes real KYC and bank-request pending lists, approval/refusal controls, required shared refusal reason and refresh; advisor component test was updated and passed.
- Initial admin UI lists real bank accounts and supports admin-only status updates. The client account modal exposes RIB/IBAN copy and PDF download, plus balance masking.
- Local role demo users are configurable by environment variables. Keycloak/Compose YAML and realm JSON parse locally.
- Remaining within Lot B: account requests timeline, detailed counselor decision history and client notification center integration, admin rules/audit management, full design and e2e scenario.
- Remaining within Lot C: PostgreSQL Testcontainers, E2E, compose migration test, harden CD credentials/environment setup, and successful test suite.

## LOTS 2–6
- In progress only: preliminary Angular API client, default light mode, Keycloak theme default, and CD workflow trigger. Need frontend views and adviser actions, broader Keycloak/security/event coverage, workflow validation and required production environment secrets/approval configuration.
- No push or Azure deployment has been performed.
