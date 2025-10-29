package com.example.myloveapp.ui.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * Bottom navigation bar with 6 tabs: Home, AI, Islam, Mood, Photos, Settings
 * Features smooth transitions and fade-in animations
 */
@Composable
fun BottomNavigationBar(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val navItems = listOf(
        NavItem("home", "Home", Icons.Default.Home),
        NavItem("ai", "AI", Icons.Default.SmartToy),
        NavItem("islam", "Islam", Icons.Default.AutoStories),
        NavItem("mood", "Mood", Icons.Default.Favorite),
        NavItem("menstrual", "Cycle", Icons.Default.CalendarToday),
        NavItem("photos", "Photos", Icons.Default.Collections),
        NavItem("settings", "Settings", Icons.Default.Settings)
    )
    
    NavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp
    ) {
        navItems.forEach { item ->
            val selected = currentRoute == item.route || 
                          (item.route == "ai" && currentRoute == "chat") // Chat screen is the AI tab
            
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(item.route) },
                icon = {
                    AnimatedNavIcon(
                        icon = item.icon,
                        selected = selected
                    )
                },
                label = {
                    AnimatedNavLabel(
                        text = item.label,
                        selected = selected
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

/**
 * Animated navigation icon with scale and fade effects
 */
@Composable
private fun AnimatedNavIcon(
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.1f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "icon_scale"
    )
    
    val alpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0.7f,
        animationSpec = tween(durationMillis = 200),
        label = "icon_alpha"
    )
    
    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = modifier
            .size(24.dp)
            .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
                alpha = alpha
            )
    )
}

/**
 * Animated navigation label with fade effect
 */
@Composable
private fun AnimatedNavLabel(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val alpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0.8f,
        animationSpec = tween(durationMillis = 200),
        label = "label_alpha"
    )
    
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier.alpha(alpha)
    )
}

/**
 * Data class for navigation items
 */
private data class NavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

