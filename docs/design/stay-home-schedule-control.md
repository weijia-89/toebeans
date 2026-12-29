# Stay-home schedule control design note

Date: 2026-12-29
Status: Approved for implementation (2026-12-29)
Related: [ADR-0007](../adr/0007-timezone-and-travel-mode.md), [ROADMAP](../ROADMAP.md)

## Problem

`AnchorMode.STAY_HOME_TZ` and `TimeZonePolicy.resolve` already support schedules that
stay on the pet's home timezone. `TimezoneChangeReceiver` already preserves those
schedules when the phone timezone changes. The two schedule forms offer only
`FOLLOW_PHONE` and `ELAPSED_INTERVAL`, so an owner cannot choose the stored home
timezone for a schedule.

## Proposed behavior

1. Add a third scheduling mode radio option to `ScheduleCreateScreen` and
   `UnifiedMedicationScreen`, between Normal scheduling and Time-sensitive:
   - Label: `Pet's home timezone`
   - Helper when valid: `Dose times follow <zone id> even when your phone changes timezone`
   - Disabled helper when missing: `Add a home timezone on the pet's edit screen first`
   - Disabled helper when quarantined: `Fix the pet's home timezone on the pet's edit screen first`
   - Selecting it persists `AnchorMode.STAY_HOME_TZ`; no schema change or migration.
2. Keep `FOLLOW_PHONE` as the default for new schedules. Choosing `STAY_HOME_TZ` is
   explicit per schedule, and existing schedules keep their stored mode until edited.
   Recommendation: do not auto-switch schedules when a pet gains a home timezone.
3. Load the pet through `PetRepository` in both view models and wire it explicitly in
   `AppModule`. Expose the pet's home timezone id and whether it is available, missing,
   or invalid. `TimeZonePolicy.resolve` stays the single source of truth for zone
   selection and quarantine.
4. Validation and materialization:
   - Saving with `STAY_HOME_TZ` requires a valid non-null `Pet.homeTimezone`. Without
     one, show a form error and leave pending rows and alarms untouched.
   - Quarantined pets keep the existing paused message and materialize no new dose
     times.
   - Preflight and the first 72-hour materialization both use the resolved zone.
   - `ScheduleCreate` edit replaces only pending rows and alarms for that schedule,
     preserving `GIVEN`, `SKIPPED`, and `MISSED` rows.
   - `ELAPSED_INTERVAL` stays on UTC and `FOLLOW_PHONE` stays on the device zone.
5. Re-materialization:
   - No `TimezoneChangeReceiver` change is needed. Its existing policy already skips
     schedules whose resolved zone differs from the device zone, and the policy tests
     pin `STAY_HOME_TZ` preservation.
   - Pet Edit's explicit `Recalculate dose times` button remains the path for moving
     existing alarms after a pet's home timezone changes. Recommendation: do not
     auto-recalculate on pet save in this slice; record that as a follow-up if wanted.

## Scope

In scope: both schedule forms, pet lookup and validation in both view models, save and
edit materialization, rendered and view-model tests, and documentation updates.

Out of scope: first-pet onboarding, ADR-0007 G1 and G3, changes to `TimeZonePolicy` or
DST warning behavior, schema migrations, and migrating existing `FOLLOW_PHONE`
schedules.

## Test contract before implementation

- Both view models persist `STAY_HOME_TZ` and materialize the home-zone 08:00 instant
  while the device zone differs.
- Missing and quarantined home timezones surface the proposed error states without
  creating pending rows or alarms.
- Editing from `FOLLOW_PHONE` to `STAY_HOME_TZ` cancels and replaces pending rows and
  alarms, preserving non-pending dose history.
- Rendered Compose tests for both screens show the third option, helper copy, and
  disabled states.
- Existing `TimezoneChangeReceiverPolicyTest` and `TravelModeHomeTimezoneContractTest`
  stay green.

## Approved decisions

1. New schedules default to `FOLLOW_PHONE`. The owner chooses `Pet's home timezone`
   explicitly per schedule, and existing schedules keep their stored mode until edited.
2. Changing a pet's home timezone keeps the existing explicit `Recalculate dose times`
   button. Pet save does not automatically re-materialize schedules.
