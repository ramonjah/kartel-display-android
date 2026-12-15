package com.kartel.display.sync

import android.util.Log
import com.kartel.display.network.DisplayApi
import com.kartel.display.network.Layout
import com.kartel.display.network.ScreenConfigResponse
import com.kartel.display.storage.ConfigCache
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ScreenSyncManagerTest {
    private val api = mockk<DisplayApi>()
    private val cache = mockk<ConfigCache>(relaxUnitFun = true)
    private val menu = ScreenConfigResponse(ok = true, layout_version = 1, layout = Layout(id = "menu"))

    @Before
    fun mockAndroidLog() {
        mockkStatic(Log::class)
        every { Log.w(any(), any<String>()) } returns 0
    }

    @After
    fun restoreAndroidLog() {
        unmockkStatic(Log::class)
    }

    @Test
    fun cachedMenuSurvivesConsecutiveTimeoutsAndRefreshesAfterRecovery() = runTest {
        every { cache.load() } returns menu
        var online = false
        val updatedMenu = menu.copy(layout_version = 2)
        coEvery { api.getScreenConfig("test-device") } coAnswers {
            if (!online) throw requestTimeout()
            updatedMenu
        }
        val sync = ScreenSyncManager(api, cache, client = mockk())

        sync.start(backgroundScope, "test-device")
        runCurrent()
        advanceTimeBy(60_000)
        runCurrent()

        assertEquals(menu, sync.config.value)
        assertNull(sync.errorMessage.value)
        coVerify(exactly = 2) { api.getScreenConfig("test-device") }
        verify(exactly = 0) { cache.save(any()) }

        online = true
        advanceTimeBy(60_000)
        runCurrent()

        assertEquals(updatedMenu, sync.config.value)
        verify(exactly = 1) { cache.save(updatedMenu) }
    }

    @Test
    fun firstSuccessfulRetryClearsTheErrorWhenThereIsNoCache() = runTest {
        every { cache.load() } returns null
        coEvery { api.getScreenConfig("test-device") } throws requestTimeout() andThen menu
        val sync = ScreenSyncManager(api, cache, client = mockk())

        sync.start(backgroundScope, "test-device")
        runCurrent()
        assertNull(sync.config.value)
        assertNotNull(sync.errorMessage.value)

        advanceTimeBy(60_000)
        runCurrent()

        assertEquals(menu, sync.config.value)
        assertNull(sync.errorMessage.value)
    }

    private fun requestTimeout() = HttpRequestTimeoutException("https://example.invalid", 10_000)
}
