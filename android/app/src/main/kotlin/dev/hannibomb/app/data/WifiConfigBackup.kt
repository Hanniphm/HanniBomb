package dev.hannibomb.app.data

import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/** Secure export/import of Android's native WifiConfigStore.xml (contains saved credentials). */
object WifiConfigBackup {
    private const val MAX_XML_BYTES = 8 * 1024 * 1024
    private val candidatePaths = listOf(
        "/data/misc/apexdata/com.android.wifi/WifiConfigStore.xml",
        "/data/misc_ce/0/apexdata/com.android.wifi/WifiConfigStore.xml",
        "/data/misc/wifi/WifiConfigStore.xml",
    )

    data class Result(val success: Boolean, val message: String)

    private fun locateStore(): String? = candidatePaths.firstOrNull { RootShell.exists(it) }

    /** Accept only Android Wi-Fi config-store XML; external entities and DTDs are disabled. */
    fun validateXml(bytes: ByteArray): Boolean {
        if (bytes.isEmpty() || bytes.size > MAX_XML_BYTES) return false
        return runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                setFeature("http://xml.org/sax/features/external-general-entities", false)
                setFeature("http://xml.org/sax/features/external-parameter-entities", false)
                isXIncludeAware = false
                isExpandEntityReferences = false
            }
            val builder = factory.newDocumentBuilder()
            builder.setEntityResolver { _, _ -> throw IllegalArgumentException("External entities are not allowed") }
            val root = builder.parse(ByteArrayInputStream(bytes)).documentElement
            root.tagName == "WifiConfigStoreData" && root.getElementsByTagName("NetworkList").length > 0
        }.getOrDefault(false)
    }

    fun exportTo(context: Context, destination: Uri): Result {
        if (!RootShell.hasRoot()) return Result(false, "Root permission is required")
        val path = locateStore() ?: return Result(false, "Android Wi-Fi config store was not found on this device")
        val bytes = RootShell.readBytesStrict(path, MAX_XML_BYTES) ?: return Result(false, "Could not read Wi-Fi config store")
        if (!validateXml(bytes)) return Result(false, "The system Wi-Fi XML is invalid or unsupported")
        return try {
            val output = context.contentResolver.openOutputStream(destination, "wt")
                ?: return Result(false, "Could not open the selected destination")
            output.use { it.write(bytes); it.flush() }
            Result(true, "Wi-Fi XML backup exported. It contains saved network credentials; keep it private.")
        } catch (e: Exception) {
            Result(false, "Export failed: ${e.javaClass.simpleName}")
        }
    }

    fun readImport(context: Context, source: Uri): ByteArray? {
        return try {
            val input = context.contentResolver.openInputStream(source) ?: return null
            val bytes = input.use { stream ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val n = stream.read(buffer)
                    if (n < 0) break
                    total += n
                    if (total > MAX_XML_BYTES) return null
                    out.write(buffer, 0, n)
                }
                out.toByteArray()
            }
            bytes.takeIf(::validateXml)
        } catch (_: Exception) {
            null
        }
    }

    /** Replaces the native store only after backing up the current file and validating the input. */
    fun restore(context: Context, xml: ByteArray): Result {
        if (!RootShell.hasRoot()) return Result(false, "Root permission is required")
        if (!validateXml(xml)) return Result(false, "Invalid Wi-Fi backup XML")
        val target = locateStore() ?: return Result(false, "Android Wi-Fi config store was not found on this device")
        val current = RootShell.readBytesStrict(target, MAX_XML_BYTES)
            ?: return Result(false, "Could not create a safety backup of the current Wi-Fi settings")
        if (!validateXml(current)) return Result(false, "Current system Wi-Fi config is not valid XML; restore cancelled")

        val safetyDir = File(context.filesDir, "wifi-restore-safety").apply { mkdirs() }
        val safetyFile = File(safetyDir, "before-restore-${System.nanoTime()}.xml")
        return try {
            // Keep the last known-good file in app-private storage as a second recovery path.
            safetyFile.writeBytes(current)
            if (!safetyFile.isFile || safetyFile.length() != current.size.toLong()) {
                return Result(false, "Could not save the private safety copy; restore cancelled")
            }

            // Do not toggle Wi-Fi from here: stopping/starting the framework can write
            // its stale in-memory config back over the imported store. Require it off,
            // replace atomically, then ask the user to reboot to reload the store.
            val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
                ?: return Result(false, "Could not inspect Wi-Fi state; restore cancelled")
            if (runCatching { wifi.isWifiEnabled }.getOrDefault(true)) {
                return Result(false, "Turn Wi-Fi off in Android settings before restoring this XML")
            }

            // Capture the system file's exact numeric owner and permissions before replacement.
            val statOutput = RootShell.run("if [ -f '$target' ] && [ ! -L '$target' ]; then stat -c '%a:%u:%g' '$target'; fi").trim()
            val stat = statOutput.split(':')
            if (stat.size != 3 || !stat[0].matches(Regex("[0-7]{3,4}")) ||
                !stat[1].matches(Regex("[0-9]{1,10}")) || !stat[2].matches(Regex("[0-9]{1,10}"))) {
                return Result(false, "Could not verify Wi-Fi store permissions; restore cancelled")
            }
            val mode = stat[0]
            val owner = "${stat[1]}:${stat[2]}"

            val written = RootShell.writeBytesAtomic(target, xml, mode = mode, owner = owner)
            val verified = written && RootShell.readBytesStrict(target, MAX_XML_BYTES)?.contentEquals(xml) == true
            if (!verified) {
                val rolledBack = RootShell.writeBytesAtomic(target, current, mode = mode, owner = owner) &&
                    RootShell.readBytesStrict(target, MAX_XML_BYTES)?.contentEquals(current) == true
                Result(false, if (rolledBack) {
                    "Restore failed; the original Wi-Fi config was put back"
                } else {
                    "Restore failed and automatic rollback could not be verified. The private safety copy remains in app storage."
                })
            } else {
                Result(true, "Wi-Fi XML restored. Reboot Android to reload saved networks.")
            }
        } catch (e: Exception) {
            val stat = RootShell.run("stat -c '%a:%u:%g' '$target' 2>/dev/null").trim().split(':')
            if (stat.size == 3 && stat.all { it.matches(Regex("[0-9:]+")) }) {
                RootShell.writeBytesAtomic(target, current, mode = stat[0], owner = "${stat[1]}:${stat[2]}")
            }
            Result(false, "Restore failed; check the private safety copy (${e.javaClass.simpleName})")
        }
    }

}
