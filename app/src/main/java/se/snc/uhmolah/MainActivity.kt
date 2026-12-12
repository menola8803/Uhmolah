package se.snc.uhmolah

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import se.snc.uhmolah.service.FloatingWidgetService
import se.snc.uhmolah.ui.screens.ContractScreen
import se.snc.uhmolah.ui.screens.FinishedScreen
import se.snc.uhmolah.ui.screens.HomeScreen
import se.snc.uhmolah.ui.screens.RecordingScreen
import se.snc.uhmolah.ui.screens.SettingsScreen
import se.snc.uhmolah.ui.screens.ShareScreen
import se.snc.uhmolah.ui.screens.SignatureSetupScreen
import se.snc.uhmolah.ui.screens.SplashScreen
import se.snc.uhmolah.ui.screens.TemplatesScreen
import se.snc.uhmolah.ui.screens.UpdateScreen
import se.snc.uhmolah.ui.theme.UhmolahTheme

class MainActivity : AppCompatActivity() {

    private var startRoute = "splash"
    private var askedOverlay = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.action == ACTION_SHOW_FINISHED) startRoute = "finished"
        val settings = AppSettings(this)

        setContent {
            var theme by remember { mutableStateOf(settings.theme) }
            val dark = when (theme) {
                ThemeChoice.LIGHT -> false
                ThemeChoice.DARK -> true
                ThemeChoice.SYSTEM -> isSystemInDarkTheme()
            }
            val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
            LaunchedEffect(Unit) {
                val wanted = mutableListOf(
                    Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA,
                    Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
                if (Build.VERSION.SDK_INT >= 33) wanted += Manifest.permission.POST_NOTIFICATIONS
                permissions.launch(wanted.toTypedArray())
                startWidgetIfAllowed()
            }

            UhmolahTheme(dark) {
                Surface(Modifier.fillMaxSize()) {
                    val nav = rememberNavController()
                    NavHost(nav, startDestination = startRoute, modifier = Modifier.safeDrawingPadding()) {
                        composable("splash") { SplashScreen { nav.navigate("home") { popUpTo("splash") { inclusive = true } } } }
                        composable("home") {
                            HomeScreen(
                                onStarted = { nav.navigate("recording") },
                                onSettings = { nav.navigate("settings") },
                                onArchive = { nav.navigate("finished") },
                            )
                        }
                        composable("recording") { RecordingScreen { nav.navigate("finished") { popUpTo("home") } } }
                        composable("finished") {
                            FinishedScreen(
                                onOpenContract = { nav.navigate("contract") },
                                onShare = { nav.navigate("share") },
                                onHome = { if (!nav.popBackStack()) nav.navigate("home") },
                            )
                        }
                        composable("contract") { ContractScreen(onBack = { nav.popBackStack() }, onShare = { nav.navigate("share") }) }
                        composable("share") { ShareScreen { nav.popBackStack() } }
                        composable("settings") {
                            SettingsScreen(
                                onBack = { nav.popBackStack() },
                                onThemeChanged = { theme = it },
                                onSignature = { nav.navigate("signature") },
                                onTemplates = { nav.navigate("templates") },
                                onUpdates = { nav.navigate("updates") },
                            )
                        }
                        composable("signature") { SignatureSetupScreen { nav.popBackStack() } }
                        composable("templates") { TemplatesScreen { nav.popBackStack() } }
                        composable("updates") { UpdateScreen { nav.popBackStack() } }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (AndroidSettings.canDrawOverlays(this)) startForegroundService(Intent(this, FloatingWidgetService::class.java))
    }

    /** Den flytande widgeten kräver "Visa över andra appar". */
    private fun startWidgetIfAllowed() {
        if (AndroidSettings.canDrawOverlays(this)) {
            startForegroundService(Intent(this, FloatingWidgetService::class.java))
        } else if (!askedOverlay) {
            askedOverlay = true
            startActivity(
                Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        }
    }

    companion object {
        const val ACTION_SHOW_FINISHED = "se.snc.uhmolah.SHOW_FINISHED"
    }
}
