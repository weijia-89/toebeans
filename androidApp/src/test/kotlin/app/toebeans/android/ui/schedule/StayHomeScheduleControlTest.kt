package app.toebeans.android.ui.schedule

import app.toebeans.core.model.AnchorMode
import app.toebeans.core.model.DoseEvent
import app.toebeans.core.model.DoseStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toLocalDateTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Test-as-spec for stay-home schedule control (design note:
 * `docs/design/stay-home-schedule-control.md`).
 *
 * **Contract:**
 * 1. New schedules default to `FOLLOW_PHONE` in both agenda forms.
 * 2. `STAY_HOME_TZ` persists and both preflight and materialization resolve the pet's
 *    home zone while the device zone differs.
 * 3. Choosing `STAY_HOME_TZ` without a non-null pet home zone is rejected with a form
 *    error, no persistence, and no pending-row or alarm rewrite.
 * 4. Quarantined pets keep the existing paused message and materialize no doses.
 * 5. Editing from `FOLLOW_PHONE` to `STAY_HOME_TZ` replaces pending rows and alarms
 *    while preserving `GIVEN`, `SKIPPED`, and `MISSED` history.
 *
 * Compile surface is existing production symbols only; the pet repository parameter is
 * already on both view models.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class StayHomeScheduleControlTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `new schedules default to FOLLOW_PHONE in both forms`() =
        runTest {
            val petRepo = StayHomeFakePetRepository(stayHomePet())
            val medRepo = StayHomeFakeMedicationRepository(stayHomeMedication())
            val schedRepo = StayHomeFakeScheduleRepository()
            val doseRepo = StayHomeFakeDoseEventRepository()
            val actuator = StayHomeFakeActuator()
            val scheduleVm =
                stayHomeScheduleVm(
                    petRepository = petRepo,
                    medicationRepository = medRepo,
                    scheduleRepository = schedRepo,
                    doseEventRepository = doseRepo,
                    notificationActuator = actuator,
                )
            val unifiedVm =
                stayHomeUnifiedVm(
                    petRepository = petRepo,
                    medicationRepository = medRepo,
                    scheduleRepository = schedRepo,
                    doseEventRepository = doseRepo,
                    notificationActuator = actuator,
                )

            assertEquals(AnchorMode.FOLLOW_PHONE, scheduleVm.state.value.anchorMode)
            assertEquals(AnchorMode.FOLLOW_PHONE, unifiedVm.state.value.anchorMode)
        }

    @Test
    fun `schedule create persists STAY_HOME_TZ and uses the home zone for preflight and materialization`() =
        runTest {
            val petRepo = StayHomeFakePetRepository(stayHomePet())
            val medRepo = StayHomeFakeMedicationRepository(stayHomeMedication())
            val schedRepo = StayHomeFakeScheduleRepository()
            val doseRepo = StayHomeFakeDoseEventRepository()
            val actuator = StayHomeFakeActuator()
            val calculator = StayHomeRecordingCalculator()
            val vm =
                stayHomeScheduleVm(
                    petRepository = petRepo,
                    medicationRepository = medRepo,
                    scheduleRepository = schedRepo,
                    doseEventRepository = doseRepo,
                    notificationActuator = actuator,
                    scheduleCalculator = calculator,
                )
            vm.setMedicationId(STAY_HOME_MED_ID)
            vm.onStartDateChange(stayHomeStartDate())
            vm.onAnchorModeChange(AnchorMode.STAY_HOME_TZ)

            val id = vm.save()

            assertNotNull("save should return the new schedule id", id)
            val saved = schedRepo.snapshotSchedules().values.single()
            assertEquals(AnchorMode.STAY_HOME_TZ, saved.anchorMode)
            val pending = doseRepo.snapshot().filter { it.status == DoseStatus.PENDING }
            assertTrue("save must materialize pending doses", pending.isNotEmpty())
            assertTrue(
                "every pending dose must be at 08:00 in the pet home zone",
                pending.all { it.scheduledAt.toLocalDateTime(STAY_HOME_HOME_ZONE).time == LocalTime(8, 0) },
            )
            assertTrue(
                "no pending dose may be anchored to 08:00 in the device zone",
                pending.none { it.scheduledAt.toLocalDateTime(STAY_HOME_DEVICE_ZONE).time == LocalTime(8, 0) },
            )
            assertTrue(
                "preflight and materialization must both use the home zone; recorded ${calculator.recordedTimeZones}",
                calculator.recordedTimeZones.isNotEmpty() &&
                    calculator.recordedTimeZones.all { it == STAY_HOME_HOME_ZONE },
            )
            assertEquals(pending.size, actuator.scheduled.size)
            assertEquals(
                pending.map { it.scheduledAt }.toSet(),
                actuator.scheduled.map { it.scheduledAt }.toSet(),
            )
        }

    @Test
    fun `unified medication persists STAY_HOME_TZ and uses the home zone for preflight and materialization`() =
        runTest {
            val petRepo = StayHomeFakePetRepository(stayHomePet())
            val medRepo = StayHomeFakeMedicationRepository()
            val schedRepo = StayHomeFakeScheduleRepository()
            val doseRepo = StayHomeFakeDoseEventRepository()
            val actuator = StayHomeFakeActuator()
            val calculator = StayHomeRecordingCalculator()
            val vm =
                stayHomeUnifiedVm(
                    petRepository = petRepo,
                    medicationRepository = medRepo,
                    scheduleRepository = schedRepo,
                    doseEventRepository = doseRepo,
                    notificationActuator = actuator,
                    scheduleCalculator = calculator,
                )
            fillStayHomeUnifiedForm(vm)

            val result = vm.save()

            assertNotNull("save should return the new schedule id", result)
            val saved = schedRepo.snapshotSchedules().values.single()
            assertEquals(AnchorMode.STAY_HOME_TZ, saved.anchorMode)
            val pending = doseRepo.snapshot().filter { it.status == DoseStatus.PENDING }
            assertTrue("save must materialize pending doses", pending.isNotEmpty())
            assertTrue(
                "every pending dose must be at 08:00 in the pet home zone",
                pending.all { it.scheduledAt.toLocalDateTime(STAY_HOME_HOME_ZONE).time == LocalTime(8, 0) },
            )
            assertTrue(
                "no pending dose may be anchored to 08:00 in the device zone",
                pending.none { it.scheduledAt.toLocalDateTime(STAY_HOME_DEVICE_ZONE).time == LocalTime(8, 0) },
            )
            assertTrue(
                "preflight and materialization must both use the home zone; recorded ${calculator.recordedTimeZones}",
                calculator.recordedTimeZones.isNotEmpty() &&
                    calculator.recordedTimeZones.all { it == STAY_HOME_HOME_ZONE },
            )
            assertEquals(pending.size, actuator.scheduled.size)
            assertEquals(
                pending.map { it.scheduledAt }.toSet(),
                actuator.scheduled.map { it.scheduledAt }.toSet(),
            )
        }

    @Test
    fun `schedule create rejects STAY_HOME_TZ without a pet home timezone and writes nothing`() =
        runTest {
            val petRepo = StayHomeFakePetRepository(stayHomePet(homeTimezone = null))
            val medRepo = StayHomeFakeMedicationRepository(stayHomeMedication())
            val schedRepo = StayHomeFakeScheduleRepository()
            val doseRepo = StayHomeFakeDoseEventRepository()
            val actuator = StayHomeFakeActuator()
            val vm =
                stayHomeScheduleVm(
                    petRepository = petRepo,
                    medicationRepository = medRepo,
                    scheduleRepository = schedRepo,
                    doseEventRepository = doseRepo,
                    notificationActuator = actuator,
                )
            vm.setMedicationId(STAY_HOME_MED_ID)
            vm.onStartDateChange(stayHomeStartDate())
            vm.onAnchorModeChange(AnchorMode.STAY_HOME_TZ)

            val id = vm.save()

            assertNull("save must reject STAY_HOME_TZ without a home timezone", id)
            val error = vm.state.value.formError
            assertNotNull("missing home timezone must surface a form error", error)
            assertTrue(
                "error should name the home timezone; got $error",
                error!!.contains("home timezone", ignoreCase = true),
            )
            assertTrue("rejected save must not persist a schedule", schedRepo.snapshotSchedules().isEmpty())
            assertTrue("rejected save must not create dose rows", doseRepo.snapshot().isEmpty())
            assertTrue("rejected save must not arm alarms", actuator.scheduled.isEmpty())
        }

    @Test
    fun `schedule edit rejects STAY_HOME_TZ without a pet home timezone and leaves rows and alarms untouched`() =
        runTest {
            val existingSchedule = stayHomeSchedule(anchorMode = AnchorMode.FOLLOW_PHONE)
            val existingPhases = stayHomePhases()
            val existingPending =
                DoseEvent(
                    id = "stay-home-existing-pending",
                    scheduleId = STAY_HOME_SCHED_ID,
                    medicationId = STAY_HOME_MED_ID,
                    scheduledAt =
                        stayHomeAt(
                            stayHomeStartDate(),
                            LocalTime(8, 0),
                            STAY_HOME_DEVICE_ZONE,
                        ),
                    firedAt = null,
                    resolvedAt = null,
                    status = DoseStatus.PENDING,
                    note = null,
                )
            val petRepo = StayHomeFakePetRepository(stayHomePet(homeTimezone = null))
            val medRepo = StayHomeFakeMedicationRepository(stayHomeMedication())
            val schedRepo = StayHomeFakeScheduleRepository(existingSchedule, existingPhases)
            val doseRepo = StayHomeFakeDoseEventRepository(listOf(existingPending))
            val actuator = StayHomeFakeActuator()
            val vm =
                stayHomeScheduleVm(
                    petRepository = petRepo,
                    medicationRepository = medRepo,
                    scheduleRepository = schedRepo,
                    doseEventRepository = doseRepo,
                    notificationActuator = actuator,
                )
            vm.loadForEdit(STAY_HOME_SCHED_ID)
            vm.onAnchorModeChange(AnchorMode.STAY_HOME_TZ)

            val result = vm.save()

            assertNull("edit save must reject STAY_HOME_TZ without a home timezone", result)
            val error = vm.state.value.formError
            assertNotNull("missing home timezone must surface a form error", error)
            assertTrue(
                "error should name the home timezone; got $error",
                error!!.contains("home timezone", ignoreCase = true),
            )
            assertEquals(existingSchedule, schedRepo.snapshotSchedules()[STAY_HOME_SCHED_ID])
            assertEquals(existingPhases, schedRepo.snapshotPhases()[STAY_HOME_SCHED_ID])
            assertEquals(listOf(existingPending), doseRepo.snapshot())
            assertTrue("rejected edit must not cancel existing alarms", actuator.cancelled.isEmpty())
            assertTrue("rejected edit must not arm new alarms", actuator.scheduled.isEmpty())
        }

    @Test
    fun `unified medication rejects STAY_HOME_TZ without a pet home timezone and writes nothing`() =
        runTest {
            val petRepo = StayHomeFakePetRepository(stayHomePet(homeTimezone = null))
            val medRepo = StayHomeFakeMedicationRepository()
            val schedRepo = StayHomeFakeScheduleRepository()
            val doseRepo = StayHomeFakeDoseEventRepository()
            val actuator = StayHomeFakeActuator()
            val vm =
                stayHomeUnifiedVm(
                    petRepository = petRepo,
                    medicationRepository = medRepo,
                    scheduleRepository = schedRepo,
                    doseEventRepository = doseRepo,
                    notificationActuator = actuator,
                )
            fillStayHomeUnifiedForm(vm)

            val result = vm.save()

            assertNull("save must reject STAY_HOME_TZ without a home timezone", result)
            val error = vm.state.value.formError
            assertNotNull("missing home timezone must surface a form error", error)
            assertTrue(
                "error should name the home timezone; got $error",
                error!!.contains("home timezone", ignoreCase = true),
            )
            assertTrue("rejected save must not persist a medication", medRepo.snapshot().isEmpty())
            assertTrue("rejected save must not persist a schedule", schedRepo.snapshotSchedules().isEmpty())
            assertTrue("rejected save must not create dose rows", doseRepo.snapshot().isEmpty())
            assertTrue("rejected save must not arm alarms", actuator.scheduled.isEmpty())
        }

    @Test
    fun `schedule create keeps the paused message for a quarantined home timezone`() =
        runTest {
            val petRepo = StayHomeFakePetRepository(stayHomePet(homeTimezone = STAY_HOME_INVALID_ZONE_ID))
            val medRepo = StayHomeFakeMedicationRepository(stayHomeMedication())
            val schedRepo = StayHomeFakeScheduleRepository()
            val doseRepo = StayHomeFakeDoseEventRepository()
            val actuator = StayHomeFakeActuator()
            val vm =
                stayHomeScheduleVm(
                    petRepository = petRepo,
                    medicationRepository = medRepo,
                    scheduleRepository = schedRepo,
                    doseEventRepository = doseRepo,
                    notificationActuator = actuator,
                )
            vm.setMedicationId(STAY_HOME_MED_ID)
            vm.onStartDateChange(stayHomeStartDate())
            vm.onAnchorModeChange(AnchorMode.STAY_HOME_TZ)

            vm.save()

            assertEquals(STAY_HOME_QUARANTINE_MESSAGE, vm.state.value.formError)
            assertTrue("quarantined pet must not materialize doses", doseRepo.snapshot().isEmpty())
            assertTrue("quarantined pet must not arm alarms", actuator.scheduled.isEmpty())
        }

    @Test
    fun `unified medication keeps the paused message for a quarantined home timezone`() =
        runTest {
            val petRepo = StayHomeFakePetRepository(stayHomePet(homeTimezone = STAY_HOME_INVALID_ZONE_ID))
            val medRepo = StayHomeFakeMedicationRepository()
            val schedRepo = StayHomeFakeScheduleRepository()
            val doseRepo = StayHomeFakeDoseEventRepository()
            val actuator = StayHomeFakeActuator()
            val vm =
                stayHomeUnifiedVm(
                    petRepository = petRepo,
                    medicationRepository = medRepo,
                    scheduleRepository = schedRepo,
                    doseEventRepository = doseRepo,
                    notificationActuator = actuator,
                )
            fillStayHomeUnifiedForm(vm)

            vm.save()

            assertEquals(STAY_HOME_QUARANTINE_MESSAGE, vm.state.value.formError)
            assertTrue("quarantined pet must not persist a medication", medRepo.snapshot().isEmpty())
            assertTrue("quarantined pet must not persist a schedule", schedRepo.snapshotSchedules().isEmpty())
            assertTrue("quarantined pet must not materialize doses", doseRepo.snapshot().isEmpty())
            assertTrue("quarantined pet must not arm alarms", actuator.scheduled.isEmpty())
        }

    @Test
    fun `schedule edit switches FOLLOW_PHONE to STAY_HOME_TZ and preserves resolved dose history`() =
        runTest {
            val existingSchedule = stayHomeSchedule(anchorMode = AnchorMode.FOLLOW_PHONE)
            val existingPhases = stayHomePhases()
            val oldPendingInstant =
                stayHomeAt(
                    stayHomeStartDate(),
                    LocalTime(8, 0),
                    STAY_HOME_DEVICE_ZONE,
                )
            val oldPending = stayHomePendingEvent("stay-home-old-pending", oldPendingInstant)
            val resolvedEvents = stayHomeResolvedEvents(oldPendingInstant)
            val petRepo = StayHomeFakePetRepository(stayHomePet())
            val medRepo = StayHomeFakeMedicationRepository(stayHomeMedication())
            val schedRepo = StayHomeFakeScheduleRepository(existingSchedule, existingPhases)
            val doseRepo = StayHomeFakeDoseEventRepository(listOf(oldPending) + resolvedEvents)
            val actuator = StayHomeFakeActuator()
            val vm =
                stayHomeScheduleVm(
                    petRepository = petRepo,
                    medicationRepository = medRepo,
                    scheduleRepository = schedRepo,
                    doseEventRepository = doseRepo,
                    notificationActuator = actuator,
                )
            vm.loadForEdit(STAY_HOME_SCHED_ID)
            assertEquals(AnchorMode.FOLLOW_PHONE, vm.state.value.anchorMode)
            vm.onAnchorModeChange(AnchorMode.STAY_HOME_TZ)

            val result = vm.save()

            assertEquals(STAY_HOME_SCHED_ID, result)
            assertEquals(AnchorMode.STAY_HOME_TZ, schedRepo.snapshotSchedules()[STAY_HOME_SCHED_ID]!!.anchorMode)
            assertTrue(
                "old pending row must be cancelled",
                actuator.cancelled.count { it == oldPending.id } == 1,
            )
            val allAfter = doseRepo.snapshot()
            assertTrue("old pending row must be deleted", allAfter.none { it.id == oldPending.id })
            assertEquals(
                "GIVEN, SKIPPED, and MISSED rows must survive unchanged",
                resolvedEvents.toSet(),
                allAfter.filter { it.status != DoseStatus.PENDING }.toSet(),
            )
            val pendingAfter = allAfter.filter { it.status == DoseStatus.PENDING }
            assertTrue("new home-zone pending rows must exist", pendingAfter.isNotEmpty())
            assertTrue(
                "new pending rows must fire at 08:00 in the pet home zone",
                pendingAfter.all { it.scheduledAt.toLocalDateTime(STAY_HOME_HOME_ZONE).time == LocalTime(8, 0) },
            )
            assertTrue(
                "no pending row may remain at the old device-zone slot",
                pendingAfter.none { it.scheduledAt == oldPendingInstant },
            )
            assertEquals(
                "new pending rows must be armed",
                pendingAfter.map { it.scheduledAt }.toSet(),
                actuator.scheduled.map { it.scheduledAt }.toSet(),
            )
        }
}
