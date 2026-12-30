# Changelog

All notable changes are recorded here. The format follows [Keep a
Changelog](https://keepachangelog.com/en/1.1.0/) and the project follows
[Semantic Versioning](https://semver.org/spec/v2.0.0.html). One section per
large chunk of merged work.

## [0.4.30] - Stay-home schedule control (2026-12-29)

### Added

- **Stay-home scheduling option**: Schedule Create and Add Medication show `Pet's home timezone` between Normal scheduling and Time-sensitive. A valid pet home zone shows `Dose times follow <zone id> even when your phone changes timezone`; missing and quarantined home zones disable the option with the approved helper copy. Selecting it persists `AnchorMode.STAY_HOME_TZ`, while new schedules keep `FOLLOW_PHONE` as the default.
- **Home-zone validation and materialization**: both view models load the pet through `PetRepository` (wired explicitly in `AppModule`) and reject `STAY_HOME_TZ` without a non-null pet home zone before writing rows or alarms, with an inline form error naming the home timezone. Preflight and the first 72-hour materialization use the resolved zone; quarantined pets keep the paused message and materialize no new doses, and edit replaces only pending rows and alarms while preserving given, skipped, and missed history. The approved red tests from [#221](https://github.com/weijia-89/toebeans/pull/221) pass (15/15), and existing receiver and travel-mode contracts stay green. Verified on branch `feat/stay-home-schedule-control`; ships in [#222](https://github.com/weijia-89/toebeans/pull/222).

## [0.4.29] - Stay-home schedule control red tests (2026-12-29)

### Added

- Test-as-spec red tests for the approved [stay-home schedule control design](docs/design/stay-home-schedule-control.md): `StayHomeScheduleControlTest` and `StayHomeScheduleControlRenderTest` pin the default `FOLLOW_PHONE` mode, home-zone persistence and materialization for both schedule forms, missing and quarantined home-zone error states with no pending rows or alarms, edit replacing pending rows while preserving given/skipped/missed history, and the rendered `Pet's home timezone` option with valid, missing, and quarantined helper copy. The targeted run has 15 tests with 11 designed failures and 4 passing characterization tests; `:androidApp:detekt :androidApp:ktlintCheck` exit 0. No production code, manifest, schema, or Gradle change; implementation starts only after operator review of test signatures and assertions.

## [0.4.0] - History shows every dose status (2026-11-08)

### Added

- History lists pending, given, skipped, and missed doses from the last 30 days to show the full record, and a pet chip filters that list to one pet.

## [0.4.1] - Demo load registers the 72-hour alarms (2026-11-08)

### Changed

- `loadDemoData` writes the next 72 hours of pending doses and registers those alarms, to arm each demo schedule.

## [0.4.2] - Boot receiver enabled flag test (2026-11-08)

### Added

- `BootReceiverManifestEnabledTest` expects `android:enabled="false"` on `.notifications.BootReceiver` to keep the receiver off until the first schedule materializes. The manifest change and the green test shipped together in section 0.4.4 (PR [#133](https://github.com/weijia-89/toebeans/pull/133), 2026-11-08); no test is red on `main`.

## [0.4.3] - Buildscript pins and weekly Dependabot updates ([#133](https://github.com/weijia-89/toebeans/pull/133), 2026-11-08)

### Security

- Netty settings pin is `4.2.19.Final`, the same version the buildscript already forces. The app release classpath still has no Netty.
- Macrobench `wire-runtime` resolves to `6.4.5` (CVE-2026-45799 and CVE-2026-63126).
- Buildscript Guava is `33.7.2-jre` and FreeMarker is `2.3.35`. Neither jar is on the app release classpath.
- Kotlin Gradle plugin stays `2.0.21`. Alert 68 stays open until a stable release at or above 2.4.20.
- Dependabot checks Gradle and GitHub Actions weekly. A version-update pull request waits until the release is 30 days old.

## [0.4.4] - BootReceiver starts disabled (2026-11-08)

### Changed

- `BootReceiver` is `android:enabled="false"` in the manifest (ADR-0012). `AndroidNotificationActuator.schedule` enables the component. An existing install with pending doses in the 72-hour horizon enables it on the next cold start.

## [0.4.5] - F-Droid tester channel and listing draft (2026-11-08)

### Added

- Operator guide, tester tutorial, and F-Droid metadata draft, so three testers can install from an F-Droid path after a release exists. Gradle stays at versionName 0.1.0 and versionCode 1.

## [0.4.6] - Gradle 9 is the next slice (2026-11-09)

### Added

- Roadmap row for a Gradle 9 wrapper that configures. AGP 9 waits until that wrapper passes tests. The Gradle 9 work now sits on the roadmap; the weekend scheduler kit that drove it has been removed.

## [0.4.7] - Gradle 9.9.0 wrapper (2026-11-09)

### Changed

- The Gradle wrapper is 9.9.0. `./gradlew help` configures.
- `wire-runtime-jvm` is excluded. `useTarget` made `ResolvedGraphResult.getVariant` call itself during dependency submission. `wire-runtime` stays 6.4.5.

## [0.4.8] - Debug build on Gradle 9.9.0 (2026-11-09)

### Fixed

- `:androidApp:checkDebugAarMetadata` runs on Gradle 9.9.0 and AGP 8.7.0. Resolution pins Compose UI, foundation, animation, and runtime to 1.11.4, `core` to 1.16.0, `activity` to 1.9.2, `lifecycle` to 2.8.6, `navigation` to 2.9.6, and `kotlinx-datetime` to 0.6.2. `material3` stays unpinned. Robolectric UI tests use SDK 34. The debug APK drops the duplicate OSGI manifest from bouncycastle and jspecify.

## [0.4.9] - AGP 9.5.1 reland (2026-11-11)

### Changed

- AGP is 9.5.1 on the Gradle 9.9.0 wrapper (reland of the closed dependabot pull request 141). AGP 9 turns on built-in Kotlin and the new DSL, so `gradle.properties` opts out with `android.builtInKotlin=false` and `android.newDsl=false` until the build files migrate to built-in Kotlin and the KMP Android library plugin. Both opt-outs are removed in AGP 10. Verified locally: `:shared:jvmTest` 210 passed, `:shared:testDebugUnitTest` 120 passed, `:androidApp:checkDebugAarMetadata` and `:androidApp:assembleDebug` exit 0.

## [0.4.10] - Schedule edit keeps dose history (2026-11-11)

### Added

- Schedule Detail gains a top-bar Edit action that opens the create form in edit mode (`SCHEDULE_EDIT_ROUTE`). `loadForEdit` prefills dates, anchor mode, and phase drafts from the stored schedule; save upserts under the same schedule id and keeps the original `created_at`. Pending dose rows for the edited schedule are cancelled and deleted, then the 72-hour horizon rematerializes for the new times and the alarms re-arm. Given, skipped, and missed rows are never touched, so dose history survives the edit. Verified locally: `scripts/verify_before_push.sh` all green, `:androidApp:testDebugUnitTest` 264 passed, `:shared:testDebugUnitTest` 120 passed, `:shared:koverVerify` and `:androidApp:assembleDebug` exit 0.

## [0.4.11] - Remove demo data from Settings (2026-11-11)

### Added

- Settings Data card gains a destructive "Remove demo data" action behind a confirmation dialog. Confirming cancels every pending demo dose alarm through the notification actuator, then deletes the demo schedules, medications, and pets; the database cascades remove the demo phases and dose rows. Removal matches the fixed demo id set (the schema does not tag demo rows, so the set is the honest contract, documented in `DemoDataIds`). A no-op when no demo rows exist. The first-launch dialog does not reappear afterwards. Verified locally: `scripts/verify_before_push.sh` all green, `:androidApp:testDebugUnitTest` 271 passed, `:shared:testDebugUnitTest` 120 passed, `:shared:koverVerify` and `:androidApp:assembleDebug` exit 0, `scripts/test_manual_qa_catalog.sh` exit 0.

## [0.4.12] - Dose-history test (2026-11-12)

### Added

- Test-as-spec gate `DoseHistorySurvivesScheduleDeleteTest` (`:shared:jvmTest`) pins the desired behavior: dose events recorded for a schedule survive `scheduleRepository.delete`. The red review commit preceded the implementation, per the test-as-spec protocol. Shipped in section 0.4.16 (PR [#165](https://github.com/weijia-89/toebeans/pull/165), 2026-11-22): migration 4 made `DoseEvent.schedule_id` nullable with ON DELETE SET NULL, and the test runs green.

## [0.4.13] - Vet-visit schema test (2026-11-16)

### Added

- The test-as-spec gate for the accepted ADR-0020 F5a slice: `VetVisitSchemaContractTest` (jvmTest) pins the desired end state where a pet's vet visits (kind, date, vet clinic, notes) and vaccine records (name, date administered, next-due date) persist and round-trip, and a vaccine rule-pack entry is looked up by (species, age range, regulatory region). Shipped in PR [#168](https://github.com/weijia-89/toebeans/pull/168) (2026-11-22): migration 5 added the `VetVisit`, `Vaccine`, and `VaccinationGiven` tables, and the test runs green.

## [0.4.14] - Travel-mode homeTimezone test (2026-11-16)

### Added

- The test-as-spec gate for the ADR-0007 travel-mode remainder (timezone gate, `Pet.homeTimezone` plus the `STAY_HOME_TZ` caller policy): `TravelModeHomeTimezoneContractTest` (jvmTest, package `app.toebeans.core.scheduler` beside the DST rules test) pins the desired end state where a pet with a persisted `home_timezone` and a schedule in `STAY_HOME_TZ` mode computes its doses in the pet's home timezone even when the device timezone changes, simulated through the domain layer (horizon recomputed across a Los Angeles to Tokyo device move, no OS broadcast), with a `FOLLOW_PHONE` divergence pin on the same pet. Shipped in PR [#170](https://github.com/weijia-89/toebeans/pull/170) (2026-11-22): the `Pet.home_timezone` column, `TimeZonePolicy`, quarantine, and repair landed, and the test runs green. ADR-0007 gates G1 and G3 stay out of scope.

## [0.4.15] - Emergency resources card (2026-11-16)

### Added

- The Today screen gains a collapsible Emergency card, rendered in both the zero-pets and populated branches, with a Settings "Emergency resources" row in the About card that opens the same content as a dialog. The card is static curated public contact info: ASPCA Animal Poison Control (888) 426-4435 and Pet Poison Helpline (855) 764-7661, both 24/7 with a fee note, verified against aspca.org and petpoisonhelpline.com on 2026-11-16; a first line directing the user to their veterinarian or the nearest emergency animal hospital; find-an-emergency-vet guidance text (no URL shipped: the VECCS certified-facility directory is sunsetting and lists only certified facilities, so the row says to search "emergency veterinarian near me" instead); and the ADR-0019 §3 framing line "toebeans does not provide medical advice. In an emergency, call a veterinary professional." Hotline taps fire user-initiated `ACTION_DIAL` intents (no permission, no network, no new dependency). No AI, no model, no dynamic content. Verified locally: `scripts/verify_before_push.sh` all green, `:androidApp:testDebugUnitTest` 284 passed, `:shared:testDebugUnitTest` 120 passed, `:shared:koverVerify` and `:androidApp:assembleDebug` exit 0, `scripts/test_manual_qa_catalog.sh` exit 0.

## [0.4.16] - Dose history survives schedule delete (2026-11-22)

### Changed

- Operator decision: deleting a schedule keeps the dose log. Migration 4 changes `DoseEvent.schedule_id` from NOT NULL with ON DELETE CASCADE to nullable with ON DELETE SET NULL. Given and pending dose rows survive; the enriched receiver lookup and boot rehydration INNER JOIN Schedule, so an orphaned row cannot fire an alarm for a deleted plan. Medication deletion still cascades, so Remove demo data keeps its clear-all behavior. Dose event edit on an orphaned row opens the medication form, which is where the shell already routed all dose edits. Verified locally: `scripts/verify_before_push.sh` all green, `:shared:jvmTest` 213 passed, `:androidApp:testDebugUnitTest` green, `:shared:koverVerify` and `:androidApp:assembleDebug` exit 0.

## [0.4.17] - Em-dash fitness gate removed (2026-11-22)

### Changed

- PR [#166](https://github.com/weijia-89/toebeans/pull/166) deletes the em-dash fitness gate and its script. Voice consistency is now a review duty instead of a mechanical check. No other gate changed.

## [0.4.18] - Vet-visit schema and home timezone persistence (2026-11-22)

### Added

- **Vet-visit and vaccine schema** ([#168](https://github.com/weijia-89/toebeans/pull/168)): migration 5 adds the `VetVisit`, `Vaccine`, and `VaccinationGiven` tables. `VetVisitSchemaContractTest` runs green.
- **Travel-mode home timezone** ([#170](https://github.com/weijia-89/toebeans/pull/170)): `Pet.homeTimezone` persists with a `TimeZonePolicy` caller gate, a Pet Edit field, edit-field quarantine, and a repair action for out-of-date zones. `TravelModeHomeTimezoneContractTest` runs green.

### Fixed

- **Medication schema reconciliation** ([#171](https://github.com/weijia-89/toebeans/pull/171)): the `Medication` schema matches the golden migration again.

## [0.4.19] - AGP 9 built-in Kotlin (2026-11-22)

### Changed

- **Built-in Kotlin and new DSL enabled** ([#169](https://github.com/weijia-89/toebeans/pull/169)): the `android.builtInKotlin` and `android.newDsl` opt-outs are gone from `gradle.properties`. AGP 10 removes the opt-outs, so the build now runs on the supported path.
- **detekt 2 wired into CI** ([#174](https://github.com/weijia-89/toebeans/pull/174)): shared detekt findings are cleared and the CI gate is added. detekt runs with `--no-configuration-cache` because detekt 2 alpha is not configuration-cache safe.

## [0.4.20] - Med List, grouped reminders, dose-time edit (2026-11-22)

### Added

- **Med List rename and grouped reminders** ([#183](https://github.com/weijia-89/toebeans/pull/183)): the Reminders tab is renamed **Med List** and groups reminders by medication.
- **Dose-time edit and bottom-bar actions** ([#183](https://github.com/weijia-89/toebeans/pull/183)): medication End actions move to a bottom bar, and dose times are editable.
- **Link-out drug references and weight units** ([#185](https://github.com/weijia-89/toebeans/pull/185)): medication rows link out to a drug-reference source in the browser, and an app-wide weight unit preference lives in Settings.
- **D7 unit preselection** ([#187](https://github.com/weijia-89/toebeans/pull/187)): the medication form preselects the dose unit with no entry content.

### Fixed

- **Today pet chip** ([#172](https://github.com/weijia-89/toebeans/pull/172)): the pet chip opens the pet page.
- **Device feedback** ([#189](https://github.com/weijia-89/toebeans/pull/189)): the emergency card shows only hotlines, and dose time picks use a Material3 dialog.

## [0.4.21] - Decompose navigation (2026-11-27)

### Added

- **Decompose shared navigation adopted** ([#190](https://github.com/weijia-89/toebeans/pull/190), [#191](https://github.com/weijia-89/toebeans/pull/191)): the forcing-constraint record and RED gate landed first, then the navigation model replaced ad-hoc navigation, with restored scroll state and hardware back sync. ADR-0023 stays Proposed pending the operator decision.

## [0.4.22] - CI gates and repo hygiene (2026-11-22 to 2026-11-27)

### Added

- **Drug-reference approval gate in CI** ([#192](https://github.com/weijia-89/toebeans/pull/192)): `.github/workflows/ci.yml` runs `scripts/test_drug_reference_approval.sh` and its self-test, and pins every action ref to a real tag.
- **Five posture fitness functions** ([#194](https://github.com/weijia-89/toebeans/pull/194)).
- **Real dose-behavior falsifiers** ([#193](https://github.com/weijia-89/toebeans/pull/193)): tests assert real dose behavior with hand-written falsifiers.
- **Contract parity self-test** ([#175](https://github.com/weijia-89/toebeans/pull/175)).
- **Tablet device prep** ([#195](https://github.com/weijia-89/toebeans/pull/195)).

### Removed

- **Public repo leftovers** ([#176](https://github.com/weijia-89/toebeans/pull/176)) and **internal records** ([#177](https://github.com/weijia-89/toebeans/pull/177)): safe-to-delete public leftovers are gone; internal records are removed and tester names are anonymized.
- **Trainer review gate and weekend scheduler kit** ([#178](https://github.com/weijia-89/toebeans/pull/178), [#179](https://github.com/weijia-89/toebeans/pull/179), [#180](https://github.com/weijia-89/toebeans/pull/180)): both are removed, each after a RED absence guard pinned the removal.
- **Agent hooks moved** ([#188](https://github.com/weijia-89/toebeans/pull/188)): hook content moved out of `.cursor` into `scripts/agent-hooks`; six script headers gained a one-line contract-file note ([#186](https://github.com/weijia-89/toebeans/pull/186)).

## [0.4.23] - Docs truth and ADR records (2026-11-22 to 2026-11-27)

### Added

- **Docs truth wave** ([#167](https://github.com/weijia-89/toebeans/pull/167), [#181](https://github.com/weijia-89/toebeans/pull/181), [#198](https://github.com/weijia-89/toebeans/pull/198)): the repo describes the shipped state, stale public docs are fixed, one-shot artifacts are removed, and the roadmap and follow-ups recovery landed.
- **ADR records** ([#173](https://github.com/weijia-89/toebeans/pull/173), [#182](https://github.com/weijia-89/toebeans/pull/182), [#196](https://github.com/weijia-89/toebeans/pull/196)): a FOSS library adoption ADR with costed options, on-device vet assist recorded as rejected, and the 2026-11-23 FOSS decisions recorded in ADR-0022.
- **F-Droid listing docs** ([#184](https://github.com/weijia-89/toebeans/pull/184)): listing docs are prepared and the licence token is aligned.

## [0.4.24] - Dependabot wave 1 (2026-11-30 to 2026-12-11)

### Security

- **Guava 33.8.0-jre** ([#201](https://github.com/weijia-89/toebeans/pull/201)): buildscript bump. The jar is not on the app release classpath.

### Changed

- **gradle/actions 6** ([#199](https://github.com/weijia-89/toebeans/pull/199)).
- **Gradle minor-patch groups** ([#200](https://github.com/weijia-89/toebeans/pull/200), [#202](https://github.com/weijia-89/toebeans/pull/202)).

## [0.4.25] - Dependabot wave 2 and hosted CI fixes (2026-12-26)

### Changed

- **Gradle 9.9.2 wrapper and 20 gradle minor-patch updates** ([#209](https://github.com/weijia-89/toebeans/pull/209)); the Netty force moves to 4.2.21.Final and stale pins are refreshed.
- **ktlint 15.0.0** ([#206](https://github.com/weijia-89/toebeans/pull/206), [#210](https://github.com/weijia-89/toebeans/pull/210)).
- **actions/setup-java 6** ([#204](https://github.com/weijia-89/toebeans/pull/204), [#208](https://github.com/weijia-89/toebeans/pull/208)).

### Fixed

- **Hosted CI self-tests** ([#211](https://github.com/weijia-89/toebeans/pull/211)): self-test scripts use GNU-sed-portable syntax and handle the `workflow_dispatch` range. Main CI ran green at that head.

## [0.4.26] - Gradle 9.9.3, docs truth, and timezone-change red test (2026-12-28)

### Changed

- **Gradle 9.9.3 wrapper** ([#212](https://github.com/weijia-89/toebeans/pull/212)): the wrapper moves from 9.9.2 to 9.9.3.
- **Docs truth sync** ([#213](https://github.com/weijia-89/toebeans/pull/213)): README, CHANGELOG, ROADMAP, follow-ups, and ARCHITECTURE describe the shipped state at `19d7c01`.

### Added

- **Add Pet home timezone on create** ([#214](https://github.com/weijia-89/toebeans/pull/214)): Add Pet saves the `homeTimezone` typed on the create form. `PetEditViewModelHomeTimezoneTest` pins the save path, and `docs/manual-qa/cases/pet-create-home-timezone.md` records the device check.
- **Timezone-change receiver red test** ([#215](https://github.com/weijia-89/toebeans/pull/215)): `TimezoneChangeReceiverTest` pins alarm re-registration for `ACTION_TIMEZONE_CHANGED`. The test landed red in this PR and turned green when the receiver merged in 0.4.27. Full local verify failed on that single designed assertion, with 338 Android app tests and 1 failure.

## [0.4.27] - Timezone-change receiver and commons-lang3 force (2026-12-29)

### Added

- **Timezone-change receiver** ([#217](https://github.com/weijia-89/toebeans/pull/217)): `TimezoneChangeReceiver` handles `ACTION_TIMEZONE_CHANGED` and re-materializes the 72-hour dose horizon in the new device zone, turning the reviewed `TimezoneChangeReceiverTest` from #215 green. The receiver is registered in the manifest with `exported="false"` and no new permission. `ACTION_TIME_CHANGED` (manual clock edits) remains open.

### Security

- **commons-lang3 3.18.0 buildscript force** ([#216](https://github.com/weijia-89/toebeans/pull/216)): clears Dependabot alert 76. The jar is buildscript-only and not on the app runtime classpath.

## [0.4.28] - Manual clock-change handling (2026-12-29)

### Added

- **`ACTION_TIME_CHANGED` receiver support** ([#219](https://github.com/weijia-89/toebeans/pull/219)): `TimezoneChangeReceiver` now accepts manual clock edits (`android.intent.action.TIME_SET`) alongside `ACTION_TIMEZONE_CHANGED` and re-materializes the 72-hour dose horizon, preserving non-target schedules and non-pending rows. `TimezoneChangeReceiverPolicyTest` pins the remaining receiver branches, manual clock handling, and the `exported="false"` manifest contract with both actions.

## [0.3.0] - Notification denial UX, History tab, rendered UI tests (2026-10)

### Added

- **History tab** ([#119](https://github.com/weijia-89/toebeans/pull/119), 2026-10-24): fifth bottom-nav tab with a read-only, newest-first 30-day dose-event log (status label, local scheduled time, alarm-fired line), joined across every pet.
- **Scoped all-statuses history query** ([#122](https://github.com/weijia-89/toebeans/pull/122), 2026-10-25): `DoseEventRepository.observeRecentForHistory(sinceInclusive, limit)` returns pending, given, skipped, and missed events inside a parameterized window, newest first, truncated at the SQL level (`selectRecentForHistory`). Contract pinned by `SqlDelightDoseEventRepositoryHistoryQueryTest` (test-as-spec: the red commit was reviewed before the implementation landed).
- **Night-dose affirm button reachable by TalkBack** ([#123](https://github.com/weijia-89/toebeans/pull/123), 2026-10-25): the night-dose and midnight-straddle banners use merged semantics with a polite live region, so the affirm and dismiss buttons stay in the accessibility tree instead of being erased by `clearAndSetSemantics`.
- **Rendered banner tests for B7, B8, B9** ([#117](https://github.com/weijia-89/toebeans/pull/117), 2026-10-24): three rendered Compose tests close the ADR-0013 F4 gap. The schedule-delete dialog, the inline calculator error banner, and the night-dose affirm banner now have rendered-UI contract tests instead of ViewModel-only coverage.
- **Midnight-straddle banner render test** ([#121](https://github.com/weijia-89/toebeans/pull/121), 2026-10-24): pins the exact banner copy, the polite live region, and the absent-when-flag-false case, with the flag derived through the production detection rule.
- **Denied-notification device QA run** ([#118](https://github.com/weijia-89/toebeans/pull/118), 2026-10-24): recorded manual QA run of the ADR-0011 denial path on the `toebeans-pixel7` emulator, cataloged at `docs/manual-qa/cases/notification-denied-dose-alarm.md`.
- **ADR-0013 rendered-UI test adoption** ([#116](https://github.com/weijia-89/toebeans/pull/116), 2026-10-24): first rendered-UI contract test via `androidx.compose.ui:ui-test-junit4-android` under Robolectric, pinning the ADR-0011 denial banner sentence and settings tap. Adds test-only Gradle deps (`ui-test-junit4-android`, `ui-test-manifest` debug-only) plus `testOptions.unitTests.isIncludeAndroidResources` and a `robolectric.properties` default application so existing Robolectric tests keep their pre-adoption boot behavior.
- **Manual QA case catalog** ([#107](https://github.com/weijia-89/toebeans/pull/107), [#109](https://github.com/weijia-89/toebeans/pull/109), 2026-10-13): one file per recorded manual case under `docs/manual-qa/cases/`, indexed from `docs/manual-qa.md`; PR test plans that name device steps must add a case file (CI-enforced).
- **Exact-alarm denial banner** ([#105](https://github.com/weijia-89/toebeans/pull/105), 2026-10-13, ADR-0002): Today shows a non-dismissable banner when exact alarms are denied. Copy names the 10 minute window. "Open alarm settings" opens the system Alarms and reminders screen.

### Fixed

- **Silent notify gate** ([#113](https://github.com/weijia-89/toebeans/pull/113), 2026-10-14): CI fails if `AndroidNotificationActuator.kt` calls `.notify(` before `areNotificationsEnabled()` (ADR-0011).
- **First launch asks for notifications** ([#112](https://github.com/weijia-89/toebeans/pull/112), 2026-10-14): on API 33 the welcome dialog requests `POST_NOTIFICATIONS` before it closes. A denial shows "Notifications are off, so a dose alarm will not show. Tap to fix in Settings." on Today. A grant does not show that line.
- **Today banner when a fired dose was not delivered** ([#111](https://github.com/weijia-89/toebeans/pull/111), 2026-10-14): if one of the latest ten dose rows has `fired_at` and no `NotificationAudit` row, Today shows the ADR-0011 sentence. A tap opens notification settings. A successful `notify` writes the audit row.
- **Denied dose alarms leave a crash-log line** ([#110](https://github.com/weijia-89/toebeans/pull/110), 2026-10-13): when notifications are off, `DoseAlarmReceiver` still writes `fired_at` and appends `POST_NOTIFICATIONS_DENIED_AT_FIRE` plus the reminder id. Pet and medication names stay out of the log.
- **Notification denial is visible to the caller** ([#108](https://github.com/weijia-89/toebeans/pull/108), 2026-10-13): `AndroidNotificationActuator.show()` returns `NotificationOutcome.PermissionDenied` when notifications are off, and does not call `notify`. Success returns `NotificationOutcome.Posted`.

### Security

- **Wire 6.3.0** ([#104](https://github.com/weijia-89/toebeans/pull/104), 2026-10-14): force `com.squareup.wire:wire-runtime` 6.3.0 (CVE-2026-45799) and substitute discontinued `wire-runtime-jvm` on the `:macrobench` benchmark classpath (Dependabot alerts #44, #45). No app-runtime classpath change.
- **Okio 3.17.0:** force `com.squareup.okio:okio` and `okio-jvm` on Gradle plugin and `:macrobench` classpaths (CVE-2023-3635, Dependabot alert #46). Not on `:androidApp:releaseRuntimeClasspath` or `:shared:jvmRuntimeClasspath`.

## [0.2.0] - Medication UX and anchor mode (2026-07)

### Added

- **Unified medication modal (create flow)** ([#100](https://github.com/weijia-89/toebeans/pull/100), 2026-07-25): one surface for medication, initial schedule window, dose times, and notification settings; required fields are name and dose amount only.
- **Dose unit picker** ([#97](https://github.com/weijia-89/toebeans/pull/97), 2026-07-20): separate unit dropdown (tbsp, tsp, g, mL, tablet, and more) alongside the dose amount.
- **Medicine name search** (`27426dc`, 2026-07): local typeahead against an on-device medicine-name index in the medication form; no cloud.
- **ADR-0007 anchor mode** ([#98](https://github.com/weijia-89/toebeans/pull/98), 2026-07-21): `ELAPSED_INTERVAL` scheduling alongside `FOLLOW_PHONE`, with the SQLDelight v3 migration.
- **ADR-0007 G2 DST warnings** ([#99](https://github.com/weijia-89/toebeans/pull/99), 2026-07-23): DST-related scheduler warning surfaces, pinning kotlinx-datetime snap behavior.
- **Style-lab design handoff** (`8531bb8`): `docs/design-handoff/manifest.yaml` with per-screen `androidApp/` Compose paths; `scripts/style_lab_handoff_check.sh` compares Kotlin mtimes to `docs/style-lab/index.html`; editor-agnostic agent hooks under `scripts/agent-hooks/` (registered by `.cursor/hooks.json`); operator doc `docs/design-handoff.md`. Magic Patterns MCP is denied in-repo (local-only policy).

### Changed

- **Bottom nav order** ([#95](https://github.com/weijia-89/toebeans/pull/95), 2026-07-16): **Today, Reminders, Pets, Settings**, Reminders adjacent to Today (supersedes the [#74](https://github.com/weijia-89/toebeans/pull/74) order of 2026-05-28).

### Fixed

- **Trainer PR head sync** ([#96](https://github.com/weijia-89/toebeans/pull/96), 2026-07-16): guard against an empty `gh api` response in `trainer_pr_review_patch_head.sh`.

## [0.1.0] - Milestone 1, Wave 1 merge train (2026-05-28)

### Added

- **Today M1.2 UX** ([#75](https://github.com/weijia-89/toebeans/pull/75)): scrollable Today body, in-page pet filter, Edit beside Log dose.
- **Trainer PR head sync** ([#76](https://github.com/weijia-89/toebeans/pull/76)): port `trainer_pr_review_patch_head.sh` from buds for the CI gate.
- **Reminders add affordances** ([#77](https://github.com/weijia-89/toebeans/pull/77)): extended FAB when schedules exist; empty-state add CTA.
- **Pets tab IA** ([#78](https://github.com/weijia-89/toebeans/pull/78)): compact top-bar add; drop extended FAB on Pets list.
- **Medication edit context** ([#80](https://github.com/weijia-89/toebeans/pull/80)): read-only pet and schedule hint on the edit screen.
- **AppModule SQLDelight DI swap** ([#43](https://github.com/weijia-89/toebeans/pull/43), merge `951ac09`): `ToebeansDatabase` singleton with ADR-0010 `SqliteForeignKeysCallback`; `PetRepository`, `MedicationRepository`, `ScheduleRepository`, and `DoseEventRepository` bind to SQLDelight impls on the shared `toebeans.db` file.
- **SqlDelight `DoseEventRepository`** (M1 step 3): `SqlDelightDoseEventRepository` persists dose rows for UI quick-log, backup import, and receiver lookup (`selectDoseEventById`); green `SqlDelightDoseEventRepositoryContractTest` on JVM. Production DI no longer uses `FakeDoseEventRepository`.
- **SqlDelight `MedicationRepository`** (M1 step 3, option B): satisfies `MedicationRepositoryContract`; green contract test on JVM. First-launch demo seeding upserts pets, meds, and schedules via repositories.
- **SqlDelight `ReminderLookup`** (M1.3): resolves dose-event ids to `ScheduledReminder` snapshots for the receiver fire path; `DoseAlarmReceiver` default lookup opens SQLDelight outside Koin. Indexed `selectDoseEventById` query. Contract suite includes the schedule-delete CASCADE row-gone case. Green `SqlDelightReminderLookupContractTest` + Robolectric `DoseAlarmReceiverLookupTest`.
- **SqlDelight `ScheduleRepository`** (M1 step 3): satisfies `ScheduleRepositoryContract`; green contract test on JVM.
- **BootReceiver phase 3**: on `RECEIVE_BOOT_COMPLETED`, `ToebeansApp.loadPendingRemindersInHorizon` queries pending `DoseEvent` rows inside the 72-hour window via SQLDelight and re-schedules AlarmManager entries (empty DB still schedules zero alarms).
- **BootReceiver phase 2** ([#40](https://github.com/weijia-89/toebeans/pull/40), merge `b5da01b`): replays alarm rehydration within a 72-hour horizon via `ToebeansApp.rehydrateBootAlarms`; schedule lookup was stubbed until phase 3. Receiver SQLDelight lookup in [#52](https://github.com/weijia-89/toebeans/pull/52).
- Dose-log surface on the Pet Detail screen: a **Log dose now** button per medication row when an active schedule exists, plus a `Last dose: X ago` subtitle once a dose has been recorded.
- `DoseEventRepository` contract in `shared/.../core/data/` with an in-memory fake implementation behind it.
- Functional Settings screen: theme override (Auto, Light, Dark) and an optional Material You toggle persisted via `SharedPreferences`; an `Export data` placeholder ahead of the backup format decision.
- Empty-state illustrations across the main screens: an emoji glyph inside a sage-tinted circle above the headline.
- Custom paw `ImageVector` for the Pets bottom-navigation tab.
- WCAG semantics pass: explicit headings, merged-label semantics on the pet identity card and theme rows, `clearAndSetSemantics` on decorative emoji so screen readers do not announce them as content.
- Pet detail: identity card computes age from `birthdate`; weight shown to one decimal place.
- Today screen shows the current date below the title and renders pet chips for the household roster.
- Bottom-nav-aware FAB placement and a warm color palette across screens.
- `docs/screenshots/` directory with seven captures from the `toebeans-pixel7` emulator, embedded inline in the README.

### Changed

- The `medications`, `schedules`, `phasesByScheduleId`, and `doseEvents` fake stores moved from file-private to module-internal so the dose-event fake can join across them without duplicating storage.
- `PetDetailViewModel` now exposes a richer `MedicationWithStatus` row type that pre-computes the active schedule id and the last given dose for each medication, moving the join from Compose into the testable view model.

### Fixed

- `PetEdit` no longer drops `createdAt` or `archivedAt` on save; both are preserved instead of being treated as defaults.
- The pet detail screen subscribes to `observeById` so edits made in the edit flow appear immediately on return.
- **ToebeansApp KDoc** (sdk-review F1): startup docs match the AppModule SqlDelight DoseEvent DI; stale fake-repository wording removed.
- **Codereview P4 pass** (F1/F3/F4/F5): `FakeDoseEventRepository` KDoc reflects SqlDelight DI; `DoseEventRepositoryContract` + SqlDelight subclass; `selectAllGivenSinceLimited` (SQL `LIMIT 50`); AppModule/receiver ordering comments; ROADMAP date 2026-05-25.

### Verified on the emulator

- All four main screens (Today, Pets, Pet Detail, Settings) render correctly in light and dark themes.
- Toggling Dark in Settings flips the entire app to dark mode without an app restart, and back to Light or Auto the same way.
- Tapping **Log dose now** on Luna's Methimazole row records a dose and the `Last dose: just now` subtitle appears reactively, with no app restart.
- All six CI fitness functions pass on the current head: `no-network`, `no-analytics`, `permission allow-list`, `scheduler purity`, `AGENTS/CLAUDE` parity.

## [0.0.1] - Initial scaffold

### Added

- Kotlin Multiplatform plus Compose Multiplatform Gradle skeleton.
- SQLDelight schema for `Pet`, `Medication`, `Schedule`, `SchedulePhase`, and `DoseEvent`.
- `ScheduleCalculator` interface in `shared/`, with a stub implementation and a failing `SchedulePhaseRulesTest` that pins the taper-correctness contract before the implementation ships.
- An AGPL-3.0-or-later license, plus a `SECURITY.md` threat model and a draft `ROADMAP.md`.
- Eight short ADRs covering KMP+Compose, the AlarmManager + WorkManager hybrid, the local-first posture, the tapering schedule model, the dose-event firing path, deferred mutation testing, the timezone + travel-mode policy, and a target performance class.
- CI workflow with six fitness functions covering networking, analytics, permission additions, scheduler purity, plus a parity check on the agent-contract documents.

[0.4.5]: https://github.com/weijia-89/toebeans/compare/v0.4.4...v0.4.5
[0.3.0]: https://github.com/weijia-89/toebeans/compare/v0.2.0...v0.3.0
[0.2.0]: https://github.com/weijia-89/toebeans/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/weijia-89/toebeans/compare/v0.0.1...v0.1.0
[0.0.1]: https://github.com/weijia-89/toebeans/releases/tag/v0.0.1
