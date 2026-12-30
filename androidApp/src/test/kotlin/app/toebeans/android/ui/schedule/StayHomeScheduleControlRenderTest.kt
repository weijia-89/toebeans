package app.toebeans.android.ui.schedule

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.toebeans.android.ui.medications.UnifiedMedicationScreen
import app.toebeans.android.ui.medications.UnifiedMedicationViewModel
import app.toebeans.core.model.AnchorMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Test-as-spec for the rendered stay-home scheduling option on both forms.
 *
 * **Contract:**
 * 1. Both screens show `Pet's home timezone` between Normal scheduling and Time-sensitive.
 * 2. With a valid pet home zone, the helper names that zone and selecting the option
 *    persists `STAY_HOME_TZ` in view-model state.
 * 3. Missing and quarantined home zones show the approved helper copy and disable the
 *    option, leaving the default `FOLLOW_PHONE` untouched.
 *
 * SDK 34 and the plain-Application override follow the existing rendered Compose test
 * pattern; ViewModels are injected directly so Koin never boots.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class StayHomeScheduleControlRenderTest {
    @get:Rule
    val rule = createComposeRule()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `schedule create shows the home option with the valid zone helper and selects it`() {
        val vm = scheduleVm(homeTimezone = STAY_HOME_HOME_ZONE_ID)
        renderSchedule(vm)

        assertModeLabelsPresent()
        rule.onNodeWithText("Pet's home timezone").assertExists()
        rule
            .onNodeWithText("Dose times follow America/New_York even when your phone changes timezone")
            .assertExists()
        rule.onNodeWithText("Pet's home timezone").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(AnchorMode.STAY_HOME_TZ, vm.state.value.anchorMode)
    }

    @Test
    fun `schedule create disables the home option when the pet has no home timezone`() {
        val vm = scheduleVm(homeTimezone = null)
        renderSchedule(vm)

        assertModeLabelsPresent()
        rule.onNodeWithText("Pet's home timezone").assertExists()
        rule.onNodeWithText("Add a home timezone on the pet's edit screen first").assertExists()
        rule.onNodeWithText("Pet's home timezone").assertIsNotEnabled()
        assertEquals(AnchorMode.FOLLOW_PHONE, vm.state.value.anchorMode)
    }

    @Test
    fun `schedule create disables the home option when the pet home timezone is quarantined`() {
        val vm = scheduleVm(homeTimezone = STAY_HOME_INVALID_ZONE_ID)
        renderSchedule(vm)

        assertModeLabelsPresent()
        rule.onNodeWithText("Pet's home timezone").assertExists()
        rule.onNodeWithText("Fix the pet's home timezone on the pet's edit screen first").assertExists()
        rule.onNodeWithText("Pet's home timezone").assertIsNotEnabled()
        assertEquals(AnchorMode.FOLLOW_PHONE, vm.state.value.anchorMode)
    }

    @Test
    fun `unified medication shows the home option with the valid zone helper and selects it`() {
        val vm = unifiedVm(homeTimezone = STAY_HOME_HOME_ZONE_ID)
        renderUnified(vm)

        assertModeLabelsPresent()
        rule.onNodeWithText("Pet's home timezone").assertExists()
        rule
            .onNodeWithText("Dose times follow America/New_York even when your phone changes timezone")
            .assertExists()
        rule.onNodeWithText("Pet's home timezone").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(AnchorMode.STAY_HOME_TZ, vm.state.value.anchorMode)
    }

    @Test
    fun `unified medication disables the home option when the pet has no home timezone`() {
        val vm = unifiedVm(homeTimezone = null)
        renderUnified(vm)

        assertModeLabelsPresent()
        rule.onNodeWithText("Pet's home timezone").assertExists()
        rule.onNodeWithText("Add a home timezone on the pet's edit screen first").assertExists()
        rule.onNodeWithText("Pet's home timezone").assertIsNotEnabled()
        assertEquals(AnchorMode.FOLLOW_PHONE, vm.state.value.anchorMode)
    }

    @Test
    fun `unified medication disables the home option when the pet home timezone is quarantined`() {
        val vm = unifiedVm(homeTimezone = STAY_HOME_INVALID_ZONE_ID)
        renderUnified(vm)

        assertModeLabelsPresent()
        rule.onNodeWithText("Pet's home timezone").assertExists()
        rule.onNodeWithText("Fix the pet's home timezone on the pet's edit screen first").assertExists()
        rule.onNodeWithText("Pet's home timezone").assertIsNotEnabled()
        assertEquals(AnchorMode.FOLLOW_PHONE, vm.state.value.anchorMode)
    }

    private fun assertModeLabelsPresent() {
        rule.onNodeWithText("Normal scheduling").assertExists()
        rule.onNodeWithText("Time-sensitive: keep interval constant").assertExists()
    }

    private fun renderSchedule(vm: ScheduleCreateViewModel) {
        rule.setContent {
            MaterialTheme {
                ScheduleCreateScreen(
                    petId = STAY_HOME_PET_ID,
                    medicationId = STAY_HOME_MED_ID,
                    onBack = {},
                    onSaved = {},
                    viewModel = vm,
                )
            }
        }
        rule.waitForIdle()
    }

    private fun renderUnified(vm: UnifiedMedicationViewModel) {
        rule.setContent {
            MaterialTheme {
                UnifiedMedicationScreen(
                    petId = STAY_HOME_PET_ID,
                    onBack = {},
                    onSaved = {},
                    viewModel = vm,
                )
            }
        }
        rule.waitForIdle()
    }

    private fun scheduleVm(homeTimezone: String?): ScheduleCreateViewModel =
        stayHomeScheduleVm(
            petRepository = StayHomeFakePetRepository(stayHomePet(homeTimezone)),
            medicationRepository = StayHomeFakeMedicationRepository(stayHomeMedication()),
            scheduleRepository = StayHomeFakeScheduleRepository(),
            doseEventRepository = StayHomeFakeDoseEventRepository(),
            notificationActuator = StayHomeFakeActuator(),
        )

    private fun unifiedVm(homeTimezone: String?): UnifiedMedicationViewModel =
        stayHomeUnifiedVm(
            petRepository = StayHomeFakePetRepository(stayHomePet(homeTimezone)),
            medicationRepository = StayHomeFakeMedicationRepository(),
            scheduleRepository = StayHomeFakeScheduleRepository(),
            doseEventRepository = StayHomeFakeDoseEventRepository(),
            notificationActuator = StayHomeFakeActuator(),
        )
}
