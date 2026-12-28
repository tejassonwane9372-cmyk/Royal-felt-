package com.example.ui

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.TableEmerald
import com.example.ui.theme.VoidObsidian
import kotlinx.coroutines.delay

/**
 * Frosted iOS-inspired Liquid Glass panel with subtle top specular highlight
 * and theme-aware emerald/gold depth.
 */
@Composable
fun LiquidGlassPanel(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    cornerRadius: Dp = 20.dp,
    accentBorder: Color? = null,
    content: @Composable () -> Unit
) {
    val glass = LocalGlassTokens.current
    val shape = RoundedCornerShape(cornerRadius)
    val bgTop = if (elevated) glass.panelBgElevated else glass.panelBg
    val borderColor = accentBorder ?: glass.panelBorder

    Box(
        modifier = modifier
            .shadow(
                elevation = if (elevated) 10.dp else 4.dp,
                shape = shape,
                ambientColor = VoidObsidian.copy(alpha = if (glass.isDark) 0.55f else 0.16f),
                spotColor = ChampagneGold.copy(alpha = if (glass.isDark) 0.2f else 0.1f)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        bgTop,
                        bgTop.copy(alpha = (bgTop.alpha * 0.94f).coerceIn(0.6f, 1f))
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        glass.specularTop,
                        borderColor,
                        borderColor.copy(alpha = 0.55f)
                    )
                ),
                shape = shape
            )
    ) {
        content()
    }
}

/**
 * Smooth 60 FPS loading shimmer placeholder for slow connections.
 */
@Composable
fun GlassShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp
) {
    val glass = LocalGlassTokens.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerShift"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    colors = listOf(glass.shimmerBase, glass.shimmerHighlight, glass.shimmerBase),
                    start = Offset(shift, 0f),
                    end = Offset(shift + 280f, 160f)
                )
            )
    )
}

/**
 * Animated Royal Felt luxury splash overlay with floating gold particles and 3D emblem spin.
 */
@Composable
fun AnimatedSplashOverlay(onFinished: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "splashPulse")
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "drift"
    )

    LaunchedEffect(Unit) {
        delay(1100L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A241B), Color(0xFF06130E), VoidObsidian)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val particles = listOf(
                0.15f to 0.25f, 0.82f to 0.20f, 0.28f to 0.72f,
                0.76f to 0.68f, 0.50f to 0.14f, 0.60f to 0.85f
            )
            particles.forEachIndexed { idx, (fx, fy) ->
                val yOffset = ((drift + idx * 0.17f) % 1f) * 90f
                drawCircle(
                    color = ChampagneGold.copy(alpha = 0.18f),
                    radius = (3 + (idx % 3) * 2).dp.toPx(),
                    center = Offset(size.width * fx, size.height * fy - yOffset)
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .graphicsLayer {
                        scaleX = pulse
                        scaleY = pulse
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(ChampagneGold.copy(alpha = 0.28f), Color.Transparent)
                        )
                    )
                    .border(2.dp, ChampagneGold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("♠", fontSize = 44.sp, color = ChampagneGoldBright)
            }
            Text(
                text = "ROYAL FELT",
                style = MaterialTheme.typography.headlineLarge,
                color = ChampagneGoldBright,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "RUMMY PRACTICE LOUNGE • 18+",
                style = MaterialTheme.typography.labelSmall,
                color = TableEmerald
            )
        }
    }
}

/**
 * Live network connectivity monitor with automatic reconnection notice.
 * Uses only the normal ACCESS_NETWORK_STATE manifest permission.
 */
@Composable
fun NetworkStatusBanner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val cm = remember(context) { context.getSystemService(ConnectivityManager::class.java) }
    var isOnline by remember { mutableStateOf(checkIsOnline(cm)) }
    var showReconnected by remember { mutableStateOf(false) }

    DisposableEffect(cm) {
        if (cm == null) return@DisposableEffect onDispose {}
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (!isOnline) {
                    showReconnected = true
                }
                isOnline = true
            }

            override fun onLost(network: Network) {
                isOnline = checkIsOnline(cm)
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            cm.registerNetworkCallback(request, callback)
        } catch (_: SecurityException) {
            // Leave current state safely
        }
        onDispose {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
                // Safe cleanup
            }
        }
    }

    LaunchedEffect(showReconnected) {
        if (showReconnected) {
            delay(2500L)
            showReconnected = false
        }
    }

    AnimatedVisibility(
        visible = !isOnline || showReconnected,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Surface(
            color = if (isOnline) EmeraldContainer else AmberContainer,
            border = BorderStroke(1.dp, (if (isOnline) TableEmerald else AmberWarn).copy(alpha = 0.5f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                    contentDescription = if (isOnline) "Reconnected" else "Offline",
                    tint = if (isOnline) TableEmerald else AmberWarn,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isOnline) "Back online • Auto-reconnected to Cloud Firestore" else "Slow or offline network • Auto-reconnecting...",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOnline) TableEmerald else AmberWarn,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun checkIsOnline(cm: ConnectivityManager?): Boolean {
    val active = cm?.activeNetwork ?: return true
    val caps = cm.getNetworkCapabilities(active) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
