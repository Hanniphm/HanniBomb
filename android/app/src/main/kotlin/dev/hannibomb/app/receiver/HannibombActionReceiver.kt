package dev.hannibomb.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import dev.hannibomb.app.data.UiDropboxStore
import dev.hannibomb.app.data.stats.AutoRecordPrefs
import dev.hannibomb.app.data.stats.BenchmarkRecorder
import dev.hannibomb.app.discord.DiscordAuthManager
import dev.hannibomb.app.service.DiscordPresenceService
import dev.hannibomb.app.util.VersionSkewChecker

class HannibombActionReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        when (intent.action) {
            "dev.hannibomb.app.ACTION_GAME_ENTER" -> {
                val pkg = intent.getStringExtra("pkg") ?: return
                val mode = intent.getStringExtra("mode") ?: "Performance"
                val message = intent.getStringExtra("message") ?: "$pkg: $mode"
                val sessionId = intent.getStringExtra("session_id")
                val daemonVersion = intent.getStringExtra("daemon_version")

                if (!daemonVersion.isNullOrBlank()) {
                    val appVersion = VersionSkewChecker.readAppVersion(context)
                    VersionSkewChecker
                        .detectSkew(appVersion, daemonVersion, VersionSkewChecker.EXPECTED_PROTOCOL_VERSION)
                        ?.let { skew ->
                            UiDropboxStore.forApp(context).emit(
                                tag = "VERSION_SKEW",
                                body = "Tag: VERSION_SKEW\nSource: ACTION_GAME_ENTER\nSessionId: ${sessionId ?: "none"}\nDetail: $skew\n",
                                cooldownKey = "skew:$daemonVersion",
                                cooldownMs = 300_000L,
                            )
                        }
                }

                // 1. Show Toast
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

                // 2. Check Auto Record
                val autoRecordPrefs = AutoRecordPrefs.getInstance(context)
                if (autoRecordPrefs.isAutoRecordEnabled(pkg)) {
                    BenchmarkRecorder.getInstance(context).startAutoRecording(pkg, mode.lowercase())
                }

                // 3. Start Discord Rich Presence only when configured and enabled
                if (DiscordAuthManager.getInstance(context).shouldTriggerService()) {
                    DiscordPresenceService.startForGame(context, pkg, mode)
                }
            }

            "dev.hannibomb.app.ACTION_GAME_EXIT" -> {
                // Finalize Auto Record if recording
                val recorder = BenchmarkRecorder.getInstance(context)
                if (recorder.isRecording.value) {
                    recorder.stopManualRecording()
                }
                if (DiscordAuthManager.getInstance(context).shouldTriggerService()) {
                    DiscordPresenceService.scheduleExit(context)
                }
            }

            "dev.hannibomb.app.ACTION_SHOW_TOAST", "dev.hannibomb.app.TOAST" -> {
                val message = intent.getStringExtra("message") ?: "hannibomb: Tweaks applied"
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
