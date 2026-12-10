package com.vidlingo.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info as FilledInfo
import androidx.compose.material.icons.filled.PlayArrow as FilledPlayArrow
import androidx.compose.material.icons.filled.Settings as FilledSettings
import androidx.compose.material.icons.filled.Star as FilledStar
import androidx.compose.material.icons.outlined.Info as OutlinedInfo
import androidx.compose.material.icons.outlined.PlayArrow as OutlinedPlayArrow
import androidx.compose.material.icons.outlined.Settings as OutlinedSettings
import androidx.compose.material.icons.outlined.Star as OutlinedStar
import androidx.compose.material.icons.rounded.Info as RoundedInfo
import androidx.compose.material.icons.rounded.PlayArrow as RoundedPlayArrow
import androidx.compose.material.icons.rounded.Settings as RoundedSettings
import androidx.compose.material.icons.rounded.Star as RoundedStar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.WindowInsets
import com.vidlingo.app.R
import com.vidlingo.core.ui.pressScale
import com.vidlingo.core.ui.soft.LocalSoftPalette
import com.vidlingo.core.ui.soft.SoftNavIcon

/** COMPACT 用底部 NavigationBar；MEDIUM/EXPANDED 用左侧 NavigationRail；选中图标弹跳。 */
@Composable
fun ResponsiveScaffold(
    windowSize: WindowSize,
    currentDestination: BottomNavDestination,
    onDestinationSelected: (BottomNavDestination) -> Unit,
    modifier: Modifier = Modifier,
    showNavigation: Boolean = true,
    showTopBar: Boolean = true,
    topBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val useRail = showNavigation && windowSize != WindowSize.COMPACT
    val containerColor = MaterialTheme.colorScheme.background
    if (useRail) {
        Row(modifier = modifier) {
            NavigationRail(
                modifier = Modifier.fillMaxHeight().width(80.dp).statusBarsPadding().navigationBarsPadding(),
                containerColor = MaterialTheme.colorScheme.surface,
                header = null,
            ) {
                BottomNavDestination.entries.forEach { destination ->
                    NavigationRailItem(
                        selected = destination == currentDestination,
                        onClick = { onDestinationSelected(destination) },
                        icon = {
                            SoftNavIcon(
                                destination = destination,
                                selected = destination == currentDestination,
                                modifier = Modifier.size(26.dp),
                            )
                        },
                        label = null,
                        modifier = Modifier.pressScale(),
                    )
                }
            }
            Scaffold(
                containerColor = containerColor,
                contentWindowInsets = WindowInsets(0),
                topBar = { if (showTopBar) topBar() },
            ) { content(it) }
        }
    } else {
        Scaffold(
            modifier = modifier,
            containerColor = containerColor,
            contentWindowInsets = WindowInsets(0),
            topBar = { if (showTopBar) topBar() },
            bottomBar = {
                if (showNavigation && windowSize == WindowSize.COMPACT) {
                    SoftDock(currentDestination, onDestinationSelected)
                }
            },
            content = content,
        )
    }
}

/**
 * v3.9 无文字悬浮 Dock：四个自绘图标，选中项下压凹入，不显示中文标签。
 * 视觉紧凑但热区仍为 48dp；无障碍标签保留。
 */
@Composable
private fun SoftDock(
    current: BottomNavDestination,
    onSelect: (BottomNavDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSoftPalette.current
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            Modifier
                .fillMaxWidth(0.82f)
                .height(64.dp)
                .shadow(
                    16.dp,
                    RoundedCornerShape(32.dp),
                    ambientColor = palette.raisedAmbient,
                    spotColor = palette.raisedSpot,
                )
                .clip(RoundedCornerShape(32.dp))
                .background(palette.card)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomNavDestination.entries.forEach { destination ->
                val selected = destination == current
                val label = stringResource(destination.labelRes)
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (selected) palette.canvas else Color.Transparent)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelect(destination) }
                        .pressScale()
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    SoftNavIcon(destination, selected, Modifier.size(26.dp))
                }
            }
        }
    }
}

@Composable
private fun BouncingIcon(destination: BottomNavDestination, selected: Boolean) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.18f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
        label = "nav_icon_scale",
    )
    Icon(
        destination.icon(),
        contentDescription = null,
        modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
    )
}

@Composable
private fun BottomNavDestination.icon(): ImageVector = Icons.Rounded.run {
    when (this@icon) {
        BottomNavDestination.MEDIA -> RoundedPlayArrow
        BottomNavDestination.REVIEW -> RoundedStar
        BottomNavDestination.VOCABULARY -> RoundedInfo
        BottomNavDestination.SETTINGS -> RoundedSettings
    }
}

private fun BottomNavDestination.filledIcon(): ImageVector = Icons.Filled.run {
    when (this@filledIcon) {
        BottomNavDestination.MEDIA -> FilledPlayArrow
        BottomNavDestination.REVIEW -> FilledStar
        BottomNavDestination.VOCABULARY -> FilledInfo
        BottomNavDestination.SETTINGS -> FilledSettings
    }
}

private fun BottomNavDestination.outlinedIcon(): ImageVector = Icons.Outlined.run {
    when (this@outlinedIcon) {
        BottomNavDestination.MEDIA -> OutlinedPlayArrow
        BottomNavDestination.REVIEW -> OutlinedStar
        BottomNavDestination.VOCABULARY -> OutlinedInfo
        BottomNavDestination.SETTINGS -> OutlinedSettings
    }
}
