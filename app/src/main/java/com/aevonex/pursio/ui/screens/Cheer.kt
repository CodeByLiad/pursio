package com.aevonex.pursio.ui.screens

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aevonex.pursio.MainVm
import com.aevonex.pursio.core.Money
import com.aevonex.pursio.data.GoalE
import com.aevonex.pursio.ui.components.PocketShape
import com.aevonex.pursio.ui.theme.PT
import kotlin.random.Random

/** The whole screen turns the theme colour, with confetti, when a goal is reached. */
@Composable
fun CheerScreen(vm: MainVm, g: GoalE) {
    val t = PT.c
    val cur = vm.settings.value.currency
    fun close() { vm.cheer.value = null }
    BackHandler { close() }
    // Taps must not reach the screen underneath.
    Box(Modifier.fillMaxSize().background(t.pri).pointerInput(Unit) { detectTapGestures { } }) {
        Confetti()
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.Bottom) {
            Text("YOU\nDID\nIT!", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = t.onPri,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 80.sp, lineHeight = 76.sp, fontWeight = FontWeight.Black))
            Spacer(Modifier.height(16.dp))
            Text("${Money.format(g.savedMinor, cur)} saved for ${g.name}. You earned every bit of it.", color = t.onPri, fontSize = 18.sp, lineHeight = 26.sp)
            Spacer(Modifier.height(24.dp))
            Button({ vm.finishGoal(g.id); close() }, Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = PocketShape,
                colors = ButtonDefaults.buttonColors(containerColor = t.onPri, contentColor = t.pri)) { Text("I bought it", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            TextButton({ close() }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Keep saving", color = t.onPri, fontSize = 16.sp) }
        }
    }
}

private class Bit(val x: Float, val delay: Float, val drift: Float, val spin: Float, val color: Color)

/** One shower of paper. Left out when the phone has animations turned off. */
@Composable
private fun Confetti() {
    val ctx = LocalContext.current
    if (Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f) return
    val colors = listOf(Color(0xFFFFD23F), Color(0xFF9DC3F5), Color(0xFFA8E0CF), Color(0xFFF4A9C0), Color.White, Color(0xFF231710))
    val bits = remember { List(90) { Bit(Random.nextFloat(), Random.nextFloat() * 1.4f, Random.nextFloat() - .5f, 360f + Random.nextFloat() * 540f, colors[it % colors.size]) } }
    var seconds by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (seconds < 4.8f) seconds = (withFrameNanos { it } - start) / 1e9f
    }
    Canvas(Modifier.fillMaxSize()) {
        val w = 10.dp.toPx(); val h = 18.dp.toPx()
        bits.forEach { b ->
            val p = (seconds - b.delay) / 3.2f
            if (p in 0f..1f) {
                val at = Offset(b.x * size.width + b.drift * 120.dp.toPx() * p, -h + (size.height + h * 2) * p)
                rotate(b.spin * p, at + Offset(w / 2, h / 2)) { drawRoundRect(b.color, at, Size(w, h), CornerRadius(3.dp.toPx())) }
            }
        }
    }
}
