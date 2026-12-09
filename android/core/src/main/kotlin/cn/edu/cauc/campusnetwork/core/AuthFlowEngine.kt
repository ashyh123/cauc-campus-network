package cn.edu.cauc.campusnetwork.core

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

data class FlowEvent(
    val status: ConnectivityStatus? = null,
    val portalResult: PortalQueryResult? = null,
    val message: String? = null,
    val openPortal: Boolean = false,
    val closePortal: Boolean = false,
    val triggerIPv6: Boolean = false,
    val done: Boolean = false,
)

data class FlowServices(
    val check: suspend (ustcFallback: Boolean) -> ConnectivityStatus,
    val fetchQuota: suspend () -> PortalQueryResult,
    val attemptSilentLogin: suspend (AccountProfile) -> SilentLoginResult,
    val triggerIPv6Nudge: suspend () -> Unit,
    val pollIntervalMillis: Long = 2000L,
    val timeoutMillis: Long = 55_000L,
)

suspend fun runNetworkFlow(
    authenticate: Boolean,
    profile: AccountProfile?,
    services: FlowServices,
    publish: suspend (FlowEvent) -> Unit,
) {
    val (initialStatus, initialPortal) = coroutineScope {
        val statusJob = async { services.check(false) }
        val quotaJob = async { services.fetchQuota() }
        statusJob.await() to quotaJob.await()
    }

    if (!currentCoroutineContext().isActive) return

    if (!authenticate || initialStatus.isDualStackOnline) {
        val summary = statusSummary(initialStatus, initialPortal)
        publish(
            FlowEvent(
                status = initialStatus,
                portalResult = initialPortal,
                message = summary,
                closePortal = authenticate && initialStatus.isDualStackOnline,
                done = true,
            )
        )
        return
    }

    var currentStatus = initialStatus

    if (profile != null && profile.preferSilentLogin &&
        profile.username.isNotBlank() && profile.password.isNotBlank()
    ) {
        publish(
            FlowEvent(
                status = currentStatus,
                portalResult = initialPortal,
                message = "正在尝试静默认证…",
            )
        )
        val silent = services.attemptSilentLogin(profile)
        if (!currentCoroutineContext().isActive) return

        if (silent.ok) {
            currentStatus = services.check(false)
            if (currentStatus.isDualStackOnline) {
                val freshQuota = services.fetchQuota()
                publish(
                    FlowEvent(
                        status = currentStatus,
                        portalResult = freshQuota,
                        message = "静默认证成功，IPv4 和 IPv6 均可访问公网",
                        closePortal = true,
                        done = true,
                    )
                )
                return
            }
            if (currentStatus.ipv4 && !currentStatus.ipv6) {
                services.triggerIPv6Nudge()
                val recheck = services.check(true)
                val freshQuota = services.fetchQuota()
                if (recheck.isDualStackOnline) {
                    publish(
                        FlowEvent(
                            status = recheck,
                            portalResult = freshQuota,
                            message = "静默认证完成，IPv4 和 IPv6 均可访问公网",
                            closePortal = true,
                            done = true,
                        )
                    )
                    return
                }
                currentStatus = recheck
            }
        }
        publish(
            FlowEvent(
                status = currentStatus,
                portalResult = initialPortal,
                message = "正在打开认证页并自动填入账号…",
                openPortal = true,
            )
        )
    } else {
        val loginPrompt = if (profile != null && profile.autoFillEnabled) {
            "正在打开认证页并自动填入账号…"
        } else {
            "请在认证页完成登录"
        }
        publish(
            FlowEvent(
                status = currentStatus,
                portalResult = initialPortal,
                message = loginPrompt,
                openPortal = true,
            )
        )
    }

    var triggered = false
    val deadlineMillis = System.currentTimeMillis() + services.timeoutMillis

    while (currentCoroutineContext().isActive) {
        if (currentStatus.ipv4 && !currentStatus.ipv6 && !triggered) {
            triggered = true
            publish(
                FlowEvent(
                    message = "IPv4 已连通，正在激活并复检 IPv6…",
                    triggerIPv6 = true,
                )
            )
            services.triggerIPv6Nudge()
        }

        val remaining = deadlineMillis - System.currentTimeMillis()
        if (remaining <= 0L) break

        delay(minOf(services.pollIntervalMillis, remaining))
        if (!currentCoroutineContext().isActive) return
        if (System.currentTimeMillis() >= deadlineMillis) break

        val nextStatus = services.check(triggered)
        if (!currentCoroutineContext().isActive) return
        currentStatus = nextStatus

        if (currentStatus.isDualStackOnline) {
            val freshQuota = services.fetchQuota()
            if (!currentCoroutineContext().isActive) return
            publish(
                FlowEvent(
                    status = currentStatus,
                    portalResult = freshQuota,
                    message = "认证完成，IPv4 和 IPv6 均可访问公网",
                    closePortal = true,
                    done = true,
                )
            )
            return
        }

        publish(FlowEvent(status = currentStatus))
    }

    if (!currentCoroutineContext().isActive) return

    val freshQuota = services.fetchQuota()
    if (!currentCoroutineContext().isActive) return

    val timeoutMessage = if (currentStatus.ipv4 && !currentStatus.ipv6) {
        "IPv4 已连通，IPv6 仍未通过探测"
    } else {
        "等待认证超时，请确认登录结果"
    }

    publish(
        FlowEvent(
            status = currentStatus,
            portalResult = freshQuota,
            message = timeoutMessage,
            done = true,
        )
    )
}

private fun statusSummary(status: ConnectivityStatus, portalResult: PortalQueryResult): String =
    when {
        status.isDualStackOnline -> "IPv4 和 IPv6 均可访问公网"
        status.ipv4 && !status.ipv6 -> "IPv4 已连通，IPv6 暂不可达"
        !status.ipv4 && status.ipv6 -> "仅 IPv6 可访问公网"
        portalResult == PortalQueryResult.Offline -> "已连接校园网，待认证登录"
        else -> "暂未连通公网"
    }
