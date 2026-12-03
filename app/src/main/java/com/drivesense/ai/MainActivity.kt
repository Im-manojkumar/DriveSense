package com.drivesense.ai

import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.drivesense.ai.navigation.DriveSenseNavGraph
import com.drivesense.ai.ui.theme.DriveSenseTheme
import com.drivesense.ai.utils.PipState
import com.drivesense.ai.utils.SessionState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        addOnPictureInPictureModeChangedListener { info -> PipState.inPip = info.isInPictureInPictureMode }
        setContent {
            DriveSenseTheme {
                DriveSenseNavGraph()
            }
        }
    }

    /**
     * Leaving the app (home, recents, another app) while monitoring shrinks it into a floating window instead of
     * stopping. The camera keeps running while the window is visible, so alerts continue over a navigation app.
     */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (SessionState.monitoring && SessionState.pipEnabled &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            try {
                enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(3, 4)).build())
            } catch (e: IllegalStateException) {
                // The system refused (for example the user disabled picture-in-picture for this app). Nothing to do.
            }
        }
    }
}
