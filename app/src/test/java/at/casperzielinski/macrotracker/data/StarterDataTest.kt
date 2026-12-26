package at.casperzielinski.macrotracker.data

import at.casperzielinski.macrotracker.data.fake.FakeRepository
import at.casperzielinski.macrotracker.data.seed.addStarterData
import at.casperzielinski.macrotracker.data.seed.starterFoods
import at.casperzielinski.macrotracker.data.seed.starterMeals
import at.casperzielinski.macrotracker.domain.Macros
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class StarterDataTest {
    private val repository = FakeRepository()

    @Test
    fun addsAllFoodsAndMealsOnlyOnce() = runTest {
        addStarterData(repository, repository)
        addStarterData(repository, repository)

        assertEquals(starterFoods.size, repository.observeFoods().first().size)
        assertEquals(starterMeals.size, repository.observeTemplates().first().size)
    }

    @Test
    fun keepsExistingFoodWithSameName() = runTest {
        val own = starterFoods.first().copy(name = "OATS (raw weighed)", macrosPerReference = Macros(1.0, 1.0, 1.0, 1.0))
        val id = repository.saveFood(own)

        addStarterData(repository, repository)

        assertEquals(own.copy(id = id), repository.getFood(id))
        assertEquals(starterFoods.size, repository.observeFoods().first().size)
    }

    @Test
    fun doesNotBringBackHiddenFood() = runTest {
        addStarterData(repository, repository)
        val used = repository.observeTemplates().first().first().portions.first().food
        repository.deleteFood(used.id)

        addStarterData(repository, repository)

        assertFalse(repository.observeFoods().first().any { it.name == used.name })
    }
}
