package com.example.myloveapp.ui.home

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.LaunchedEffect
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
import java.util.Calendar

/**
 * Home screen - Dashboard with greeting, quick access, and daily highlights
 * Features smooth fade-in animations and soothing design
 */
@Composable
fun HomeScreen(
    onNavigateToChat: () -> Unit,
    onNavigateToIslam: () -> Unit,
    onNavigateToMood: () -> Unit,
    onNavigateToPhotos: () -> Unit,
    modifier: Modifier = Modifier
) {
    val greeting = remember { getGreeting() }
    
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
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Animated greeting section
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(600)) + slideInVertically(
                initialOffsetY = { -it },
                animationSpec = tween(600, easing = FastOutSlowInEasing)
            ),
            exit = fadeOut()
        ) {
            GreetingCard(greeting = greeting)
        }
        
        // Quick access cards with staggered animations
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(animationSpec = tween(800, delayMillis = 100)) + 
                        slideInHorizontally(
                            initialOffsetX = { -it },
                            animationSpec = tween(600, delayMillis = 100, easing = FastOutSlowInEasing)
                        ),
                modifier = Modifier.weight(1f)
            ) {
                QuickAccessCard(
                    title = "Chat",
                    icon = Icons.Default.Email,
                    onClick = onNavigateToChat,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(animationSpec = tween(800, delayMillis = 200)) + 
                        slideInHorizontally(
                            initialOffsetX = { it },
                            animationSpec = tween(600, delayMillis = 200, easing = FastOutSlowInEasing)
                        ),
                modifier = Modifier.weight(1f)
            ) {
                QuickAccessCard(
                    title = "Islam",
                    icon = Icons.Default.AutoStories,
                    onClick = onNavigateToIslam,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(animationSpec = tween(800, delayMillis = 300)) + 
                        slideInHorizontally(
                            initialOffsetX = { -it },
                            animationSpec = tween(600, delayMillis = 300, easing = FastOutSlowInEasing)
                        ),
                modifier = Modifier.weight(1f)
            ) {
                QuickAccessCard(
                    title = "Mood",
                    icon = Icons.Default.Favorite,
                    onClick = onNavigateToMood,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(animationSpec = tween(800, delayMillis = 400)) + 
                        slideInHorizontally(
                            initialOffsetX = { it },
                            animationSpec = tween(600, delayMillis = 400, easing = FastOutSlowInEasing)
                        ),
                modifier = Modifier.weight(1f)
            ) {
                QuickAccessCard(
                    title = "Photos",
                    icon = Icons.Default.Collections,
                    onClick = onNavigateToPhotos,
                    color = MaterialTheme.colorScheme.primaryContainer
                )
            }
        }
        
        // Daily highlight section
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(1000, delayMillis = 500)) + 
                    slideInVertically(
                        initialOffsetY = { it },
                        animationSpec = tween(700, delayMillis = 500, easing = FastOutSlowInEasing)
                    ),
        ) {
            DailyHighlightCard()
        }
        
        Spacer(modifier = Modifier.height(80.dp)) // Space for bottom nav
    }
}

/**
 * Greeting card with personalized message
 */
@Composable
private fun GreetingCard(
    greeting: String,
    modifier: Modifier = Modifier
) {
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
                text = greeting,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = "Welcome back, Aayat",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
        }
    }
}

/**
 * Quick access card for navigation
 */
@Composable
private fun QuickAccessCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp),
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = color.copy(alpha = 0.15f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                modifier = Modifier.size(32.dp),
                tint = color
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Daily highlight card
 */
@Composable
private fun DailyHighlightCard(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Today's Highlights",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "• Check your mood tracker\n• View prayer times\n• Browse photo memories",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}

/**
 * Get time-based greeting
 */
private fun getGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> "Good Morning"
        hour < 17 -> "Good Afternoon"
        hour < 21 -> "Good Evening"
        else -> "Good Night"
    }
}

