package app.mendme

import android.content.ClipData
import android.content.ClipboardManager
import android.telecom.DisconnectCause
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp

class CallsActivity : Page() {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable override fun Content() {
        val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        Scaffold(Modifier.nestedScroll(scroll.nestedScrollConnection), topBar = {
            MediumFlexibleTopAppBar(title = { Text("Answer app calls") }, scrollBehavior = scroll, navigationIcon = {
                IconButton(onClick = { finish() }, shapes = IconButtonDefaults.shapes()) {
                    Icon(painterResource(R.drawable.ms_arrow_back), "Back")
                }
            })
        }) { pad ->
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pad), Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(16.dp, 8.dp)) { Body() }
            }
        }
    }

    @Composable private fun Body() {
        val on = live { Events.enabled(this) }
        val steps = live { Setup.steps(this) }
        val needed = steps.filter { !it.optional }
        val next = needed.firstOrNull { !it.done }
        val extra = steps.firstOrNull { it.optional && !it.done }

        val watch = live { Events.watch(this) }
        Text("When WhatsApp or a similar app rings, answer or decline from your ${live { Events.from(this) }}. MendMi never answers by itself.",
            Modifier.padding(horizontal = 4.dp), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(20.dp))
        SegmentedListItem(onClick = {
            Bridge.stopWaiting()
            if (on) Bridge.end(applicationContext, DisconnectCause.CANCELED, "turned off")
            Events.setEnabled(this@CallsActivity, !on)
        }, shapes = ListItemDefaults.segmentedShapes(0, 3), colors = rowColors(),
            modifier = Modifier.semantics { role = Role.Switch; toggleableState = ToggleableState(on) },
            trailingContent = {
                Switch(on, null, thumbContent = if (on) ({
                    Icon(painterResource(R.drawable.ms_check), null, Modifier.size(SwitchDefaults.IconSize))
                }) else null)
            }) { Text("Use for app calls") }
        Spacer(Modifier.height(ListItemDefaults.SegmentedGap))
        SegmentedListItem(onClick = {
            Events.setWatch(this@CallsActivity, !watch)
            if (!watch && !CallerCard.allowed(this@CallsActivity)) Setup.steps(this@CallsActivity).lastOrNull { it.optional }?.let { open(it) }
        }, shapes = ListItemDefaults.segmentedShapes(1, 3), colors = rowColors(),
            modifier = Modifier.semantics { role = Role.Switch; toggleableState = ToggleableState(watch) },
            supportingContent = { Text("Shows who is calling, using one added contact. Don’t call that contact back: it isn’t a real person. Leave off if you only use earbuds.") },
            trailingContent = {
                Switch(watch, null, thumbContent = if (watch) ({
                    Icon(painterResource(R.drawable.ms_check), null, Modifier.size(SwitchDefaults.IconSize))
                }) else null)
            }) { Text("I use a smartwatch") }
        val hangUp = live { Events.hangUp(this) }
        Spacer(Modifier.height(ListItemDefaults.SegmentedGap))
        SegmentedListItem(onClick = { Events.setHangUp(this@CallsActivity, !hangUp) },
            shapes = ListItemDefaults.segmentedShapes(2, 3), colors = rowColors(),
            modifier = Modifier.semantics { role = Role.Switch; toggleableState = ToggleableState(hangUp) },
            supportingContent = { Text("Double tap during a call to end it. New, so it could end a call by mistake if the sound moves to your phone.") },
            trailingContent = {
                Switch(hangUp, null, thumbContent = if (hangUp) ({
                    Icon(painterResource(R.drawable.ms_check), null, Modifier.size(SwitchDefaults.IconSize))
                }) else null)
            }) { Text("Hang up from my earbuds") }

        if (next != null) {
            Spacer(Modifier.height(16.dp))
            AnimatedContent(next.title, label = "step") { title ->
                needed.firstOrNull { it.title == title }?.let { Guide(it, needed.indexOf(it) + 1, needed.size, needed.count { s -> s.done }) }
            }
        } else TryIt()

        if (next == null && extra != null) {
            Heading("Optional")
            SegmentedListItem(onClick = { open(extra) }, shapes = ListItemDefaults.segmentedShapes(0, 1), colors = rowColors(),
                leadingContent = { RowIcon(extra.icon) }, supportingContent = { Text(extra.why) }) { Text(extra.title) }
        }

        val rest = if (next == null) steps.filter { it.done } else steps.filter { it !== next }
        Heading(if (next == null) "Allowed" else "Other steps")
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            rest.forEachIndexed { i, s ->
                val shapes = ListItemDefaults.segmentedShapes(i, rest.size)
                val lead = @Composable { RowIcon(s.icon) }
                if (s.done) SegmentedListItem(shapes = shapes, colors = rowColors(), leadingContent = lead, trailingContent = {
                    Icon(painterResource(R.drawable.ms_check), "Allowed", tint = MaterialTheme.colorScheme.primary)
                }) { Text(s.title) }
                else SegmentedListItem(onClick = { open(s) }, shapes = shapes, colors = rowColors(), leadingContent = lead,
                    trailingContent = { Text(if (s.optional) "Optional" else "To do") }) { Text(s.title) }
            }
        }
        TextButton(onClick = {
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("MendMi log", Events.log(this@CallsActivity)))
        }, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(top = 20.dp, bottom = 16.dp)) {
            Icon(painterResource(R.drawable.ms_content_copy), null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Copy troubleshooting log")
        }
    }

    private fun open(s: Setup.Step) {
        try { s.open.run() } catch (e: RuntimeException) { Events.add(this, "Couldn't open settings for ${s.title}") }
    }

    /** One step at a time, with the reason next to the button. */
    @Composable private fun Guide(s: Setup.Step, number: Int, total: Int, done: Int) {
        val c = MaterialTheme.colorScheme
        Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.extraLargeIncreased, c.primaryContainer, c.onPrimaryContainer) {
            Column(Modifier.padding(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(s.icon, false, 72.dp, c.primary, c.onPrimary)
                    Spacer(Modifier.width(16.dp))
                    Text("Step $number of $total", style = MaterialTheme.typography.labelLargeEmphasized)
                }
                Spacer(Modifier.height(20.dp))
                Text(s.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmallEmphasized)
                Spacer(Modifier.height(4.dp))
                Text(s.why, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(24.dp))
                LinearWavyProgressIndicator({ done / total.toFloat() }, Modifier.fillMaxWidth(), trackColor = c.surface)
                Spacer(Modifier.height(24.dp))
                BigButton("Allow") { open(s) }
            }
        }
    }

    @Composable private fun TryIt() {
        val ringing = live { Bridge.current } != null
        val devices = live { devices(this) }
        val watch = live { Events.watch(this) }
        val c = MaterialTheme.colorScheme
        Spacer(Modifier.height(16.dp))
        Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.extraLargeIncreased, c.primaryContainer, c.onPrimaryContainer) {
            Column(Modifier.padding(24.dp)) {
                StatusBadge(R.drawable.ms_ring_volume, ringing, 72.dp, c.primary, c.onPrimary)
                Spacer(Modifier.height(20.dp))
                Text(if (ringing) "Ringing now" else "Try a test ring", Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmallEmphasized)
                Spacer(Modifier.height(4.dp))
                Text(when {
                    ringing -> if (watch) "Double tap your earbuds, or press Answer on your watch." else "Double tap your earbuds to answer."
                    devices.isEmpty() -> "Connect your earbuds first, then come back here."
                    else -> if (watch) "Nobody gets called. Answer it from your earbuds or watch to check that both work." else "Nobody gets called. Double tap your earbuds to check that it works."
                }, style = MaterialTheme.typography.bodyLarge)
                if (ringing || devices.isNotEmpty()) {
                    Spacer(Modifier.height(24.dp))
                    BigButton(if (ringing) "Stop" else "Start test ring") {
                        if (Bridge.current != null) Bridge.end(applicationContext, DisconnectCause.CANCELED, "stopped")
                        else Bridge.start(applicationContext, Bridge.Ring("test", "Test", null, null, null))
                        Events.changed()
                    }
                }
            }
        }
    }
}
