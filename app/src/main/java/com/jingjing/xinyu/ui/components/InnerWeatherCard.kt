package com.jingjing.xinyu.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jingjing.xinyu.domain.model.DailyState
import com.jingjing.xinyu.domain.model.StateSource

@Composable
fun InnerWeatherCard(state: DailyState, modifier: Modifier = Modifier) {
    SoftCard(modifier, MaterialTheme.colorScheme.surface) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            MoodPebble(state.mood, Modifier.size(46.dp).semantics { contentDescription = "心情 ${state.mood}" })
            Column(Modifier.weight(1f)) {
                Text(moodWeatherLabel(state.mood), style = MaterialTheme.typography.titleLarge)
                Text("心情 ${if (state.mood > 0) "+" else ""}${state.mood}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(when (state.source) {
                StateSource.DEMO -> "示例状态"
                StateSource.SELF -> "自己记录"
                StateSource.AI_INFERRED -> "AI 推测 · 待确认"
                StateSource.MIXED -> "一起整理"
            }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WeatherMetric(0, "精力", state.energy, energyLabel(state.energy), Color(0xFF729780), Modifier.weight(1f))
            WeatherMetric(1, "压力", state.stress, stressLabel(state.stress), Color(0xFFA084A6), Modifier.weight(1f))
            WeatherMetric(2, "社交意愿", state.social, socialLabel(state.social), Color(0xFF7A92BA), Modifier.weight(1f))
        }
        if (state.note.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            Text(state.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WeatherMetric(kind: Int, label: String, value: Int, description: String, tint: Color, modifier: Modifier) {
    val dark = MaterialTheme.colorScheme.background.luminance() < .35f
    val ink = if (dark) lerp(tint, Color.White, .45f) else lerp(tint, Color(0xFF354358), .3f)
    Surface(modifier.semantics(mergeDescendants = true) { contentDescription = "$label，$description，$value，范围零到五" },
        color = lerp(MaterialTheme.colorScheme.surface, tint, if (dark) .13f else .09f), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            StateGlyph(kind, ink, Modifier.size(32.dp))
            Spacer(Modifier.height(9.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(5.dp))
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
            Spacer(Modifier.height(7.dp))
            Text("$value / 5", style = MaterialTheme.typography.labelSmall, color = ink)
        }
    }
}

@Composable
private fun StateGlyph(kind: Int, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val line = Stroke(w * .045f, cap = StrokeCap.Round)
        when (kind) {
            0 -> {
                val stem = Path().apply { moveTo(w*.45f,h*.88f); quadraticTo(w*.43f,h*.45f,w*.72f,h*.13f) }
                drawPath(stem,color,style=line)
                val leaf1 = Path().apply { moveTo(w*.5f,h*.62f); cubicTo(w*.13f,h*.62f,w*.16f,h*.24f,w*.5f,h*.62f) }
                val leaf2 = Path().apply { moveTo(w*.53f,h*.45f); cubicTo(w*.56f,h*.12f,w*.96f,h*.17f,w*.53f,h*.45f) }
                drawPath(leaf1,color.copy(alpha=.2f)); drawPath(leaf1,color,style=line)
                drawPath(leaf2,color.copy(alpha=.2f)); drawPath(leaf2,color,style=line)
            }
            1 -> {
                drawOval(color.copy(alpha=.12f), Offset(w*.08f,h*.49f), Size(w*.84f,h*.32f))
                drawOval(color.copy(alpha=.55f), Offset(w*.08f,h*.49f), Size(w*.84f,h*.32f), style=line)
                drawOval(color, Offset(w*.27f,h*.55f), Size(w*.46f,h*.19f), style=line)
                val drop = Path().apply { moveTo(w*.5f,h*.12f); cubicTo(w*.21f,h*.47f,w*.78f,h*.47f,w*.5f,h*.12f) }
                drawPath(drop,color.copy(alpha=.2f)); drawPath(drop,color,style=line)
            }
            else -> {
                val bubble = Path().apply {
                    moveTo(w*.39f,h*.7f); cubicTo(w*.05f,h*.73f,w*.07f,h*.21f,w*.42f,h*.2f)
                    cubicTo(w*.79f,h*.18f,w*.8f,h*.63f,w*.48f,h*.68f)
                    lineTo(w*.3f,h*.83f); lineTo(w*.32f,h*.68f)
                }
                drawPath(bubble,color.copy(alpha=.13f)); drawPath(bubble,color,style=line)
                drawCircle(color,w*.025f,Offset(w*.34f,h*.44f)); drawCircle(color,w*.025f,Offset(w*.51f,h*.44f))
                drawArc(color.copy(alpha=.65f), -65f, 190f, false, Offset(w*.54f,h*.43f), Size(w*.34f,h*.34f), style=line)
            }
        }
    }
}

fun moodWeatherLabel(value: Int) = listOf("想被轻轻接住", "有些低落", "薄雾停留", "平静如常", "一点晴意", "心里放晴", "明亮舒展")[value.coerceIn(-3, 3) + 3]
private fun energyLabel(value: Int) = listOf("想歇一歇", "有些疲乏", "精力不多", "还有余力", "精神不错", "活力充沛")[value.coerceIn(0,5)]
private fun stressLabel(value: Int) = listOf("轻松自在", "一点牵挂", "略有压力", "有些紧绷", "压力偏大", "很有压力")[value.coerceIn(0,5)]
private fun socialLabel(value: Int) = listOf("想独处", "想安静", "熟人就好", "愿意聊聊", "想见朋友", "很想交流")[value.coerceIn(0,5)]

@Composable
fun MoodPebble(mood: Int, modifier: Modifier = Modifier) {
    val color = when (mood.coerceIn(-3, 3)) {
        -3 -> Color(0xFFC4CCE7)
        -2 -> Color(0xFFCCD8EA)
        -1 -> Color(0xFFD8E3EC)
        0 -> Color(0xFFDCE7E6)
        1 -> Color(0xFFD2E7DC)
        2 -> Color(0xFFF0DFC9)
        else -> Color(0xFFECCFCE)
    }
    val ink = Color(0xFF535D74)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawCircle(color)
        drawCircle(Color.White.copy(alpha = .22f), radius = w * .31f, center = Offset(w * .4f, h * .36f))
        drawCircle(ink, w * .035f, Offset(w * .34f, h * .43f))
        drawCircle(ink, w * .035f, Offset(w * .66f, h * .43f))
        val mouth = Path().apply {
            moveTo(w * .35f, h * .66f)
            quadraticTo(w * .5f, h * (.66f + mood.coerceIn(-3, 3) * .04f), w * .65f, h * .66f)
        }
        drawPath(mouth, ink, style = Stroke(width = w * .045f, cap = StrokeCap.Round))
    }
}
