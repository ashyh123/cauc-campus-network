package cn.edu.cauc.campusnetwork.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

object CampusQuotaParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Serializable
    private data class RawChkStatus(
        val result: JsonElement? = null,
        val uid: String? = null,
        val fee: Long? = null,
        val olflow: Long? = null,
        val flow: Long? = null,
        val v6af: Long? = null,
        val time: Long? = null,
        val v4ip: String? = null,
        val v46ip: String? = null,
        val v6ip: String? = null,
    )

    @Serializable
    private data class RawLoginResponse(
        val result: JsonElement? = null,
        val msg: String? = null,
        val msga: String? = null,
    )

    fun parse(rawBytes: ByteArray): PortalQueryResult? {
        if (rawBytes.isEmpty()) return null
        // Decode lossily as UTF-8 so raw GBK bytes inside fields such as "NID" never abort parsing.
        val jsonSlice = extractJsonObject(rawBytes.decodeToString()) ?: return null
        val raw = runCatching { json.decodeFromString<RawChkStatus>(jsonSlice) }.getOrNull() ?: return null

        return when (parseIntElement(raw.result)) {
            0 -> PortalQueryResult.Offline
            1 -> {
                val balanceYuan = raw.fee?.let { rawFee ->
                    if (rawFee >= 0) {
                        (rawFee - (rawFee % 100)) / 10_000.0
                    } else {
                        rawFee / 10_000.0
                    }
                }
                val unlimited = raw.olflow == 4_294_967_295L
                val remainingKB = if (unlimited) null else raw.olflow

                PortalQueryResult.Online(
                    CampusQuota(
                        accountID = nonEmpty(raw.uid),
                        balanceYuan = balanceYuan,
                        remainingKB = remainingKB,
                        isUnlimitedFlow = unlimited,
                        usedKB = raw.flow,
                        ipv6UsedKB = raw.v6af,
                        onlineMinutes = raw.time,
                        ipv4Address = nonEmpty(raw.v4ip) ?: nonEmpty(raw.v46ip),
                        ipv6Address = nonEmpty(raw.v6ip),
                    )
                )
            }
            else -> null
        }
    }

    fun parseLoginResult(rawBytes: ByteArray, via: String): SilentLoginResult {
        val text = rawBytes.decodeToString()
        val jsonSlice = extractJsonObject(text)
            ?: return SilentLoginResult(ok = false, message = "网关返回非 JSON 响应", via = via)

        val raw = runCatching { json.decodeFromString<RawLoginResponse>(jsonSlice) }.getOrNull()
            ?: return SilentLoginResult(ok = false, message = "无法解析网关登录响应", via = via)

        val resultCode = parseIntElement(raw.result)
        val msg = nonEmpty(raw.msg) ?: nonEmpty(raw.msga) ?: ""
        return if (resultCode == 1) {
            SilentLoginResult(ok = true, message = msg.ifEmpty { "登录成功" }, via = via)
        } else {
            SilentLoginResult(ok = false, message = msg.ifEmpty { "网关未接受登录 (result=$resultCode)" }, via = via)
        }
    }

    fun extractIpv4FromHtml(html: String): String? {
        val v4ipMatch = Regex("""v4ip\s*=\s*['"]([0-9.]+)['"]""").find(html)
            ?: Regex("""lip\s*=\s*['"]([0-9.]+)['"]""").find(html)
        return v4ipMatch?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
    }

    private fun extractJsonObject(text: String): String? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end < start) return null
        return text.substring(start, end + 1)
    }

    private fun parseIntElement(element: JsonElement?): Int? {
        val primitive = element as? JsonPrimitive ?: return null
        return primitive.intOrNull ?: primitive.content.trim().toIntOrNull()
    }

    private fun nonEmpty(value: String?): String? =
        value?.trim()?.takeIf { it.isNotEmpty() }
}
