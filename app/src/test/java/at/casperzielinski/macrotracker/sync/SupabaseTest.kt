package at.casperzielinski.macrotracker.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import at.casperzielinski.macrotracker.domain.LogSource
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SupabaseTest {
    private val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("test", Context.MODE_PRIVATE)
    private val server = FakeSupabaseServer()
    private val clock = object : Clock() {
        var now: Instant = Instant.parse("2026-12-31T20:00:00Z")
        override fun instant() = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?) = this
    }
    private val supabase = Supabase(prefs, server, clock)

    @Test
    fun signsInWithTheCodeAndStaysSignedIn() = runTest {
        assertNull(supabase.user.value)
        supabase.sendCode("casper@example.com")
        assertEquals("otp_expired", failure { supabase.signIn("casper@example.com", "000000") }.code)
        assertNull(supabase.user.value)

        supabase.signIn("casper@example.com", FakeSupabaseServer.CODE)

        val user = User(FakeSupabaseServer.USER_ID, "casper@example.com")
        assertEquals(user, supabase.user.value)
        assertEquals(user, Supabase(prefs, server, clock).user.value)
    }

    @Test
    fun itemsSurviveTheRoundtrip() = runTest {
        signIn()
        val items = List(250) { item(it) }
        supabase.put(items)
        val before = supabase.list()
        assertEquals(items.map { it.id to it.date }.toSet(), before.map { it.id to it.date }.toSet())
        assertEquals(items.toSet(), supabase.get(items.map { it.id }).toSet())

        val changed = items[0].copy(name = "Changed", section = null)
        supabase.put(listOf(changed))
        assertEquals(listOf(changed), supabase.get(listOf(changed.id)))
        assertEquals("only its version changes", listOf(changed.id), (supabase.list() - before.toSet()).map { it.id })

        supabase.delete(items.drop(1).map { it.id })
        assertEquals(listOf(changed.id), supabase.list().map { it.id })
    }

    @Test
    fun longListsAreReadCompletely() = runTest {
        signIn()
        supabase.put(List(2_000) { item(it) })
        assertEquals(2_000, supabase.list().map { it.id }.toSet().size)
    }

    @Test
    fun anExpiredSessionIsRenewed() = runTest {
        signIn()
        clock.now = clock.now.plusSeconds(3_590)
        assertTrue(supabase.list().isEmpty())
        assertEquals(1, server.requests.count { "grant_type=refresh_token" in it.url })
        assertTrue(supabase.list().isEmpty())
        assertEquals(1, server.requests.count { "grant_type=refresh_token" in it.url })
    }

    @Test
    fun aRejectedSessionSignsOut() = runTest {
        signIn()
        server.acceptsRefresh = false
        clock.now = clock.now.plusSeconds(4_000)
        assertEquals(Supabase.SIGNED_OUT, failure { supabase.list() }.code)
        assertNull(supabase.user.value)
    }

    @Test
    fun beingOfflineKeepsTheSessionButSigningOutWorks() = runTest {
        signIn()
        server.isOffline = true
        clock.now = clock.now.plusSeconds(4_000)
        val error = runCatching { supabase.list() }.exceptionOrNull()
        assertTrue(error is IOException && error !is SupabaseException)
        assertEquals(FakeSupabaseServer.USER_ID, supabase.user.value?.id)

        supabase.signOut()
        assertNull(supabase.user.value)
        assertNull(Supabase(prefs, server, clock).user.value)
    }

    @Test
    fun nothingIsSentWithoutAnAccount() = runTest {
        assertEquals(Supabase.SIGNED_OUT, failure { supabase.list() }.code)
        assertEquals(Supabase.SIGNED_OUT, failure { supabase.put(listOf(item(1))) }.code)
        assertTrue(server.requests.isEmpty())
    }

    private suspend fun signIn() = supabase.signIn("casper@example.com", FakeSupabaseServer.CODE)

    private suspend fun failure(block: suspend () -> Unit): SupabaseException = try {
        block()
        throw AssertionError("Expected a failure")
    } catch (e: SupabaseException) {
        e
    }

    private fun item(index: Int) = SharedLog(
        id = UUID.randomUUID().toString(),
        date = "2026-12-31",
        loggedAtMillis = 1_798_750_000_123 + index,
        source = if (index % 2 == 0) LogSource.PHONE else LogSource.WEB,
        section = "Frühstück".takeIf { index % 3 == 0 },
        name = "Bowl \"$index\"".takeIf { index % 5 == 0 },
        portions = listOf(SharedPortion(33.3, SharedFood("f$index", "Öats", 100.0, 372.5, 13.5, 58.7, 7.0))),
    )
}
