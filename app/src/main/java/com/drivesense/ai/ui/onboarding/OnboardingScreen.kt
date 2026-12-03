package com.drivesense.ai.ui.onboarding

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.drivesense.ai.ui.components.GradientBackground
import com.drivesense.ai.ui.components.HairlineDivider
import com.drivesense.ai.ui.components.PrimaryButton
import com.drivesense.ai.ui.theme.DriveColors
import com.drivesense.ai.utils.hasCameraPermission
import kotlinx.coroutines.launch

private data class OnboardingPage(val icon: ImageVector, val title: String, val body: String, val points: List<String>)

private val pages = listOf(
    OnboardingPage(
        Icons.Filled.Face,
        "Camera access",
        "DriveSense AI uses the front camera to watch your face while you drive.",
        listOf(
            "The camera is only used while monitoring is running.",
            "You can take access away at any time in system settings.",
            "Without camera access, monitoring cannot start.",
        ),
    ),
    OnboardingPage(
        Icons.Filled.Info,
        "How monitoring works",
        "Your face is analysed on this phone, frame by frame.",
        listOf(
            "Eyes: how long they stay closed separates blinks from drowsiness.",
            "Mouth: a long opening is counted as an estimated yawn.",
            "Head and eyes: looking away from the road for too long is flagged.",
            "These signals combine into a prototype risk indicator.",
        ),
    ),
    OnboardingPage(
        Icons.Filled.Notifications,
        "Spoken and felt alerts",
        "When unsafe behaviour continues, the app speaks a short warning.",
        listOf(
            "Voice uses the phone's text-to-speech and works offline.",
            "Vibration and an alarm tone back it up for severe warnings.",
            "A cooldown stops warnings from repeating. Volume, cooldown and sensitivity are adjustable in Settings.",
        ),
    ),
    OnboardingPage(
        Icons.Filled.Phone,
        "Position your phone",
        "Detection accuracy depends on a clear view of your face.",
        listOf(
            "Mount the phone securely at eye level on the dashboard.",
            "Keep your whole face in the picture, facing the screen.",
            "Avoid strong backlight. Sunglasses and heavy shadows reduce accuracy.",
            "Set up before you drive, never while moving.",
        ),
    ),
    OnboardingPage(
        Icons.Filled.Lock,
        "Privacy and limits",
        "Video is processed on this phone by default.",
        listOf(
            "No video or face images are uploaded or saved.",
            "Only trip statistics and event times are stored, and you can delete them.",
            "DriveSense AI is a driver-assistance prototype, not a certified safety system. It cannot guarantee accident prevention.",
        ),
    ),
)

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = viewModel(factory = OnboardingViewModel.Factory),
) {
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == pages.lastIndex

    // Permission is requested only here, on the user's explicit tap. Either result completes onboarding;
    // the dashboard shows a clear readiness item if access was denied.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.complete(onFinished)
    }

    GradientBackground {
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (!isLast) {
                    TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(pages.lastIndex) } }) {
                        Text("Skip", color = DriveColors.TextSecondary)
                    }
                }
            }

            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
                val page = pages[index]
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).background(DriveColors.ElectricBlue.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(page.icon, contentDescription = null, tint = DriveColors.ElectricBlue, modifier = Modifier.size(28.dp))
                    }
                    Text(page.title, modifier = Modifier.padding(top = 20.dp), style = MaterialTheme.typography.headlineLarge)
                    Text(
                        page.body,
                        modifier = Modifier.padding(top = 6.dp, bottom = 20.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = DriveColors.TextSecondary,
                    )
                    Surface(shape = RoundedCornerShape(14.dp), color = DriveColors.Card, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            page.points.forEachIndexed { i, point ->
                                if (i > 0) HairlineDivider(Modifier.padding(horizontal = 16.dp))
                                Text(
                                    point,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }

            // Progress as short bars, the current one longer and in the accent colour
            Row(
                Modifier.fillMaxWidth().padding(vertical = 18.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(pages.size) { i ->
                    val current = i == pagerState.currentPage
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .width(if (current) 22.dp else 8.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (current) DriveColors.ElectricBlue else DriveColors.CardBorder),
                    )
                }
            }

            if (isLast) {
                PrimaryButton(
                    text = "Allow camera and continue",
                    onClick = {
                        if (context.hasCameraPermission()) viewModel.complete(onFinished)
                        else permissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                )
                TextButton(onClick = { viewModel.complete(onFinished) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Not now", color = DriveColors.TextSecondary)
                }
            } else {
                PrimaryButton(
                    text = "Next",
                    onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                )
            }
        }
    }
}
