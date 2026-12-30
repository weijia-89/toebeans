package app.toebeans.android.ui.schedule

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.toebeans.core.model.AnchorMode
import app.toebeans.core.model.HomeTimezone
import app.toebeans.core.model.Pet
import app.toebeans.core.model.Schedule
import app.toebeans.core.scheduler.TimeZonePolicy
import kotlinx.datetime.TimeZone

internal const val HOME_TIMEZONE_MISSING_MESSAGE = "Add a home timezone on the pet's edit screen first"
internal const val HOME_TIMEZONE_INVALID_MESSAGE = "Fix the pet's home timezone on the pet's edit screen first"
internal const val HOME_TIMEZONE_QUARANTINE_MESSAGE =
    "New dose times for this pet are paused until its home timezone is repaired. " +
        "Existing alarms are unchanged."

public enum class HomeTimezoneAvailability {
    AVAILABLE,
    MISSING,
    INVALID,
}

public fun homeTimezoneAvailabilityOf(pet: Pet?): HomeTimezoneAvailability =
    when {
        pet == null || pet.homeTimezone == null -> HomeTimezoneAvailability.MISSING
        HomeTimezone.isQuarantined(pet) -> HomeTimezoneAvailability.INVALID
        else -> HomeTimezoneAvailability.AVAILABLE
    }

internal sealed interface StayHomeZoneResolution {
    public data class Use(
        val timeZone: TimeZone,
    ) : StayHomeZoneResolution

    public data object MissingHomeTimezone : StayHomeZoneResolution

    public data object Quarantined : StayHomeZoneResolution
}

internal fun resolveStayHomeZone(
    schedule: Schedule,
    pet: Pet?,
    deviceTimeZone: TimeZone,
): StayHomeZoneResolution {
    if (schedule.anchorMode == AnchorMode.STAY_HOME_TZ && pet?.homeTimezone == null) {
        return StayHomeZoneResolution.MissingHomeTimezone
    }
    val resolution =
        if (pet != null) {
            TimeZonePolicy.resolve(schedule, pet, deviceTimeZone)
        } else {
            when (schedule.anchorMode) {
                AnchorMode.FOLLOW_PHONE -> TimeZonePolicy.Resolution.Use(deviceTimeZone)
                AnchorMode.ELAPSED_INTERVAL -> TimeZonePolicy.Resolution.Use(TimeZone.UTC)
                AnchorMode.STAY_HOME_TZ -> return StayHomeZoneResolution.MissingHomeTimezone
            }
        }
    return when (resolution) {
        is TimeZonePolicy.Resolution.Use -> StayHomeZoneResolution.Use(resolution.timeZone)
        TimeZonePolicy.Resolution.Quarantined -> StayHomeZoneResolution.Quarantined
    }
}

internal fun homeTimezoneHelperText(
    availability: HomeTimezoneAvailability,
    homeTimezoneId: String?,
): String =
    when (availability) {
        HomeTimezoneAvailability.AVAILABLE ->
            "Dose times follow ${homeTimezoneId.orEmpty()} even when your phone changes timezone"
        HomeTimezoneAvailability.MISSING -> HOME_TIMEZONE_MISSING_MESSAGE
        HomeTimezoneAvailability.INVALID -> HOME_TIMEZONE_INVALID_MESSAGE
    }

@Composable
public fun HomeTimezoneAnchorOption(
    selected: Boolean,
    availability: HomeTimezoneAvailability,
    homeTimezoneId: String?,
    onSelect: () -> Unit,
) {
    val enabled = availability == HomeTimezoneAvailability.AVAILABLE
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                enabled = enabled,
                onClick = onSelect,
            ).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
        )
        Spacer(Modifier.padding(horizontal = 8.dp))
        Column {
            Text(
                text = "Pet's home timezone",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = homeTimezoneHelperText(availability, homeTimezoneId),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
