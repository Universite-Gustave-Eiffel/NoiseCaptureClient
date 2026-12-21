package org.noiseplanet.noisecapture.ui.features.home

import Platform
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import org.koin.compose.koinInject
import org.koin.compose.module.rememberKoinModules
import org.koin.core.annotation.KoinExperimentalAPI
import org.noiseplanet.noisecapture.model.dao.Campaign
import org.noiseplanet.noisecapture.ui.features.campaign.CampaignExpiredDialog
import org.noiseplanet.noisecapture.ui.features.campaign.CampaignManageDialog
import org.noiseplanet.noisecapture.ui.features.campaign.CampaignNotFoundDialog
import org.noiseplanet.noisecapture.ui.navigation.router.HomeRouter
import org.noiseplanet.noisecapture.util.navigationBarInsetsTop
import org.noiseplanet.noisecapture.util.paddingBottomWithInsets
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Home screen layout.
 */
@OptIn(KoinExperimentalAPI::class)
@Composable
fun HomeScreen(
    viewModel: HomeScreenViewModel,
    router: HomeRouter,
) {
    // - DI

    rememberKoinModules {
        listOf(homeModule)
    }


    // - Properties

    val sizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current

    val currentCampaign: Campaign? by viewModel.currentCampaign.collectAsStateWithLifecycle()
    val pendingCampaign: Campaign? by viewModel.pendingCampaign.collectAsStateWithLifecycle()
    val showCampaignNotFoundDialog by viewModel.showCampaignNotFoundDialog.collectAsStateWithLifecycle()


    // - Lifecycle

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    // Whenever user comes back to the home screen, refresh the current campaign state.
                    viewModel.refreshCurrentCampaign()
                }

                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }


    // - Layout

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
        when (sizeClass.minWidthDp) {
            WindowSizeClass.WIDTH_DP_LARGE_LOWER_BOUND -> HomeScreenLarge(router)
            else -> HomeScreenCompact(
                viewModel = viewModel,
                onManageCampaignRequest = {
                    viewModel.setPendingCampaign(it)
                },
                router = router,
            )
        }

        pendingCampaign?.let { campaign ->
            if (
                campaign.endTimestamp != null &&
                Clock.System.now() > Instant.fromEpochMilliseconds(campaign.endTimestamp)
            ) {
                CampaignExpiredDialog(
                    campaign = campaign,
                    onDismissRequest = { viewModel.dismissPendingCampaign() }
                )
            } else {
                CampaignManageDialog(
                    campaign = campaign,
                    isCurrentCampaign = campaign == currentCampaign,
                    onDismissRequest = { viewModel.dismissPendingCampaign() },
                    onJoinRequest = { viewModel.joinPendingCampaign() },
                    onLeaveRequest = { viewModel.leaveCurrentCampaign() },
                )
            }
        }

        if (showCampaignNotFoundDialog) {
            CampaignNotFoundDialog(onDismissRequest = {
                viewModel.showCampaignNotFoundDialog.tryEmit(false)
            })
        }
    }
}


@Composable
private fun HomeScreenCompact(
    viewModel: HomeScreenViewModel,
    onManageCampaignRequest: (Campaign) -> Unit,
    router: HomeRouter,
) {

    // - Properties

    val sizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val scrollState = rememberScrollState()
    val horizontalPadding =
        if (sizeClass.minWidthDp >= WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) 16.dp else 0.dp
    val topPadding =
        if (sizeClass.minWidthDp >= WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) 32.dp else 0.dp

    val enableMeasurementCampaigns = koinInject<Platform>().enableMeasurementCampaigns
    val currentCampaign: Campaign? by viewModel.currentCampaign.collectAsStateWithLifecycle()


    // - Layout

    Column(
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.verticalScroll(scrollState)
            .navigationBarInsetsTop()
            .paddingBottomWithInsets(32.dp)
            .padding(top = topPadding)
            .padding(horizontal = horizontalPadding)
    ) {
        SoundLevelMeterHeaderView(
            onClickOpenSoundLevelMeterButton = router::onClickOpenSoundLevelMeterButton,
            showPermissionPrompt = router.showPermissionPrompt,
            modifier = Modifier.padding(horizontal = horizontalPadding)
        )

        HomeMicrophoneSetupView(
            router = router,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        HomeMapView(
            router = router,
            modifier = Modifier.fillMaxWidth()
                .aspectRatio(1.5f)
                .padding(horizontal = 16.dp)
        )

        currentCampaign?.let {
            if (enableMeasurementCampaigns) {
                HomeCurrentCampaignView(
                    campaign = it,
                    onManageCampaignRequest = onManageCampaignRequest,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        LastMeasurementsView(
            onClickMeasurement = router::onClickMeasurement,
            onClickOpenHistoryButton = router::onClickOpenHistoryButton,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        if (currentCampaign == null && enableMeasurementCampaigns) {
            HomeCampaignJoinView(
                modifier = Modifier.padding(horizontal = 16.dp),
                onCampaignJoinRequest = { inviteCode ->
                    viewModel.redeemInviteCode(inviteCode)
                },
            )
        }

        HomeAboutView(modifier = Modifier.padding(horizontal = 16.dp))
    }
}


@Composable
private fun HomeScreenLarge(router: HomeRouter) {

    // - Properties

    val scrollState = rememberScrollState()


    // - Layout

    Column(
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.navigationBarInsetsTop()
            .verticalScroll(state = scrollState)
            .paddingBottomWithInsets(withNavBar = 16.dp, withoutNavBar = 24.dp)
            .padding(horizontal = 24.dp)
            .padding(top = 24.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.height(IntrinsicSize.Min)
        ) {
            SoundLevelMeterHeaderView(
                onClickOpenSoundLevelMeterButton = router::onClickOpenSoundLevelMeterButton,
                showPermissionPrompt = router.showPermissionPrompt,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )

            LastMeasurementsView(
                onClickMeasurement = router::onClickMeasurement,
                onClickOpenHistoryButton = router::onClickOpenHistoryButton,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            HomeMapView(
                router = router,
                modifier = Modifier.weight(1f).height(400.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                HomeMicrophoneSetupView(
                    router = router
                )

                HomeAboutView()
            }

        }

        // TODO: Add more info section
    }
}
