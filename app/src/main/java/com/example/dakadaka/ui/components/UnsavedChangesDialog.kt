package com.example.dakadaka.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dakadaka.ui.theme.DakaCard
import com.example.dakadaka.ui.theme.DakaError
import com.example.dakadaka.ui.theme.DakaGreenDark
import com.example.dakadaka.ui.theme.DakaSubText
import com.example.dakadaka.ui.theme.DakaText

/**
 * v0.9.3 编辑面板未保存改动的退出确认弹窗：
 * - 主按钮（右侧）「继续编辑」：关闭弹窗，保留当前表单内容；
 * - 次按钮（左侧）「不保留」：放弃本次编辑并关闭面板。
 * 点外部或返回键也按「继续编辑」处理，避免误丢内容。
 */
@Composable
fun UnsavedChangesDialog(
    title: String,
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onKeepEditing,
        shape = RoundedCornerShape(20.dp),
        containerColor = DakaCard,
        title = {
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = DakaText
            )
        },
        text = {
            Text(
                text = "当前编辑的内容尚未保存，退出后将不会保留。",
                fontSize = 14.sp,
                color = DakaSubText,
                lineHeight = 21.sp
            )
        },
        confirmButton = {
            TextButton(onClick = onKeepEditing) {
                Text("继续编辑", color = DakaGreenDark, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDiscard) {
                Text("不保留", color = DakaError)
            }
        }
    )
}