package app.mendme

import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.text.format.DateUtils
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

class HomeActivity : Page() {
    private fun openCalls() = startActivity(Intent(this, CallsActivity::class.java))

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable override fun Content() {
        val scroll = TopAppBarDefaults.pinnedScrollBehavior()
        Scaffold(Modifier.nestedScroll(scroll.nestedScrollConnection), topBar = {
            TopAppBar(title = { Text(stringResource(R.string.app_name)) }, scrollBehavior = scroll, navigationIcon = {
                Icon(painterResource(R.drawable.ic_mark), null, Modifier.padding(start = 12.dp, end = 4.dp).size(28.dp),
                    MaterialTheme.colorScheme.primary)
            })
        }) { pad ->
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val scrolling = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pad)
                if (maxWidth >= 600.dp) Row(scrolling.padding(horizontal = 24.dp, vertical = 8.dp), Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.weight(1f)) { Hero() }
                    Column(Modifier.weight(1f)) { Lists() }
                } else Column(scrolling.padding(16.dp, 8.dp)) { Hero(); Lists() }
            }
        }
    }

    @Composable private fun Hero() {
        val on = live { Events.enabled(this) }
        val left = live { Setup.left(this) }
        val total = live { Setup.steps(this).count { !it.optional } }
        val ring = live { Bridge.current }
        val ready = on && left == 0 && live { CallWatcher.live }
        val devices = live { devices(this) }
        val from = live { Events.from(this) }
        val watch = live { Events.watch(this) }
        val c = MaterialTheme.colorScheme
        val back by animateColorAsState(if (ring != null || ready) c.primaryContainer else c.surfaceContainerHigh,
            MaterialTheme.motionScheme.slowEffectsSpec(), label = "hero")
        val lit = ring != null || ready
        Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.extraLargeIncreased, back, if (lit) c.onPrimaryContainer else c.onSurface) {
            Column(Modifier.padding(24.dp, 32.dp, 24.dp, 28.dp)) {
                StatusBadge(if (ring != null) R.drawable.ms_ring_volume else R.drawable.ms_call, ring != null, 120.dp,
                    if (lit) c.primary else c.secondaryContainer, if (lit) c.onPrimary else c.onSecondaryContainer)
                Spacer(Modifier.height(28.dp))
                Text(when {
                    ring != null -> "${ring.app} is ringing"
                    !on -> "Calls are paused"
                    left > 0 -> "Almost there"
                    ready -> "Ready for calls"
                    else -> "Reconnecting"
                }, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.displaySmallEmphasized)
                Spacer(Modifier.height(8.dp))
                Text(when {
                    ring != null -> if (watch) "Double tap your earbuds, or press Answer on your watch." else "Double tap your earbuds to answer."
                    !on -> "App calls won't reach your $from."
                    left > 0 -> if (left == 1) "One step left before you can answer hands-free." else "$left steps left before you can answer hands-free."
                    ready && devices.isEmpty() -> "Connect your $from to answer hands-free."
                    ready -> "Answer from your $from."
                    else -> "This usually takes a few seconds."
                }, style = MaterialTheme.typography.bodyLarge)
                if (on && left > 0) {
                    Spacer(Modifier.height(24.dp))
                    LinearWavyProgressIndicator({ (total - left) / total.toFloat() }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(24.dp))
                    BigButton("Continue setup") { openCalls() }
                } else if (!on) {
                    Spacer(Modifier.height(24.dp))
                    BigButton("Turn on") { Events.setEnabled(this@HomeActivity, true) }
                } else if (devices.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ms_headphones), "Connected", Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(devices.joinToString(", "), style = MaterialTheme.typography.labelLargeEmphasized)
                    }
                }
            }
        }
    }

    @Composable private fun Lists() {
        val on = live { Events.enabled(this) }
        val left = live { Setup.left(this) }
        Heading("Fixes")
        SegmentedListItem(onClick = { openCalls() }, shapes = ListItemDefaults.segmentedShapes(0, 1), colors = rowColors(),
            leadingContent = { RowIcon(R.drawable.ms_call) },
            supportingContent = { Text("From your ${live { Events.from(this) }}") },
            trailingContent = { Text(if (!on) "Off" else if (left > 0) "Set up" else "On") }) { Text("Answer app calls") }

        Heading("Recent calls")
        val calls = live { Events.calls(this).take(6) }
        if (calls.isEmpty()) Text("App calls will show up here after they ring.", Modifier.padding(horizontal = 4.dp),
            MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            calls.forEachIndexed { i, e ->
                SegmentedListItem(shapes = ListItemDefaults.segmentedShapes(i, calls.size), colors = rowColors(),
                    leadingContent = {
                        RowIcon(when {
                            e.outcome.startsWith("Answered") -> R.drawable.ms_call
                            e.outcome.startsWith("Declined") -> R.drawable.ms_call_end
                            else -> R.drawable.ms_call_missed
                        })
                    },
                    supportingContent = { Text(e.outcome) },
                    trailingContent = {
                        Text(DateUtils.getRelativeTimeSpanString(e.time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS,
                            DateUtils.FORMAT_ABBREV_RELATIVE).toString())
                    }) { Text(e.app) }
            }
        }
        Text("Everything stays on your phone. MendMi can't use the internet.", Modifier.padding(4.dp, 24.dp, 4.dp, 16.dp),
            MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable fun BigButton(text: String, onClick: () -> Unit) {
    val height = ButtonDefaults.MediumContainerHeight
    Button(onClick, ButtonDefaults.shapesFor(height), Modifier.fillMaxWidth().heightIn(height),
        contentPadding = ButtonDefaults.contentPaddingFor(height)) { Text(text, style = ButtonDefaults.textStyleFor(height)) }
}

/** Bluetooth audio devices in use. Their names need no permission. */
fun devices(c: android.content.Context): List<String> =
    c.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter {
        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
    }.map { it.productName.toString() }.distinct()
