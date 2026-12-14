package se.snc.uhmolah.contract

import androidx.compose.ui.graphics.luminance
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import se.snc.uhmolah.R

/**
 * Signering som i Sign: skärmen vänds till liggande läge (manifestet: sensorLandscape) i helskärm.
 * Menyn står i en smal kolumn på sidan, så att resten av skärmen är signeringsyta.
 * Tre signaturer kan sparas (plats 1–3, [EXTRA_SLOT]); den valda används i dokumenten. Ångra och Gör om steg för steg, Rensa kan också ångras.
 * Dragen sparas så att signaturen kan öppnas och ändras igen.
 */
class SignActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val repo = SignatureSealRepository(this)
        val pad = SignatureView(this)
        pad.ink = repo.load().inkColor.takeIf { it == INK_BLUE || it == INK_BLACK } ?: INK_BLUE

        val slot = intent.getIntExtra(EXTRA_SLOT, repo.activeSlot).coerceIn(1, SignatureSealRepository.SLOTS)

        val themeChoice = se.snc.uhmolah.AppSettings(this).theme
        setContent {
            // Följer appens tema (ljust/mörkt/system). Signeringsytan är alltid ljus som papperet signaturen hamnar på.
            val dark = when (themeChoice) {
                se.snc.uhmolah.ThemeChoice.DARK -> true
                se.snc.uhmolah.ThemeChoice.LIGHT -> false
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            se.snc.uhmolah.ui.theme.UhmolahTheme(dark) {
            val t = se.snc.uhmolah.ui.theme.LocalUhm.current
            var tick by remember { mutableIntStateOf(0) }
            var ink by remember { mutableStateOf(pad.ink) }
            pad.onChange = { tick++ }

            val paper = t.paper; val ink2 = t.ink; val gold = t.gold; val line = t.line
            // tick ändras vid varje drag/ångra; att läsa det här gör att knapparna uppdateras.
            val canUndo = tick >= 0 && pad.canUndo
            val canRedo = tick >= 0 && pad.canRedo
            val empty = tick >= 0 && pad.isEmpty

            @Composable
            fun SideButton(label: String, enabled: Boolean = true, onClick: () -> Unit) = OutlinedButton(
                onClick = onClick, enabled = enabled, shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                modifier = Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.4f),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, gold.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = t.surface),
            ) { Text(label, color = if (t.ground.luminance() < 0.5f) gold else t.accentInk, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }

            // Hela skärmen är signeringsyta; menyn står i en smal kolumn på sidan.
            Row(Modifier.fillMaxSize().background(t.ground).safeDrawingPadding().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight().background(paper, RoundedCornerShape(14.dp)).border(1.dp, line, RoundedCornerShape(14.dp))) {
                    // Linje och kryss att signera på, som i Sign
                    Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 28.dp, end = 28.dp, bottom = 40.dp)) {
                        if (empty) Row {
                            Text("✕", color = Color(0xFF9AA3BA), fontSize = 22.sp)
                            Spacer(Modifier.weight(1f))
                            Text(stringResource(R.string.sign_here), color = Color(0xFF9AA3BA), fontSize = 12.sp, letterSpacing = 1.5.sp)
                        }
                        Box(Modifier.fillMaxWidth().height(2.dp).background(Color(0xFFC6CBD8)))
                    }
                    Text(stringResource(R.string.signature_n, slot), color = Color(0xFF9AA3BA), fontSize = 12.sp, letterSpacing = 2.sp,
                        modifier = Modifier.align(Alignment.TopStart).padding(14.dp))
                    AndroidView(factory = { pad }, modifier = Modifier.fillMaxSize())
                }
                Column(
                    Modifier.width(112.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SideButton(stringResource(R.string.cancel)) { finish() }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(INK_BLUE, INK_BLACK).forEach { c ->
                            Box(
                                Modifier.size(34.dp).background(Color(c), CircleShape)
                                    .border(if (ink == c) 3.dp else 1.dp, if (ink == c) gold else line, CircleShape)
                                    .clickable { pad.ink = c; ink = c; repo.save(repo.load().copy(inkColor = c)) }
                            )
                        }
                    }
                    SideButton("↶ " + stringResource(R.string.undo), canUndo) { pad.undo() }
                    SideButton(stringResource(R.string.redo) + " ↷", canRedo) { pad.redo() }
                    SideButton(stringResource(R.string.clear), !empty) { pad.clear() }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            val bmp = pad.toTrimmedBitmap()
                            if (bmp == null) {
                                Toast.makeText(this@SignActivity, R.string.sign_empty, Toast.LENGTH_SHORT).show()
                            } else {
                                repo.saveSignature(bmp, slot)
                                pad.saveStrokes(repo.strokesFile(slot))
                                setResult(RESULT_OK); finish()
                            }
                        },
                        shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth(),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, gold.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.buttonColors(containerColor = t.surface,
                            contentColor = if (t.ground.luminance() < 0.5f) gold else t.accentInk),
                    ) { Text(stringResource(R.string.done), fontWeight = FontWeight.ExtraBold) }
                }
            }
            }
        }
        // Fortsätt på den sparade signaturen: dragen kan ångras ett i taget.
        repo.strokesFile(slot).takeIf { it.exists() }?.let { f -> pad.post { pad.loadStrokes(f) } }
    }

    companion object {
        const val EXTRA_SLOT = "slot"
    }
}
