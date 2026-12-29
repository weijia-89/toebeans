package app.toebeans.android.notifications

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.core.app.NotificationManagerCompat
import app.toebeans.android.ToebeansApp
import app.toebeans.android.data.SqliteForeignKeysCallback
import app.toebeans.core.data.db.DatabaseFactory
import app.toebeans.core.db.ToebeansDatabase
import app.toebeans.core.notifications.ScheduledReminder
import app.toebeans.core.scheduler.ReminderRescheduler
import kotlinx.datetime.Instant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TimeZone

/**
 * Test-as-spec for the `ACTION_TIMEZONE_CHANGED` receiver slice (ADR-0007 G2; ROADMAP open
 * gap "timezone-change receiver").
 *
 * Landed red in PR #215; the receiver implementation in `TimezoneChangeReceiver` turns it
 * green. Dispatch goes through the OS path ([Context.sendBroadcast]) and idles the paused
 * main looper so the matched receiver runs before the assertions below.
 *
 * **Contract the receiver must satisfy:**
 * 1. The pending 72-hour dose horizon is re-materialized for the new device zone.
 *    `FOLLOW_PHONE` doses keep their local wall-clock date and time; their UTC instants move
 *    to the new zone's offset (the wall-clock semantics of DefaultScheduleCalculator).
 * 2. Pending AlarmManager alarms are replaced for the new zone: the alarm armed for the
 *    old-zone instant is gone, and an alarm fires at the new-zone instant.
 *
 * **Compile surface:** existing production symbols only (AndroidNotificationActuator,
 * ToebeansApp receiver-database test seam, SQLDelight generated queries,
 * ReminderRescheduler.doseEventIdForSlot). No reference to a future receiver class or method.
 *
 * Horizon assertions tolerate either re-materialization shape (re-anchor pending rows in
 * place, or delete pending rows and re-project the horizon, as HomeTimezoneRepair does):
 * the pending horizon must contain the new-zone instant and must not contain the old one.
 *
 * Per AGENTS.md vibe-dangerous protocol: the operator reviewed this test signature on
 * 2026-12-28 before implementation. Keep the assertions unchanged.
 */
@Suppress("DEPRECATION")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TimezoneChangeReceiverTest {
    private lateinit var context: Context
    private lateinit var alarmManager: AlarmManager
    private lateinit var database: ToebeansDatabase
    private val dbName = "timezone-change-receiver-test.db"

    /** The JVM default zone before this test runs; restored in [tearDown] so the change
     *  cannot leak into other tests sharing the JVM. */
    private val deviceZoneBeforeChange: TimeZone = TimeZone.getDefault()

    @Before
    fun setUp() {
        // Every wall-clock value in this fixture is derived in the pre-change device zone.
        TimeZone.setDefault(TimeZone.getTimeZone(OLD_ZONE))
        context = RuntimeEnvironment.getApplication()
        context
            .getSharedPreferences(RequestCodeAllocator.PREFS_FILE_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        ToebeansApp.resetReceiverDatabaseCacheForTests()
        context.deleteDatabase(dbName)
        database =
            DatabaseFactory(
                context = context,
                databaseName = dbName,
                callback = SqliteForeignKeysCallback(),
            ).create()
        ToebeansApp.receiverDatabaseFactory = { database }
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(deviceZoneBeforeChange)
        ToebeansApp.resetReceiverDatabaseCacheForTests()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `ACTION_TIMEZONE_CHANGED re-materializes the 72h dose horizon and replaces pending alarms`() {
        // Seeded state, all derived in the pre-change device zone: one active FOLLOW_PHONE
        // schedule dosing daily at 08:00 local, with one pending dose tomorrow at 08:00 in
        // the old zone (between 11 and 35 hours out, so it always sits inside the 72-hour
        // horizon), and its alarm armed exactly as the app arms it.
        val doseDate = ZonedDateTime.now(OLD_ZONE).toLocalDate().plusDays(1)
        val oldInstant = ZonedDateTime.of(doseDate, DOSE_TIME_LOCAL, OLD_ZONE).toInstant()
        val newInstant = ZonedDateTime.of(doseDate, DOSE_TIME_LOCAL, NEW_ZONE).toInstant()
        val oldMillis = oldInstant.toEpochMilli()
        val newMillis = newInstant.toEpochMilli()
        val doseId =
            ReminderRescheduler.doseEventIdForSlot(
                SCHEDULE_ID,
                Instant.fromEpochMilliseconds(oldMillis),
            )

        seedActiveScheduleWithPendingDose(
            doseId = doseId,
            scheduledAtMillis = oldMillis,
        )
        armAlarmFor(doseId = doseId, triggerAtMillis = oldMillis)
        assertFixtureBeforeBroadcast(oldMillis, newMillis, doseId)

        // Simulate the OS: the device zone changes, then the system broadcasts
        // ACTION_TIMEZONE_CHANGED. EXTRA_TIMEZONE carries the new zone id; changing
        // the JVM default zone models the changed device zone for code reading it.
        TimeZone.setDefault(TimeZone.getTimeZone(NEW_ZONE))
        context.sendBroadcast(
            Intent(Intent.ACTION_TIMEZONE_CHANGED).putExtra(Intent.EXTRA_TIMEZONE, NEW_ZONE.id),
        )
        // Robolectric defaults to PAUSED looper mode: sendBroadcast queues the matched
        // receiver on the main looper, so idle it before asserting on the receiver's work.
        shadowOf(Looper.getMainLooper()).idle()

        assertHorizonReanchored(newMillis, oldMillis, doseDate)
        assertAlarmsReplaced(oldMillis, newMillis)
    }

    /**
     * Fixture guards: the phone holds exactly one alarm at the old-zone instant, the
     * pending row matches it, and the two zones genuinely differ on the seeded date.
     */
    private fun assertFixtureBeforeBroadcast(
        oldMillis: Long,
        newMillis: Long,
        doseId: String,
    ) {
        val alarmsBefore = shadowOf(alarmManager).scheduledAlarms
        assertEquals("fixture: exactly one alarm armed for the pending dose", 1, alarmsBefore.size)
        assertEquals(
            "fixture: the armed alarm fires at the old-zone wall-clock instant",
            oldMillis,
            alarmsBefore[0].triggerAtTime,
        )
        val seededRow = database.doseEventQueries.selectDoseEventById(doseId).executeAsOne()
        assertEquals(
            "fixture: the pending dose row sits at the old-zone wall-clock instant",
            oldMillis,
            seededRow.scheduled_at,
        )
        assertNotEquals(
            "fixture: the two zones must produce different instants on the seeded date",
            oldMillis,
            newMillis,
        )
    }

    /** Contract 1: the 72-hour pending horizon is re-materialized for the new zone. */
    private fun assertHorizonReanchored(
        newMillis: Long,
        oldMillis: Long,
        doseDate: LocalDate,
    ) {
        val pendingMillisForSchedule =
            database.doseEventQueries
                .selectAllDoseEvents()
                .executeAsList()
                .filter { it.schedule_id == SCHEDULE_ID && it.status == "pending" }
                .map { it.scheduled_at }
        assertTrue(
            "pending dose rows must be re-anchored to 08:00 $NEW_ZONE_ID on $doseDate " +
                "(epoch $newMillis); pending horizon held $pendingMillisForSchedule",
            pendingMillisForSchedule.contains(newMillis),
        )
        assertTrue(
            "no pending dose row may remain at the old-zone instant (epoch $oldMillis); " +
                "pending horizon held $pendingMillisForSchedule",
            !pendingMillisForSchedule.contains(oldMillis),
        )
    }

    /** Contract 2: pending AlarmManager alarms are replaced for the new zone. */
    private fun assertAlarmsReplaced(
        oldMillis: Long,
        newMillis: Long,
    ) {
        val alarmTriggersAfter =
            shadowOf(alarmManager).scheduledAlarms.map { it.triggerAtTime }
        assertTrue(
            "the alarm for the old-zone instant must be replaced (epoch $oldMillis); " +
                "AlarmManager held $alarmTriggersAfter",
            !alarmTriggersAfter.contains(oldMillis),
        )
        assertTrue(
            "an alarm must fire at the new-zone wall-clock instant (epoch $newMillis); " +
                "AlarmManager held $alarmTriggersAfter",
            alarmTriggersAfter.contains(newMillis),
        )
    }

    /**
     * Seeds one active chain (pet, medication, FOLLOW_PHONE schedule, daily 08:00 phase) and
     * one pending dose row at [scheduledAtMillis]. Mirrors BootReceiverTest's seeding shape.
     */
    private fun seedActiveScheduleWithPendingDose(
        doseId: String,
        scheduledAtMillis: Long,
    ) {
        val now = System.currentTimeMillis()
        val startDateIso = ZonedDateTime.now(OLD_ZONE).toLocalDate().toString()
        database.petQueries.insertPet(
            id = PET_ID,
            name = "Luna",
            species = "cat",
            birthdate_iso = null,
            weight_kg = 4.0,
            notes = null,
            created_at = now,
            archived_at = null,
        )
        database.medicationQueries.insertMedication(
            id = MEDICATION_ID,
            pet_id = PET_ID,
            name = "Methimazole",
            dose_amount = "2.5mg",
            dose_unit = "MG",
            notes = null,
            created_at = now,
            discontinued_at = null,
        )
        database.scheduleQueries.insertSchedule(
            id = SCHEDULE_ID,
            medication_id = MEDICATION_ID,
            start_date_iso = startDateIso,
            end_date_iso = null,
            created_at = now,
            anchor_mode = "FOLLOW_PHONE",
        )
        database.scheduleQueries.upsertSchedulePhase(
            id = PHASE_ID,
            schedule_id = SCHEDULE_ID,
            phase_order = 0,
            duration_days = 30,
            doses_per_day = 1,
            dose_times_local = """["08:00"]""",
            dose_amount = null,
            dose_unit = null,
        )
        database.doseEventQueries.insertDoseEvent(
            id = doseId,
            schedule_id = SCHEDULE_ID,
            medication_id = MEDICATION_ID,
            scheduled_at = scheduledAtMillis,
            fired_at = null,
            resolved_at = null,
            status = "pending",
            note = null,
        )
    }

    /** Arms the alarm for [doseId] through the production actuator path. */
    private fun armAlarmFor(
        doseId: String,
        triggerAtMillis: Long,
    ) {
        val actuator =
            AndroidNotificationActuator(
                context = context,
                alarmManager = alarmManager,
                notificationManager = NotificationManagerCompat.from(context),
                requestCodeAllocator = RequestCodeAllocator.fromContext(context),
            )
        actuator.schedule(
            ScheduledReminder(
                id = doseId,
                scheduleId = SCHEDULE_ID,
                scheduledAt = Instant.fromEpochMilliseconds(triggerAtMillis),
                medicationName = "",
                petName = "",
            ),
        )
    }

    private companion object {
        // Zone pair chosen so both zones keep a constant 3-hour offset on every calendar
        // date (they shift to and from DST together), keeping the fixture deterministic
        // for runs on any date, including DST transition days.
        private val OLD_ZONE: ZoneId = ZoneId.of("America/New_York")
        private val NEW_ZONE: ZoneId = ZoneId.of("America/Los_Angeles")
        private const val OLD_ZONE_ID = "America/New_York"
        private const val NEW_ZONE_ID = "America/Los_Angeles"

        // The phase seeds doses at 08:00 local; expected instants derive from the same
        // hand-checked wall-clock literal (never from production code).
        private val DOSE_TIME_LOCAL: LocalTime = LocalTime.of(8, 0)

        private const val PET_ID = "pet-luna-tz"
        private const val MEDICATION_ID = "med-luna-methimazole-tz"
        private const val SCHEDULE_ID = "sched-luna-methimazole-tz"
        private const val PHASE_ID = "phase-luna-methimazole-tz-0"
    }
}
