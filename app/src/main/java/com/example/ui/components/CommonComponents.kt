package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DesignAssets
import com.example.data.ThemeMode
import com.example.ui.theme.SpeakMateThemeExtras
import java.util.Locale
import kotlin.math.sin

enum class MainTab(
    val route: String,
    val label: String,
    val filledIcon: ImageVector,
    val outlinedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    PRACTICE("practice", "Practice", Icons.Filled.RecordVoiceOver, Icons.Outlined.RecordVoiceOver),
    PROGRESS("progress", "Progress", Icons.Filled.Insights, Icons.Outlined.Insights),
    PROFILE("profile", "Profile", Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle)
}

@Composable
fun SpeakMateTopBar(
    title: String,
    themeMode: ThemeMode,
    avatarUrl: String?,
    onToggleTheme: () -> Unit,
    onNotificationsClick: () -> Unit,
    onAvatarClick: () -> Unit
) {
    val extras = SpeakMateThemeExtras.colors
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shadowElevation = if (extras.isDark) 4.dp else 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AsyncImage(
                        model = DesignAssets.LOGO_URL,
                        contentDescription = stringResource(R.string.cd_brand_logo),
                        modifier = Modifier
                            .height(32.dp)
                            .width(32.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Fit
                    )
                    Column {
                        Text(
                            text = "SPEAKMATE AI",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Tactile Theme Mode Toggle Pill (Light -> Dark -> OLED)
                    Surface(
                        onClick = onToggleTheme,
                        shape = CircleShape,
                        color = extras.cardSurface,
                        border = BorderStroke(1.dp, extras.cardBorder),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("theme_mode_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (themeMode == ThemeMode.LIGHT) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = stringResource(R.string.cd_toggle_theme),
                                tint = if (themeMode == ThemeMode.OLED) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = themeMode.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    IconButton(
                        onClick = onNotificationsClick,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("notifications_button")
                    ) {
                        Box {
                            Icon(
                                imageVector = if (extras.isDark) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                                contentDescription = stringResource(R.string.cd_notifications),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onAvatarClick)
                            .testTag("header_avatar_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = avatarUrl?.takeIf { it.isNotBlank() } ?: DesignAssets.DEFAULT_AVATAR_URL,
                            contentDescription = stringResource(R.string.cd_profile_avatar),
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SpeakMateStackTopBar(
    title: String,
    avatarUrl: String?,
    onBackClick: () -> Unit,
    onHelpClick: () -> Unit
) {
    val extras = SpeakMateThemeExtras.colors
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        shadowElevation = if (extras.isDark) 4.dp else 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("stack_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_navigate_back),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                AsyncImage(
                    model = DesignAssets.LOGO_URL,
                    contentDescription = stringResource(R.string.cd_brand_logo),
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    contentScale = ContentScale.Fit
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onHelpClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("session_help_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                        contentDescription = stringResource(R.string.cd_session_help),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AsyncImage(
                    model = avatarUrl?.takeIf { it.isNotBlank() } ?: DesignAssets.DEFAULT_AVATAR_URL,
                    contentDescription = stringResource(R.string.cd_profile_avatar),
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(32.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
        }
    }
}

@Composable
fun SpeakMateBottomBar(
    currentTab: MainTab,
    onTabSelected: (MainTab) -> Unit
) {
    val extras = SpeakMateThemeExtras.colors
    Surface(
        color = extras.navBarBackground,
        shadowElevation = 10.dp,
        border = if (extras.isDark) BorderStroke(0.5.dp, extras.cardBorder) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(68.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            MainTab.entries.forEach { tab ->
                val isSelected = tab == currentTab
                val pillWidth by animateDpAsState(
                    targetValue = if (isSelected) 64.dp else 44.dp,
                    animationSpec = tween(220),
                    label = "pillWidth"
                )
                val pillColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        if (extras.isDark) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        else MaterialTheme.colorScheme.surfaceContainer
                    } else Color.Transparent,
                    animationSpec = tween(220),
                    label = "pillColor"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        if (extras.isDark) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primaryContainer
                    } else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(220),
                    label = "navColor"
                )

                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onTabSelected(tab) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("nav_tab_${tab.route}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(pillWidth)
                            .height(32.dp)
                            .clip(CircleShape)
                            .background(pillColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) tab.filledIcon else tab.outlinedIcon,
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = contentColor
                    )
                }
            }
        }
    }
}

@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val extras = SpeakMateThemeExtras.colors
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(cornerRadius),
            color = extras.cardSurface,
            border = BorderStroke(1.dp, extras.cardBorder),
            shadowElevation = if (extras.isDark) 4.dp else 1.5.dp,
            modifier = modifier,
            content = content
        )
    } else {
        Surface(
            shape = RoundedCornerShape(cornerRadius),
            color = extras.cardSurface,
            border = BorderStroke(1.dp, extras.cardBorder),
            shadowElevation = if (extras.isDark) 4.dp else 1.5.dp,
            modifier = modifier,
            content = content
        )
    }
}

@Composable
fun AnimatedWaveformBars(
    isActive: Boolean,
    rmsLevel: Float = 0.5f,
    barCount: Int = 16,
    maxHeight: Dp = 38.dp,
    barWidth: Dp = 4.dp,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val secondary = MaterialTheme.colorScheme.secondary

    val phaseState = if (isActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "waveform")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavePhase"
        )
    } else {
        null
    }

    val spacing = 4.dp
    val totalWidth = barWidth * barCount + spacing * (barCount - 1).coerceAtLeast(0)

    Canvas(
        modifier = modifier
            .width(totalWidth)
            .height(maxHeight)
    ) {
        val barWidthPx = barWidth.toPx()
        val spacingPx = spacing.toPx()
        val totalContentW = barWidthPx * barCount + spacingPx * (barCount - 1).coerceAtLeast(0)
        val startX = ((size.width - totalContentW) / 2f).coerceAtLeast(0f)
        val cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidthPx / 2f, barWidthPx / 2f)
        val minBarH = 5.dp.toPx()
        val phase = phaseState?.value ?: 0f
        val halfSpan = ((barCount - 1) / 2f).coerceAtLeast(1f)

        for (i in 0 until barCount) {
            val centerDistance = kotlin.math.abs(i - halfSpan) / halfSpan
            val envelope = (1f - centerDistance * 0.65f).coerceIn(0.2f, 1f)
            val wave = if (isActive) {
                val osc = ((sin(phase + i * 0.65f) + 1f) / 2f)
                val boost = (0.35f + rmsLevel * 0.65f).coerceIn(0.35f, 1f)
                (0.18f + 0.82f * osc * envelope * boost)
            } else {
                0.15f + 0.15f * envelope
            }

            val barH = (size.height * wave).coerceIn(minBarH, size.height)
            val topY = (size.height - barH) / 2f
            val x = startX + i * (barWidthPx + spacingPx)
            val color = when {
                i % 4 == 1 -> secondary
                i % 3 == 0 -> primary
                else -> primaryContainer.copy(alpha = 0.75f)
            }

            drawRoundRect(
                color = color,
                topLeft = Offset(x, topY),
                size = Size(barWidthPx, barH),
                cornerRadius = cornerRadius
            )
        }
    }
}

@Composable
fun BandScoreCircularRing(
    bandScore: Double,
    size: Dp = 152.dp,
    strokeWidth: Dp = 11.dp,
    showMicCenter: Boolean = false,
    modifier: Modifier = Modifier
) {
    val progress by animateFloatAsState(
        targetValue = (bandScore / 9.0).toFloat().coerceIn(0.05f, 1f),
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "bandArc"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val activeColor = MaterialTheme.colorScheme.primaryContainer
    val primaryColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        if (showMicCenter) {
            Icon(
                imageVector = Icons.Filled.Mic,
                contentDescription = null,
                tint = primaryColor,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = String.format(Locale.US, "%.1f", bandScore),
                    style = MaterialTheme.typography.displayMedium,
                    color = primaryColor
                )
                Text(
                    text = "EST. BAND",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
