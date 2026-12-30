package app.toebeans.android.ui.schedule

import app.toebeans.android.ui.medications.UnifiedMedicationViewModel
import app.toebeans.core.data.DoseEventRepository
import app.toebeans.core.data.GivenSlotRequest
import app.toebeans.core.data.InMemoryMedicationNameIndex
import app.toebeans.core.data.MedicationRepository
import app.toebeans.core.data.PetRepository
import app.toebeans.core.data.ScheduleRepository
import app.toebeans.core.data.ScheduleWithPhases
import app.toebeans.core.model.AnchorMode
import app.toebeans.core.model.DoseEvent
import app.toebeans.core.model.DoseStatus
import app.toebeans.core.model.DoseUnit
import app.toebeans.core.model.Medication
import app.toebeans.core.model.Pet
import app.toebeans.core.model.Schedule
import app.toebeans.core.model.SchedulePhase
import app.toebeans.core.model.Species
import app.toebeans.core.notifications.NotificationActuator
import app.toebeans.core.notifications.NotificationOutcome
import app.toebeans.core.notifications.ScheduledReminder
import app.toebeans.core.scheduler.DefaultScheduleCalculator
import app.toebeans.core.scheduler.ScheduleCalculator
import app.toebeans.core.scheduler.ScheduledDose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.hours

internal const val STAY_HOME_PET_ID = "pet-stay-home"
internal const val STAY_HOME_MED_ID = "med-stay-home"
internal const val STAY_HOME_SCHED_ID = "sched-stay-home"
internal const val STAY_HOME_HOME_ZONE_ID = "America/New_York"
internal const val STAY_HOME_INVALID_ZONE_ID = "Mars/Olympus_Mons"
internal const val STAY_HOME_QUARANTINE_MESSAGE =
    "New dose times for this pet are paused until its home timezone is repaired. " +
        "Existing alarms are unchanged."

internal val STAY_HOME_DEVICE_ZONE: TimeZone = TimeZone.of("America/Los_Angeles")
internal val STAY_HOME_HOME_ZONE: TimeZone = TimeZone.of(STAY_HOME_HOME_ZONE_ID)

internal fun stayHomePet(homeTimezone: String? = STAY_HOME_HOME_ZONE_ID): Pet =
    Pet(
        id = STAY_HOME_PET_ID,
        name = "Luna",
        species = Species.CAT,
        birthdate = LocalDate(2022, 7, 1),
        weightKg = 4.1,
        notes = null,
        createdAt = Instant.fromEpochMilliseconds(0),
        archivedAt = null,
        homeTimezone = homeTimezone,
    )

internal fun stayHomeMedication(): Medication =
    Medication(
        id = STAY_HOME_MED_ID,
        petId = STAY_HOME_PET_ID,
        name = "Amoxicillin",
        doseAmount = "50",
        doseUnit = DoseUnit.MG,
        notes = null,
        createdAt = Instant.fromEpochMilliseconds(0),
        discontinuedAt = null,
    )

internal fun stayHomeStartDate(): LocalDate =
    Clock.System
        .now()
        .toLocalDateTime(STAY_HOME_DEVICE_ZONE)
        .date
        .plus(1, DateTimeUnit.DAY)

internal fun stayHomeAt(
    date: LocalDate,
    time: LocalTime,
    zone: TimeZone,
): Instant = LocalDateTime(date, time).toInstant(zone)

@Suppress("LongParameterList")
internal fun stayHomeSchedule(
    id: String = STAY_HOME_SCHED_ID,
    medicationId: String = STAY_HOME_MED_ID,
    anchorMode: AnchorMode = AnchorMode.FOLLOW_PHONE,
    startDate: LocalDate = stayHomeStartDate(),
    endDate: LocalDate? = null,
): Schedule =
    Schedule(
        id = id,
        medicationId = medicationId,
        startDate = startDate,
        endDate = endDate,
        createdAt = Instant.fromEpochMilliseconds(0),
        anchorMode = anchorMode,
    )

internal fun stayHomePhases(scheduleId: String = STAY_HOME_SCHED_ID): List<SchedulePhase> =
    listOf(
        SchedulePhase(
            id = "phase-stay-home",
            scheduleId = scheduleId,
            phaseOrder = 0,
            durationDays = 7,
            dosesPerDay = 1,
            doseTimesLocal = listOf(LocalTime(8, 0)),
            doseAmount = null,
            doseUnit = DoseUnit.MG,
            dayInterval = 1,
        ),
    )

internal fun stayHomePendingEvent(
    id: String,
    scheduledAt: Instant,
): DoseEvent =
    DoseEvent(
        id = id,
        scheduleId = STAY_HOME_SCHED_ID,
        medicationId = STAY_HOME_MED_ID,
        scheduledAt = scheduledAt,
        firedAt = null,
        resolvedAt = null,
        status = DoseStatus.PENDING,
        note = null,
    )

internal fun stayHomeResolvedEvents(baseInstant: Instant): List<DoseEvent> =
    listOf(
        stayHomePendingEvent("stay-home-given", baseInstant - 24.hours).copy(
            firedAt = baseInstant - 24.hours,
            resolvedAt = baseInstant - 23.hours,
            status = DoseStatus.GIVEN,
        ),
        stayHomePendingEvent("stay-home-skipped", baseInstant - 48.hours).copy(
            status = DoseStatus.SKIPPED,
        ),
        stayHomePendingEvent("stay-home-missed", baseInstant - 72.hours).copy(
            resolvedAt = baseInstant - 68.hours,
            status = DoseStatus.MISSED,
        ),
    )

internal class StayHomeFakePetRepository(
    initial: Pet? = null,
) : PetRepository {
    private val store = MutableStateFlow(if (initial == null) emptyMap() else mapOf(initial.id to initial))

    override fun observeAll(): Flow<List<Pet>> = store.map { it.values.toList() }

    override fun observeById(id: String): Flow<Pet?> = store.map { it[id] }

    override suspend fun getById(id: String): Pet? = store.value[id]

    override suspend fun upsert(pet: Pet) {
        store.update { it + (pet.id to pet) }
    }

    override suspend fun delete(id: String) {
        store.update { it - id }
    }
}

internal class StayHomeFakeMedicationRepository(
    initial: Medication? = null,
) : MedicationRepository {
    private val store = MutableStateFlow(if (initial == null) emptyMap() else mapOf(initial.id to initial))

    fun snapshot(): Map<String, Medication> = store.value

    override fun observeAll(): Flow<List<Medication>> = store.map { it.values.toList() }

    override fun observeForPet(petId: String): Flow<List<Medication>> =
        store.map { snap -> snap.values.filter { it.petId == petId } }

    override suspend fun getById(id: String): Medication? = store.value[id]

    override suspend fun upsert(medication: Medication) {
        store.update { it + (medication.id to medication) }
    }

    override suspend fun delete(id: String) {
        store.update { it - id }
    }
}

internal class StayHomeFakeScheduleRepository(
    initialSchedule: Schedule? = null,
    initialPhases: List<SchedulePhase> = emptyList(),
) : ScheduleRepository {
    private val schedules =
        MutableStateFlow(
            if (initialSchedule == null) emptyMap() else mapOf(initialSchedule.id to initialSchedule),
        )
    private val phases =
        MutableStateFlow(
            if (initialSchedule == null) emptyMap() else mapOf(initialSchedule.id to initialPhases),
        )

    fun snapshotSchedules(): Map<String, Schedule> = schedules.value

    fun snapshotPhases(): Map<String, List<SchedulePhase>> = phases.value

    override fun observeForMedication(medicationId: String): Flow<List<Schedule>> =
        schedules.map { snap -> snap.values.filter { it.medicationId == medicationId } }

    override fun observeById(id: String): Flow<Schedule?> = schedules.map { it[id] }

    override fun observePhases(scheduleId: String): Flow<List<SchedulePhase>> = phases.map { it[scheduleId].orEmpty() }

    override fun observeActiveWithPhases(onOrAfter: LocalDate): Flow<List<ScheduleWithPhases>> =
        combine(schedules, phases) { scheduleMap, phaseMap ->
            scheduleMap.values
                .filter { it.endDate == null || it.endDate!! >= onOrAfter }
                .map { ScheduleWithPhases(it, phaseMap[it.id].orEmpty()) }
        }

    override fun observeAll(): Flow<List<Schedule>> = schedules.map { it.values.toList() }

    override fun observeAllPhases(): Flow<List<SchedulePhase>> = phases.map { it.values.flatten() }

    override suspend fun upsert(
        schedule: Schedule,
        phases: List<SchedulePhase>,
    ) {
        schedules.update { it + (schedule.id to schedule) }
        this.phases.update { it + (schedule.id to phases) }
    }

    override suspend fun delete(id: String) {
        schedules.update { it - id }
        phases.update { it - id }
    }
}

internal class StayHomeFakeDoseEventRepository(
    initial: List<DoseEvent> = emptyList(),
) : DoseEventRepository {
    private val store = MutableStateFlow(initial)

    fun snapshot(): List<DoseEvent> = store.value

    override fun observeForPet(
        petId: String,
        sinceInclusive: Instant,
    ): Flow<List<DoseEvent>> = store.map { events -> events.filter { it.scheduledAt >= sinceInclusive } }

    override fun observeLastGivenForMedication(medicationId: String): Flow<DoseEvent?> =
        store.map { events ->
            events
                .filter { it.medicationId == medicationId && it.status == DoseStatus.GIVEN }
                .maxByOrNull { it.scheduledAt }
        }

    override fun observeAllRecent(sinceInclusive: Instant): Flow<List<DoseEvent>> =
        store.map { events ->
            events.filter { it.status == DoseStatus.GIVEN && it.scheduledAt >= sinceInclusive }
        }

    override fun observeRecentForHistory(
        sinceInclusive: Instant,
        limit: Int,
    ): Flow<List<DoseEvent>> =
        store.map { events ->
            events
                .filter { it.scheduledAt >= sinceInclusive }
                .sortedByDescending { it.scheduledAt }
                .take(limit)
        }

    override fun observeAll(): Flow<List<DoseEvent>> = store

    override suspend fun recordGivenNow(
        doseEventId: String,
        scheduleId: String,
        medicationId: String,
        at: Instant,
        note: String?,
    ): DoseEvent = error("unused in stay-home tests")

    override suspend fun recordGivenForSlot(request: GivenSlotRequest): DoseEvent = error("unused in stay-home tests")

    override suspend fun delete(doseEventId: String) {
        store.update { events -> events.filterNot { it.id == doseEventId } }
    }

    override suspend fun upsert(event: DoseEvent) {
        store.update { events -> events.filterNot { it.id == event.id } + event }
    }

    override suspend fun markStalePendingAsMissed(cutoff: Instant): Int = 0
}

internal class StayHomeFakeActuator : NotificationActuator {
    val scheduled = mutableListOf<ScheduledReminder>()
    val cancelled = mutableListOf<String>()

    override fun schedule(reminder: ScheduledReminder) {
        scheduled.add(reminder)
    }

    override fun cancel(reminderId: String) {
        cancelled.add(reminderId)
    }

    override fun show(reminder: ScheduledReminder): NotificationOutcome = NotificationOutcome.Posted(0)
}

internal class StayHomeRecordingCalculator(
    private val delegate: ScheduleCalculator = DefaultScheduleCalculator(),
) : ScheduleCalculator {
    val recordedTimeZones = mutableListOf<TimeZone>()

    override fun computeScheduledDoses(
        schedule: Schedule,
        phases: List<SchedulePhase>,
        timeZone: TimeZone,
        fromInclusive: Instant,
        toExclusive: Instant,
    ): List<ScheduledDose> {
        recordedTimeZones.add(timeZone)
        return delegate.computeScheduledDoses(schedule, phases, timeZone, fromInclusive, toExclusive)
    }
}

@Suppress("LongParameterList")
internal fun stayHomeScheduleVm(
    petRepository: PetRepository,
    medicationRepository: MedicationRepository,
    scheduleRepository: ScheduleRepository,
    doseEventRepository: DoseEventRepository,
    notificationActuator: NotificationActuator,
    scheduleCalculator: ScheduleCalculator = DefaultScheduleCalculator(),
    timeZone: TimeZone = STAY_HOME_DEVICE_ZONE,
): ScheduleCreateViewModel =
    ScheduleCreateViewModel(
        medicationRepository = medicationRepository,
        scheduleRepository = scheduleRepository,
        doseEventRepository = doseEventRepository,
        scheduleCalculator = scheduleCalculator,
        notificationActuator = notificationActuator,
        timeZone = timeZone,
        petRepository = petRepository,
    )

@Suppress("LongParameterList")
internal fun stayHomeUnifiedVm(
    petRepository: PetRepository,
    medicationRepository: MedicationRepository,
    scheduleRepository: ScheduleRepository,
    doseEventRepository: DoseEventRepository,
    notificationActuator: NotificationActuator,
    scheduleCalculator: ScheduleCalculator = DefaultScheduleCalculator(),
    timeZone: TimeZone = STAY_HOME_DEVICE_ZONE,
): UnifiedMedicationViewModel =
    UnifiedMedicationViewModel(
        medicationRepository = medicationRepository,
        scheduleRepository = scheduleRepository,
        doseEventRepository = doseEventRepository,
        scheduleCalculator = scheduleCalculator,
        notificationActuator = notificationActuator,
        medicationNameIndex = InMemoryMedicationNameIndex(emptyList()),
        timeZone = timeZone,
        petRepository = petRepository,
    )

internal fun fillStayHomeUnifiedForm(vm: UnifiedMedicationViewModel) {
    vm.setPetId(STAY_HOME_PET_ID)
    vm.onNameChange("Amoxicillin")
    vm.onDoseAmountChange("10")
    vm.onDoseUnitChange(DoseUnit.MG)
    vm.onStartDateChange(stayHomeStartDate())
    vm.onAnchorModeChange(AnchorMode.STAY_HOME_TZ)
}
