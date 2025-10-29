package com.example.myloveapp.ui.menstrual

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Menstrual Cycle Screen - Minimalistic design with three main sections:
 * 1. Cycle Tracker
 * 2. Mood Monitor
 * 3. Health Tips
 */
@Composable
fun MenstrualCycleScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Fade-in animation for entire screen
    var visible by remember { mutableStateOf(false) }
    
    LaunchedEffect(Unit) {
        visible = true
    }
    
    Column(
        modifier = modifier
            .fillMaxSize()
            .alpha(if (visible) 1f else 0f)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Header section
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(600)) + slideInVertically(
                initialOffsetY = { -it },
                animationSpec = tween(600, easing = FastOutSlowInEasing)
            ),
            exit = fadeOut()
        ) {
            HeaderSection()
        }
        
        // Cycle Tracker Section
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(800, delayMillis = 100)) + 
                    slideInHorizontally(
                        initialOffsetX = { -it },
                        animationSpec = tween(600, delayMillis = 100, easing = FastOutSlowInEasing)
                    ),
        ) {
            CycleTrackerSection(
                onCycleTrackerClick = {
                    // Navigate to cycle tracker detail screen (placeholder)
                }
            )
        }
        
        // Mood Monitor Section
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(800, delayMillis = 200)) + 
                    slideInHorizontally(
                        initialOffsetX = { it },
                        animationSpec = tween(600, delayMillis = 200, easing = FastOutSlowInEasing)
                    ),
        ) {
            MoodMonitorSection(
                onMoodMonitorClick = {
                    // Navigate to mood monitor detail screen (placeholder)
                }
            )
        }
        
        // Health Tips Section
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(800, delayMillis = 300)) + 
                    slideInVertically(
                        initialOffsetY = { it },
                        animationSpec = tween(600, delayMillis = 300, easing = FastOutSlowInEasing)
                    ),
        ) {
            HealthTipsSection(
                onHealthTipsClick = {
                    // Navigate to health tips detail screen (placeholder)
                }
            )
        }
        
        Spacer(modifier = Modifier.height(80.dp)) // Space for bottom nav
    }
}

/**
 * Header section with title and description
 */
@Composable
private fun HeaderSection(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Menstrual Cycle",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = "Track your cycle, monitor your mood, and get health insights",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
        }
    }
}

/**
 * Cycle Tracker Section Card
 */
@Composable
private fun CycleTrackerSection(
    onCycleTrackerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SectionCard(
        title = "Cycle Tracker",
        description = "Track your menstrual cycle, log periods, and view predictions",
        icon = Icons.Default.CalendarToday,
        iconTint = MaterialTheme.colorScheme.primary,
        onClick = onCycleTrackerClick,
        modifier = modifier
    )
}

/**
 * Mood Monitor Section Card
 */
@Composable
private fun MoodMonitorSection(
    onMoodMonitorClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SectionCard(
        title = "Mood Monitor",
        description = "Log your daily mood and track patterns throughout your cycle",
        icon = Icons.Default.Mood,
        iconTint = MaterialTheme.colorScheme.secondary,
        onClick = onMoodMonitorClick,
        modifier = modifier
    )
}

/**
 * Health Tips Section Card
 */
@Composable
private fun HealthTipsSection(
    onHealthTipsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SectionCard(
        title = "Health Tips",
        description = "Personalized wellness tips based on your cycle phase",
        icon = Icons.Default.LocalHospital,
        iconTint = MaterialTheme.colorScheme.tertiary,
        onClick = onHealthTipsClick,
        modifier = modifier
    )
}

/**
 * Reusable section card component
 */
@Composable
private fun SectionCard(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = iconTint.copy(alpha = 0.1f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon container
            Surface(
                modifier = Modifier.size(56.dp),
                shape = RoundedCornerShape(12.dp),
                color = iconTint.copy(alpha = 0.15f)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        modifier = Modifier.size(28.dp),
                        tint = iconTint
                    )
                }
            }
            
            // Text content
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
            
            // Chevron icon
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Navigate to $title",
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

