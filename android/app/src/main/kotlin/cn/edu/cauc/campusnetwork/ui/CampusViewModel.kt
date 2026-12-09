package cn.edu.cauc.campusnetwork.ui

import android.app.Application
import android.net.ConnectivityManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cn.edu.cauc.campusnetwork.core.AccountProfile
import cn.edu.cauc.campusnetwork.core.CachedCampusQuota
import cn.edu.cauc.campusnetwork.core.CampusEndpoints
import cn.edu.cauc.campusnetwork.core.CampusQuota
import cn.edu.cauc.campusnetwork.core.ConnectivityProber
import cn.edu.cauc.campusnetwork.core.ConnectivityStatus
import cn.edu.cauc.campusnetwork.core.DrcomGatewayClient
import cn.edu.cauc.campusnetwork.core.FlowEvent
import cn.edu.cauc.campusnetwork.core.FlowServices
import cn.edu.cauc.campusnetwork.core.LocalNetworkInspector
import cn.edu.cauc.campusnetwork.core.PortalQueryResult
import cn.edu.cauc.campusnetwork.core.runNetworkFlow
import cn.edu.cauc.campusnetwork.storage.CredentialVault
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.InetAddress
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class AppRoute {
    Home,
    Profiles,
    Portal,
}

data class CampusUiState(
    val connectivity: ConnectivityStatus? = null,
    val portalResult: PortalQueryResult = PortalQueryResult.Unreachable,
    val cachedQuota: CachedCampusQuota? = null,
    val message: String = "正在检测网络状态…",
    val isBusy: Boolean = false,
    val isAuthenticating: Boolean = false,
    val lastCheckedTime: String? = null,
    val profiles: List<AccountProfile> = emptyList(),
    val activeRoute: AppRoute = AppRoute.Home,
    val activePortalProfile: AccountProfile? = null,
    val portalSessionToken: String = "",
    val portalAutofillStatus: String? = null,
    val ipv6TriggerNonce: Long = 0L,
    val localGlobalIpv6: String? = null,
) {
    val defaultProfile: AccountProfile?
        get() = profiles.firstOrNull { it.isDefault } ?: profiles.firstOrNull()

    val liveQuota: CampusQuota?
        get() = (portalResult as? PortalQueryResult.Online)?.quota

    val displayedQuota: CampusQuota?
        get() = liveQuota ?: cachedQuota?.quota

    val isShowingCachedQuota: Boolean
        get() = portalResult == PortalQueryResult.Unreachable && cachedQuota != null

    val cachedQuotaTimeText: String?
        get() {
            val epoch = cachedQuota?.updatedAtEpochMillis ?: return null
            val date = Date(epoch)
            val cal = Calendar.getInstance()
            val targetCal = Calendar.getInstance().apply { time = date }
            val isToday = cal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
            val pattern = if (isToday) "HH:mm" else "MM-dd HH:mm"
            return SimpleDateFormat(pattern, Locale.getDefault()).format(date)
        }

    val showQuotaUnreachableHint: Boolean
        get() = portalResult == PortalQueryResult.Unreachable &&
            cachedQuota == null &&
            !isBusy &&
            connectivity != null

    val effectivePortalUrl: String
        get() = activePortalProfile?.normalizedPortalUrl()
            ?: defaultProfile?.normalizedPortalUrl()
            ?: CampusEndpoints.DEFAULT_PORTAL_URL
}

class CampusViewModel(application: Application) : AndroidViewModel(application) {
    private val vault = CredentialVault(application.applicationContext)
    private val connectivityManager: ConnectivityManager? =
        application.getSystemService(ConnectivityManager::class.java)
    private val prober = ConnectivityProber(
        dnsResolver = { host ->
            val network = connectivityManager?.activeNetwork
            runCatching { network?.getAllByName(host) }.getOrNull()?.takeIf { it.isNotEmpty() }
                ?: InetAddress.getAllByName(host)
        },
    )
    private val gatewayClient = DrcomGatewayClient()

    private val _uiState = MutableStateFlow(CampusUiState())
    val uiState: StateFlow<CampusUiState> = _uiState.asStateFlow()

    private var flowJob: Job? = null
    private var generation: Long = 0L
    private var lastRefreshMillis: Long = 0L
    private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    init {
        viewModelScope.launch {
            vault.profilesFlow.collect { list ->
                _uiState.update { it.copy(profiles = list) }
            }
        }
        viewModelScope.launch {
            vault.cachedQuotaFlow.collect { cached ->
                _uiState.update { it.copy(cachedQuota = cached) }
            }
        }
        refresh(force = true)
    }

    fun onForegroundResumed() {
        val state = _uiState.value
        if (state.isBusy || state.activeRoute == AppRoute.Portal) return
        if (System.currentTimeMillis() - lastRefreshMillis < 3000L) return
        refresh(force = true)
    }

    fun refresh(force: Boolean = true) {
        if (!force && _uiState.value.isBusy) return
        startFlow(authenticate = false, profileOverride = null)
    }

    fun startAuthentication(profileIdOverride: String? = null) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            val profiles = vault.getProfilesSnapshot()
            val selected = profileIdOverride?.let { id -> profiles.firstOrNull { it.id == id } }
                ?: profiles.firstOrNull { it.isDefault }
                ?: profiles.firstOrNull()
            startFlow(authenticate = true, profileOverride = selected)
        }
    }

    fun handleAutomationTrigger(profileId: String?) {
        if (_uiState.value.isBusy) return
        startAuthentication(profileIdOverride = profileId)
    }

    fun stopChecking() {
        flowJob?.cancel()
        flowJob = null
        generation++
        _uiState.update {
            it.copy(
                isBusy = false,
                isAuthenticating = false,
                message = "已停止检测",
            )
        }
    }

    fun openPortalManually() {
        val profile = _uiState.value.defaultProfile
        _uiState.update {
            it.copy(
                activeRoute = AppRoute.Portal,
                activePortalProfile = profile,
                portalSessionToken = UUID.randomUUID().toString(),
                portalAutofillStatus = null,
            )
        }
    }

    fun closePortal() {
        _uiState.update {
            it.copy(
                activeRoute = AppRoute.Home,
                portalAutofillStatus = null,
            )
        }
        if (!_uiState.value.isBusy) {
            refresh(force = true)
        }
    }

    fun requestManualRefill() {
        _uiState.update {
            it.copy(
                portalSessionToken = UUID.randomUUID().toString(),
                portalAutofillStatus = "正在重新填入账号信息…",
            )
        }
    }

    fun onPortalAutofillFeedback(rawResult: String) {
        val cleaned = rawResult.trim().removeSurrounding("\"")
        val statusText = when {
            cleaned == "SUBMITTED" -> "已自动填入并提交，等待双栈复检…"
            cleaned == "FILLED" -> "已自动填入账号密码，请点击登录"
            cleaned == "ALREADY_SUBMITTED" -> "当前会话已自动填入过，如需重试可手动点击「重新填入」"
            cleaned == "FORM_NOT_FOUND" -> "未识别到标准登录表单，请手动输入或已处于登录结果页"
            cleaned.startsWith("ERROR:") -> "自动填入脚本异常，请手动输入"
            else -> null
        }
        if (statusText != null) {
            _uiState.update { it.copy(portalAutofillStatus = statusText) }
        }
    }

    fun openProfiles() {
        _uiState.update { it.copy(activeRoute = AppRoute.Profiles) }
    }

    fun closeProfiles() {
        _uiState.update { it.copy(activeRoute = AppRoute.Home) }
    }

    fun saveProfile(profile: AccountProfile) {
        viewModelScope.launch {
            vault.saveProfile(profile)
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            vault.deleteProfile(profileId)
        }
    }

    fun setDefaultProfile(profileId: String) {
        viewModelScope.launch {
            vault.setDefault(profileId)
        }
    }

    private fun startFlow(authenticate: Boolean, profileOverride: AccountProfile?) {
        flowJob?.cancel()
        generation++
        val activeGen = generation
        lastRefreshMillis = System.currentTimeMillis()

        val activeProfile = profileOverride ?: _uiState.value.defaultProfile
        val portalBase = activeProfile?.normalizedPortalUrl() ?: CampusEndpoints.DEFAULT_PORTAL_URL
        val (localIpv6, localIpv4) = resolveActiveNetworkIps()

        _uiState.update {
            it.copy(
                isBusy = true,
                isAuthenticating = authenticate,
                activePortalProfile = activeProfile,
                localGlobalIpv6 = localIpv6,
                message = if (authenticate) "正在检查当前网络并准备认证…" else "正在检测 IPv4 与 IPv6…",
            )
        }

        val services = FlowServices(
            check = { fallback -> prober.check(fallback) },
            fetchQuota = { gatewayClient.fetchQuota(portalBase) },
            attemptSilentLogin = { profile -> gatewayClient.attemptSilentLogin(profile, localIpv6, localIpv4) },
            triggerIPv6Nudge = { gatewayClient.triggerIPv6Nudge(activeProfile, localIpv6) },
        )

        flowJob = viewModelScope.launch {
            runNetworkFlow(
                authenticate = authenticate,
                profile = activeProfile,
                services = services,
            ) { event ->
                applyEvent(event, activeGen)
            }
        }
    }

    private suspend fun applyEvent(event: FlowEvent, eventGeneration: Long) {
        if (eventGeneration != generation) return

        val portal = event.portalResult
        if (portal != null) {
            when (portal) {
                is PortalQueryResult.Online -> vault.saveCachedQuota(portal.quota)
                PortalQueryResult.Offline -> vault.clearCachedQuota()
                PortalQueryResult.Unreachable -> Unit
            }
        }

        _uiState.update { current ->
            var next = current
            if (event.status != null) {
                val now = System.currentTimeMillis()
                lastRefreshMillis = now
                next = next.copy(
                    connectivity = event.status,
                    lastCheckedTime = timeFormatter.format(Date(now)),
                )
            }
            if (portal != null) {
                next = next.copy(portalResult = portal)
            }
            event.message?.let { msg ->
                next = next.copy(message = msg)
            }
            if (event.openPortal) {
                next = next.copy(
                    activeRoute = AppRoute.Portal,
                    portalSessionToken = UUID.randomUUID().toString(),
                    portalAutofillStatus = null,
                )
            }
            if (event.triggerIPv6) {
                next = next.copy(ipv6TriggerNonce = next.ipv6TriggerNonce + 1L)
            }
            if (event.closePortal && next.activeRoute == AppRoute.Portal) {
                next = next.copy(
                    activeRoute = AppRoute.Home,
                    portalAutofillStatus = null,
                )
            }
            if (event.done) {
                next = next.copy(
                    isBusy = false,
                    isAuthenticating = false,
                )
            }
            next
        }
    }

    private fun resolveActiveNetworkIps(): Pair<String?, String?> {
        val linkAddresses = runCatching {
            val network = connectivityManager?.activeNetwork ?: return@runCatching null
            connectivityManager.getLinkProperties(network)?.linkAddresses?.map { it.address }
        }.getOrNull().orEmpty()

        val ipv6 = LocalNetworkInspector.selectPreferredGlobalIpv6(linkAddresses)
            ?: LocalNetworkInspector.findLocalGlobalIpv6()
        val ipv4 = LocalNetworkInspector.selectPreferredLanIpv4(linkAddresses)
            ?: LocalNetworkInspector.findLocalLanIpv4()
        return ipv6 to ipv4
    }
}
