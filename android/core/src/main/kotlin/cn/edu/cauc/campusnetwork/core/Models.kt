package cn.edu.cauc.campusnetwork.core

import kotlinx.serialization.Serializable
import java.net.URI
import java.util.Locale

object CampusEndpoints {
    const val DEFAULT_PORTAL_URL = "http://192.168.100.200/"
    const val WIFI_PORTAL_URL = "http://192.168.4.252/"
    const val IPV6_TRIGGER_URL = "http://test6.ustc.edu.cn/"
    const val USTC_IPV6_PROBE_URL = "https://test6.ustc.edu.cn/"
    val PUBLIC_TARGETS = listOf(
        "https://www.cloudflare.com/cdn-cgi/trace",
        "https://www.apple.com/library/test/success.html",
    )
    val IPV6_EXTRA_TARGETS = listOf(
        "https://ipv6.tsinghua.edu.cn/",
    )
}

@Serializable
data class AccountProfile(
    val id: String,
    val label: String,
    val username: String,
    val password: String,
    val portalUrl: String = CampusEndpoints.DEFAULT_PORTAL_URL,
    val autoFillEnabled: Boolean = true,
    val autoSubmitEnabled: Boolean = true,
    val preferSilentLogin: Boolean = false,
    val isDefault: Boolean = false,
) {
    fun normalizedPortalUrl(): String {
        val trimmed = portalUrl.trim()
        if (trimmed.isEmpty()) return CampusEndpoints.DEFAULT_PORTAL_URL
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
    }

    fun portalOrigin(): String {
        val normalized = normalizedPortalUrl()
        return runCatching {
            val uri = URI(normalized)
            val scheme = uri.scheme ?: "http"
            val host = uri.host ?: return normalized.trimEnd('/')
            val portPart = if (uri.port != -1) ":${uri.port}" else ""
            "$scheme://$host$portPart"
        }.getOrElse { normalized.trimEnd('/') }
    }

    fun portalHost(): String {
        return runCatching { URI(normalizedPortalUrl()).host.orEmpty() }
            .getOrDefault("")
    }

    fun maskedUsername(): String {
        val trimmed = username.trim()
        if (trimmed.length <= 4) return trimmed
        return "${trimmed.take(2)}****${trimmed.takeLast(3)}"
    }
}

@Serializable
data class ConnectivityStatus(
    val ipv4: Boolean = false,
    val ipv6: Boolean = false,
) {
    val isDualStackOnline: Boolean
        get() = ipv4 && ipv6
}

@Serializable
data class CampusQuota(
    val accountID: String? = null,
    val balanceYuan: Double? = null,
    val remainingKB: Long? = null,
    val isUnlimitedFlow: Boolean = false,
    val usedKB: Long? = null,
    val ipv6UsedKB: Long? = null,
    val onlineMinutes: Long? = null,
    val ipv4Address: String? = null,
    val ipv6Address: String? = null,
) {
    val remainingText: String
        get() = when {
            isUnlimitedFlow -> "不限量"
            remainingKB != null -> formatTraffic(remainingKB)
            else -> "--"
        }

    val balanceText: String
        get() = balanceYuan?.let(::formatCurrency) ?: "--"

    val usedText: String?
        get() = usedKB?.let(::formatTraffic)

    val ipv6UsedText: String?
        get() = ipv6UsedKB?.let(::formatTraffic)

    val isLowRemainingFlow: Boolean
        get() = remainingKB != null && remainingKB < 1_048_576L

    val isLowBalance: Boolean
        get() = balanceYuan != null && balanceYuan < 5.0

    companion object {
        fun formatTraffic(kb: Long): String {
            val safe = kb.coerceAtLeast(0L)
            return when {
                safe < 1024L -> "$safe KB"
                safe < 1_048_576L -> String.format(Locale.US, "%.1f MB", safe / 1024.0)
                else -> String.format(Locale.US, "%.2f GB", safe / 1_048_576.0)
            }
        }

        fun formatCurrency(yuan: Double): String =
            String.format(Locale.US, "¥%.2f", yuan)
    }
}

@Serializable
data class CachedCampusQuota(
    val quota: CampusQuota,
    val updatedAtEpochMillis: Long,
)

sealed interface PortalQueryResult {
    data class Online(val quota: CampusQuota) : PortalQueryResult
    data object Offline : PortalQueryResult
    data object Unreachable : PortalQueryResult
}

data class SilentLoginResult(
    val ok: Boolean,
    val message: String,
    val via: String = "",
)
