package com.example.myloveapp.ui.specialdates

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.myloveapp.data.models.SpecialDate
import com.example.myloveapp.data.models.*
import kotlin.math.cos
import kotlin.math.sin

/**
 * Celebration dialog for special dates with animations
 */
@Composable
fun SpecialDateCelebrationScreen(
    specialDate: SpecialDate,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Animation states for glowing hearts
    val infiniteTransition = rememberInfiniteTransition(label = "celebration")
    
    val heartScale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heart_scale"
    )
    
    val heartAlpha by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heart_alpha"
    )
    
    val confettiOffset by infiniteTransition.animateFloat(
        initialValue = -100f,
        targetValue = 100f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "confetti"
    )
    
    // Parse theme color
    val themeColor = try {
        Color(android.graphics.Color.parseColor(specialDate.themeColor))
    } catch (e: Exception) {
        Color(0xFFFFD4AF37) // Default gold
    }
    
    val goldColor = Color(0xFFFFD4AF37)
    val pinkColor = Color(0xFFFFB6C1)
    
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            themeColor.copy(alpha = 0.3f),
                            pinkColor.copy(alpha = 0.2f),
                            themeColor.copy(alpha = 0.3f)
                        )
                    ),
                    shape = RoundedCornerShape(24.dp)
                )
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Animated hearts
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .alpha(heartAlpha)
                        .scale(heartScale),
                    contentAlignment = Alignment.Center
                ) {
                    GlowingHearts(themeColor = themeColor, goldColor = goldColor)
                }
                
                // Confetti effect
                ConfettiCanvas(
                    offset = confettiOffset,
                    themeColor = themeColor,
                    pinkColor = pinkColor,
                    modifier = Modifier.fillMaxWidth()
                )
                
                // Title
                Text(
                    text = specialDate.title,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColor,
                    textAlign = TextAlign.Center
                )
                
                // Date
                Text(
                    text = specialDate.getFormattedDate(),
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                
                // Personalized message
                Text(
                    text = specialDate.message,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                
                // Dismiss button
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = themeColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                ) {
                    Text("Continue", fontSize = 16.sp)
                }
            }
        }
    }
}

/**
 * Animated glowing hearts
 */
@Composable
fun GlowingHearts(
    themeColor: Color,
    goldColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(120.dp)) {
        val centerX = size.width / 2
        val centerY = size.height / 2
        val heartSize = 40.dp.toPx()
        
        // Draw multiple hearts with different sizes for glow effect
        repeat(3) { i ->
            val scale = 1f - (i * 0.15f)
            val alpha = 0.8f - (i * 0.2f)
            val color = if (i == 0) themeColor else goldColor.copy(alpha = alpha)
            
            drawHeart(
                centerX = centerX,
                centerY = centerY,
                size = heartSize * scale,
                color = color
            )
        }
    }
}

/**
 * Draw a heart shape
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHeart(
    centerX: Float,
    centerY: Float,
    size: Float,
    color: Color
) {
    val path = Path().apply {
        moveTo(centerX, centerY + size * 0.3f)
        
        // Left curve
        cubicTo(
            x1 = centerX - size * 0.5f, y1 = centerY - size * 0.2f,
            x2 = centerX - size * 0.5f, y2 = centerY - size * 0.5f,
            x3 = centerX, y3 = centerY - size * 0.5f
        )
        
        // Right curve
        cubicTo(
            x1 = centerX + size * 0.5f, y1 = centerY - size * 0.5f,
            x2 = centerX + size * 0.5f, y2 = centerY - size * 0.2f,
            x3 = centerX, y3 = centerY + size * 0.3f
        )
        
        // Bottom point
        lineTo(centerX, centerY + size * 0.8f)
        close()
    }
    
    drawPath(path, color = color, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f))
    drawPath(path, color = color.copy(alpha = 0.3f))
}

/**
 * Confetti animation canvas
 */
@Composable
fun ConfettiCanvas(
    offset: Float,
    themeColor: Color,
    pinkColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.height(100.dp)) {
        val colors = listOf(themeColor, pinkColor, Color(0xFFFFD4AF), Color(0xFFFFE4E1))
        
        repeat(20) { i ->
            val x = (size.width / 20) * i + offset
            val y = (i * 30) % size.height
            
            drawCircle(
                color = colors[i % colors.size],
                radius = 8.dp.toPx(),
                center = androidx.compose.ui.geometry.Offset(x, y)
            )
        }
    }
}

