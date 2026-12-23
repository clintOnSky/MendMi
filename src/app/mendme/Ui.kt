package app.mendme

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.graphics.shapes.Morph

/** Draws a page and redraws it whenever the engine reports a change or the person comes back to it. */
abstract class Page : ComponentActivity() {
    private var version by mutableIntStateOf(0)

    @Composable abstract fun Content()

    override fun onCreate(state: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(state)
        setContent {
            val dark = isSystemInDarkTheme()
            val base = Typography()
            MaterialExpressiveTheme(
                colorScheme = if (dark) dynamicDarkColorScheme(LocalContext.current) else dynamicLightColorScheme(LocalContext.current),
                motionScheme = MotionScheme.expressive(),
                typography = base.copy(displaySmallEmphasized = base.displaySmallEmphasized.copy(fontWeight = FontWeight.Bold)),
            ) { key(Unit) { version; Content() } }
        }
    }

    /** Reads engine state again after every change. */
    @Composable fun <T> live(read: () -> T): T = version.let { read() }

    override fun onResume() {
        super.onResume()
        Events.onChange = Runnable { version++ }
        version++
        if (Setup.listening(this) && !CallWatcher.live) CallWatcher.reconnect(applicationContext)
    }

    override fun onPause() { Events.onChange = null; super.onPause() }

    override fun onRequestPermissionsResult(code: Int, names: Array<String>, results: IntArray) {
        super.onRequestPermissionsResult(code, names, results)
        if (code == 2 && CallerCard.allowed(this) && Events.watch(this)) CallerCard.set(applicationContext, CallerCard.IDLE, null)
        // After two refusals Android stops asking, so take the person to the page where they can still allow it.
        val refused = names.indices.any { results[it] != PackageManager.PERMISSION_GRANTED && !shouldShowRequestPermissionRationale(names[it]) }
        if (refused) startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        version++
    }
}

/** The app's one signature shape: a soft cookie that turns and sharpens into a burst while a call rings. */
@Composable fun StatusBadge(icon: Int, ringing: Boolean, size: Dp, back: Color, front: Color) {
    val morph = remember { Morph(MaterialShapes.Cookie9Sided, MaterialShapes.SoftBurst) }
    val progress by animateFloatAsState(if (ringing) 1f else 0f, MaterialTheme.motionScheme.slowSpatialSpec(), label = "shape")
    val turn = if (ringing) rememberInfiniteTransition(label = "ring").animateFloat(0f, 360f,
        infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "turn").value else 0f
    val shape = remember(progress) { MorphShape(morph, progress.coerceIn(0f, 1f)) }
    Box(Modifier.size(size), Alignment.Center) {
        Box(Modifier.fillMaxSize().rotate(turn).clip(shape).background(back))
        Icon(painterResource(icon), null, Modifier.size(size * 0.42f), front)
    }
}

private class MorphShape(val morph: Morph, val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = morph.toPath(progress)
        path.transform(Matrix().apply { scale(size.width, size.height) })
        path.translate(androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2) - path.getBounds().center)
        return Outline.Generic(path)
    }
}

@Composable fun RowIcon(icon: Int, back: Color = MaterialTheme.colorScheme.secondaryContainer,
                        front: Color = MaterialTheme.colorScheme.onSecondaryContainer) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(back), Alignment.Center) {
        Icon(painterResource(icon), null, Modifier.size(22.dp), front)
    }
}

@Composable fun Heading(text: String) {
    Text(text, Modifier.padding(start = 4.dp, top = 28.dp, bottom = 12.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMediumEmphasized)
}

@Composable fun rowColors() = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
