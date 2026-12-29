package app.toebeans.android.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.toebeans.android.ToebeansApp
import app.toebeans.core.data.SqlDelightDoseEventRepository
import app.toebeans.core.data.SqlDelightPetRepository
import app.toebeans.core.data.SqlDelightScheduleRepository
import app.toebeans.core.db.ToebeansDatabase
import app.toebeans.core.model.DoseStatus
import app.toebeans.core.model.Pet
import app.toebeans.core.model.Schedule
import app.toebeans.core.scheduler.DefaultScheduleCalculator
import app.toebeans.core.scheduler.MaterializeHorizonRequest
import app.toebeans.core.scheduler.ReminderRescheduler
import app.toebeans.core.scheduler.TimeZonePolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Re-materializes the 72-hour dose horizon when the device timezone changes or the user
 * manually edits the clock (ADR-0007).
 *
 * Schedules whose resolved zone follows the device zone have their pending dose rows and
 * AlarmManager entries replaced with wall-clock slots in the device zone. Schedules anchored
 * to `STAY_HOME_TZ` or `ELAPSED_INTERVAL` keep their existing rows and alarms; quarantined
 * pets are left unchanged, matching the UI repair gate.
 *
 * Runs synchronously on the receiver thread via SQLDelight, like [BootReceiver]; no Koin graph
 * or network access in the broadcast path.
 */
public class TimezoneChangeReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != Intent.ACTION_TIMEZONE_CHANGED && intent.action != Intent.ACTION_TIME_CHANGED) {
            return
        }
        runBlocking {
            rematerializeForDeviceZone(context.applicationContext)
        }
    }

    private suspend fun rematerializeForDeviceZone(context: Context) {
        val database = ToebeansApp.openReceiverDatabase(context)
        val doseRepository = SqlDelightDoseEventRepository(database, Dispatchers.Unconfined)
        val scheduleRepository = SqlDelightScheduleRepository(database, Dispatchers.Unconfined)
        val petRepository = SqlDelightPetRepository(database, Dispatchers.Unconfined)
        val actuator = ToebeansApp.notificationActuatorFor(context)
        val now = Clock.System.now()
        val deviceZone = TimeZone.currentSystemDefault()
        val bundles =
            scheduleRepository.observeActiveWithPhases(now.toLocalDateTime(deviceZone).date).first()
        val pets = petRepository.observeAll().first().associateBy { it.id }
        val allDoses = doseRepository.observeAll().first()
        val preservedIds = allDoses.filter { it.status != DoseStatus.PENDING }.map { it.id }.toSet()
        val pendingBySchedule = allDoses.filter { it.status == DoseStatus.PENDING }.groupBy { it.scheduleId }
        val calculator = DefaultScheduleCalculator()
        var armed = 0

        for (bundle in bundles) {
            if (!followsDeviceZone(bundle.schedule, database, pets, deviceZone)) continue
            for (old in pendingBySchedule[bundle.schedule.id].orEmpty()) {
                actuator.cancel(old.id)
                doseRepository.delete(old.id)
            }
            val reminders =
                ReminderRescheduler.materializeHorizonForSchedule(
                    MaterializeHorizonRequest(
                        schedule = bundle.schedule,
                        phases = bundle.phases,
                        medicationId = bundle.schedule.medicationId,
                        doseEventRepository = doseRepository,
                        scheduleCalculator = calculator,
                        timeZone = deviceZone,
                        now = now,
                        skipExistingIds = preservedIds,
                    ),
                )
            for (reminder in reminders) actuator.schedule(reminder)
            armed += reminders.size
        }
        Log.i(TAG, "TIMEZONE_CHANGE_REPLAY_OK zone=$deviceZone armed=$armed")
    }

    private fun followsDeviceZone(
        schedule: Schedule,
        database: ToebeansDatabase,
        pets: Map<String, Pet>,
        deviceZone: TimeZone,
    ): Boolean {
        val petId =
            database.medicationQueries
                .selectMedicationById(schedule.medicationId)
                .executeAsOneOrNull()
                ?.pet_id
        val pet = petId?.let { pets[it] }
        val resolution =
            if (pet == null) {
                TimeZonePolicy.Resolution.Use(deviceZone)
            } else {
                TimeZonePolicy.resolve(schedule, pet, deviceZone)
            }
        return resolution is TimeZonePolicy.Resolution.Use && resolution.timeZone == deviceZone
    }

    private companion object {
        const val TAG = "TimezoneChangeReceiver"
    }
}
