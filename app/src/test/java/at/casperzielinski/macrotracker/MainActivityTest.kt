package at.casperzielinski.macrotracker

import android.content.pm.PackageManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @Test
    fun appStarts() {
        ActivityScenario.launch(MainActivity::class.java).close()
    }

    @Test
    fun appOnlyRequestsInternet() {
        val context = ApplicationProvider.getApplicationContext<MacroTrackerApp>()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requested = info.requestedPermissions.orEmpty().filter { it.startsWith("android.permission.") }

        assertEquals(listOf("android.permission.INTERNET"), requested)
    }
}
