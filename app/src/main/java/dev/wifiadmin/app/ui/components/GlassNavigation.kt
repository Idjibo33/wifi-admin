package dev.wifiadmin.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.wifiadmin.app.ui.theme.WifiAdminGlass
import dev.wifiadmin.app.ui.theme.WifiDims

/** Top-level navigation destination for the adaptive glass navigation shell. */
data class NavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

/**
 * Floating frosted-glass pill navigation bar for compact Android screens.
 *
 * Clears system gesture insets via [navigationBarsPadding], keeps every tab
 * target >= 48 dp, and honours the system reduced-motion setting.
 */
@Composable
fun GlassFloatingNavBar(
    destinations: List<NavDestination>,
    currentRoute: String?,
    onSelect: (NavDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = WifiAdminGlass.colors
    val shape = RoundedCornerShape(WifiDims.RadiusNavPill)
    val fadeMs = rememberFadeMillis(180)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = WifiDims.Space4, vertical = WifiDims.Space3),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    BorderStroke(
                        WifiDims.BorderHairline,
                        Brush.verticalGradient(listOf(glass.navBarBorderTop, glass.navBarBorderBottom))
                    ),
                    shape
                ),
            shape = shape,
            color = glass.navBarFill,
            shadowElevation = if (glass.isDark) 8.dp else 10.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WifiDims.Space2, vertical = WifiDims.Space2),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                destinations.forEach { dest ->
                    val isSelected = currentRoute == dest.route
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) glass.navActivePill else Color.Transparent,
                        animationSpec = tween(fadeMs),
                        label = "NavPillColor",
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) glass.navActiveContent else glass.navInactiveContent,
                        animationSpec = tween(fadeMs),
                        label = "NavContentColor",
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = WifiDims.TouchMin)
                            .clip(RoundedCornerShape(WifiDims.RadiusHero))
                            .background(pillColor)
                            .semantics { selected = isSelected }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelect(dest) },
                            )
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (isSelected) dest.selectedIcon else dest.icon,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            tint = contentColor,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Vertical frosted-glass navigation rail for expanded screens (>= 600 dp).
 */
@Composable
fun GlassNavigationRail(
    destinations: List<NavDestination>,
    currentRoute: String?,
    onSelect: (NavDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = WifiAdminGlass.colors
    val shape = RoundedCornerShape(WifiDims.RadiusHero)
    val fadeMs = rememberFadeMillis(180)

    Column(
        modifier = modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = WifiDims.Space3, top = WifiDims.Space3, bottom = WifiDims.Space3)
            .width(84.dp)
            .clip(shape)
            .background(glass.navBarFill, shape)
            .border(
                BorderStroke(
                    WifiDims.BorderHairline,
                    Brush.verticalGradient(listOf(glass.navBarBorderTop, glass.navBarBorderBottom))
                ),
                shape
            )
            .padding(vertical = WifiDims.Space4, horizontal = WifiDims.Space2),
        verticalArrangement = Arrangement.spacedBy(WifiDims.Space2),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        destinations.forEach { dest ->
            val isSelected = currentRoute == dest.route
            val pillColor by animateColorAsState(
                targetValue = if (isSelected) glass.navActivePill else Color.Transparent,
                animationSpec = tween(fadeMs),
                label = "RailPillColor",
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) glass.navActiveContent else glass.navInactiveContent,
                animationSpec = tween(fadeMs),
                label = "RailContentColor",
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(WifiDims.RadiusMd))
                    .background(pillColor)
                    .semantics { selected = isSelected }
                    .clickable(
                        role = Role.Tab,
                        onClick = { onSelect(dest) },
                    )
                    .padding(vertical = WifiDims.Space2, horizontal = WifiDims.Space1),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = if (isSelected) dest.selectedIcon else dest.icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = contentColor,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = dest.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
