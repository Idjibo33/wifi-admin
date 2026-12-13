package dev.wifiadmin.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.wifiadmin.app.ui.theme.WifiAdminGlass
import dev.wifiadmin.app.ui.theme.WifiDims
import dev.wifiadmin.app.ui.theme.WifiMotion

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
    val hazeState = LocalHazeState.current
    val shape = RoundedCornerShape(WifiDims.RadiusNavPill)
    val fadeMs = rememberFadeMillis(WifiMotion.DurationShort)
    val borderStroke = remember(glass) {
        BorderStroke(
            WifiDims.BorderHairline,
            Brush.verticalGradient(listOf(glass.navBarBorderTop, glass.navBarBorderBottom))
        )
    }

    val blurModifier = if (hazeState != null) {
        Modifier.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = glass.navBarFill,
                tint = HazeTint(glass.navBarFill.copy(alpha = if (glass.isDark) 0.55f else 0.62f)),
                blurRadius = 20.dp,
            ),
        )
    } else {
        Modifier
    }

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
                .clip(shape)
                .then(blurModifier)
                .border(borderStroke, shape),
            shape = shape,
            color = if (hazeState != null) Color.Transparent else glass.navBarFill,
            shadowElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WifiDims.Space2, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(WifiDims.Space1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                destinations.forEach { dest ->
                    val isSelected = currentRoute == dest.route
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) glass.navActivePill else Color.Transparent,
                        animationSpec = tween(fadeMs, easing = WifiMotion.StandardEasing),
                        label = "NavPillColor",
                    )
                    val pillWidth by animateDpAsState(
                        targetValue = if (isSelected) 56.dp else 36.dp,
                        animationSpec = tween(fadeMs, easing = WifiMotion.StandardEasing),
                        label = "NavPillWidth",
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) glass.navActiveContent else glass.navInactiveContent,
                        animationSpec = tween(fadeMs, easing = WifiMotion.StandardEasing),
                        label = "NavContentColor",
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
                            .clip(RoundedCornerShape(WifiDims.RadiusHero))
                            .semantics { selected = isSelected }
                            .clickable(
                                role = Role.Tab,
                                onClick = { onSelect(dest) },
                            )
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = pillWidth, height = 30.dp)
                                .clip(RoundedCornerShape(50))
                                .background(pillColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isSelected) dest.selectedIcon else dest.icon,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                                tint = contentColor,
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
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
    val fadeMs = rememberFadeMillis(WifiMotion.DurationShort)
    val borderStroke = remember(glass) {
        BorderStroke(
            WifiDims.BorderHairline,
            Brush.verticalGradient(listOf(glass.navBarBorderTop, glass.navBarBorderBottom))
        )
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = WifiDims.Space3, top = WifiDims.Space3, bottom = WifiDims.Space3)
            .width(84.dp)
            .clip(shape)
            .background(glass.navBarFill, shape)
            .border(borderStroke, shape)
            .padding(vertical = WifiDims.Space4, horizontal = WifiDims.Space2),
        verticalArrangement = Arrangement.spacedBy(WifiDims.Space2),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        destinations.forEach { dest ->
            val isSelected = currentRoute == dest.route
            val pillColor by animateColorAsState(
                targetValue = if (isSelected) glass.navActivePill else Color.Transparent,
                animationSpec = tween(fadeMs, easing = WifiMotion.StandardEasing),
                label = "RailPillColor",
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) glass.navActiveContent else glass.navInactiveContent,
                animationSpec = tween(fadeMs, easing = WifiMotion.StandardEasing),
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
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
