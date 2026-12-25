package at.casperzielinski.macrotracker.data

import at.casperzielinski.macrotracker.data.fake.FakeRepository

class FakeRepositoryTest : RepositoryContractTest() {
    private val repository = FakeRepository(TickingClock())
    override val foods = repository
    override val meals = repository
    override val logs = repository
}
