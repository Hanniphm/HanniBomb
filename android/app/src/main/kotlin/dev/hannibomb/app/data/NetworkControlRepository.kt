package dev.hannibomb.app.data

import android.content.Context

/** Root-backed network controls adapted to hannibomb's existing libsu bridge. */
object NetworkControlRepository {
    data class NetworkStatus(
        val interfaceName: String,
        val privateDnsMode: String,
        val privateDnsHost: String,
        val tcpCurrent: String,
        val tcpAvailable: List<String>,
        val ipv6Enabled: Boolean?,
    )

    data class LinkTest(
        val reachable: Boolean,
        val averageRttMs: Double?,
        val packetLossPercent: Int?,
        val raw: String,
    )

    private const val PREFS = "hannibomb_network_control"
    const val SYSTEM_DNS = "@system"

    val dnsProviders: List<Pair<String, String>> = listOf(
        "System default" to SYSTEM_DNS,
        "Cloudflare" to "one.one.one.one",
        "Cloudflare Family" to "family.cloudflare-dns.com",
        "Google Public DNS" to "dns.google",
        "Quad9" to "dns.quad9.net",
        "AdGuard DNS" to "dns.adguard-dns.com",
    )

    private val hostnamePattern = Regex(
        "^[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)*$",
    )

    fun isValidDnsHost(host: String): Boolean =
        host.length in 1..253 && hostnamePattern.matches(host) && !host.all { it.isDigit() || it == '.' }

    fun status(): NetworkStatus {
        val route = RootShell.run("ip route get 1.1.1.1 2>/dev/null")
        val iface = Regex("\\bdev\\s+([A-Za-z0-9_.:-]+)").find(route)?.groupValues?.get(1) ?: "—"
        val dnsMode = RootShell.run("settings get global private_dns_mode").ifBlank { "null" }
        val dnsHost = RootShell.run("settings get global private_dns_specifier").ifBlank { "null" }
        val tcpCurrent = RootShell.run("cat /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null").trim()
        val tcpAvailable = RootShell.run("cat /proc/sys/net/ipv4/tcp_available_congestion_control 2>/dev/null")
            .split(Regex("\\s+"))
            .filter { it.matches(Regex("[A-Za-z0-9_-]{1,32}")) }
            .distinct()
        val ipv6Raw = RootShell.run("cat /proc/sys/net/ipv6/conf/all/disable_ipv6 2>/dev/null").trim()
        val ipv6Enabled = when (ipv6Raw) { "0" -> true; "1" -> false; else -> null }
        return NetworkStatus(iface, dnsMode, dnsHost, tcpCurrent, tcpAvailable, ipv6Enabled)
    }

    fun testLink(): LinkTest {
        val output = RootShell.runWithStderr("ping -c 4 -W 2 1.1.1.1 2>&1")
        val loss = Regex("([0-9]{1,3})%\\s*packet loss", RegexOption.IGNORE_CASE)
            .find(output)?.groupValues?.get(1)?.toIntOrNull()
        val rtt = Regex("(?:min/avg/max/(?:mdev|stddev))\\s*=\\s*[0-9.]+/([0-9.]+)/")
            .find(output)?.groupValues?.get(1)?.toDoubleOrNull()
        return LinkTest(
            reachable = loss != null && loss < 100,
            averageRttMs = rtt,
            packetLossPercent = loss,
            raw = output.take(1600),
        )
    }

    fun applyPrivateDns(context: Context, rawHost: String): Boolean {
        if (!RootShell.hasRoot()) return false
        val host = rawHost.trim()
        if (host != SYSTEM_DNS && !isValidDnsHost(host)) return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("dns_original_saved", false)) {
            val mode = RootShell.run("settings get global private_dns_mode").trim().ifBlank { "null" }
            val specifier = RootShell.run("settings get global private_dns_specifier").trim().ifBlank { "null" }
            if (mode !in setOf("null", "off", "opportunistic", "hostname")) return false
            if (specifier != "null" && specifier.isNotEmpty() && !isValidDnsHost(specifier)) return false
            if (!prefs.edit()
                    .putBoolean("dns_original_saved", true)
                    .putString("dns_original_mode", mode)
                    .putString("dns_original_host", specifier)
                    .commit()) return false
        }
        val script = if (host == SYSTEM_DNS) {
            "settings delete global private_dns_specifier && settings put global private_dns_mode opportunistic"
        } else {
            "settings put global private_dns_specifier '$host' && settings put global private_dns_mode hostname"
        }
        if (RootShell.exec(script) != 0) return false
        val modeNow = RootShell.run("settings get global private_dns_mode").trim()
        val hostNow = RootShell.run("settings get global private_dns_specifier").trim()
        return if (host == SYSTEM_DNS) modeNow == "opportunistic" && hostNow in setOf("null", "")
        else modeNow == "hostname" && hostNow == host
    }

    fun restorePrivateDns(context: Context): Boolean {
        if (!RootShell.hasRoot()) return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("dns_original_saved", false)) return true
        val mode = prefs.getString("dns_original_mode", "null") ?: "null"
        val host = prefs.getString("dns_original_host", "null") ?: "null"
        if (mode !in setOf("null", "", "off", "opportunistic", "hostname")) return false
        if (host !in setOf("null", "") && !isValidDnsHost(host)) return false
        val hostCmd = if (host in setOf("null", "")) "settings delete global private_dns_specifier"
            else "settings put global private_dns_specifier '$host'"
        val modeCmd = if (mode in setOf("null", "")) "settings delete global private_dns_mode"
            else "settings put global private_dns_mode '$mode'"
        if (RootShell.exec("$hostCmd && $modeCmd") != 0) return false
        val modeNow = RootShell.run("settings get global private_dns_mode").trim()
        val hostNow = RootShell.run("settings get global private_dns_specifier").trim()
        val modeMatches = modeNow == mode || modeNow in setOf("null", "") && mode in setOf("null", "")
        val hostMatches = hostNow == host || hostNow in setOf("null", "") && host in setOf("null", "")
        if (modeMatches && hostMatches) {
            prefs.edit().remove("dns_original_saved").remove("dns_original_mode").remove("dns_original_host").commit()
            return true
        }
        return false
    }

    fun applyTcpCongestion(context: Context, algorithm: String): Boolean {
        if (!RootShell.hasRoot() || !algorithm.matches(Regex("[A-Za-z0-9_-]{1,32}"))) return false
        val available = RootShell.run("cat /proc/sys/net/ipv4/tcp_available_congestion_control 2>/dev/null")
            .split(Regex("\\s+")).filter { it.isNotBlank() }.toSet()
        if (algorithm !in available) return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("tcp_original_saved", false)) {
            val original = RootShell.run("cat /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null").trim()
            if (!original.matches(Regex("[A-Za-z0-9_-]{1,32}"))) return false
            if (!prefs.edit().putBoolean("tcp_original_saved", true).putString("tcp_original", original).commit()) return false
        }
        return RootShell.exec("echo '$algorithm' > /proc/sys/net/ipv4/tcp_congestion_control") == 0 &&
            RootShell.run("cat /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null").trim() == algorithm
    }

    fun restoreTcpCongestion(context: Context): Boolean {
        if (!RootShell.hasRoot()) return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("tcp_original_saved", false)) return true
        val original = prefs.getString("tcp_original", null) ?: return false
        if (!original.matches(Regex("[A-Za-z0-9_-]{1,32}"))) return false
        val available = RootShell.run("cat /proc/sys/net/ipv4/tcp_available_congestion_control 2>/dev/null")
            .split(Regex("\\s+")).filter { it.isNotBlank() }.toSet()
        if (original !in available) return false
        val ok = RootShell.exec("echo '$original' > /proc/sys/net/ipv4/tcp_congestion_control") == 0 &&
            RootShell.run("cat /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null").trim() == original
        if (ok) prefs.edit().remove("tcp_original_saved").remove("tcp_original").commit()
        return ok
    }
}
