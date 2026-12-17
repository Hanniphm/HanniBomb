package dev.hannibomb.app

import android.app.Application
import android.content.Context
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.request.crossfade
import com.topjohnwu.superuser.Shell
import dev.hannibomb.app.util.HttpUrlConnectionFetcher
import dev.hannibomb.app.util.LocaleHelper

class HannibombApplication :
    Application(),
    SingletonImageLoader.Factory {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(base))
    }

    override fun onCreate() {
        // Configure the global libsu Shell BEFORE super.onCreate so any
        // early IO that touches /data/adb/* uses the cached root shell.
        // FLAG_MOUNT_MASTER ensures we see the real filesystem (not the
        // module's overlay) when reading config/log paths.
        Shell.enableVerboseLogging = false
        Shell.setDefaultBuilder(
            Shell.Builder
                .create()
                .setFlags(Shell.FLAG_MOUNT_MASTER)
                .setTimeout(10),
        )
        super.onCreate()
        LocaleHelper.applySavedLocale(this)
        dev.hannibomb.app.data.stats.BenchmarkRecorder
            .getInstance(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .crossfade(true)
            .memoryCache {
                MemoryCache
                    .Builder()
                    .maxSizePercent(context, 0.20)
                    .build()
            }.diskCache {
                DiskCache
                    .Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(32L * 1024 * 1024)
                    .build()
            }.components {
                add(HttpUrlConnectionFetcher.Factory())
                if (Build.VERSION.SDK_INT >= 28) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
}
