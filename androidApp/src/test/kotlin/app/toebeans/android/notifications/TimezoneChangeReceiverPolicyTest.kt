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
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TimeZone

/**
 * Test-as-spec for the remaining ADR-0007 clock-change gap and the receiver policy branches
 * left unpinned by [TimezoneChangeReceiverTest].
 *
 * **Contract:**
 * 1. On `ACTION_TIMEZONE_CHANGED`, non-target schedules keep their pending row and alarm
 *    untouched: `STAY_HOME_TZ` with a valid home zone, `ELAPSED_INTERVAL`, and any schedule
 *    whose pet is quarantined by an invalid home zone id.
 * 2. `GIVEN`, `SKIPPED`, and `MISSED` rows survive target re-materialization unchanged; a
 *    resolved row occupying a new-zone slot is not overwritten by a pending row.
 * 3. `ACTION_TIME_CHANGED` (manual clock edit, wire action `android.intent.action.TIME_SET`)
 *    re-materializes the 72-hour horizon for target schedules and replaces pending alarms,
 *    while preserving non-target schedules and non-pending rows.
 * 4. The manifest keeps `TimezoneChangeReceiver` unexported and registers both actions.
 *
 * Dispatch goes through the OS path ([Context.sendBroadcast]) and idles the paused main
 * looper before assertions, matching [TimezoneChangeReceiverTest]. Compile surface is existing
 * production symbols plus Android SDK [Intent.ACTION_TIME_CHANGED] and manifest text only.
 *
 * Per AGENTS.md vibe-dangerous protocol: this test-only change lands first; implementation
 * waits for operator review of the test signature and assertions.
 */
@Suppress("DEPRECATION")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TimezoneChangeReceiverPolicyTest {
    private lateinit var context: Context
    private lateinit var alarmManager: AlarmManager
    private lateinit var database: ToebeansDatabase
    private val dbName = "timezone-change-receiver-policy-test.db"
    private val deviceZoneBeforeChange: TimeZone = TimeZone.getDefault()

    @Before
    fun setUp() {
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
    fun `ACTION_TIMEZONE_CHANGED leaves STAY_HOME_TZ with a home zone untouched`() {
        val doseDate = ZonedDateTime.now(OLD_ZONE).toLocalDate().plusDays(1)
        val homeMillis = epochMillis(doseDate, DOSE_TIME_LOCAL, OLD_ZONE)
        val newDeviceMillis = epochMillis(doseDate, DOSE_TIME_LOCAL, NEW_ZONE)
        val chain = seedChain(key = "stay-home", anchorMode = "STAY_HOME_TZ", homeZoneId = HOME_ZONE_ID)
        val pendingId = insertPendingDose(chain, homeMillis)
        armAlarm(pendingId, homeMillis)
        assertNotEquals("fixture: home and new device zones must differ", homeMillis, newDeviceMillis)
        assertEquals("fixture: one row armed before broadcast", listOf(homeMillis), pendingMillisFor(chain.scheduleId))

        dispatchTimezoneChange()

        assertPendingAndAlarmUnchanged(chain.scheduleId, homeMillis)
    }

    @Test
    fun `ACTION_TIMEZONE_CHANGED leaves ELAPSED_INTERVAL schedule untouched`() {
        val doseDate = ZonedDateTime.now(OLD_ZONE).toLocalDate().plusDays(1)
        val oldMillis = epochMillis(doseDate, DOSE_TIME_LOCAL, OLD_ZONE)
        val newMillis = epochMillis(doseDate, DOSE_TIME_LOCAL, NEW_ZONE)
        val chain = seedChain(key = "elapsed", anchorMode = "ELAPSED_INTERVAL")
        val pendingId = insertPendingDose(chain, oldMillis)
        armAlarm(pendingId, oldMillis)
        assertNotEquals("fixture: zones must differ", oldMillis, newMillis)

        dispatchTimezoneChange()

        assertPendingAndAlarmUnchanged(chain.scheduleId, oldMillis)
    }

    @Test
    fun `ACTION_TIMEZONE_CHANGED leaves quarantined pet schedules untouched`() {
        val doseDate = ZonedDateTime.now(OLD_ZONE).toLocalDate().plusDays(1)
        val oldMillis = epochMillis(doseDate, DOSE_TIME_LOCAL, OLD_ZONE)
        val chain =
            seedChain(
                key = "quarantined",
                anchorMode = "FOLLOW_PHONE",
                homeZoneId = QUARANTINED_ZONE_ID,
            )
        val pendingId = insertPendingDose(chain, oldMillis)
        armAlarm(pendingId, oldMillis)
        val storedHomeZone =
            database.petQueries
                .selectPetById(chain.petId)
                .executeAsOne()
                .home_timezone
        assertEquals("fixture: pet must carry the invalid stored zone", QUARANTINED_ZONE_ID, storedHomeZone)

        dispatchTimezoneChange()

        assertPendingAndAlarmUnchanged(chain.scheduleId, oldMillis)
    }

    @Test
    fun `ACTION_TIMEZONE_CHANGED preserves GIVEN SKIPPED and MISSED rows`() {
        val doseDate = ZonedDateTime.now(OLD_ZONE).toLocalDate().plusDays(1)
        val oldMillis = epochMillis(doseDate, DOSE_TIME_LOCAL, OLD_ZONE)
        val newMillis = epochMillis(doseDate, DOSE_TIME_LOCAL, NEW_ZONE)
        val chain = seedChain(key = "resolved", anchorMode = "FOLLOW_PHONE")
        val pendingId = insertPendingDose(chain, oldMillis)
        armAlarm(pendingId, oldMillis)
        insertResolvedDose("given", chain, newMillis)
        insertResolvedDose("skipped", chain, epochMillis(doseDate.minusDays(1), DOSE_TIME_LOCAL, OLD_ZONE))
        insertResolvedDose("missed", chain, epochMillis(doseDate.minusDays(2), DOSE_TIME_LOCAL, OLD_ZONE))
        val resolvedBefore = resolvedRowsFor(chain.scheduleId)
        assertEquals("fixture: three resolved rows seeded", 3, resolvedBefore.size)

        dispatchTimezoneChange()

        assertEquals(
            "GIVEN, SKIPPED, and MISSED rows must survive re-materialization unchanged",
            resolvedBefore,
            resolvedRowsFor(chain.scheduleId),
        )
        val pendingAfter = pendingMillisFor(chain.scheduleId)
        assertTrue(
            "stale pending slot at epoch $oldMillis must be removed; held $pendingAfter",
            !pendingAfter.contains(oldMillis),
        )
        assertTrue(
            "GIVEN row at new-zone slot epoch $newMillis must not become PENDING; held $pendingAfter",
            !pendingAfter.contains(newMillis),
        )
        assertTrue("remaining horizon slots must still be materialized", pendingAfter.isNotEmpty())
        assertEquals(
            "alarms must match the re-materialized pending horizon",
            pendingAfter.toSet(),
            alarmTriggers().toSet(),
        )
    }

    @Test
    fun `ACTION_TIME_CHANGED re-materializes target horizon and preserves other rows`() {
        val doseDate = ZonedDateTime.now(OLD_ZONE).toLocalDate().plusDays(1)
        val newMillis = epochMillis(doseDate, DOSE_TIME_LOCAL, OLD_ZONE)
        val staleMillis = epochMillis(doseDate, LocalTime.of(9, 0), OLD_ZONE)
        val otherMillis = epochMillis(doseDate, LocalTime.of(8, 30), OLD_ZONE)
        val target = seedChain(key = "clock-target", anchorMode = "FOLLOW_PHONE")
        val other = seedChain(key = "clock-elapsed", anchorMode = "ELAPSED_INTERVAL")
        val staleId = insertPendingDose(target, staleMillis)
        armAlarm(staleId, staleMillis)
        val otherId = insertPendingDose(other, otherMillis)
        armAlarm(otherId, otherMillis)
        insertResolvedDose("given", target, epochMillis(doseDate.minusDays(1), DOSE_TIME_LOCAL, OLD_ZONE))
        insertResolvedDose("skipped", target, epochMillis(doseDate.minusDays(2), DOSE_TIME_LOCAL, OLD_ZONE))
        insertResolvedDose("missed", target, epochMillis(doseDate.minusDays(3), DOSE_TIME_LOCAL, OLD_ZONE))
        val resolvedBefore = resolvedRowsFor(target.scheduleId)
        assertEquals("fixture: stale and other alarms armed", setOf(staleMillis, otherMillis), alarmTriggers().toSet())

        dispatch(Intent.ACTION_TIME_CHANGED)

        assertTargetHorizonReplaced(target.scheduleId, staleMillis, newMillis)
        assertPendingAndAlarmContains(other.scheduleId, otherMillis)
        assertEquals(
            "non-pending rows must survive ACTION_TIME_CHANGED re-materialization unchanged",
            resolvedBefore,
            resolvedRowsFor(target.scheduleId),
        )
    }

    @Test
    fun `manifest keeps TimezoneChangeReceiver unexported and registers both actions`() {
        val block = timezoneReceiverBlock()

        assertTrue(
            "TimezoneChangeReceiver must stay exported=false (system broadcasts only)",
            block.contains("android:exported=\"false\""),
        )
        assertTrue(
            "TimezoneChangeReceiver must listen for ACTION_TIMEZONE_CHANGED",
            block.contains("android:name=\"${Intent.ACTION_TIMEZONE_CHANGED}\""),
        )
        assertTrue(
            "TimezoneChangeReceiver must listen for ACTION_TIME_CHANGED (${Intent.ACTION_TIME_CHANGED})",
            block.contains("android:name=\"${Intent.ACTION_TIME_CHANGED}\""),
        )
    }

    private fun assertTargetHorizonReplaced(
        scheduleId: String,
        oldMillis: Long,
        newMillis: Long,
    ) {
        val pendingAfter = pendingMillisFor(scheduleId)
        assertTrue(
            "pending horizon must contain the wall-clock slot at epoch $newMillis; held $pendingAfter",
            pendingAfter.contains(newMillis),
        )
        assertTrue(
            "stale pending slot at epoch $oldMillis must be removed; held $pendingAfter",
            !pendingAfter.contains(oldMillis),
        )
        val alarmsAfter = alarmTriggers()
        assertTrue(
            "an alarm must be armed for the wall-clock slot at epoch $newMillis; held $alarmsAfter",
            alarmsAfter.contains(newMillis),
        )
        assertTrue(
            "the stale alarm at epoch $oldMillis must be cancelled; held $alarmsAfter",
            !alarmsAfter.contains(oldMillis),
        )
    }

    private fun assertPendingAndAlarmUnchanged(
        scheduleId: String,
        expectedMillis: Long,
    ) {
        assertEquals(
            "non-target schedule $scheduleId must keep its pending row at epoch $expectedMillis",
            listOf(expectedMillis),
            pendingMillisFor(scheduleId),
        )
        assertEquals(
            "non-target schedule $scheduleId must keep its alarm at epoch $expectedMillis",
            listOf(expectedMillis),
            alarmTriggers(),
        )
    }

    private fun assertPendingAndAlarmContains(
        scheduleId: String,
        expectedMillis: Long,
    ) {
        assertEquals(
            "non-target schedule $scheduleId must keep its pending row",
            listOf(expectedMillis),
            pendingMillisFor(scheduleId),
        )
        assertTrue(
            "non-target schedule $scheduleId must keep its alarm at epoch $expectedMillis",
            alarmTriggers().contains(expectedMillis),
        )
    }

    private data class Chain(
        val petId: String,
        val medicationId: String,
        val scheduleId: String,
        val phaseId: String,
    )

    private fun seedChain(
        key: String,
        anchorMode: String,
        homeZoneId: String? = null,
    ): Chain {
        val now = System.currentTimeMillis()
        val startDateIso = ZonedDateTime.now(OLD_ZONE).toLocalDate().toString()
        val chain = Chain("pet-$key", "med-$key", "sched-$key", "phase-$key-0")
        database.petQueries.insertPet(
            id = chain.petId,
            name = "Luna",
            species = "cat",
            birthdate_iso = null,
            weight_kg = 4.0,
            notes = null,
            created_at = now,
            archived_at = null,
        )
        if (homeZoneId != null) {
            database.petQueries.setPetHomeTimezone(homeZoneId, chain.petId)
        }
        database.medicationQueries.insertMedication(
            id = chain.medicationId,
            pet_id = chain.petId,
            name = "Methimazole",
            dose_amount = "2.5mg",
            dose_unit = "MG",
            notes = null,
            created_at = now,
            discontinued_at = null,
        )
        database.scheduleQueries.insertSchedule(
            id = chain.scheduleId,
            medication_id = chain.medicationId,
            start_date_iso = startDateIso,
            end_date_iso = null,
            created_at = now,
            anchor_mode = anchorMode,
        )
        database.scheduleQueries.upsertSchedulePhase(
            id = chain.phaseId,
            schedule_id = chain.scheduleId,
            phase_order = 0,
            duration_days = 30,
            doses_per_day = 1,
            dose_times_local = """["08:00"]""",
            dose_amount = null,
            dose_unit = null,
        )
        return chain
    }

    private fun insertPendingDose(
        chain: Chain,
        atMillis: Long,
    ): String {
        val id = doseId(chain.scheduleId, atMillis)
        insertDose(id, chain.scheduleId, chain.medicationId, atMillis, "pending")
        return id
    }

    private fun insertResolvedDose(
        status: String,
        chain: Chain,
        atMillis: Long,
    ) {
        insertDose(doseId(chain.scheduleId, atMillis), chain.scheduleId, chain.medicationId, atMillis, status)
    }

    private fun insertDose(
        id: String,
        scheduleId: String,
        medicationId: String,
        scheduledAtMillis: Long,
        status: String,
    ) {
        database.doseEventQueries.insertDoseEvent(
            id = id,
            schedule_id = scheduleId,
            medication_id = medicationId,
            scheduled_at = scheduledAtMillis,
            fired_at = null,
            resolved_at = null,
            status = status,
            note = null,
        )
    }

    private fun armAlarm(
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
                scheduleId = "fixture",
                scheduledAt = Instant.fromEpochMilliseconds(triggerAtMillis),
                medicationName = "",
                petName = "",
            ),
        )
    }

    private fun doseId(
        scheduleId: String,
        atMillis: Long,
    ): String = ReminderRescheduler.doseEventIdForSlot(scheduleId, Instant.fromEpochMilliseconds(atMillis))

    private fun epochMillis(
        date: LocalDate,
        time: LocalTime,
        zone: ZoneId,
    ): Long = ZonedDateTime.of(date, time, zone).toInstant().toEpochMilli()

    private fun pendingMillisFor(scheduleId: String): List<Long> =
        database.doseEventQueries
            .selectAllDoseEvents()
            .executeAsList()
            .filter { it.schedule_id == scheduleId && it.status == "pending" }
            .map { it.scheduled_at }

    private fun resolvedRowsFor(scheduleId: String): Map<String, Pair<String, Long>> =
        database.doseEventQueries
            .selectAllDoseEvents()
            .executeAsList()
            .filter { it.schedule_id == scheduleId && it.status != "pending" }
            .associate { it.id to (it.status to it.scheduled_at) }

    private fun alarmTriggers(): List<Long> = shadowOf(alarmManager).scheduledAlarms.map { it.triggerAtTime }

    private fun dispatchTimezoneChange() {
        TimeZone.setDefault(TimeZone.getTimeZone(NEW_ZONE))
        context.sendBroadcast(
            Intent(Intent.ACTION_TIMEZONE_CHANGED).putExtra(Intent.EXTRA_TIMEZONE, NEW_ZONE.id),
        )
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun dispatch(action: String) {
        context.sendBroadcast(Intent(action))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun timezoneReceiverBlock(): String {
        val candidates =
            listOf(
                File("src/main/AndroidManifest.xml"),
                File("androidApp/src/main/AndroidManifest.xml"),
            )
        val manifest =
            candidates.firstOrNull { it.isFile }?.readText()
                ?: error("Could not locate AndroidManifest.xml from ${System.getProperty("user.dir")}")
        return RECEIVER_BLOCK_REGEX.find(manifest)?.value
            ?: error("TimezoneChangeReceiver declaration is missing from AndroidManifest.xml")
    }

    private companion object {
        private val OLD_ZONE: ZoneId = ZoneId.of("America/New_York")
        private val NEW_ZONE: ZoneId = ZoneId.of("America/Los_Angeles")
        private const val HOME_ZONE_ID = "America/New_York"
        private const val QUARANTINED_ZONE_ID = "Mars/Olympus_Mons"
        private val DOSE_TIME_LOCAL: LocalTime = LocalTime.of(8, 0)
        private val RECEIVER_BLOCK_REGEX =
            Regex(
                """<receiver\b[^>]*android:name="\.notifications\.TimezoneChangeReceiver"[^>]*>.*?</receiver>""",
                RegexOption.DOT_MATCHES_ALL,
            )
    }
}
