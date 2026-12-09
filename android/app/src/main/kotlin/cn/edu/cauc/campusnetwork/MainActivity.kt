package cn.edu.cauc.campusnetwork

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.edu.cauc.campusnetwork.ui.AccountProfileScreen
import cn.edu.cauc.campusnetwork.ui.AppRoute
import cn.edu.cauc.campusnetwork.ui.CampusViewModel
import cn.edu.cauc.campusnetwork.ui.HiddenIPv6TriggerWebView
import cn.edu.cauc.campusnetwork.ui.HomeScreen
import cn.edu.cauc.campusnetwork.ui.PortalWebViewScreen
import cn.edu.cauc.campusnetwork.ui.theme.CAUCCampusTheme

class MainActivity : ComponentActivity() {
    private val viewModel: CampusViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        setContent {
            CAUCCampusTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                Box(modifier = Modifier.fillMaxSize()) {
                    when (state.activeRoute) {
                        AppRoute.Home -> {
                            HomeScreen(
                                state = state,
                                onRefresh = { viewModel.refresh(force = true) },
                                onStop = { viewModel.stopChecking() },
                                onStartAuth = { viewModel.startAuthentication() },
                                onOpenPortal = { viewModel.openPortalManually() },
                                onOpenProfiles = { viewModel.openProfiles() },
                            )
                        }
                        AppRoute.Profiles -> {
                            BackHandler { viewModel.closeProfiles() }
                            AccountProfileScreen(
                                profiles = state.profiles,
                                onBack = { viewModel.closeProfiles() },
                                onSave = { viewModel.saveProfile(it) },
                                onDelete = { viewModel.deleteProfile(it) },
                                onSetDefault = { viewModel.setDefaultProfile(it) },
                            )
                        }
                        AppRoute.Portal -> {
                            BackHandler { viewModel.closePortal() }
                            PortalWebViewScreen(
                                portalUrl = state.effectivePortalUrl,
                                profile = state.activePortalProfile ?: state.defaultProfile,
                                sessionToken = state.portalSessionToken,
                                autofillStatus = state.portalAutofillStatus,
                                localIpv6 = state.localGlobalIpv6,
                                onAutofillFeedback = { viewModel.onPortalAutofillFeedback(it) },
                                onManualRefill = { viewModel.requestManualRefill() },
                                onClose = { viewModel.closePortal() },
                            )
                        }
                    }

                    HiddenIPv6TriggerWebView(
                        triggerNonce = state.ipv6TriggerNonce,
                        profile = state.activePortalProfile ?: state.defaultProfile,
                        localIpv6 = state.localGlobalIpv6,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onForegroundResumed()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        val isAutoLoginAction = intent.action == ACTION_AUTO_LOGIN
        val isDeepLink = intent.action == Intent.ACTION_VIEW &&
            intent.data?.scheme == "caucnet" &&
            intent.data?.host == "auto-login"

        if (isAutoLoginAction || isDeepLink) {
            val profileId = intent.getStringExtra(EXTRA_PROFILE_ID)
                ?: intent.data?.getQueryParameter("profile")
            viewModel.handleAutomationTrigger(profileId)
        }
    }

    companion object {
        const val ACTION_AUTO_LOGIN = "cn.edu.cauc.campusnetwork.ACTION_AUTO_LOGIN"
        const val EXTRA_PROFILE_ID = "profile_id"
    }
}
