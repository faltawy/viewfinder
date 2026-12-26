package app.viewfinder.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import app.viewfinder.learn.Control
import app.viewfinder.learn.Mode
import app.viewfinder.learn.Step
import app.viewfinder.ui.Palette
import app.viewfinder.ui.SplitView

/** A recipe: the result as a before/after photo, the steps that make it lighting the camera, then what to expect. */
@Composable
internal fun RecipeStepContent(step: Step.Recipe) {
    var active by rememberSaveable(step.title) { mutableIntStateOf(-1) }
    var visited by remember { mutableStateOf(emptySet<Control>()) }
    val controls = remember(step) { step.steps.mapNotNull { it.control }.distinct() }
    val selected = step.steps.getOrNull(active)?.control

    fun activate(i: Int) {
        active = if (active == i) -1 else i
        step.steps.getOrNull(active)?.control?.let { visited = visited + it }
    }

    BeforeAfter(step.look.photo, before = { LookLayer(step.look, after = false) }, after = { LookLayer(step.look, after = true) })
    Title(step.title)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        step.steps.forEachIndexed { i, s -> Numbered(i + 1, s.text, active = i == active) { activate(i) } }
    }
    if (controls.isNotEmpty()) {
        FigureCard {
            CameraBody(
                highlighted = controls,
                visited = visited,
                selected = selected,
                onSelect = { c ->
                    // A part tapped on the figure picks the first step done with it; tapping it again, or away, clears.
                    active = if (c == null || c == selected) -1 else step.steps.indexOfFirst { it.control == c }
                    if (c != null) visited = visited + c
                },
                mode = step.mode ?: Mode.Auto,
                cue = active,
            )
        }
    }
    Note("Expect", step.expect, Palette.Accent)
    Note("Won't work when", step.failsWhen, Palette.Muted)
}

@Composable
private fun Note(label: String, body: String, tint: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = tint)
        Text(body, style = MaterialTheme.typography.bodyLarge, color = Palette.TextSecondary)
    }
}

@Composable
internal fun BeforeAfter(photo: String, before: @Composable BoxScope.() -> Unit, after: @Composable BoxScope.() -> Unit) = SplitView(
    key = photo,
    loaded = rememberLearnPhoto(photo) != null,
    left = "BEFORE",
    right = "AFTER · ≈ PREVIEW",
    description = "Before and after. Drag to compare.",
    frame = { modifier, content -> CreditedPhoto(photo, modifier, content = content) },
    before = before,
    after = after,
)
