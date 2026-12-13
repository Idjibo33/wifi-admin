package dev.wifiadmin.app.ui.settings

import dev.wifiadmin.app.data.ConnectionState
import dev.wifiadmin.app.data.RouterAdapter
import dev.wifiadmin.app.data.RouterRepository
import dev.wifiadmin.app.data.SettingsStorage
import dev.wifiadmin.app.data.ThemeMode
import dev.wifiadmin.router.DeviceSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeSettingsStorage(
        initial: String = "admin",
        initialTheme: ThemeMode = ThemeMode.SYSTEM,
    ) : SettingsStorage {
        private val _username = MutableStateFlow(initial)
        override val username: Flow<String> = _username.asStateFlow()
        private val _themeMode = MutableStateFlow(initialTheme)
        override val themeMode: Flow<ThemeMode> = _themeMode.asStateFlow()
        val saved = mutableListOf<String>()
        val savedThemes = mutableListOf<ThemeMode>()

        override suspend fun saveUsername(username: String) {
            val trimmed = username.trim()
            saved += trimmed
            _username.value = trimmed
        }

        override suspend fun saveThemeMode(mode: ThemeMode) {
            savedThemes += mode
            _themeMode.value = mode
        }
    }

    private class FakeAdapter : RouterAdapter {
        override val displayName = "Fake"
        var disconnectCalls = 0
        override suspend fun connect(host: String, username: String, password: String) = true
        override suspend fun fetchDevices() = DeviceSnapshot(emptyList())
        override fun disconnect() { disconnectCalls++ }
    }

    @Test
    fun `loads stored username and saves edited username with confirmation`() = runTest(dispatcher) {
        val storage = FakeSettingsStorage(initial = "operator")
        val repo = RouterRepository(FakeAdapter(), dispatcher)
        val vm = SettingsViewModel(repo, storage)
        advanceUntilIdle()

        assertEquals("operator", vm.state.value.username)
        assertFalse(vm.state.value.savedConfirmation)

        vm.onUsernameChanged("  root  ")
        assertFalse(vm.state.value.savedConfirmation)

        vm.save()
        advanceUntilIdle()

        assertEquals(listOf("root"), storage.saved)
        assertEquals("root", vm.state.value.username)
        assertFalse(vm.state.value.isSaving)
        assertTrue(vm.state.value.savedConfirmation)

        // Editing again clears the saved confirmation banner.
        vm.onUsernameChanged("admin")
        assertFalse(vm.state.value.savedConfirmation)
    }

    @Test
    fun `disconnect clears repository session and invokes callback`() = runTest(dispatcher) {
        val adapter = FakeAdapter()
        val repo = RouterRepository(adapter, dispatcher)
        repo.connect("192.168.1.1", "admin", "secret")
        assertEquals(ConnectionState.Connected, repo.state.value.connection)

        val vm = SettingsViewModel(repo, FakeSettingsStorage())
        var callbackInvoked = false

        vm.disconnect { callbackInvoked = true }
        advanceUntilIdle()

        assertTrue(callbackInvoked)
        assertEquals(1, adapter.disconnectCalls)
        assertEquals(ConnectionState.Disconnected, repo.state.value.connection)
    }

    @Test
    fun `loads stored theme mode and persists changes immediately`() = runTest(dispatcher) {
        val storage = FakeSettingsStorage(initialTheme = ThemeMode.DARK)
        val repo = RouterRepository(FakeAdapter(), dispatcher)
        val vm = SettingsViewModel(repo, storage)
        advanceUntilIdle()

        assertEquals(ThemeMode.DARK, vm.state.value.themeMode)

        vm.onThemeModeChanged(ThemeMode.LIGHT)
        advanceUntilIdle()

        assertEquals(ThemeMode.LIGHT, vm.state.value.themeMode)
        assertEquals(listOf(ThemeMode.LIGHT), storage.savedThemes)
    }
}
