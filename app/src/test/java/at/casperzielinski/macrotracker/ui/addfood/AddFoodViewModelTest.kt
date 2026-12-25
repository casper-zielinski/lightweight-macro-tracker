package at.casperzielinski.macrotracker.ui.addfood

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
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddFoodViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 25)
    private val selectedDay = today.plusDays(2)
    private val repository = FakeRepository(TickingClock())

    // Liste und Suche

    @Test
    fun withoutQueryRecentsComeBeforeNeverLoggedFoods() = test {
        val egg = save("Egg", 60.0)
        val oats = save("Oats")
        save("Banana")
        repository.log(today, Portion(food = oats, grams = 50.0))
        repository.log(today, meal(null, Portion(food = oats, grams = 50.0), Portion(food = egg, grams = 60.0)))

        val state = viewModel().observe(this)

        assertEquals(
            listOf(listOf("Oats", "Egg"), listOf("Oats"), listOf("Banana"), listOf("Egg")),
            state().entries.map { it.item.foodNames() },
        )
        assertEquals(listOf(today, today, null, null), state().entries.map { it.lastLoggedOn })
    }

    @Test
    fun searchFindsFoodsAndMealsByNameAndContent() = test {
        val oats = save("Oats")
        val egg = save("Egg")
        val rice = save("Rice")
        repository.saveTemplate(meal("Breakfast", Portion(food = oats, grams = 50.0), Portion(food = egg, grams = 60.0)))
        repository.log(today, meal(null, Portion(food = rice, grams = 50.0), Portion(food = egg, grams = 60.0)))
        val viewModel = viewModel()
        val state = viewModel.observe(this)

        viewModel.setQuery("eGG ")
        assertEquals(
            listOf(listOf("Rice", "Egg"), listOf("Oats", "Egg"), listOf("Egg")),
            state().entries.map { it.item.foodNames() },
        )

        viewModel.setQuery("break")
        assertEquals(listOf("Breakfast"), state().entries.map { it.item.name })
        assertEquals(listOf("Breakfast"), state().myMeals.map { it.item.name })

        viewModel.setQuery("rice")
        assertTrue(state().myMeals.isEmpty())
    }

    @Test
    fun loggedTemplateIsListedOnce() = test {
        val oats = save("Oats")
        val id = repository.saveTemplate(meal("Breakfast", Portion(food = oats, grams = 50.0)))
        repository.log(today, repository.getTemplate(id)!!)
        val viewModel = viewModel()
        val state = viewModel.observe(this)

        viewModel.setQuery("breakfast")

        assertEquals(1, state().entries.size)
    }

    @Test
    fun entryKeysAreUniqueEvenForEqualTemplates() = test {
        val oats = save("Oats")
        repeat(2) { repository.saveTemplate(meal("Breakfast", Portion(food = oats, grams = 50.0))) }

        val state = viewModel().observe(this)

        assertEquals(2, state().myMeals.distinctBy { it.key }.size)
    }

    @Test
    fun defaultGramsAreLastUsedOrReference() = test {
        val oats = save("Oats")
        save("Egg", referenceGrams = 60.0)
        repository.log(today, meal(null, Portion(food = oats, grams = 45.0), Portion(food = oats, grams = 45.0)))
        val viewModel = viewModel()
        val state = viewModel.observe(this)

        viewModel.setQuery("egg")
        assertEquals(60.0, (state().entries.single().item as Portion).grams, 0.0)

        viewModel.setQuery("oats")
        assertEquals(45.0, state().entries.map { it.item }.filterIsInstance<Portion>().single().grams, 0.0)
    }

    @Test
    fun recentFoodUsesGramsOfALaterMeal() = test {
        val oats = save("Oats")
        repository.log(today, Portion(food = oats, grams = 50.0))
        repository.log(today, meal("Breakfast", Portion(food = oats, grams = 80.0)))

        val state = viewModel().observe(this)

        assertEquals(listOf(80.0, 80.0), state().entries.map { it.item.portions.single().grams })
    }

    // Loggen

    @Test
    fun logUsesTheSelectedDay() = test {
        val oats = save("Oats")
        val viewModel = viewModel()
        val events = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.logged.collect { events += it } }

        viewModel.log(Portion(food = oats, grams = 70.0))

        assertEquals(70.0, (loggedItems().single() as Portion).grams, 0.0)
        assertTrue(repository.observeDay(today).first().entries.isEmpty())
        assertEquals(1, events.size)
    }

    @Test
    fun doubleTapLogsOnce() = test {
        val oats = save("Oats")
        val viewModel = viewModel()

        repeat(2) { viewModel.log(Portion(food = oats, grams = 70.0)) }
        assertEquals(1, loggedItems().size)

        advanceTimeBy(1_001)
        viewModel.log(Portion(food = oats, grams = 70.0))
        assertEquals(2, loggedItems().size)
    }

    // Your Meal

    @Test
    fun yourMealCollectsPortionsWithoutLogging() = test {
        val oats = save("Oats")
        val egg = save("Egg", 60.0)
        val viewModel = viewModel()
        val state = viewModel.observe(this)

        viewModel.addToMeal(Portion(food = oats, grams = 50.0))
        viewModel.addToMeal(meal("Eggs", Portion(food = egg, grams = 60.0), Portion(food = egg, grams = 120.0)))

        assertEquals(3, state().yourMeal.portions.size)
        assertEquals(50.0 + 100.0 + 200.0, state().yourMeal.macros.kcal, 1e-9)
        assertTrue(loggedItems().isEmpty())
    }

    @Test
    fun yourMealPortionsCanBeChangedAndRemoved() = test {
        val oats = save("Oats")
        val viewModel = viewModel()
        val state = viewModel.observe(this)
        repeat(2) { viewModel.addToMeal(Portion(food = oats, grams = 50.0)) }

        viewModel.setGrams(state().yourMeal.portions[1].id, 80.0)
        viewModel.removeFromMeal(state().yourMeal.portions[0].id)

        assertEquals(listOf(80.0), state().yourMeal.portions.map { it.grams })
    }

    @Test
    fun quickSaveLogsUnnamedMealWithoutTemplate() = test {
        val oats = save("Oats")
        val viewModel = viewModel()
        val state = viewModel.observe(this)
        repeat(2) { viewModel.addToMeal(Portion(food = oats, grams = 50.0)) }

        viewModel.quickSave()

        val logged = loggedItems().single() as Meal
        assertNull(logged.name)
        assertEquals(2, logged.portions.size)
        assertTrue(repository.observeTemplates().first().isEmpty())
        assertTrue(state().yourMeal.portions.isEmpty())
    }

    @Test
    fun quickSaveWithNameAlsoCreatesATemplate() = test {
        val oats = save("Oats")
        val viewModel = viewModel()
        val state = viewModel.observe(this)
        viewModel.addToMeal(Portion(food = oats, grams = 50.0))
        viewModel.setMealName(" Breakfast ")

        viewModel.quickSave()

        assertEquals("Breakfast", loggedItems().single().name)
        assertEquals(listOf("Breakfast"), repository.observeTemplates().first().map { it.name })
        assertEquals("", state().yourMeal.name)
    }

    @Test
    fun quickSaveTwiceLogsOnceAndEmptyMealIsIgnored() = test {
        val oats = save("Oats")
        val viewModel = viewModel()
        viewModel.addToMeal(Portion(food = oats, grams = 50.0))

        viewModel.quickSave()
        viewModel.quickSave()

        assertEquals(1, loggedItems().size)
    }

    @Test
    fun yourMealSurvivesProcessDeathAndShowsEditedFoods() = test {
        val oats = save("Oats")
        val savedState = SavedStateHandle()
        viewModel(savedState).run {
            addToMeal(Portion(food = oats, grams = 50.0))
            setMealName("Breakfast")
        }
        repository.saveFood(oats.copy(macrosPerReference = Macros(400.0, 0.0, 0.0, 0.0)))

        val restored = viewModel(savedState).observe(this)

        assertEquals("Breakfast", restored().yourMeal.name)
        assertEquals(200.0, restored().yourMeal.macros.kcal, 1e-9)
    }

    private fun test(block: suspend TestScope.() -> Unit) = runTest { block() }

    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()) =
        AddFoodViewModel(selectedDay, repository, repository, repository, savedState)

    private fun AddFoodViewModel.observe(scope: TestScope): () -> AddFoodUiState {
        scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) { state.collect {} }
        return { state.value }
    }

    private suspend fun loggedItems() = repository.observeDay(selectedDay).first().entries.map { it.item }

    private suspend fun save(name: String, referenceGrams: Double = 100.0): Food {
        val food = Food(name = name, referenceGrams = referenceGrams, macrosPerReference = Macros(100.0, 1.0, 2.0, 3.0))
        return food.copy(id = repository.saveFood(food))
    }

    private fun meal(name: String?, vararg portions: Portion) =
        Meal(name = name, portions = portions.toList(), isTemplate = false)

    private fun Item.foodNames() = portions.map { it.name }
}
