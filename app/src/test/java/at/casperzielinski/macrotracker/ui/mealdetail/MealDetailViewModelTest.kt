package at.casperzielinski.macrotracker.ui.mealdetail

import androidx.lifecycle.SavedStateHandle
import at.casperzielinski.macrotracker.MainDispatcherRule
import at.casperzielinski.macrotracker.data.TickingClock
import at.casperzielinski.macrotracker.data.fake.FakeRepository
import at.casperzielinski.macrotracker.domain.Food
import at.casperzielinski.macrotracker.domain.Item
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.Portion
import at.casperzielinski.macrotracker.domain.portions
import at.casperzielinski.macrotracker.domain.toDraft
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MealDetailViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 25)
    private val yesterday = today.minusDays(1)
    private val repository = FakeRepository(TickingClock())
    private lateinit var oats: Food
    private lateinit var egg: Food
    private lateinit var template: Meal

    @Before
    fun setUp() = runTest {
        oats = save("Oats", 100.0)
        egg = save("Egg", 60.0)
        val id = repository.saveTemplate(
            Meal(name = "Breakfast", portions = listOf(Portion(food = oats, grams = 50.0), Portion(food = egg, grams = 60.0)), isTemplate = true),
        )
        template = repository.getTemplate(id)!!
    }

    @Test
    fun showsPortionsAndTotals() = runTest {
        val state = logViewModel().observe(this)

        assertEquals("Breakfast", state().name)
        assertEquals(listOf("Oats" to 50.0, "Egg" to 60.0), state().portions.map { it.name to it.grams })
        assertEquals(150.0, state().macros.kcal, 1e-9)
        assertFalse(state().hasChanges)
        assertFalse(state().isLoading)
    }

    @Test
    fun amountCanBeSetInGramsOrServings() = runTest {
        val viewModel = logViewModel()
        val state = viewModel.observe(this)

        viewModel.setGrams(state().portions[0].id, 75.0)
        viewModel.setServings(state().portions[1].id, 2.5)

        assertEquals(listOf(75.0, 150.0), state().portions.map { it.grams })
        assertEquals(2.5, state().portions[1].servings, 1e-9)
        assertTrue(state().hasChanges)
    }

    @Test
    fun mealServingsScaleAllPortionsAndCanBeUndone() = runTest {
        val viewModel = logViewModel()
        val state = viewModel.observe(this)

        viewModel.setMealServings(2.0)
        assertEquals(listOf(100.0, 120.0), state().portions.map { it.grams })
        assertTrue(state().hasChanges)

        viewModel.setMealServings(0.1)
        viewModel.setMealServings(1.0)
        assertEquals(listOf(50.0, 60.0), state().portions.map { it.grams })
        assertFalse(state().hasChanges)
    }

    @Test
    fun savingALogChangesOnlyThatDay() = runTest {
        repository.log(yesterday, template)
        val viewModel = logViewModel()
        val state = viewModel.observe(this)

        viewModel.setGrams(state().portions[0].id, 75.0)
        viewModel.save()

        assertEquals(listOf("Oats" to 75.0, "Egg" to 60.0), logged(today).content())
        assertEquals(listOf("Oats" to 50.0, "Egg" to 60.0), logged(yesterday).content())
        assertEquals(template, repository.getTemplate(template.id))
        assertFalse(state().hasChanges)
    }

    @Test
    fun savingATemplateKeepsLogs() = runTest {
        repository.log(today, template)
        val viewModel = viewModel(MealDetailTarget.Template(template.id))
        val state = viewModel.observe(this)

        viewModel.rename("Big breakfast")
        viewModel.add(Portion(food = egg, grams = 120.0))
        viewModel.save()

        val saved = repository.observeTemplates().first().single()
        assertEquals("Big breakfast", saved.name)
        assertEquals(3, saved.portions.size)
        assertEquals("Breakfast", logged(today).name)
        assertTrue(state().isTemplate)
    }

    @Test
    fun unsavedChangesAreNotStored() = runTest {
        val viewModel = logViewModel()
        val state = viewModel.observe(this)

        viewModel.remove(state().portions[0].id)

        assertTrue(state().hasChanges)
        assertEquals(2, logged(today).portions.size)
    }

    @Test
    fun swapAndAddReplaceAndAppend() = runTest {
        val viewModel = logViewModel()
        val state = viewModel.observe(this)

        viewModel.swap(state().portions[0].id, Portion(food = egg, grams = 180.0))
        viewModel.add(template)
        viewModel.save()

        assertEquals(
            listOf("Egg" to 180.0, "Egg" to 60.0, "Oats" to 50.0, "Egg" to 60.0),
            logged(today).content(),
        )
    }

    @Test
    fun undoingAChangeByHandIsNoChange() = runTest {
        val viewModel = logViewModel()
        val state = viewModel.observe(this)

        viewModel.setGrams(state().portions[0].id, 75.0)
        viewModel.setGrams(state().portions[0].id, 50.0)

        assertFalse(state().hasChanges)
    }

    @Test
    fun emptyMealAndUnnamedTemplateCannotBeSaved() = runTest {
        val log = logViewModel()
        val logState = log.observe(this)
        logState().portions.forEach { log.remove(it.id) }
        assertFalse(logState().canSave)
        log.save()
        assertEquals(2, logged(today).portions.size)

        val templateViewModel = viewModel(MealDetailTarget.Template(template.id))
        val templateState = templateViewModel.observe(this)
        templateViewModel.rename(" ")
        assertFalse(templateState().canSave)
        templateViewModel.save()
        assertEquals("Breakfast", repository.getTemplate(template.id)?.name)
    }

    @Test
    fun editedFoodIsShownImmediatelyWithoutLosingChanges() = runTest {
        val viewModel = logViewModel()
        val state = viewModel.observe(this)
        viewModel.setGrams(state().portions[0].id, 100.0)

        repository.saveFood(oats.copy(macrosPerReference = Macros(400.0, 0.0, 0.0, 0.0)))

        assertEquals(400.0, state().portions[0].macros.kcal, 1e-9)
        assertEquals(100.0, state().portions[0].grams, 0.0)
        assertTrue(state().hasChanges)
    }

    @Test
    fun singleLoggedFoodStaysAPortion() = runTest {
        val id = repository.log(today, Portion(food = oats, grams = 50.0))
        val viewModel = viewModel(MealDetailTarget.Log(id))
        val state = viewModel.observe(this)
        assertEquals("", state().name)

        viewModel.setGrams(state().portions.single().id, 80.0)
        viewModel.save()

        assertEquals(80.0, (repository.getLog(id)!!.item as Portion).grams, 0.0)
    }

    @Test
    fun deletingATemplateKeepsLogsAndCloses() = runTest {
        repository.log(today, template)
        val viewModel = viewModel(MealDetailTarget.Template(template.id))
        val closed = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.closed.collect { closed += it } }

        viewModel.deleteTemplate()

        assertTrue(repository.observeTemplates().first().isEmpty())
        assertEquals("Breakfast", logged(today).name)
        assertEquals(1, closed.size)
    }

    @Test
    fun deleteTemplateDoesNothingForALog() = runTest {
        logViewModel().deleteTemplate()

        assertEquals(1, repository.observeTemplates().first().size)
        assertEquals("Breakfast", logged(today).name)
    }

    @Test
    fun changesSurviveProcessDeath() = runTest {
        val savedState = SavedStateHandle()
        val target = MealDetailTarget.Log(repository.log(today, template))
        viewModel(target, savedState).let { it.setGrams(it.observe(this)().portions[0].id, 75.0) }

        val restored = viewModel(target, savedState).observe(this)

        assertEquals(75.0, restored().portions[0].grams, 0.0)
        assertTrue(restored().hasChanges)
    }

    @Test
    fun anEntryIsPickedAsAnAdjustedCopy() = runTest {
        repository.log(yesterday, template)
        val target = MealDetailTarget.Entry(1, template.toDraft(), EntryPurpose.Log(today.toEpochDay()))
        val viewModel = viewModel(target)
        val state = viewModel.observe(this)
        val picked = mutableListOf<PickedEntry>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.picked.collect { picked += it } }
        assertEquals("Breakfast", state().name)
        assertFalse(state().hasChanges)

        viewModel.setMealServings(2.0)
        viewModel.remove(state().portions[1].id)
        viewModel.pick(logNow = true)

        assertTrue(picked.single().logNow)
        assertEquals("Breakfast", picked.single().item.name)
        assertEquals(listOf("Oats" to 100.0), picked.single().item.content())
        assertEquals(template, repository.getTemplate(template.id))
        assertEquals(listOf("Oats" to 50.0, "Egg" to 60.0), logged(yesterday).content())
    }

    @Test
    fun saveAndMissingTargetSendClosed() = runTest {
        val viewModel = logViewModel()
        viewModel.observe(this)
        val missing = viewModel(MealDetailTarget.Log(999))
        val closed = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.closed.collect { closed += "saved" } }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { missing.closed.collect { closed += "missing" } }

        viewModel.save()

        assertEquals(setOf("saved", "missing"), closed.toSet())
    }

    private suspend fun logViewModel() = viewModel(MealDetailTarget.Log(repository.log(today, template)))

    private fun viewModel(target: MealDetailTarget, savedState: SavedStateHandle = SavedStateHandle()) =
        MealDetailViewModel(target, repository, repository, repository, savedState)

    private fun MealDetailViewModel.observe(scope: TestScope): () -> MealDetailUiState {
        scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) { state.collect {} }
        return { state.value }
    }

    private suspend fun logged(date: LocalDate) = repository.observeDay(date).first().entries.single().item

    private suspend fun save(name: String, referenceGrams: Double): Food {
        val food = Food(name = name, referenceGrams = referenceGrams, macrosPerReference = Macros(100.0, 1.0, 2.0, 3.0))
        return food.copy(id = repository.saveFood(food))
    }

    private fun Item.content() = portions.map { it.name to it.grams }
}
