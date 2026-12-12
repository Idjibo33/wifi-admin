package dev.wifiadmin.app.ui.components

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.wifiadmin.app.ui.theme.WifiAdminGlass
import dev.wifiadmin.app.ui.theme.WifiDims
import java.util.Locale

private val BadgeShape = RoundedCornerShape(WifiDims.RadiusSm)

/**
 * Resolves the local Android device name (Settings.Global.DEVICE_NAME on API 25+,
 * falling back to [Build.MODEL]) without requiring any additional permission.
 */
@Composable
fun rememberLocalPhoneName(): String {
    val context = LocalContext.current
    return remember(context) {
        val settingName = runCatching {
            Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
        }.getOrNull()?.trim().orEmpty()
        settingName.ifEmpty {
            Build.MODEL?.trim().orEmpty().ifEmpty { "Téléphone Android" }
        }
    }
}

/**
 * Picks an illustrative Material icon matching the device name, alias or wired state.
 *
 * Specific device classes (tablets, watches, TVs, printers, consoles, speakers,
 * cameras, routers, laptops/PCs) are matched before generic smartphone brand names
 * so devices like "Galaxy Tab", "Samsung TV", "Android TV" or "Pixel Watch"
 * receive the right icon.
 */
fun deviceCategoryIcon(
    displayName: String,
    originalName: String? = null,
    isCabled: Boolean = false,
): ImageVector {
    val combined = buildString {
        append(displayName)
        if (!originalName.isNullOrBlank()) {
            append(' ')
            append(originalName)
        }
    }.lowercase(Locale.ROOT)

    return when {
        combined.containsAny("ipad", "tablet", "tablette", "galaxy tab", "matepad") ->
            Icons.Default.TabletMac

        combined.containsAny("watch", "montre", "garmin", "fitbit") ->
            Icons.Default.Watch

        combined.containsAny(
            "apple tv", "apple-tv", "appletv", "chromecast", "firetv", "fire-tv",
            "roku", "shield", "bravia", "webos", "tizen", "smarttv", "smart-tv",
            "android tv", "google tv", "tv", "télé"
        ) -> Icons.Default.Tv

        combined.containsAny("printer", "imprimante", "epson", "canon", "brother", "laserjet", "deskjet", "officejet") ->
            Icons.Default.Print

        combined.containsAny("playstation", "ps4", "ps5", "xbox", "nintendo", "switch", "steamdeck", "console") ->
            Icons.Default.SportsEsports

        combined.containsAny("homepod", "sonos", "bose", "echo", "alexa", "enceinte", "speaker", "nest audio") ->
            Icons.Default.Speaker

        combined.containsAny("camera", "caméra", "ring", "blink", "tapo", "wyze", "arlo", "ezviz", "hikvision") ->
            Icons.Default.Videocam

        combined.containsAny("router", "routeur", "repeater", "répéteur", "mesh", "gateway", "bridge", "orbi") ->
            Icons.Default.Router

        combined.containsAny(
            "macbook", "laptop", "thinkpad", "zenbook", "xps", "surface",
            "portable", "notebook", "chromebook", "hp-envy", "spectre", "latitude"
        ) -> Icons.Default.Laptop

        combined.containsAny(
            "imac", "desktop", "ordinateur", "poste", "workstation", "pc-",
            "-pc", "ubuntu", "linux", "windows", "dell", "asus", "lenovo", "acer", "mac-mini"
        ) -> Icons.Default.Computer

        combined.containsAny(
            "iphone", "pixel", "galaxy", "samsung", "redmi", "xiaomi", "poco",
            "oneplus", "oppo", "huawei", "honor", "realme", "motorola", "moto",
            "nokia", "sony xperia", "telephone", "téléphone", "phone", "mobile", "android"
        ) -> Icons.Default.Smartphone

        isCabled -> Icons.Default.Lan
        else -> Icons.Default.Devices
    }
}

private fun String.containsAny(vararg tokens: String): Boolean =
    tokens.any { token -> this.contains(token) }

/**
 * Compact frosted-glass icon medallion used on device cards and detail headers.
 */
@Composable
fun DeviceIconBadge(
    icon: ImageVector,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    val glass = WifiAdminGlass.colors
    val borderStroke = remember(glass) {
        BorderStroke(
            WifiDims.BorderHairline,
            Brush.verticalGradient(listOf(glass.borderTop, glass.borderBottom)),
        )
    }
    val bgColor = if (highlighted) glass.navActivePill else glass.pillFill
    val tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .size(40.dp)
            .clip(BadgeShape)
            .background(bgColor, BadgeShape)
            .border(borderStroke, BadgeShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = tint,
        )
    }
}
