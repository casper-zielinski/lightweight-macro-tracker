package at.casperzielinski.macrotracker.ui.createfood

import androidx.lifecycle.SavedStateHandle
import at.casperzielinski.macrotracker.MainDispatcherRule
import at.casperzielinski.macrotracker.data.fake.FakeRepository
import at.casperzielinski.macrotracker.domain.Food
import at.casperzielinski.macrotracker.domain.Macros
import at.casperzielinski.macrotracker.domain.Meal
import at.casperzielinski.macrotracker.domain.Portion
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CreateFoodViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val repository = FakeRepository()

    @Test
    fun parseDecimalSupportsCommaAndDot() {
        assertEquals(13.5, parseDecimal("13.5")!!, 1e-9)
        assertEquals(13.5, parseDecimal("13,5")!!, 1e-9)
        assertEquals(0.25, parseDecimal(" 0,25 ")!!, 1e-9)
        assertNull(parseDecimal(""))
        assertNull(parseDecimal("1,2,3"))
        assertNull(parseDecimal("abc"))
    }

    @Test
    fun createsNewFoodWithCommaAndDotDecimals() = runTest {
        val viewModel = CreateFoodViewModel(foodId = null, foodRepository = repository, mealRepository = repository)
        val savedIds = mutableListOf<Long>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.saved.collect { savedIds += it } }

        viewModel.setName("  Oats  ")
        viewModel.setReferenceGrams("100,0")
        viewModel.setKcal("370.5")
        viewModel.setProtein("13,5")
        viewModel.setCarbs("58.7")
        viewModel.setFat("7,0")
        viewModel.save()

        val savedId = savedIds.single()
        val food = repository.getFood(savedId)!!
        assertEquals("Oats", food.name)
        assertEquals(100.0, food.referenceGrams, 1e-9)
        assertEquals(Macros(370.5, 13.5, 58.7, 7.0), food.macrosPerReference)
        // Form resets after creating a new food
        assertEquals("", viewModel.state.value.name)
        assertEquals("100", viewModel.state.value.referenceGrams)
    }

    @Test
    fun createFoodEmitsPortionWithReferenceAmountAndNoTemplate() = runTest {
        val viewModel = CreateFoodViewModel(foodId = null, foodRepository = repository, mealRepository = repository)
        viewModel.setName("Oats")
        viewModel.setKcal("370")
        viewModel.save()

        val item = viewModel.created.first() as Portion
        assertEquals("Oats", item.name)
        assertEquals(100.0, item.grams, 1e-9)
        assertTrue(repository.observeTemplates().first().isEmpty())
    }

    @Test
    fun createMealSavesFoodAndTemplate() = runTest {
        val viewModel = CreateFoodViewModel(foodId = null, foodRepository = repository, mealRepository = repository)
        viewModel.setName("Lasagne")
        viewModel.setReferenceGrams("350")
        viewModel.setKcal("500")
        viewModel.saveAsMeal()

        val item = viewModel.created.first() as Meal
        assertEquals(listOf(item.id), repository.observeTemplates().first().map { it.id })
        assertEquals("Lasagne", item.name)
        assertEquals(500.0, item.macros.kcal, 1e-9)
        assertEquals("Lasagne", repository.observeFoods().first().single().name)
    }

    @Test
    fun emptyOptionalMacrosDefaultToZero() = runTest {
        val viewModel = CreateFoodViewModel(foodId = null, foodRepository = repository, mealRepository = repository)
        viewModel.setName("Sugar")
        viewModel.setReferenceGrams("100")
        viewModel.setKcal("400")
        viewModel.setCarbs("100")
        viewModel.save()

        val food = repository.observeFoods().first().single()
        assertEquals(Macros(400.0, 0.0, 100.0, 0.0), food.macrosPerReference)
    }

    @Test
    fun invalidInputsShowErrorsAndDoNotSave() = runTest {
        val viewModel = CreateFoodViewModel(foodId = null, foodRepository = repository, mealRepository = repository)
        viewModel.setName("   ")
        viewModel.setReferenceGrams("0")
        viewModel.setKcal("-5")
        viewModel.setProtein("abc")
        viewModel.setCarbs("-1")
        viewModel.setFat("1,2,3")

        viewModel.save()

        val state = viewModel.state.value
        assertTrue(state.showValidationErrors)
        assertTrue(state.nameError)
        assertTrue(state.referenceGramsError)
        assertTrue(state.kcalError)
        assertTrue(state.proteinError)
        assertTrue(state.carbsError)
        assertTrue(state.fatError)
        assertTrue(repository.observeFoods().first().isEmpty())
    }

    @Test
    fun editsExistingFoodPrefilledAndPreservesId() = runTest {
        val id = repository.saveFood(
            Food(
                name = "Egg",
                referenceGrams = 60.0,
                macrosPerReference = Macros(90.0, 7.5, 0.6, 6.6),
            ),
        )
        val viewModel = CreateFoodViewModel(foodId = id, foodRepository = repository, mealRepository = repository)
        val savedIds = mutableListOf<Long>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.saved.collect { savedIds += it } }

        val prefilled = viewModel.state.value
        assertTrue(prefilled.isEditMode)
        assertFalse(prefilled.isLoading)
        assertEquals("Egg", prefilled.name)
        assertEquals("60", prefilled.referenceGrams)
        assertEquals("90", prefilled.kcal)
        assertEquals("7.5", prefilled.proteinG)
        assertEquals("0.6", prefilled.carbsG)
        assertEquals("6.6", prefilled.fatG)

        viewModel.setName("Large Egg")
        viewModel.setReferenceGrams("65")
        viewModel.setKcal("97,5")
        viewModel.save()

        assertEquals(listOf(id), savedIds)
        val updated = repository.getFood(id)!!
        assertEquals("Large Egg", updated.name)
        assertEquals(65.0, updated.referenceGrams, 1e-9)
        assertEquals(97.5, updated.macrosPerReference.kcal, 1e-9)
    }

    @Test
    fun unsavedInputSurvivesProcessDeath() = runTest {
        val savedState = SavedStateHandle()
        CreateFoodViewModel(foodId = null, foodRepository = repository, mealRepository = repository, savedState = savedState).run {
            setName("Oats")
            setKcal("37")
        }

        val restored = CreateFoodViewModel(foodId = null, foodRepository = repository, mealRepository = repository, savedState = savedState)

        assertEquals("Oats", restored.state.value.name)
        assertEquals("37", restored.state.value.kcal)
        restored.save()
        assertEquals("Oats", repository.observeFoods().first().single().name)
    }

    @Test
    fun unsavedEditSurvivesProcessDeath() = runTest {
        val id = repository.saveFood(
            Food(name = "Egg", referenceGrams = 60.0, macrosPerReference = Macros(90.0, 7.5, 0.6, 6.6)),
        )
        val savedState = SavedStateHandle()
        CreateFoodViewModel(foodId = id, foodRepository = repository, mealRepository = repository, savedState = savedState).setKcal("95")

        val restored = CreateFoodViewModel(foodId = id, foodRepository = repository, mealRepository = repository, savedState = savedState)

        assertEquals("Egg", restored.state.value.name)
        assertEquals("95", restored.state.value.kcal)
        assertFalse(restored.state.value.isLoading)
    }

    @Test
    fun deletingFoodRemovesItAndEmitsMissing() = runTest {
        val id = repository.saveFood(
            Food(name = "Egg", referenceGrams = 60.0, macrosPerReference = Macros(90.0, 7.5, 0.6, 6.6)),
        )
        val viewModel = CreateFoodViewModel(foodId = id, foodRepository = repository, mealRepository = repository)
        val missing = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.missing.collect { missing += it } }

        viewModel.delete()

        assertTrue(repository.observeFoods().first().isEmpty())
        assertEquals(1, missing.size)
    }

    @Test
    fun missingFoodEmitsMissingEvent() = runTest {
        val viewModel = CreateFoodViewModel(foodId = 999L, foodRepository = repository, mealRepository = repository)
        val missing = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.missing.collect { missing += it } }

        assertEquals(1, missing.size)
        assertFalse(viewModel.state.value.isLoading)
    }
}
