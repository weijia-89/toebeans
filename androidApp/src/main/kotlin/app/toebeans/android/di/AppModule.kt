package app.toebeans.android.di

import android.app.AlarmManager
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import app.toebeans.android.BuildConfig
import app.toebeans.android.data.DrugReferenceAssets
import app.toebeans.android.data.DrugReferenceReader
import app.toebeans.android.data.SqliteForeignKeysCallback
import app.toebeans.android.notifications.AndroidNotificationActuator
import app.toebeans.android.notifications.RequestCodeAllocator
import app.toebeans.android.preferences.FirstLaunchPreferences
import app.toebeans.android.preferences.ThemePreferences
import app.toebeans.android.preferences.UnitPreferences
import app.toebeans.android.ui.history.HistoryViewModel
import app.toebeans.android.ui.home.ExactAlarmReliability
import app.toebeans.android.ui.home.HomeViewModel
import app.toebeans.android.ui.medications.MedicationEditViewModel
import app.toebeans.android.ui.medications.UnifiedMedicationViewModel
import app.toebeans.android.ui.pets.PetDetailViewModel
import app.toebeans.android.ui.pets.PetEditViewModel
import app.toebeans.android.ui.pets.PetsViewModel
import app.toebeans.android.ui.reminders.ReminderListViewModel
import app.toebeans.android.ui.schedule.ScheduleCreateViewModel
import app.toebeans.android.ui.schedule.ScheduleDetailViewModel
import app.toebeans.android.ui.settings.ExportBackupViewModel
import app.toebeans.android.ui.settings.ImportBackupViewModel
import app.toebeans.android.ui.settings.SettingsViewModel
import app.toebeans.core.backup.BackupAggregator
import app.toebeans.core.backup.BackupImporter
import app.toebeans.core.backup.BackupSerializer
import app.toebeans.core.data.DoseEventRepository
import app.toebeans.core.data.InMemoryMedicationNameIndex
import app.toebeans.core.data.MedicationNameIndexRepository
import app.toebeans.core.data.MedicationRepository
import app.toebeans.core.data.PetRepository
import app.toebeans.core.data.ScheduleRepository
import app.toebeans.core.data.SqlDelightDoseEventRepository
import app.toebeans.core.data.SqlDelightMedicationRepository
import app.toebeans.core.data.SqlDelightPetRepository
import app.toebeans.core.data.SqlDelightScheduleRepository
import app.toebeans.core.data.db.DatabaseFactory
import app.toebeans.core.db.ToebeansDatabase
import app.toebeans.core.notifications.NotificationActuator
import app.toebeans.core.scheduler.DefaultScheduleCalculator
import app.toebeans.core.scheduler.ScheduleCalculator
import kotlinx.coroutines.Dispatchers
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/**
 * Koin DI module. Wires repositories as singletons and ViewModels with their factory
 * scope. Pet, Medication, Schedule, and DoseEvent use SQLDelight-backed persistence
 * (M1 step 3; ADR-0010 FK callback on the shared `toebeans.db` driver).
 */
public val appModule =
    module {
        // SQLDelight database singleton. Driver construction MUST include the ADR-0010
        // callback so ON DELETE CASCADE clauses in toebeans.sq are enforced at runtime.
        single<ToebeansDatabase> {
            DatabaseFactory(
                context = androidContext(),
                callback = SqliteForeignKeysCallback(),
            ).create()
        }

        // Repositories — all four entities persist in toebeans.db (split-brain resolved).
        single<PetRepository> { SqlDelightPetRepository(get(), Dispatchers.IO) }
        single<MedicationRepository> { SqlDelightMedicationRepository(get(), Dispatchers.IO) }
        single<ScheduleRepository> { SqlDelightScheduleRepository(get(), Dispatchers.IO) }
        // F3: dose rows must exist in toebeans.db before NotificationActuator.schedule()
        // (receiver SqlDelightReminderLookup reads the same file at fire time).
        single<DoseEventRepository> { SqlDelightDoseEventRepository(get(), Dispatchers.IO) }
        // Medication name index for typeahead search (Item 3, wave2-ui-backlog.md).
        // In-memory, loaded once at app startup.
        single<MedicationNameIndexRepository> { InMemoryMedicationNameIndex() }
        // D7: approved unit-selection entries, read from the same bundled assets path the
        // approval gate scans. An empty directory yields "no entry" and changes nothing.
        single<DrugReferenceReader> { DrugReferenceAssets(androidContext().assets) }

        // Schedule calculator (pure, KMP commonMain). Stateless, single instance is correct.
        // Vibe-dangerous per AGENTS.md; the binding is exercised at app startup by HomeViewModel.
        single<ScheduleCalculator> { DefaultScheduleCalculator() }

        single { ExactAlarmReliability() }

        single<NotificationActuator> {
            val context = androidContext()
            val reliability: ExactAlarmReliability = get()
            AndroidNotificationActuator(
                context = context,
                alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager,
                notificationManager = NotificationManagerCompat.from(context),
                requestCodeAllocator = RequestCodeAllocator.fromContext(context),
            ).also { actuator ->
                // Existing signal only. Does not change how the alarm is armed.
                actuator.setDegradedHandler(reliability::note)
            }
        }

        // Preferences (SharedPreferences-backed; no new deps per AGENTS.md).
        single { ThemePreferences(androidContext()) }
        single { FirstLaunchPreferences(androidContext()) }
        single { UnitPreferences(androidContext()) }

        // Backup pipeline per ADR-0016. The serializer is stateless (just wraps a
        // configured Json instance); aggregator and importer fan in/out over the
        // four repository contracts. All are pure-KMP; no Android types leak in
        // through their constructors so swapping the repository bindings for
        // SQLDelight-backed impls in milestone 1 leaves these untouched.
        single { BackupSerializer() }
        single {
            BackupAggregator(
                petRepository = get(),
                medicationRepository = get(),
                scheduleRepository = get(),
                doseEventRepository = get(),
            )
        }
        single {
            BackupImporter(
                petRepository = get(),
                medicationRepository = get(),
                scheduleRepository = get(),
                doseEventRepository = get(),
            )
        }

        // ViewModels
        viewModel {
            PetDetailViewModel(
                petRepository = get(),
                medicationRepository = get(),
                scheduleRepository = get(),
                doseEventRepository = get(),
                unitPreferences = get(),
            )
        }
        viewModel {
            PetEditViewModel(
                petRepository = get(),
                weightUnit = get<UnitPreferences>().weightUnit.value,
            )
        }
        viewModel {
            MedicationEditViewModel(
                medicationRepository = get(),
                petRepository = get(),
                scheduleRepository = get(),
                medicationNameIndex = get(),
            )
        }
        viewModel {
            ScheduleCreateViewModel(
                medicationRepository = get(),
                scheduleRepository = get(),
                doseEventRepository = get(),
                scheduleCalculator = get(),
                notificationActuator = get(),
                petRepository = get(),
            )
        }
        viewModel {
            UnifiedMedicationViewModel(
                medicationRepository = get(),
                scheduleRepository = get(),
                doseEventRepository = get(),
                scheduleCalculator = get(),
                notificationActuator = get(),
                medicationNameIndex = get(),
                petRepository = get(),
                drugReferenceReader = get(),
            )
        }
        viewModel {
            @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
            ScheduleDetailViewModel(
                petRepository = get(),
                medicationRepository = get(),
                scheduleRepository = get(),
            )
        }
        viewModel {
            HomeViewModel(
                petRepository = get(),
                medicationRepository = get(),
                scheduleRepository = get(),
                doseEventRepository = get(),
                scheduleCalculator = get(),
                exactAlarmReliability = get(),
            )
        }
        viewModel {
            PetsViewModel(
                petRepository = get(),
                medicationRepository = get(),
                unitPreferences = get(),
            )
        }
        viewModel {
            ReminderListViewModel(
                petRepository = get(),
                medicationRepository = get(),
                scheduleRepository = get(),
            )
        }
        viewModel {
            SettingsViewModel(
                prefs = get(),
                unitPreferences = get(),
                petRepository = get(),
                medicationRepository = get(),
                scheduleRepository = get(),
                doseEventRepository = get(),
                notificationActuator = get(),
            )
        }
        viewModel {
            HistoryViewModel(
                petRepository = get(),
                medicationRepository = get(),
                doseEventRepository = get(),
            )
        }
        viewModel {
            ExportBackupViewModel(
                aggregator = get(),
                serializer = get(),
                appVersion = BuildConfig.VERSION_NAME,
            )
        }
        viewModel {
            ImportBackupViewModel(
                serializer = get(),
                importer = get(),
            )
        }
    }
