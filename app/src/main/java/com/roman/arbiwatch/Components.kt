package com.roman.arbiwatch

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Mono = FontFamily.Monospace

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    radius: Int = 16,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(radius.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Pal.slate)
            .border(1.dp, Pal.line, shape)
            .padding(16.dp),
        content = content
    )
}

@Composable
fun Rule() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Pal.line))
}

@Composable
fun ScreenHeader(title: String, subtitle: String) {
    Column(Modifier.padding(top = 8.dp, bottom = 2.dp)) {
        Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Pal.text)
        Text(subtitle, fontSize = 13.sp, color = Pal.muted)
    }
}

@Composable
fun Pill(text: String, color: Color) {
    Text(
        text,
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val fg = if (selected) Pal.ice else Pal.muted
    val bg = if (selected) Pal.ice.copy(alpha = 0.16f) else Pal.slate
    val br = if (selected) Pal.ice.copy(alpha = 0.5f) else Pal.line
    Text(
        text,
        color = fg,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, br, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
fun ExTag(ex: Ex) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(ex.color)))
        Spacer(Modifier.width(5.dp))
        Text(ex.title, fontSize = 13.sp, color = Pal.text)
    }
}

@Composable
fun StatusRow(status: Map<Ex, ExStatus>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (ex in Ex.values()) {
            val s = status[ex]
            val c = if (s == null) Pal.muted else if (s.ok) Pal.good else Pal.bad
            val label = if (s != null && s.ok) ex.title + " " + s.latencyMs + " мс" else ex.title
            Row(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(Pal.slate)
                    .border(1.dp, Pal.line, RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(c))
                Spacer(Modifier.width(5.dp))
                Text(label, fontSize = 11.sp, color = Pal.text, maxLines = 1)
            }
        }
    }
}

@Composable
fun Stat(label: String, value: String, color: Color = Pal.text, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, fontSize = 12.sp, color = Pal.muted)
        Spacer(Modifier.height(2.dp))
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = Mono, color = color)
    }
}

@Composable
fun Hint(text: String) {
    Text(text, fontSize = 13.sp, color = Pal.muted, modifier = Modifier.padding(vertical = 8.dp))
}
