package app.viewfinder.ui

import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.viewfinder.ui.learn.Badge
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Lets the step's slide-in settle before the line glides, so the glide is seen. */
private const val GLIDE_AFTER_MS = 350L

/**
 * A photo split by a line you drag: [before] on the left of it, [after] on the right. The line glides once from a
 * third of the way in to the middle so it reads as something to move; horizontal drags move it, vertical ones
 * still scroll the page. [frame] draws the box both sides fill.
 */
@Composable
fun SplitView(
    key: String,
    loaded: Boolean,
    left: String,
    right: String,
    description: String,
    frame: @Composable (Modifier, @Composable BoxScope.() -> Unit) -> Unit,
    before: @Composable BoxScope.() -> Unit,
    after: @Composable BoxScope.() -> Unit,
) {
    val motion = Motion.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var split by rememberSaveable(key) { mutableFloatStateOf(if (motion.reduced) 0.5f else 0.35f) }
    var glided by rememberSaveable(key) { mutableStateOf(motion.reduced) }
    var glide by remember { mutableStateOf<Job?>(null) }
    // The cue to drag plays once the photo is there to see and the step has slid in, never again after.
    LaunchedEffect(loaded) {
        if (loaded && !glided) {
            glide = scope.launch {
                delay(GLIDE_AFTER_MS)
                glided = true
                animate(split, 0.5f, animationSpec = motion.move()) { v, _ -> split = v }
            }
        }
    }

    frame(
        Modifier
            .pointerInput(key) {
                detectHorizontalDragGestures(onDragStart = { glide?.cancel(); glided = true }) { change, dx ->
                    change.consume()
                    val was = split
                    split = (split + dx / size.width).coerceIn(0f, 1f)
                    if (split != was && (split == 0f || split == 1f)) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
            .semantics {
                contentDescription = description
                stateDescription = "${(split * 100).roundToInt()} percent ${left.lowercase()}"
                progressBarRangeInfo = ProgressBarRangeInfo(split, 0f..1f)
                setProgress { v -> split = v.coerceIn(0f, 1f); true }
            },
    ) {
        before()
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent { clipRect(left = size.width * split) { this@drawWithContent.drawContent() } },
        ) { after() }
        Canvas(Modifier.fillMaxSize()) {
            val x = size.width * split
            drawLine(Color.White.copy(alpha = 0.9f), Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
            // The handle sits low, out of the way of the subject most photos put near the middle.
            val handle = Offset(x, size.height * 0.84f)
            drawCircle(Color.Black.copy(alpha = 0.55f), 16.dp.toPx(), handle)
            drawCircle(Color.White.copy(alpha = 0.9f), 16.dp.toPx(), handle, style = Stroke(1.5.dp.toPx()))
        }
        Badge(left, Modifier.align(Alignment.TopStart))
        Badge(right, Modifier.align(Alignment.TopEnd))
    }
}
