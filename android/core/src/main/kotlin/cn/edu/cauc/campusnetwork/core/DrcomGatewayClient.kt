package cn.edu.cauc.campusnetwork.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URI
import java.net.URLEncoder
import kotlin.random.Random

class DrcomGatewayClient(
    private val timeoutMillis: Int = 2500,
) {
    suspend fun fetchQuota(portalUrl: String = CampusEndpoints.DEFAULT_PORTAL_URL): PortalQueryResult =
        withContext(Dispatchers.IO) {
            val origin = AccountProfile(id = "", label = "", username = "", password = "", portalUrl = portalUrl)
                .portalOrigin()
            val token = Random.nextInt(1000, 999_999)
            val url = "$origin/drcom/chkstatus?callback=dr1002&jsVersion=4.1.3&v=$token&lang=zh"

            val bytes = getDirectBytes(url, timeoutMillis) ?: return@withContext PortalQueryResult.Unreachable
            CampusQuotaParser.parse(bytes) ?: PortalQueryResult.Unreachable
        }

    suspend fun attemptSilentLogin(
        profile: AccountProfile,
        localIpv6: String? = null,
        localIpv4: String? = null,
    ): SilentLoginResult = withContext(Dispatchers.IO) {
        val sid = profile.username.trim()
        val pwd = profile.password
        if (sid.isEmpty() || pwd.isEmpty()) {
            return@withContext SilentLoginResult(ok = false, message = "账号或密码为空", via = "none")
        }

        val v6 = localIpv6?.trim()?.takeIf { it.isNotEmpty() }
            ?: LocalNetworkInspector.findLocalGlobalIpv6().orEmpty()

        val origin = profile.portalOrigin()
        val ts = System.currentTimeMillis()
        val drcomUrl = "$origin/drcom/login?callback=dr1003" +
            "&DDDDD=${urlEncode(sid)}" +
            "&upass=${urlEncode(pwd)}" +
            "&0MKKey=123456&R1=0&R2=&R3=0&R6=1&para=00&v6ip=${urlEncode(v6)}" +
            "&terminal_type=2&lang=zh-cn&jsVersion=4.1.3&v=$ts&lang=zh"

        val drcomBytes = getDirectBytes(drcomUrl, 6000)
        if (drcomBytes != null) {
            val drcomResult = CampusQuotaParser.parseLoginResult(drcomBytes, via = "drcom")
            if (drcomResult.ok) return@withContext drcomResult
        }

        val hostOnly = runCatching { URI(origin).host }.getOrNull().orEmpty()
        if (hostOnly.isEmpty()) {
            return@withContext SilentLoginResult(ok = false, message = "无法解析网关地址", via = "drcom")
        }
        val scheme = runCatching { URI(origin).scheme ?: "http" }.getOrDefault("http")
        val eportalBase = "$scheme://$hostOnly:801"

        val localIp = resolveLanIp(origin)
            ?: localIpv4?.trim()?.takeIf { it.isNotEmpty() }
            ?: LocalNetworkInspector.findLocalLanIpv4()
            ?: ""
        val eportalUrl = "$eportalBase/eportal/portal/login?callback=dr1003&login_method=1" +
            "&user_account=${urlEncode(",0,$sid")}" +
            "&user_password=${urlEncode(pwd)}" +
            "&wlan_user_ip=${urlEncode(localIp)}" +
            "&wlan_user_ipv6=${urlEncode(v6)}&wlan_user_mac=000000000000&wlan_ac_ip=&wlan_ac_name=" +
            "&jsVersion=4.1.3&terminal_type=1&lang=zh-cn&v=$ts"

        val eportalBytes = getDirectBytes(eportalUrl, 6000)
            ?: return@withContext SilentLoginResult(ok = false, message = "无法连接网关认证接口", via = "eportal")

        CampusQuotaParser.parseLoginResult(eportalBytes, via = "eportal")
    }

    suspend fun triggerIPv6Nudge(
        profile: AccountProfile? = null,
        localIpv6: String? = null,
    ) {
        withContext(Dispatchers.IO) {
            getDirectBytes(CampusEndpoints.IPV6_TRIGGER_URL, 3500, followRedirects = true)
        }
        if (profile != null && profile.username.isNotBlank() && profile.password.isNotBlank()) {
            val v6 = localIpv6?.trim()?.takeIf { it.isNotEmpty() }
                ?: LocalNetworkInspector.findLocalGlobalIpv6()
            if (v6 != null) {
                runCatching { attemptSilentLogin(profile, localIpv6 = v6) }
            }
        }
    }

    private fun resolveLanIp(origin: String): String? {
        val htmlBytes = getDirectBytes("$origin/1.htm?_t=${System.currentTimeMillis()}", 2500) ?: return null
        return CampusQuotaParser.extractIpv4FromHtml(htmlBytes.decodeToString())
    }

    private fun getDirectBytes(
        urlString: String,
        timeout: Int,
        followRedirects: Boolean = false,
    ): ByteArray? {
        return runCatching {
            val connection = (URI(urlString).toURL().openConnection(Proxy.NO_PROXY) as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeout
                readTimeout = timeout
                instanceFollowRedirects = followRedirects
                useCaches = false
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) return@runCatching null
                connection.inputStream.use { it.readBytes() }
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())
}
