package se.snc.uhmolah.contract

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
 * Signering som i Sign: skärmen vänds till liggande läge (manifestet: sensorLandscape) så att
 * det finns plats att signera. Ångra och Gör om steg för steg, Rensa kan också ångras.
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

        setContent {
            var tick by remember { mutableIntStateOf(0) }
            var ink by remember { mutableStateOf(pad.ink) }
            pad.onChange = { tick++ }

            val paper = Color(0xFFFDFBF6); val ink2 = Color(0xFF1B2230); val gold = Color(0xFFE8B04A)
            // tick ändras vid varje drag/ångra; att läsa det här gör att knapparna uppdateras.
            val canUndo = tick >= 0 && pad.canUndo
            val canRedo = tick >= 0 && pad.canRedo
            val empty = tick >= 0 && pad.isEmpty
            Column(Modifier.fillMaxSize().background(Color(0xFFF7F4EC)).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { finish() }, shape = RoundedCornerShape(20.dp)) { Text(stringResource(R.string.cancel), color = ink2) }
                    Text(stringResource(R.string.sign_title), color = ink2, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, letterSpacing = 3.sp,
                        modifier = Modifier.weight(1f))
                    listOf(INK_BLUE, INK_BLACK).forEach { c ->
                        Box(
                            Modifier.size(34.dp).background(Color(c), CircleShape)
                                .border(if (ink == c) 3.dp else 1.dp, if (ink == c) gold else Color(0xFFC6CBD8), CircleShape)
                                .clickable { pad.ink = c; ink = c; repo.save(repo.load().copy(inkColor = c)) }
                        )
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp).background(paper, RoundedCornerShape(14.dp)).border(1.dp, Color(0xFFE4DCC8), RoundedCornerShape(14.dp))) {
                    // Linje och kryss att signera på, som i Sign
                    Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 28.dp, end = 28.dp, bottom = 40.dp)) {
                        if (empty) Row {
                            Text("✕", color = Color(0xFF9AA3BA), fontSize = 22.sp)
                            Spacer(Modifier.weight(1f))
                            Text(stringResource(R.string.sign_here), color = Color(0xFF9AA3BA), fontSize = 12.sp, letterSpacing = 1.5.sp)
                        }
                        Box(Modifier.fillMaxWidth().height(2.dp).background(Color(0xFFC6CBD8)))
                    }
                    AndroidView(factory = { pad }, modifier = Modifier.fillMaxSize())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { pad.undo() }, enabled = canUndo, modifier = Modifier.alpha(if (canUndo) 1f else 0.4f)) { Text("↶ " + stringResource(R.string.undo), color = ink2) }
                    OutlinedButton(onClick = { pad.redo() }, enabled = canRedo, modifier = Modifier.alpha(if (canRedo) 1f else 0.4f)) { Text(stringResource(R.string.redo) + " ↷", color = ink2) }
                    OutlinedButton(onClick = { pad.clear() }, enabled = !empty, modifier = Modifier.alpha(if (empty) 0.4f else 1f)) { Text(stringResource(R.string.clear), color = ink2) }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            val bmp = pad.toTrimmedBitmap()
                            if (bmp == null) {
                                Toast.makeText(this@SignActivity, R.string.sign_empty, Toast.LENGTH_SHORT).show()
                            } else {
                                repo.saveSignature(bmp)
                                pad.saveStrokes(repo.strokesFile)
                                setResult(RESULT_OK); finish()
                            }
                        },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = Color(0xFF1A1408)),
                    ) { Text(stringResource(R.string.done), fontWeight = FontWeight.ExtraBold) }
                }
            }
        }
        // Fortsätt på den sparade signaturen: dragen kan ångras ett i taget.
        repo.strokesFile.takeIf { it.exists() }?.let { f -> pad.post { pad.loadStrokes(f) } }
    }
}
