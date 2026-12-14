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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import se.snc.uhmolah.service.FloatingWidgetService
import se.snc.uhmolah.ui.screens.ArchiveScreen
import se.snc.uhmolah.ui.screens.ContractScreen
import se.snc.uhmolah.ui.screens.DefaultContractScreen
import se.snc.uhmolah.ui.screens.DocumentEditorScreen
import se.snc.uhmolah.ui.screens.PermissionsScreen
import se.snc.uhmolah.ui.screens.SetupScreen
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

    /** Notisen "Stoppad och slutförd" när appen redan är öppen: gå till Granska. */
    private val showFinished = kotlinx.coroutines.flow.MutableStateFlow(0)

    override fun onPause() { se.snc.uhmolah.service.AppVisibility.inForeground = false; super.onPause() }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_SHOW_FINISHED) showFinished.value++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.action == ACTION_SHOW_FINISHED) startRoute = "finished"
        val settings = AppSettings(this)
        // Informationsmeddelandena (standard och egna) i Download/Uhmolah/Default/.
        Thread { runCatching { se.snc.uhmolah.service.InfoMessages.exportAll(applicationContext) } }.start()

        setContent {
            var theme by remember { mutableStateOf(settings.theme) }
            val dark = when (theme) {
                ThemeChoice.LIGHT -> false
                ThemeChoice.DARK -> true
                ThemeChoice.SYSTEM -> isSystemInDarkTheme()
            }
            LaunchedEffect(Unit) { startWidgetIfAllowed() }

            UhmolahTheme(dark) {
                Surface(Modifier.fillMaxSize()) {
                    val nav = rememberNavController()
                    val finishedTick by showFinished.collectAsState()
                    LaunchedEffect(finishedTick) { if (finishedTick > 0) nav.navigate("finished") { launchSingleTop = true } }
                    NavHost(nav, startDestination = startRoute, modifier = Modifier.safeDrawingPadding()) {
                        composable("splash") {
                            SplashScreen { nav.navigate(if (settings.setupDone) "home" else "setup") { popUpTo("splash") { inclusive = true } } }
                        }
                        composable("setup") {
                            val ctx = androidx.compose.ui.platform.LocalContext.current
                            SetupScreen(
                                onDone = { nav.navigate("home") { popUpTo("setup") { inclusive = true } } },
                                onSignature = { ctx.startActivity(Intent(ctx, se.snc.uhmolah.contract.SignActivity::class.java)) },
                                onSeal = { nav.navigate("signature") },
                            )
                        }
                        composable("archive") { ArchiveScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate("agreement") }) }
                        composable("permissions") { PermissionsScreen { nav.popBackStack() } }
                        composable("defaultContract") { DefaultContractScreen(invoice = false, onBack = { nav.popBackStack() }, onEdit = { u -> nav.navigate("editor/" + Uri.encode(u)) }) }
                        composable("defaultInvoice") { DefaultContractScreen(invoice = true, onBack = { nav.popBackStack() }, onEdit = { u -> nav.navigate("editor/" + Uri.encode(u)) }) }
                        composable("editor/{doc}") { entry ->
                            val doc = Uri.decode(entry.arguments?.getString("doc").orEmpty())
                            DocumentEditorScreen(doc) { nav.popBackStack() }
                        }
                        composable("home") {
                            HomeScreen(
                                onStarted = { nav.navigate("recording") },
                                onSettings = { nav.navigate("settings") },
                                onArchive = { nav.navigate("archive") },
                            )
                        }
                        composable("recording") { RecordingScreen(onCancelled = { if (!nav.popBackStack("home", false)) nav.navigate("home") }) { nav.navigate("finished") { popUpTo("home") } } }
                        // Efter samtalet: Granska → Uppgifter → OK → Avtal klart → Justera
                        composable("finished") {
                            se.snc.uhmolah.ui.screens.ReviewScreen(
                                onNext = { nav.navigate("details") },
                                onHome = { if (!nav.popBackStack("home", false)) nav.navigate("home") },
                            )
                        }
                        composable("details") {
                            se.snc.uhmolah.ui.screens.DetailsScreen(
                                onBack = { nav.popBackStack() },
                                onDone = { nav.navigate("agreement") { popUpTo("home") } },
                            )
                        }
                        composable("agreement") {
                            se.snc.uhmolah.ui.screens.AgreementReadyScreen(
                                onAdjust = { nav.navigate("adjust") },
                                onShare = { nav.navigate("share") },
                                onHome = { if (!nav.popBackStack()) nav.navigate("home") },
                                onPlace = { u -> nav.navigate("editor/" + Uri.encode(u)) },
                            )
                        }
                        composable("adjust") { se.snc.uhmolah.ui.screens.AdjustScreen { nav.popBackStack() } }
                        composable("contract") { ContractScreen(onBack = { nav.popBackStack() }, onShare = { nav.navigate("share") }) }
                        composable("share") { ShareScreen { nav.popBackStack() } }
                        composable("settings") {
                            SettingsScreen(
                                onBack = { nav.popBackStack() },
                                onThemeChanged = { theme = it },
                                onSignature = { nav.navigate("signature") },
                                onTemplates = { nav.navigate("templates") },
                                onUpdates = { nav.navigate("updates") },
                                onPermissions = { nav.navigate("permissions") },
                                onManual = { nav.navigate("manual") },
                            )
                        }
                        composable("manual") { se.snc.uhmolah.ui.screens.ManualScreen { nav.popBackStack() } }
                        composable("signature") { SignatureSetupScreen { nav.popBackStack() } }
                        composable("templates") {
                            TemplatesScreen(
                                onBack = { nav.popBackStack() },
                                onDefault = { nav.navigate("defaultContract") },
                                onDefaultInvoice = { nav.navigate("defaultInvoice") },
                                onOpenDoc = { d -> nav.navigate("editor/" + Uri.encode(d)) },
                            )
                        }
                        composable("updates") { UpdateScreen { nav.popBackStack() } }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        se.snc.uhmolah.service.AppVisibility.inForeground = true
        // Originalfilerna för informationsmeddelandet ska alltid finnas i Download/Uhmolah/Default/.
        Thread { runCatching { se.snc.uhmolah.service.InfoMessages.ensureOriginals(applicationContext) } }.start()
        // Den flytande widgeten bara om den är påslagen (Inställningar › Media); annars stoppas den.
        if (AppSettings(this).floatingWidget && AndroidSettings.canDrawOverlays(this)) startForegroundService(Intent(this, FloatingWidgetService::class.java))
        else stopService(Intent(this, FloatingWidgetService::class.java))
    }

    /** Den flytande widgeten kräver "Visa över andra appar". */
    private fun startWidgetIfAllowed() {
        if (AppSettings(this).floatingWidget && AndroidSettings.canDrawOverlays(this)) {
            startForegroundService(Intent(this, FloatingWidgetService::class.java))
        }
        // Saknas behörigheten visar Hem en förklaring och en knapp till inställningen.
    }

    companion object {
        const val ACTION_SHOW_FINISHED = "se.snc.uhmolah.SHOW_FINISHED"
    }
}
