package id.nefusoft.anime

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import id.nefusoft.anime.data.Api

/** Pemuat gambar untuk seluruh aplikasi: cache memori + disk (gulir cepat tidak mengunduh/decode ulang), RGB565 lebih ringan. */
class NefuApp : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient { Api.http }
        .allowRgb565(true)
        .crossfade(false)
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.25).build() }
        .diskCache { DiskCache.Builder().directory(cacheDir.resolve("coil_img")).maxSizeBytes(200L * 1024 * 1024).build() }
        .build()
}
