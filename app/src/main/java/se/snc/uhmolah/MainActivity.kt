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
    /** Samtalsnotisen eller inspelningsnotisen: visa inspelningsskärmen (menyn under samtalet). */
    private val showRecording = kotlinx.coroutines.flow.MutableStateFlow(0)

    /** "Starta timer" i samtalsnotisen: starta ärendet och visa menyn direkt (även vid utgående samtal). */
    private fun handleCallIntent(i: android.content.Intent?): Boolean {
        when (i?.action) {
            ACTION_START_FROM_CALL -> {
                getSystemService(android.app.NotificationManager::class.java).cancel(se.snc.uhmolah.service.Notifications.ID_CALL)
                if (!se.snc.uhmolah.service.RecordingSession.isRecording) {
                    val src = se.snc.uhmolah.domain.Source.valueOf(i.getStringExtra(EXTRA_CALL_SOURCE) ?: se.snc.uhmolah.domain.Source.PHONE_CALL.name)
                    val svc = se.snc.uhmolah.service.RecorderService.startIntent(this, src, i.getStringExtra(EXTRA_CALL_PHONE), i.getStringExtra(EXTRA_CALL_NAME))
                    if (i.getBooleanExtra(EXTRA_CALL_ARMED, false)) svc.putExtra(se.snc.uhmolah.service.RecorderService.EXTRA_ARMED, true)
                    startForegroundService(svc)
                }
                return true
            }
            ACTION_SHOW_RECORDING -> return se.snc.uhmolah.service.RecordingSession.isRecording
        }
        return false
    }

    override fun onPause() { se.snc.uhmolah.service.AppVisibility.inForeground = false; super.onPause() }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_SHOW_FINISHED) showFinished.value++
        if (handleCallIntent(intent)) showRecording.value++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.action == ACTION_SHOW_FINISHED) startRoute = "finished"
        if (savedInstanceState == null && handleCallIntent(intent)) startRoute = "recording"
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
                    val recordingTick by showRecording.collectAsState()
                    LaunchedEffect(recordingTick) { if (recordingTick > 0) nav.navigate("recording") { launchSingleTop = true } }
                    // Dokument (PDF, DOCX, ODT) öppnas i appens egen visare, var de än listas
                    androidx.compose.runtime.CompositionLocalProvider(se.snc.uhmolah.ui.LocalDocViewer provides { u, n ->
                        nav.navigate("pdf?u=${android.net.Uri.encode(u.toString())}&n=${android.net.Uri.encode(n)}")
                    }) {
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
                        composable("archive") { ArchiveScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate("agreement") }, onOpenBooking = { id -> nav.navigate("booking/$id") }) }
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
                                onBookings = { nav.navigate("bookings") },
                            )
                        }
                        // Bokningar: kalender, ny/ändra bokning, uppdraget
                        composable("bookings") {
                            se.snc.uhmolah.ui.screens.BookingsScreen(
                                onBack = { nav.popBackStack() },
                                onNew = { d -> nav.navigate("bookingEdit/new?d=${d.date}&e=${d.endDate}&f=${d.from}&t=${d.to}&a=${d.allDay}") },
                                onOpen = { id -> nav.navigate("booking/$id") },
                            )
                        }
                        composable("bookingEdit/{id}?d={d}&e={e}&f={f}&t={t}&a={a}",
                            arguments = listOf("d", "e", "f", "t", "a").map { k ->
                                androidx.navigation.navArgument(k) { type = androidx.navigation.NavType.StringType; nullable = true; defaultValue = null }
                            }) { e ->
                            val id = e.arguments?.getString("id")?.takeIf { it != "new" }
                            fun arg(k: String) = e.arguments?.getString(k)
                            val d0 = runCatching { java.time.LocalDate.parse(arg("d")) }.getOrDefault(java.time.LocalDate.now())
                            val draft = se.snc.uhmolah.ui.screens.BookingDraft(
                                date = d0,
                                endDate = runCatching { java.time.LocalDate.parse(arg("e")) }.getOrDefault(d0),
                                from = runCatching { java.time.LocalTime.parse(arg("f")) }.getOrDefault(java.time.LocalTime.of(10, 0)),
                                to = runCatching { java.time.LocalTime.parse(arg("t")) }.getOrDefault(java.time.LocalTime.of(11, 0)),
                                allDay = arg("a") == "true",
                            )
                            se.snc.uhmolah.ui.screens.BookingEditScreen(id, draft, onBack = { nav.popBackStack() }) { saved ->
                                nav.popBackStack()
                                if (id == null) nav.navigate("booking/$saved")
                            }
                        }
                        composable("booking/{id}") { e ->
                            val id = e.arguments?.getString("id").orEmpty()
                            se.snc.uhmolah.ui.screens.BookingDetailScreen(id, onBack = { nav.popBackStack() },
                                onOpenPdf = { u, n -> nav.navigate("pdf?u=${android.net.Uri.encode(u.toString())}&n=${android.net.Uri.encode(n)}") }) {
                                nav.navigate("bookingEdit/$id")
                            }
                        }
                        // PDF i appen: scrolla och zooma
                        composable("pdf?u={u}&n={n}", arguments = listOf(
                            androidx.navigation.navArgument("u") { type = androidx.navigation.NavType.StringType; defaultValue = "" },
                            androidx.navigation.navArgument("n") { type = androidx.navigation.NavType.StringType; defaultValue = "" },
                        )) { e ->
                            se.snc.uhmolah.ui.screens.PdfViewerScreen(e.arguments?.getString("u").orEmpty(), e.arguments?.getString("n").orEmpty()) { nav.popBackStack() }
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
        const val ACTION_SHOW_RECORDING = "se.snc.uhmolah.SHOW_RECORDING"
        const val ACTION_START_FROM_CALL = "se.snc.uhmolah.START_FROM_CALL"
        const val EXTRA_CALL_SOURCE = "call_source"
        const val EXTRA_CALL_PHONE = "call_phone"
        const val EXTRA_CALL_NAME = "call_name"
        const val EXTRA_CALL_ARMED = "call_armed"

        /** Öppnar appen, startar ärendet och visar inspelningsskärmen. */
        fun startFromCall(context: android.content.Context, source: se.snc.uhmolah.domain.Source, phone: String?, armed: Boolean, name: String? = null) =
            android.app.PendingIntent.getActivity(
                context, 20,
                android.content.Intent(context, MainActivity::class.java).setAction(ACTION_START_FROM_CALL)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(EXTRA_CALL_SOURCE, source.name).putExtra(EXTRA_CALL_PHONE, phone)
                    .putExtra(EXTRA_CALL_NAME, name).putExtra(EXTRA_CALL_ARMED, armed),
                android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
            )

        fun showRecordingIntent(context: android.content.Context) = android.app.PendingIntent.getActivity(
            context, 21,
            android.content.Intent(context, MainActivity::class.java).setAction(ACTION_SHOW_RECORDING)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP),
            android.app.PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
