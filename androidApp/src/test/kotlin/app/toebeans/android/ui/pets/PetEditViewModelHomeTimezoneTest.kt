package app.toebeans.android.ui.pets

import app.toebeans.core.data.PetRepository
import app.toebeans.core.model.Pet
import app.toebeans.core.model.Species
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Home-timezone contracts for [PetEditViewModel] (ADR-0007 travel mode).
 *
 * Regression guard for the create-path bug: the Add Pet form collects a home timezone,
 * but persistence kept it only for edits. After the fix the ViewModel carries the zone
 * in its state, so save() persists it on create, keeps null when the field is blank,
 * and preserves the stored zone on an untouched edit — with a single upsert and no
 * schedule writes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PetEditViewModelHomeTimezoneTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `edit preserves the stored home timezone when the field is untouched`() =
        runTest {
            val repo = HomeTimezonePetRepo(seedPet("pet-1", "Rufus", homeTimezone = "America/New_York"))
            val vm = PetEditViewModel(repo)
            vm.load("pet-1")
            assertTrue(vm.save())
            assertEquals("America/New_York", repo.getById("pet-1")!!.homeTimezone)
        }

    @Test
    fun `create with a valid home timezone persists it on the new pet`() =
        runTest {
            val repo = HomeTimezonePetRepo()
            val vm = PetEditViewModel(repo)
            vm.onNameChange("Rex")
            vm.onHomeTimezoneChange("America/New_York")
            assertTrue(vm.save())
            val saved = repo.observeAll().first().single()
            assertEquals("America/New_York", saved.homeTimezone)
        }

    @Test
    fun `create with a blank home timezone stores null`() =
        runTest {
            val repo = HomeTimezonePetRepo()
            val vm = PetEditViewModel(repo)
            vm.onNameChange("Rex")
            vm.onHomeTimezoneChange("America/New_York")
            vm.onHomeTimezoneChange("")
            assertTrue(vm.save())
            val saved =
                repo
                    .observeAll()
                    .first()
                    .single()
            assertNull(saved.homeTimezone)
        }

    @Test
    fun `invalid home timezone marks the field invalid so Save stays disabled`() =
        runTest {
            val repo = HomeTimezonePetRepo()
            val vm = PetEditViewModel(repo)
            vm.onNameChange("Rex")
            vm.onHomeTimezoneChange("Mars/Olympus_Mons")
            assertFalse(vm.state.value.homeTimezoneValid)
            // Typing a valid zone clears the invalid flag again.
            vm.onHomeTimezoneChange("America/New_York")
            assertTrue(vm.state.value.homeTimezoneValid)
        }
}

private fun seedPet(
    id: String,
    name: String,
    homeTimezone: String? = null,
): Pet =
    Pet(
        id = id,
        name = name,
        species = Species.DOG,
        birthdate = LocalDate(2020, 1, 1),
        weightKg = 10.0,
        notes = null,
        createdAt = Clock.System.now(),
        archivedAt = null,
        homeTimezone = homeTimezone,
    )

private class HomeTimezonePetRepo(
    initial: Pet? = null,
) : PetRepository {
    private val store =
        MutableStateFlow(if (initial != null) mapOf(initial.id to initial) else emptyMap<String, Pet>())

    override fun observeAll(): Flow<List<Pet>> = store.asStateFlow().map { it.values.toList() }

    override fun observeById(id: String): Flow<Pet?> = store.asStateFlow().map { it[id] }

    override suspend fun getById(id: String): Pet? = store.value[id]

    override suspend fun upsert(pet: Pet) {
        store.update { it + (pet.id to pet) }
    }

    override suspend fun delete(id: String) {
        store.update { it - id }
    }
}
