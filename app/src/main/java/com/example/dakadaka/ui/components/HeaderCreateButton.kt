package com.example.dakadaka.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 首页 / 日程 / 倒数日三个一级页面右上角统一入口。
 * - 标准模式：`＋ 文案` 实心胶囊，尺寸、内边距、字号与首页历史样式像素级一致；
 * - 极简模式：40dp 纯「＋」圆形图标按钮，不显示文字。
 */
@Composable
fun HeaderCreateButton(
    label: String,
    containerColor: Color,
    contentColor: Color,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minimal: Boolean = LocalMinimalMode.current
) {
    if (minimal) {
        Box(
            modifier = modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(containerColor)
                .clickable(onClick = onClick)
                .semantics { this.contentDescription = contentDescription },
            contentAlignment = Alignment.Center
        ) {
            PlusIcon(
                modifier = Modifier.size(18.dp),
                color = contentColor,
                strokeWidth = 2.2.dp
            )
        }
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(24.dp))
                .background(containerColor)
                .clickable(onClick = onClick)
                .semantics { this.contentDescription = contentDescription }
                .padding(horizontal = 14.dp, vertical = 9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlusIcon(
                    modifier = Modifier.size(15.dp),
                    color = contentColor,
                    strokeWidth = 2.2.dp
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
            }
        }
    }
}