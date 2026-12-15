package com.ichiyotsu.tokifonts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

private object FontSpecimens {
    data class Sample(val bitmap: Bitmap, val phrase: String)

    private val images = object : LruCache<String, Sample>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Sample) = value.bitmap.allocationByteCount
    }
    @Volatile private var phrases: JSONObject? = null

    fun get(context: Context, id: String): Sample? {
        images.get(id)?.let { return it }
        val index = phrases ?: synchronized(this) {
            phrases ?: (runCatching {
                JSONObject(context.assets.open("font-previews/index.json").bufferedReader().use { it.readText() })
            }.getOrDefault(JSONObject())).also { phrases = it }
        }
        val phrase = index.optString(id)
        if (phrase.isBlank()) return null
        val image = runCatching {
            context.assets.open("font-previews/$id.png").use { BitmapFactory.decodeStream(it) }
        }.getOrNull() ?: return null
        return Sample(image, phrase).also { images.put(id, it) }
    }
}

@Composable
internal fun BundledFontSpecimen(face: FontFace?, size: Int, fallback: String = "暂无离线预览") {
    val context = LocalContext.current.applicationContext
    val specimen by produceState<FontSpecimens.Sample?>(null, face?.id) {
        value = null
        value = face?.let { withContext(Dispatchers.IO) { FontSpecimens.get(context, it.id) } }
    }
    val result = specimen
    if (result != null && result.bitmap.width > 1) {
        Image(
            bitmap = result.bitmap.asImageBitmap(),
            contentDescription = result.phrase,
            modifier = Modifier.fillMaxWidth().height((size * 1.28f).dp)
                .testTag("bundled-font-specimen"),
            alignment = Alignment.CenterStart,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
        )
    } else {
        Text(
            result?.phrase ?: fallback,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
