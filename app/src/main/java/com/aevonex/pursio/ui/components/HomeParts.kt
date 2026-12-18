@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aevonex.pursio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.ui.theme.AiViolet
import com.aevonex.pursio.ui.theme.PT
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class Tab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Rounded.Home), Plan("Plan", Icons.Rounded.PieChart), Accounts("Accounts", Icons.Rounded.AccountBalanceWallet), Bills("Bills", Icons.Rounded.Receipt), More("More", Icons.Rounded.GridView)
}

/** Floating Bento navigation: a rounded bar of four tabs and one "+" action. */
@Composable
fun BentoNav(current: Tab, onSelect: (Tab) -> Unit, onAdd: () -> Unit, addLabel: String, modifier: Modifier = Modifier) {
    val t = PT.c
    Row(modifier.padding(horizontal = 14.dp).navigationBarsPadding().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).height(64.dp).shadow(if (t.dark) 0.dp else 6.dp, RoundedCornerShape(32.dp)).clip(RoundedCornerShape(32.dp))
            .background(t.navBg).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Tab.entries.filter { it != Tab.Bills }.forEach { tab ->
                val on = tab == current
                // The ripple used to paint a hard-edged rectangle the full height of the tab,
                // because the clickable area was never clipped: that was the grey box that
                // appeared on tap and sat there inside a bar whose every other edge is round.
                // Clipping it to a pill makes the press look like part of the bar, and the pill
                // doubles as the selected indicator.
                // A small, quick overshoot when a tab takes over. Fast enough not to be in the
                // way, big enough to feel like something happened.
                val bump by animateFloatAsState(
                    if (on) 1f else .9f,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
                    label = "navBump",
                )
                Column(
                    Modifier.weight(1f).height(52.dp).padding(horizontal = 2.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(role = Role.Tab) { onSelect(tab) }
                        .semantics { contentDescription = tab.label + if (on) ", selected" else "" },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        tab.icon, null, tint = if (on) t.priText else t.mut,
                        modifier = Modifier.size(24.dp).graphicsLayer { scaleX = bump; scaleY = bump },
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(tab.label, color = if (on) t.priText else t.mut, fontSize = 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(60.dp).shadow(if (t.dark) 0.dp else 6.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).background(t.acc)
            .clickable(role = Role.Button, onClick = onAdd).semantics { contentDescription = addLabel }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, null, tint = t.accOn, modifier = Modifier.size(28.dp))
        }
    }
}

/**
 * Small AI button, fixed violet in every theme. Drag it anywhere; on release it snaps to the nearest
 * screen edge. It never sits over the navigation area. Tap opens the AI chat (or setup).
 */
@Composable
fun AiButton(onClick: () -> Unit, initialSide: String, initialY: Float, onMoved: (String, Float) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val d = LocalDensity.current
        val hit = 48.dp; val margin = 6.dp
        val wPx = with(d) { maxWidth.toPx() }; val hPx = with(d) { maxHeight.toPx() }
        val hitPx = with(d) { hit.toPx() }; val mPx = with(d) { margin.toPx() }
        val topPx = with(d) { 96.dp.toPx() }; val botPx = hPx - with(d) { 112.dp.toPx() } - hitPx
        val minX = mPx; val maxX = wPx - hitPx - mPx
        var x by remember { mutableFloatStateOf(if (initialSide == "left") minX else maxX) }
        var y by remember { mutableFloatStateOf((topPx + (botPx - topPx) * initialY).coerceIn(topPx, botPx)) }
        var dragging by remember { mutableStateOf(false) }
        Box(Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.size(hit)
            .pointerInput(wPx, hPx) {
                detectDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = {
                        dragging = false
                        // snap to the nearest edge (left, right, top or bottom of the allowed area)
                        val dl = x - minX; val dr = maxX - x; val dt = y - topPx; val db = botPx - y
                        val m = minOf(dl, dr, dt, db)
                        when (m) { dl -> x = minX; dr -> x = maxX; dt -> y = topPx; else -> y = botPx }
                        onMoved(if (x < wPx / 2) "left" else "right", ((y - topPx) / max(1f, botPx - topPx)).coerceIn(0f, 1f))
                    },
                    onDragCancel = { dragging = false },
                ) { change, drag -> change.consume(); x = (x + drag.x).coerceIn(minX, maxX); y = (y + drag.y).coerceIn(topPx, botPx) }
            }
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Open Pursio AI. Drag to move along the screen edges." },
            contentAlignment = Alignment.Center) {
            Box(Modifier.size(if (dragging) 38.dp else 34.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(AiViolet), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** One bar per day, today in the accent, future days as faint stubs, a dashed ideal line, a $-scale on the right. */
@Composable
fun DayBars(daily: List<Long>, daysInMonth: Int, idealMinor: Long, currency: String, modifier: Modifier = Modifier) {
    val t = PT.c
    val meas = rememberTextMeasurer()
    val today = daily.size
    val scaleMax = remember(daily, idealMinor) {
        val peak = max(daily.maxOrNull() ?: 0L, idealMinor)
        niceCeil(max(peak, 1L))
    }
    val desc = "Daily spending, one bar per day. Today you spent ${Money.format(daily.lastOrNull() ?: 0, currency)}. The dashed line is the ideal daily spend of ${Money.format(idealMinor, currency)}."
    Canvas(modifier.fillMaxWidth().height(152.dp).semantics { contentDescription = desc }) {
        val labelW = 44.dp.toPx(); val plotW = size.width - labelW; val h = size.height - 24.dp.toPx()
        val pitch = plotW / daysInMonth; val bw = pitch - 2.6f.dp.toPx()
        fun y(v: Long) = h - (v.toFloat() / scaleMax) * (h - 4.dp.toPx())
        val label = TextStyle(color = t.mut, fontSize = 11.sp)
        for (i in 0..3) {
            val v = scaleMax * i / 3
            val yy = y(v)
            if (i > 0) drawLine(t.line, Offset(0f, yy), Offset(plotW, yy), 1.dp.toPx())
            val txt = Money.format(v, currency).substringBefore('.')
            val r = meas.measure(txt, label)
            drawText(r, topLeft = Offset(size.width - r.size.width, yy - r.size.height / 2f + if (i == 0) -6.dp.toPx() else 0f))
        }
        for (i in 0 until daysInMonth) {
            val x = i * pitch + 1.3f.dp.toPx()
            if (i < today) {
                val v = daily[i]
                val bh = max(y(0) - y(v), 3.dp.toPx())
                drawRoundRect(if (i == today - 1) t.acc else t.pri, Offset(x, y(0) - bh), Size(bw, bh), CornerRadius(3.dp.toPx()))
            } else {
                drawRoundRect(t.mut.copy(alpha = .3f), Offset(x, y(0) - 5.dp.toPx()), Size(bw, 5.dp.toPx()), CornerRadius(2.5f.dp.toPx()))
            }
        }
        // x axis labels under the bars: first day, today (under today's bar), last day
        val ay = y(0) + 6.dp.toPx()
        val d1 = meas.measure("Day 1", label); drawText(d1, topLeft = Offset(0f, ay))
        val dn = meas.measure("Day $daysInMonth", label); drawText(dn, topLeft = Offset(plotW - dn.size.width, ay))
        val tl = meas.measure("Today", TextStyle(color = t.tx, fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
        val tx = ((today - 0.5f) * pitch - tl.size.width / 2f).coerceIn(d1.size.width + 8.dp.toPx(), plotW - dn.size.width - tl.size.width - 8.dp.toPx())
        if (tx > d1.size.width) drawText(tl, topLeft = Offset(tx, ay))
        val yi = y(idealMinor)
        drawLine(t.tx, Offset(0f, yi), Offset(plotW, yi), 1.3f.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
        val il = meas.measure("Ideal " + Money.format(idealMinor, currency), TextStyle(color = t.tx, fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
        // Below the line when there is room under it, otherwise above, so it never lands on the day labels.
        val below = yi + 3.dp.toPx(); val room = y(0) - below - il.size.height
        drawText(il, topLeft = Offset(plotW - il.size.width, if (room >= 2.dp.toPx()) below else yi - 3.dp.toPx() - il.size.height))
    }
}

private fun niceCeil(v: Long): Long {
    var mag = 1L
    while (mag * 10 <= v) mag *= 10
    val n = listOf(10L, 15, 20, 30, 40, 50, 60, 80, 100).map { it * mag / 10 }.first { it >= v }
    return (n + 2) / 3 * 3
}


/** The month so far as one smooth line (total spent, day by day) against a dashed even-pace line. Drawn in the hero's text colour. */
@Composable
fun HeroChart(daily: List<Long>, daysInMonth: Int, idealMinor: Long, currency: String, modifier: Modifier = Modifier) {
    val t = PT.c
    val today = daily.size
    val cum = remember(daily) { var s = 0L; daily.map { s += it; s } }
    val total = cum.lastOrNull() ?: 0L
    val desc = "Spending this month so far is ${Money.format(total, currency)}. The dashed line shows an even pace of ${Money.format(idealMinor * today, currency)} by today."
    Canvas(modifier.fillMaxWidth().height(66.dp).semantics { contentDescription = desc }) {
        val padY = 8.dp.toPx(); val h = size.height - padY * 2; val w = size.width
        val top = max(max(total, idealMinor * today), 1L) * 1.08f
        fun x(i: Int) = if (daysInMonth <= 1) 0f else i.toFloat() / (daysInMonth - 1) * w
        fun y(v: Long) = padY + h - (v / top) * h
        val on = t.onPri
        if (cum.isNotEmpty()) {
            val pts = (0 until today).map { Offset(x(it), y(cum[it])) }
            val line = androidx.compose.ui.graphics.Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) { val a = pts[i - 1]; val b = pts[i]; val cx = (a.x + b.x) / 2; cubicTo(cx, a.y, cx, b.y, b.x, b.y) }
            }
            val fill = androidx.compose.ui.graphics.Path().apply { addPath(line); lineTo(pts.last().x, size.height); lineTo(pts[0].x, size.height); close() }
            drawPath(fill, on.copy(alpha = .16f))
            drawLine(on.copy(alpha = .6f), Offset(x(0), y(0)), Offset(x(today - 1), y(idealMinor * today)), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
            drawPath(line, on, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
            drawCircle(t.acc, 6.dp.toPx(), pts.last()); drawCircle(on, 6.dp.toPx(), pts.last(), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        }
    }
}
