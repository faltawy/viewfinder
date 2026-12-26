package app.viewfinder.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.viewfinder.BlurTest
import app.viewfinder.ptp.camera.StandardProps
import dev.chrisbanes.haze.HazeState

/** What to do next, where the settings deck usually is. */
@Composable
fun BlurTestCard(test: BlurTest, haze: HazeState, onClose: () -> Unit) {
    val motion = Motion.current
    val aperture = test.aperture?.let { StandardProps.fNumber(it) }
    val shot = if (test.first == null) 1 else 2
    val text = test.problem ?: when {
        !test.ready -> "Setting the aperture…"
        shot == 1 -> "Get close to your subject, with the background far behind it. Tap the subject to focus, then take the picture."
        else -> "Stay where you are and take the same picture again. The shutter is slower now, so hold still."
    }
    Row(
        Modifier.fillMaxWidth().glass(haze, RoundedCornerShape(Dimens.Radius), ThinGlassStyle).padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f).padding(top = 8.dp)) {
            Text(
                "Background blur · picture $shot of 2" + aperture?.let { " at $it" }.orEmpty(),
                style = MaterialTheme.typography.titleSmall,
                color = Palette.Accent,
            )
            Spacer(Modifier.height(4.dp))
            // Room for the longest step, so the shutter below never moves.
            AnimatedContent(text, transitionSpec = { motion.swap() }, label = "blur-step") { t ->
                Text(t, style = MaterialTheme.typography.bodyMedium, minLines = 3, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
        RoundIconButton(Icons.Rounded.Close, "Stop comparing", onClose)
    }
}

/** Both previews, or neither: null while they load, a failed load ends in [Shots.Missing]. */
private sealed interface Shots {
    data object Missing : Shots
    data class Loaded(val wide: ImageBitmap, val narrow: ImageBitmap) : Shots
}

/** The two pictures under one line to drag. Null [test] hides it. */
@Composable
fun BlurResult(test: BlurTest?, actions: RemoteActions) {
    val motion = Motion.current
    val shown = rememberLast(test)
    AnimatedVisibility(test != null, enter = motion.fadeIn, exit = motion.fadeOut) {
        val pair = shown?.pair ?: return@AnimatedVisibility
        val first = shown.first ?: return@AnimatedVisibility
        val second = shown.second ?: return@AnimatedVisibility
        val wide = StandardProps.fNumber(pair.wide)
        val narrow = StandardProps.fNumber(pair.narrow)
        val shots by produceState<Shots?>(null, first.handle, second.handle) {
            val a = actions.preview(first.handle)
            val b = actions.preview(second.handle)
            value = if (a != null && b != null) Shots.Loaded(a, b) else Shots.Missing
        }
        Column(
            // Taps on the empty parts must not reach the live view underneath and move its focus.
            Modifier.fillMaxSize().background(Palette.Background).pointerInput(Unit) { detectTapGestures {} }.statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text("What aperture does", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(16.dp))
            val loaded = shots as? Shots.Loaded
            SplitView(
                key = "blur-${first.handle}-${second.handle}",
                loaded = loaded != null,
                left = wide,
                right = narrow,
                description = "Your picture at $wide and at $narrow. Drag to compare.",
                frame = { modifier, content ->
                    val pulse = if (shots == null) rememberPulse(0.05f, 0.12f) else 0.08f
                    val aspect = loaded?.wide?.let { it.width.toFloat() / it.height } ?: 1.5f
                    Box(modifier.fillMaxWidth().aspectRatio(aspect).clip(RoundedCornerShape(Dimens.Radius)).background(Palette.Text.copy(alpha = pulse)), content = content)
                },
                before = { loaded?.let { Image(it.wide, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } },
                after = { loaded?.let { Image(it.narrow, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } },
            )
            Spacer(Modifier.height(16.dp))
            Text(
                if (shots == Shots.Missing) "The camera didn't send the previews. Both pictures are on the card, so you can compare them in the gallery."
                else "At $wide only your subject is sharp, so it stands out. At $narrow the background comes into focus too.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Not much difference? Get closer, zoom in, or move your subject farther from the background.",
                style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary,
            )
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentButton("Done", actions.endBlurTest)
                QuietButton("Try again", actions.startBlurTest)
            }
        }
    }
}
