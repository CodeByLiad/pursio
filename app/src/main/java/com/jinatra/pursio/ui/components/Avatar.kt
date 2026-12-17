package com.jinatra.pursio.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.jinatra.pursio.ui.theme.PT
import java.io.File

/** The profile picture lives only on this phone, as a small square JPEG in the app's private folder. */
object AvatarStore {
    private fun file(ctx: Context) = File(ctx.filesDir, "profile.jpg")

    fun save(ctx: Context, uri: Uri): Boolean = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 512 && bounds.outHeight / (sample * 2) >= 512) sample *= 2
        val src = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return false
        val side = minOf(src.width, src.height)
        val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        val out = Bitmap.createScaledBitmap(square, 320, 320, true)
        file(ctx).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        true
    }.getOrDefault(false)

    fun remove(ctx: Context) { file(ctx).delete() }
    fun load(ctx: Context): Bitmap? = file(ctx).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
}

/** Round profile picture, or the first letter of the name when none is set. [version] changes when the picture does. */
@Composable
fun Avatar(name: String, version: Long, size: Dp, modifier: Modifier = Modifier) {
    val t = PT.c
    val ctx = LocalContext.current
    val bmp = remember(version) { if (version > 0) AvatarStore.load(ctx) else null }
    if (bmp != null) Image(bmp.asImageBitmap(), "Profile picture", modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    else Box(modifier.size(size).clip(CircleShape).background(t.pri.copy(alpha = .18f)), contentAlignment = Alignment.Center) {
        Text(name.trim().take(1).uppercase().ifBlank { "U" }, color = t.priText, fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.SemiBold)
    }
}
