package dev.wifiadmin.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Watch
import dev.wifiadmin.app.data.DeviceIdentity
import dev.wifiadmin.app.data.DeviceMetadata
import dev.wifiadmin.app.data.diagnostics.NetworkHealthAnalyzer
import dev.wifiadmin.app.ui.devices.DeviceRow
import dev.wifiadmin.router.DevicePresence
import dev.wifiadmin.router.DeviceSignal
import dev.wifiadmin.router.DeviceSnapshot
import dev.wifiadmin.router.RouterDevice
import dev.wifiadmin.router.WifiBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceVisualsAndPlaceholderTest {

    @Test
    fun isPlaceholderNameDetectsAsteriskAndCommonRouterPlaceholders() {
        listOf("", "   ", "*", " * ", "-", "--", "?", "Unknown Device", "unknown", "NONE", "null").forEach { raw ->
            assertTrue("Expected placeholder for '$raw'", DeviceIdentity.isPlaceholderName(raw))
        }
        assertTrue(DeviceIdentity.isPlaceholderName(null))
        assertFalse(DeviceIdentity.isPlaceholderName("Pixel 7 Pro"))
        assertFalse(DeviceIdentity.isPlaceholderName("MacBook-Pro"))
    }

    @Test
    fun deviceRowReplacesAsteriskWithGenericLabel() {
        val device = RouterDevice(
            mac = "aa:bb:cc:dd:ee:01",
            ip = "192.168.1.42",
            name = "*",
            bands = setOf(WifiBand.BAND_5_GHZ),
            signal = null,
            interfaceName = "wl1",
            leaseExpiry = null,
            ipv6 = null,
            presence = DevicePresence.ACTIVE,
        )

        val unnamedRow = DeviceRow(device = device, metadata = null)
        assertEquals(DeviceMetadata.UNNAMED_DEVICE_LABEL, unnamedRow.displayName)
        assertNull(unnamedRow.originalName)

        val aliasedRow = DeviceRow(
            device = device,
            metadata = DeviceMetadata(
                key = "aa:bb:cc:dd:ee:01",
                customName = "Bureau",
                lastSeenMillis = null,
            ),
        )
        assertEquals("Bureau", aliasedRow.displayName)
        assertNull(aliasedRow.originalName)
    }

    @Test
    fun deviceCategoryIconMatchesSpecificClassesBeforeGenericSmartphoneBrands() {
        assertEquals(Icons.Default.TabletMac, deviceCategoryIcon("Galaxy Tab S9"))
        assertEquals(Icons.Default.TabletMac, deviceCategoryIcon("Huawei MatePad"))
        assertEquals(Icons.Default.Watch, deviceCategoryIcon("Galaxy Watch 6"))
        assertEquals(Icons.Default.Watch, deviceCategoryIcon("Pixel Watch 3"))
        assertEquals(Icons.Default.Tv, deviceCategoryIcon("Samsung TV Salon"))
        assertEquals(Icons.Default.Tv, deviceCategoryIcon("Android TV"))
        assertEquals(Icons.Default.Laptop, deviceCategoryIcon("MacBook Pro"))
        assertEquals(Icons.Default.Print, deviceCategoryIcon("HP LaserJet"))
        assertEquals(Icons.Default.SportsEsports, deviceCategoryIcon("PlayStation 5"))
        assertEquals(Icons.Default.Smartphone, deviceCategoryIcon("Pixel 7 Pro"))
        assertEquals(Icons.Default.Smartphone, deviceCategoryIcon("iPhone de Marie"))
        assertEquals(Icons.Default.Lan, deviceCategoryIcon("Appareil sans nom", isCabled = true))
        assertEquals(Icons.Default.Devices, deviceCategoryIcon("Appareil sans nom", isCabled = false))
    }

    @Test
    fun networkHealthAnalyzerReplacesAsteriskPlaceholderOnWeakDevices() {
        val device = RouterDevice(
            mac = "aa:bb:cc:dd:ee:99",
            ip = "192.168.1.99",
            name = "*",
            bands = setOf(WifiBand.BAND_2_4_GHZ),
            signal = DeviceSignal(rssiDbm = -82, txRateMbps = "24", rxRateMbps = "18", ssid = null),
            interfaceName = "wl0",
            leaseExpiry = null,
            ipv6 = null,
            presence = DevicePresence.ACTIVE,
        )
        val snapshot = DeviceSnapshot(devices = listOf(device), capturedAtMillis = 1000L)

        val summaryNoAlias = NetworkHealthAnalyzer.analyze(snapshot = snapshot)
        assertEquals(1, summaryNoAlias.weakSignalDevices.size)
        assertEquals(DeviceMetadata.UNNAMED_DEVICE_LABEL, summaryNoAlias.weakSignalDevices.first().displayName)

        val summaryWithAlias = NetworkHealthAnalyzer.analyze(
            snapshot = snapshot,
            customNames = mapOf("aa:bb:cc:dd:ee:99" to "Caméra jardin"),
        )
        assertEquals("Caméra jardin", summaryWithAlias.weakSignalDevices.first().displayName)
    }
}
