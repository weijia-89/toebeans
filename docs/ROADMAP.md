# toebeans roadmap

A milestone names who can use the app without a broken path.

This file is the canonical answer to what is feasible now.
When a chat claim and this file disagree, this file wins.

Last updated: 2026-12-29. Current milestone: Milestone 1.2.

## Milestone 1.2: Internal beta (current)

Ship-ability: one developer can install a debug build and use the local app.
`docs/play-store-internal-testing-walkthrough.md` stays unused until a tester cannot install from the F-Droid path.
The day-14 read has not started.
History: [#134](https://github.com/weijia-89/toebeans/pull/134) replaces the Play Store internal-testing row with the F-Droid tester channel.

### Open

| Item | Tier | Status |
|---|---|---|
| F-Droid tester channel for the operator and two private testers. Tutorial: `docs/fdroid-tester-tutorial.md`. This is Milestone 1.2's gate: the listing and the day-14 read both depend on it. This run does not publish a release. | n/a | blocked-operator-runtime |
| Stay-home schedule control. Schedule Create and the Unified Medication screen offer `Pet's home timezone` between Normal scheduling and Time-sensitive, with valid, missing, and quarantined helper states. Both forms default to `FOLLOW_PHONE`, persist `STAY_HOME_TZ`, reject a missing pet home zone before writing rows or alarms, and run preflight plus the 72-hour materialization in the resolved zone; `PetRepository` is wired explicitly in `AppModule`. The approved [design note](design/stay-home-schedule-control.md) keeps Pet Edit's explicit `Recalculate dose times` button. The reviewed red tests from [#221](https://github.com/weijia-89/toebeans/pull/221) pass; implementation and tests are verified on branch `feat/stay-home-schedule-control` in [#222](https://github.com/weijia-89/toebeans/pull/222) and await operator merge. | vibe-dangerous | blocked-operator-merge |
| Vet-visit repository and UI. `VetVisit`, `Vaccine`, and `VaccinationGiven` schema shipped in [#168](https://github.com/weijia-89/toebeans/pull/168), but no repository or owner-entry UI writes the tables. | vibe-safe | needs-spec |
| F5a backup of vet tables. `BackupExport` is schema v3 and covers pets, medications, schedules, phases, and dose events; it omits `VetVisit`, `Vaccine`, and `VaccinationGiven`. | vibe-dangerous | needs-spec |
| First-pet timezone onboarding. The onboarding screen is absent; product copy and G3 owner research are open. | vibe-safe | blocked-operator-product |
| ADR-0020 F5b first vaccine rule pack. No first vaccine rule pack exists under `shared/src/commonMain/resources`. | vibe-careful | blocked-operator-approval |
| ADR-0020 F5c vaccine reminder scheduler. The scheduler is absent and depends on F5b. | vibe-dangerous | blocked-agent-dependency |
| ADR-0023 Decompose acceptance. Decompose navigation shipped in [#190](https://github.com/weijia-89/toebeans/pull/190) and [#191](https://github.com/weijia-89/toebeans/pull/191); ADR-0023 status remains Proposed with the operator decision pending. | vibe-careful | blocked-operator-approval |
| Public F-Droid listing. The operator files the fdroiddata merge request later. This run does not file it. | n/a | blocked-operator-runtime |
| Day-14 adoption read. The developer reads the soak log in `docs/soak-test-protocol.md`. The app does not collect analytics. | n/a | blocked-operator-runtime |

Not this run.
ADR-0007 G1 and G3 stay in `docs/issues/v0.1-followups.md` item 2.
Argon2id stays unwired until an ADR-0016 v2 trigger.

The drug-reference approval gate runs in `scripts/verify_before_push.sh` and in
`.github/workflows/ci.yml` ([#192](https://github.com/weijia-89/toebeans/pull/192)).

### Shipped

| What | PR | Date |
|---|---|---|
| Style lab sign-off, terracotta-warm | decision in `docs/style-lab/DECISIONS.md` | 2026-05-26 |
| License posture AGPL-3.0 | ADR-0020 license file | 2026-05-26 |
| Distribution wedge D1, pet-owner direct | operator decision | 2026-05-26 |
| Soak-test protocol | `docs/soak-test-protocol.md` | 2026-05-26 |
| Beta smoke checklist. Anchor-mode prompt came later. | `docs/beta-smoke-add-medication.md`, [#99](https://github.com/weijia-89/toebeans/pull/99), [#100](https://github.com/weijia-89/toebeans/pull/100) | 2026-05-26, 2026-07-23, 2026-07-25 |
| First-launch dialog. Stores start empty. Demo data loads on tap. | PR not recorded | 2026-05 |
| Unified add-medication modal | [#100](https://github.com/weijia-89/toebeans/pull/100) | 2026-07-25 |
| On-device medicine name search | `27426dc` | 2026-07 |
| Dose unit picker | [#97](https://github.com/weijia-89/toebeans/pull/97) | 2026-07-20 |
| Today pet filter, scroll, and Edit | [#75](https://github.com/weijia-89/toebeans/pull/75) | 2026-05-28 |
| History tab, read-only, given-only feed | [#119](https://github.com/weijia-89/toebeans/pull/119) | 2026-10-24 |
| All-status history query | [#122](https://github.com/weijia-89/toebeans/pull/122) | 2026-10-25 |
| History lists every status for 30 days, and a pet chip filters that list | [#131](https://github.com/weijia-89/toebeans/pull/131) | 2026-11-08 |
| `BootReceiver` manifest flag is `false`. `schedule` enables the component. | [#133](https://github.com/weijia-89/toebeans/pull/133) | 2026-11-08 |
| Kotlin `2.4.21` and Kover `0.9.11` | [#140](https://github.com/weijia-89/toebeans/pull/140) | 2026-11-08 |
| ktlint `14.2.0` | [#144](https://github.com/weijia-89/toebeans/pull/144) | 2026-11-09 |
| Demo load writes the 72-hour horizon and registers those alarms | [#132](https://github.com/weijia-89/toebeans/pull/132) | 2026-11-08 |
| TalkBack reaches the night-dose and midnight-straddle buttons | [#123](https://github.com/weijia-89/toebeans/pull/123) | 2026-10-25 |
| Rendered Compose tests (denial banner, delete dialog, calculator error, night-dose, midnight-straddle) | [#116](https://github.com/weijia-89/toebeans/pull/116), [#117](https://github.com/weijia-89/toebeans/pull/117), [#121](https://github.com/weijia-89/toebeans/pull/121) | 2026-10-24 |
| Exact-alarm denial banner | [#105](https://github.com/weijia-89/toebeans/pull/105) | 2026-10-13 |
| Notification denial: outcome, crash-log line, Today banner, first-launch permission ask, silent-notify gate | [#108](https://github.com/weijia-89/toebeans/pull/108), [#110](https://github.com/weijia-89/toebeans/pull/110), [#111](https://github.com/weijia-89/toebeans/pull/111), [#112](https://github.com/weijia-89/toebeans/pull/112), [#113](https://github.com/weijia-89/toebeans/pull/113) | 2026-10-13 to 2026-10-14 |
| Manual QA case catalog | [#107](https://github.com/weijia-89/toebeans/pull/107), [#109](https://github.com/weijia-89/toebeans/pull/109) | 2026-10-13 |
| Gradle `9.9.0` wrapper. `help` and dependency submission configure. `wire-runtime-jvm` is an exclude. | [#147](https://github.com/weijia-89/toebeans/pull/147), `78171d31` | 2026-11-09 |
| Schedule edit keeps dose history: editing a schedule's times, phases, or dates recycles only its pending dose rows; given, skipped, and missed rows survive | [PR 153](https://github.com/weijia-89/toebeans/pull/153) | 2026-11-11 |
| Settings "Remove demo data" affordance: one confirmed action cancels pending demo alarms and deletes the demo pets, medications, schedules, and dose history by the fixed demo id set | [PR 154](https://github.com/weijia-89/toebeans/pull/154) | 2026-11-11 |
| Emergency resources card on Today plus a Settings entry: static curated poison-control hotlines with ACTION_DIAL, find-a-vet guidance text, and no-medical-advice framing (no AI, no dynamic content, per ADR-0019) | [PR 159](https://github.com/weijia-89/toebeans/pull/159) | 2026-11-16 |
| Em-dash fitness gate removed. Voice consistency stays a review duty; no gate enforces it. | [#166](https://github.com/weijia-89/toebeans/pull/166) | 2026-11-22 |
| Dose history survives schedule delete. Migration 4 makes `DoseEvent.schedule_id` nullable with ON DELETE SET NULL; given and pending rows survive schedule deletion, and the INNER JOIN fire path cancels an orphaned row's alarm. `DoseHistorySurvivesScheduleDeleteTest` and `DoseEventMigrationSafetyTest` pin both properties. | [#165](https://github.com/weijia-89/toebeans/pull/165) | 2026-11-22 |
| Vet-visit and vaccine schema (ADR-0020 F5a): migration 5 adds `VetVisit`, `Vaccine`, and `VaccinationGiven`; `VetVisitSchemaContractTest` runs green | [#168](https://github.com/weijia-89/toebeans/pull/168) | 2026-11-22 |
| Travel-mode homeTimezone persistence: `Pet.homeTimezone` column, `TimeZonePolicy`, Pet Edit field, quarantine, and repair; `TravelModeHomeTimezoneContractTest` runs green | [#170](https://github.com/weijia-89/toebeans/pull/170) | 2026-11-22 |
| Medication schema reconciled with the golden migration | [#171](https://github.com/weijia-89/toebeans/pull/171) | 2026-11-22 |
| AGP built-in Kotlin and new DSL enabled (the AGP 10 forcing function is handled); detekt 2 findings cleared and wired into CI | [#169](https://github.com/weijia-89/toebeans/pull/169), [#174](https://github.com/weijia-89/toebeans/pull/174) | 2026-11-22 |
| Med List tab rename and grouped reminders, medication End actions on a bottom bar, dose-time edit, Today pet chip fix | [#172](https://github.com/weijia-89/toebeans/pull/172), [#183](https://github.com/weijia-89/toebeans/pull/183) | 2026-11-22 |
| Link-out drug references and app-wide weight unit preference, D7 narrow unit preselection, emergency card shows only hotlines, dose time picks use a Material3 dialog | [#185](https://github.com/weijia-89/toebeans/pull/185), [#187](https://github.com/weijia-89/toebeans/pull/187), [#189](https://github.com/weijia-89/toebeans/pull/189) | 2026-11-22 |
| Decompose shared navigation adopted; ADR-0023 forcing-constraint record and RED gate landed first | [#190](https://github.com/weijia-89/toebeans/pull/190), [#191](https://github.com/weijia-89/toebeans/pull/191) | 2026-11-22 to 2026-11-27 |
| Contract parity RED self-test; docs recovery for roadmap and follow-ups | [#175](https://github.com/weijia-89/toebeans/pull/175), [#198](https://github.com/weijia-89/toebeans/pull/198) | 2026-11-22 to 2026-11-27 |
| Repo hygiene: public leftovers removed, internal records removed and tester names anonymized, trainer review gate and weekend scheduler kit removed with RED absence guards, agent hooks moved to `scripts/agent-hooks`, contract-file notes in six script headers | [#176](https://github.com/weijia-89/toebeans/pull/176), [#177](https://github.com/weijia-89/toebeans/pull/177), [#178](https://github.com/weijia-89/toebeans/pull/178), [#179](https://github.com/weijia-89/toebeans/pull/179), [#180](https://github.com/weijia-89/toebeans/pull/180), [#186](https://github.com/weijia-89/toebeans/pull/186), [#188](https://github.com/weijia-89/toebeans/pull/188) | 2026-11-22 |
| CI fixes and gates: action refs pinned, drug-reference approval gate wired into CI, five posture fitness functions, real dose-behavior falsifiers, tablet device prep, ADR-0022 decisions recorded | [#192](https://github.com/weijia-89/toebeans/pull/192), [#193](https://github.com/weijia-89/toebeans/pull/193), [#194](https://github.com/weijia-89/toebeans/pull/194), [#195](https://github.com/weijia-89/toebeans/pull/195), [#196](https://github.com/weijia-89/toebeans/pull/196) | 2026-11-22 to 2026-11-27 |
| Docs truth wave: repo describes shipped state, ADR-0019 folded in, stale public docs fixed, on-device vet assist rejected, F-Droid listing docs and licence token aligned | [#167](https://github.com/weijia-89/toebeans/pull/167), [#173](https://github.com/weijia-89/toebeans/pull/173), [#181](https://github.com/weijia-89/toebeans/pull/181), [#182](https://github.com/weijia-89/toebeans/pull/182), [#184](https://github.com/weijia-89/toebeans/pull/184) | 2026-11-22 |
| Dependabot and hosted CI fixes: gradle/actions 6, gradle minor-patch groups, Guava 33.8.0-jre, setup-java 6, ktlint 15.0.0, Gradle 9.9.2 wrapper with refreshed pins, GNU-sed-portable self-tests | [#199](https://github.com/weijia-89/toebeans/pull/199), [#200](https://github.com/weijia-89/toebeans/pull/200), [#201](https://github.com/weijia-89/toebeans/pull/201), [#202](https://github.com/weijia-89/toebeans/pull/202), [#204](https://github.com/weijia-89/toebeans/pull/204), [#206](https://github.com/weijia-89/toebeans/pull/206), [#208](https://github.com/weijia-89/toebeans/pull/208), [#209](https://github.com/weijia-89/toebeans/pull/209), [#210](https://github.com/weijia-89/toebeans/pull/210), [#211](https://github.com/weijia-89/toebeans/pull/211) | 2026-11-30 to 2026-12-26 |
| Gradle 9.9.3 wrapper, docs truth sync, and Add Pet create-path home timezone persistence (`PetEditViewModelHomeTimezoneTest` plus manual QA case `pet-create-home-timezone.md`) | [#212](https://github.com/weijia-89/toebeans/pull/212), [#213](https://github.com/weijia-89/toebeans/pull/213), [#214](https://github.com/weijia-89/toebeans/pull/214) | 2026-12-28 |
| Timezone-change receiver for `ACTION_TIMEZONE_CHANGED`, reviewed `TimezoneChangeReceiverTest`, and commons-lang3 3.18.0 buildscript force for Dependabot alert 76 | [#215](https://github.com/weijia-89/toebeans/pull/215), [#216](https://github.com/weijia-89/toebeans/pull/216), [#217](https://github.com/weijia-89/toebeans/pull/217) | 2026-12-28 to 2026-12-29 |
| Manual clock-change handling for `TimezoneChangeReceiver` (`ACTION_TIME_CHANGED` / `android.intent.action.TIME_SET`), `TimezoneChangeReceiverPolicyTest`, and manifest contract | [#219](https://github.com/weijia-89/toebeans/pull/219) | 2026-12-29 |
| Stay-home schedule control design note | [docs/design/stay-home-schedule-control.md](design/stay-home-schedule-control.md), [#220](https://github.com/weijia-89/toebeans/pull/220) | 2026-12-29 |

## History

### Milestone 1 (shipped)

Ship-ability at close: a developer plus 1 to 3 testers on a debug build.
The 30-day soak did not run.
That read sits in Milestone 1.2.

| What | PR | Date |
|---|---|---|
| SqlDelight `ScheduleRepository` and contract tests | [#42](https://github.com/weijia-89/toebeans/pull/42) | 2026-05-23 |
| SqlDelight `PetRepository` and contract tests | PR not recorded | 2026-05 |
| AppModule binds pet, schedule, medication, and dose-event repos to SqlDelight | [#43](https://github.com/weijia-89/toebeans/pull/43) | 2026-05 |
| SqlDelight `MedicationRepository` and contract tests | PR not recorded | 2026-05 |
| SqlDelight `DoseEventRepository` and contract tests | PR not recorded | 2026-05 |
| Schedule Detail delete, hard delete, foreign-key cascade | PR not recorded | 2026-05 |
| `DoseAlarmReceiver` reads the dose row from SqlDelight | PR not recorded | 2026-05-24 |
| `BootReceiver` rehydrates the 72-hour horizon | [#52](https://github.com/weijia-89/toebeans/pull/52) | 2026-05-26 |
| `RequestCodeAllocator` replaces `hashCode` request codes | PR not recorded | 2026-05-17 |
| Anchor mode on the scheduler, Schedule Create, and Add Medication | [#98](https://github.com/weijia-89/toebeans/pull/98), [#99](https://github.com/weijia-89/toebeans/pull/99), [#100](https://github.com/weijia-89/toebeans/pull/100) | 2026-07-21 to 2026-07-25 |
| Reminders tab and Schedule Detail | PR not recorded | 2026-05 |
| Night-dose warning and calculator error banner on Schedule Create | PR not recorded | 2026-05-17, 2026-05-18 |
| Backup export and import, plain JSON | ADR-0016 | 2026-05 |
| Macrobench cold start and Reminder List scroll | ADR-0008 | 2026-05 |
| `StaleEventGuard` on Today | PR not recorded | 2026-05 |
| Crash-log fitness gate, no domain symbols in the handler | ADR-0009 | 2026-05 |
| Bottom nav Today, Reminders, Pets, Settings | [#95](https://github.com/weijia-89/toebeans/pull/95) | 2026-07-16 |
| Wave 1 Today, Reminders, and Pets polish | [#75](https://github.com/weijia-89/toebeans/pull/75), [#76](https://github.com/weijia-89/toebeans/pull/76), [#77](https://github.com/weijia-89/toebeans/pull/77), [#78](https://github.com/weijia-89/toebeans/pull/78), [#80](https://github.com/weijia-89/toebeans/pull/80) | 2026-05-28 |

Detail lives in [CHANGELOG](../CHANGELOG.md).
Do not restate a pull request here.

### v0.1 scaffold (shipped)

This milestone is not current.
Ship-ability at the time was an engineering artifact.

| What | PR | Date |
|---|---|---|
| KMP and Compose Multiplatform scaffold (JDK 17) | PR not recorded | 2026-05 |
| Domain models and SqlDelight schema | PR not recorded | 2026-05 |
| `DefaultScheduleCalculator` and `SchedulePhaseRulesTest` | PR not recorded | 2026-05 |
| Backup codec, PBKDF2 and AES-256-GCM | PR not recorded | 2026-05 |
| Notification actuator and boot replay | PR not recorded | 2026-05 |
| CI fitness gates, lint, tests, and Android assemble | PR not recorded | 2026-05 |
| ADRs 0001 through 0020. Two files share the number 0020. | `docs/adr/` | 2026-05 |
| Calibration log and Kover line-coverage gate on `scheduler/` and `backup/` | ADR-0006 | 2026-05 |
| Koin smoke test, pet and medication delete, `DoseEvent.medicationId`, local crash log | PR not recorded | 2026-05 |
| Test failures fail the build (`ignoreFailures` removed) | PR not recorded | 2026-05 |

### Design sign-off (shipped)

Terracotta-warm is the chosen pack.
Sage stays the tertiary color for Given.
Material You stays as already shipped.
Recorded 2026-05-26 in `docs/style-lab/DECISIONS.md`.
