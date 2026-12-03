package com.drivesense.ai.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.drivesense.ai.ui.components.DriveSenseLogo
import com.drivesense.ai.ui.components.GradientBackground
import com.drivesense.ai.ui.theme.DriveColors

private const val SPLASH_DURATION_MS = 2000

@Composable
fun SplashScreen(
    onFinished: (onboardingCompleted: Boolean) -> Unit,
    viewModel: SplashViewModel = viewModel(factory = SplashViewModel.Factory),
) {
    val progress = remember { Animatable(0f) }
    val fadeIn = remember { Animatable(0f) }
    val currentOnFinished by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) { fadeIn.animateTo(1f, tween(600)) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(SPLASH_DURATION_MS, easing = FastOutSlowInEasing))
        currentOnFinished(viewModel.isOnboardingCompleted())
    }

    GradientBackground {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            DriveSenseLogo(modifier = Modifier.alpha(fadeIn.value), size = 96.dp, ringSweep = progress.value)
            Row(Modifier.padding(top = 24.dp).alpha(fadeIn.value)) {
                Text("DriveSense", style = MaterialTheme.typography.headlineLarge)
                Text(" AI", style = MaterialTheme.typography.headlineLarge, color = DriveColors.ElectricBlue)
            }
            Text(
                "Intelligence that watches over your drive.",
                modifier = Modifier.padding(top = 8.dp).alpha(fadeIn.value),
                style = MaterialTheme.typography.bodyMedium,
                color = DriveColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
        // A thin line at the bottom instead of a spinner or a "Loading" label
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 48.dp)
                .width(120.dp)
                .height(2.dp)
                .background(DriveColors.CardBorder),
        ) {
            Box(Modifier.fillMaxWidth(progress.value).height(2.dp).background(DriveColors.ElectricBlue))
        }
    }
}
