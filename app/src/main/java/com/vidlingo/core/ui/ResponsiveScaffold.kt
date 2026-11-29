package com.vidlingo.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.WindowInsets
import com.vidlingo.app.R
import com.vidlingo.core.ui.pressScale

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
                        icon = { BouncingIcon(destination, destination == currentDestination) },
                        label = { Text(stringResource(destination.labelRes)) },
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
                    InstagramBottomBar(currentDestination, onDestinationSelected)
                }
            },
            content = content,
        )
    }
}

/**
 * Instagram 风格底栏：无选中底色块、无阴影/分割线，图标下加 10sp 极小文字消除歧义。
 * 选中实心图标 + 点击时 1.0→1.2→1.0 弹性缩放；底部留 navigationBarsPadding。
 */
@Composable
private fun InstagramBottomBar(
    current: BottomNavDestination,
    onSelect: (BottomNavDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .height(52.dp)
            .background(MaterialTheme.colorScheme.background),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BottomNavDestination.entries.forEach { destination ->
            val selected = destination == current
            val scale = remember { Animatable(1f) }
            LaunchedEffect(selected) {
                if (selected) {
                    scale.snapTo(1f)
                    scale.animateTo(1.2f, tween(90))
                    scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 700f))
                }
            }
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clickable { onSelect(destination) }.pressScale(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (selected) destination.filledIcon() else destination.outlinedIcon(),
                        contentDescription = stringResource(destination.labelRes),
                        tint = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            // v3.3 P1：深色底栏未选中态提亮，0.55f 在深炭背景上对比度不足 4.5:1。
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        },
                        modifier = Modifier.size(22.dp).graphicsLayer {
                            scaleX = scale.value
                            scaleY = scale.value
                        },
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        stringResource(destination.labelRes),
                        fontSize = 10.sp,
                        maxLines = 1,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            // v3.3 P1：未选中文字提亮到 0.85f，深色下清晰可读。
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        },
                    )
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
