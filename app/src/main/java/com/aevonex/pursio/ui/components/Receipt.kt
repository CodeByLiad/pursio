package com.aevonex.pursio.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.aevonex.pursio.MainVm
import java.io.ByteArrayOutputStream
import java.io.File

/** A receipt picture made small enough to send, turned the right way up. It is never kept on the phone. */
object ReceiptImage {
    private const val LONG_SIDE = 1600

    fun file(ctx: Context) = File(File(ctx.cacheDir, "receipts").apply { mkdirs() }, "receipt.jpg")

    /** The picture as base64 JPEG, or null when it cannot be read. */
    fun encode(ctx: Context, uri: Uri): String? = runCatching {
        fun open() = ctx.contentResolver.openInputStream(uri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= LONG_SIDE) sample *= 2
        val src = open()?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return null
        val turn = when (open()?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f; ExifInterface.ORIENTATION_ROTATE_180 -> 180f; ExifInterface.ORIENTATION_ROTATE_270 -> 270f; else -> 0f
        }
        val scale = (LONG_SIDE.toFloat() / maxOf(src.width, src.height)).coerceAtMost(1f)
        val out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, Matrix().apply { postScale(scale, scale); postRotate(turn) }, true)
        val bytes = ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    }.getOrNull()
}

/**
 * Opens the camera or the photo picker when the chat asks. It sits above the app lock, so a photo taken
 * while the app locked itself is not lost, and the lock stays as strict as before.
 */
@Composable
fun ReceiptCapture(vm: MainVm) {
    val ctx = LocalContext.current
    val wanted by vm.photoWanted.collectAsState()
    var shooting by rememberSaveable { mutableStateOf(false) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && shooting) vm.sendReceipt(Uri.fromFile(ReceiptImage.file(ctx))) else ReceiptImage.file(ctx).delete()
        shooting = false
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.sendReceipt(uri) }
    LaunchedEffect(wanted) {
        val w = wanted ?: return@LaunchedEffect
        vm.photoWanted.value = null
        runCatching {
            if (w == "camera") {
                shooting = true
                camera.launch(FileProvider.getUriForFile(ctx, ctx.packageName + ".files", ReceiptImage.file(ctx)))
            } else gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure { shooting = false; vm.actionError.value = "No app on this phone could open that. Try the other choice." }
    }
}
