package com.mpora.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mpora.app.data.SpeedStatus

/**
 * The central Mpora circle: ring colour = status (green / orange / red), centre shows the
 * current speed, the legal limit and the difference, with a violation counter on the ring.
 */
@Composable
fun SpeedCircle(
    speedKmh: Int,
    limitKmh: Int,
    status: SpeedStatus,
    violations: Int,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val ring by animateColorAsState(
        if (active) status.color() else MporaColors.Border, tween(300), label = "ring",
    )
    val pulse = rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 1f, targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "alpha",
    )
    val ringAlpha = if (active && status == SpeedStatus.VIOLATION) pulse.value else 1f
    val diff = speedKmh - limitKmh

    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.055f
            drawCircle(MporaColors.Bg)
            drawCircle(
                ring.copy(alpha = ringAlpha),
                radius = size.minDimension / 2 - stroke / 2,
                style = Stroke(stroke),
            )
            drawCircle(MporaColors.Surface, radius = size.minDimension / 2 - stroke * 1.5f)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("MPORA", color = MporaColors.Muted, fontSize = 13.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
            Text(
                if (active) "$speedKmh" else "--",
                color = MporaColors.Text, fontSize = 88.sp, fontWeight = FontWeight.Bold,
            )
            Text("KPH", color = MporaColors.Muted, fontSize = 14.sp, letterSpacing = 2.sp)
            HorizontalDivider(Modifier.padding(vertical = 8.dp).width(190.dp), color = MporaColors.Border, thickness = 2.dp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                LimitSign(limitKmh)
                Box(Modifier.padding(horizontal = 14.dp).width(2.dp).height(44.dp).alpha(1f)) {
                    Canvas(Modifier.fillMaxSize()) { drawRect(MporaColors.Border) }
                }
                Text(
                    when {
                        !active -> "--"
                        diff > 0 -> "+$diff"
                        else -> "$diff"
                    },
                    color = if (active) status.color() else MporaColors.Muted,
                    fontSize = 34.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(78.dp),
                )
            }
            Surface(
                modifier = Modifier.padding(top = 10.dp),
                shape = CircleShape, color = MporaColors.Bg,
                border = BorderStroke(2.dp, if (active) status.color() else MporaColors.Border),
            ) {
                Text(
                    "$violations violations", color = MporaColors.Text, fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
fun LimitSign(limit: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.size(54.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color.White)
            drawCircle(Color(0xFFDC2626), radius = size.minDimension / 2 - 3.5.dp.toPx(), style = Stroke(7.dp.toPx()))
        }
        Text("$limit", color = Color(0xFF0F172A), fontSize = 21.sp, fontWeight = FontWeight.Bold)
    }
}
