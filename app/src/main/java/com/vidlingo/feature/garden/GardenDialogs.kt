package com.vidlingo.feature.garden

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.core.database.PlantCollection
import com.vidlingo.core.database.PlantState
import com.vidlingo.core.ui.LocalIsDarkTheme
import com.vidlingo.core.ui.pressScale
import com.vidlingo.core.ui.theme.VidLingoColors

/** v1.8.3：弹窗统一燕麦米/暖深色 + 24dp 大圆角，消除纯白断层。 */
@Composable
private fun gardenDialogContainer() = if (LocalIsDarkTheme.current) {
    VidLingoColors.SurfaceDark
} else {
    VidLingoColors.BackgroundLight
}

@Composable
private fun gardenDialogShape() = RoundedCornerShape(24.dp)

@Composable
fun PlantDialog(
    plant: PlantState,
    todayXp: Int,
    message: String,
    onDismiss: () -> Unit,
    onWater: () -> Unit,
    onOpenCollection: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = gardenDialogShape(),
        containerColor = gardenDialogContainer(),
        title = { Text("我的${plant.plantType}") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PlantCanvas(
                    level = plant.currentLevel,
                    withered = plant.isWithered,
                    variety = plant.plantType,
                    modifier = Modifier.size(130.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text("等级 ${plant.currentLevel} / 5 · 成长 ${plant.currentXp} / 100 XP", fontSize = 12.sp)
                Text("今日水滴 ${plant.waterDrops} · 今日 ${todayXp} XP", fontSize = 12.sp)
                if (plant.isWithered) {
                    Text(
                        "已经 3 天没见到你，叶子有点黄了",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(message, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(
                    onClick = onWater,
                    enabled = plant.waterDrops > 0,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                        contentColor = MaterialTheme.colorScheme.primary,
                        disabledContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
                        disabledContentColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier.pressScale(),
                ) {
                    Text("浇水 +10 XP")
                }
                TextButton(
                    onClick = onOpenCollection,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.pressScale(),
                ) {
                    Text("查看温室图鉴")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.pressScale(),
            ) { Text("关闭") }
        },
    )
}

@Composable
fun GreenhouseDialog(
    collection: List<PlantCollection>,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = gardenDialogShape(),
        containerColor = gardenDialogContainer(),
        title = { Text("温室图鉴") },
        text = {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (collection.isEmpty()) {
                    Text(
                        "还没有盛开的花。满 5 级即可收入图鉴。",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    collection.forEach { entry ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlantCanvas(
                                level = 5,
                                withered = false,
                                variety = entry.varietyName,
                                modifier = Modifier.size(36.dp),
                            )
                            Spacer(Modifier.size(8.dp))
                            Text("${entry.varietyName} · 已开花", fontSize = 13.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.pressScale(),
            ) { Text("关闭") }
        },
    )
}
