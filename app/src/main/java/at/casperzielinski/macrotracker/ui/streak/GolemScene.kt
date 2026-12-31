package at.casperzielinski.macrotracker.ui.streak

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import at.casperzielinski.macrotracker.domain.GolemForm

/** Der Golem in seiner Umgebung. Er atmet oder schwebt, Aura und Funken bewegen sich. */
@Composable
fun GolemScene(form: GolemForm, modifier: Modifier = Modifier) {
    val art = form.art
    val paths = remember(form) { PathCache() }
    val transition = rememberInfiniteTransition(label = "golem")
    // Erst beim Zeichnen lesen, dann löst die Animation keine Recomposition aus.
    val breath = transition.wave(if (art.build.floats || art.isAsleep) 2_000 else 1_000)
    val flicker = transition.wave(450)
    val pulse = transition.wave(1_500)
    val spin = transition.loop(40_000)
    val drift = transition.loop(4_000)

    Canvas(
        modifier
            .aspectRatio(ART_WIDTH / ART_HEIGHT)
            .clipToBounds(),
    ) {
        scale(size.width / ART_WIDTH, pivot = Offset.Zero) {
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(art.skyTop), Color(art.skyBottom)), endY = ART_HEIGHT),
                size = Size(ART_WIDTH, ART_HEIGHT),
            )
            drawShapes(art.scene, paths)
            drawAuraBehind(art, paths, flicker.value, pulse.value, spin.value)
            drawPath(paths[art.build.shadow], Color.Black, alpha = 0.45f)

            // Stehende Formen haben die Füße fest am Boden, schwebende bewegen sich ganz.
            val lift = if (art.build.floats) 4f - 14f * breath.value else 0f
            translate(top = lift) {
                drawShapes(art.behind, paths)
                drawParts(art.build.legs, art, paths)
                translate(top = if (art.build.floats) 0f else -4f * breath.value) {
                    drawUpperBody(art, paths, armLift = -5f * breath.value, flicker = flicker.value, pulse = pulse.value)
                }
                drawShapes(art.inFront, paths)
            }
            drawAuraInFront(art, paths, pulse.value, drift.value)
        }
    }
}

/** Kleiner Kopf für die TopBar in den Farben der Form. */
@Composable
fun GolemHead(form: GolemForm, modifier: Modifier = Modifier) {
    val art = form.art
    val paths = remember { PathCache() }
    val fill = Color(art.outline ?: art.light)
    Canvas(modifier.size(28.dp)) {
        scale(size.width / HEAD_SIZE, pivot = Offset.Zero) {
            drawStone(paths[HEAD], fill, fill, strokeWidth = 2f)
            drawPath(paths[HEAD_FACET], Color.White, alpha = 0.22f)
            drawPath(paths[HEAD_EYES], Color(if (art.outline == null) art.eye else art.dark))
        }
    }
}

private fun DrawScope.drawUpperBody(art: GolemArt, paths: PathCache, armLift: Float, flicker: Float, pulse: Float) {
    val build = art.build
    val glow = Color(art.glow)
    val glowAlpha = 0.6f + 0.4f * pulse
    val crackWidth = if (build.floats) 2f else 4f

    drawParts(build.body, art, paths)
    drawShapes(art.onBody, paths)
    if (!art.isAsleep) {
        drawLine(paths[build.cracks], glow, crackWidth, glowAlpha)
        drawPath(paths[build.core], Color(art.eye))
        drawLine(paths[build.core], glow, 4f)
    }
    translate(top = armLift) {
        drawParts(build.arms, art, paths)
        if (!art.isAsleep) drawLine(paths[build.armCracks], glow, crackWidth, glowAlpha)
    }
    if (art.isAsleep) {
        drawLine(paths[CLOSED_EYES], Color(art.eye), 4f)
    } else {
        drawPath(paths[build.eyes], Color(art.eye))
    }
    translate(left = ART_WIDTH / 2, top = build.headTop) {
        if (art.crestFlickers) {
            scale(scaleX = 1.04f - 0.08f * flicker, scaleY = 0.94f + 0.14f * flicker, pivot = Offset.Zero) {
                drawShapes(art.crest, paths)
            }
        } else {
            drawShapes(art.crest, paths)
        }
    }
}

private fun DrawScope.drawAuraBehind(art: GolemArt, paths: PathCache, flicker: Float, pulse: Float, spin: Float) {
    val color = Color(art.auraColor)
    when (art.aura) {
        Aura.Flame -> {
            val ground = Offset(ART_WIDTH / 2, 288f)
            scale(1.03f - 0.06f * flicker, 0.95f + 0.1f * flicker, ground) {
                drawPath(paths[FLAME_OUTER], color, alpha = 0.85f)
            }
            scale(0.97f + 0.06f * flicker, 1.05f - 0.1f * flicker, ground) {
                drawPath(paths[FLAME_INNER], Color(FLAME_INNER_COLOR), alpha = 0.75f)
            }
        }
        Aura.Bolts -> {
            drawGlow(color, 0.3f + 0.15f * pulse)
            // Blitze zucken nur kurz auf.
            drawLine(paths[BOLTS], color, 4f, if (flicker > 0.55f) 1f else 0.15f)
        }
        Aura.Rays -> {
            rotate(spin * 360f, AuraCenter) { drawPath(paths[RAYS], color, alpha = 0.25f) }
            drawGlow(color, 0.45f + 0.35f * pulse)
        }
        Aura.Rings -> drawGlow(color, 0.3f + 0.15f * pulse)
        Aura.Glow -> drawGlow(color, 0.45f + 0.35f * pulse)
    }
}

private fun DrawScope.drawAuraInFront(art: GolemArt, paths: PathCache, pulse: Float, drift: Float) {
    if (art.aura == Aura.Rings) {
        RINGS.forEachIndexed { index, ring ->
            translate(top = (if (index % 2 == 0) 6f else -6f) * pulse) {
                drawLine(paths[ring], Color(art.auraColor), 3f, alpha = 0.7f)
            }
        }
    }
    Particles.forEachIndexed { index, start ->
        val progress = (drift + index.toFloat() / Particles.size) % 1f
        val way = PARTICLE_WAY * progress
        drawCircle(
            color = Color(art.particles),
            radius = 2.5f + index % 2,
            center = Offset(start.x, if (art.particlesFall) start.y - PARTICLE_WAY + way else start.y - way),
            // Weich auftauchen und verschwinden.
            alpha = (4f * progress * (1f - progress)).coerceIn(0f, 1f),
        )
    }
}

private fun DrawScope.drawGlow(color: Color, alpha: Float) = drawCircle(
    brush = Brush.radialGradient(
        0f to color.copy(alpha = 0.95f),
        0.5f to color.copy(alpha = 0.55f),
        1f to color.copy(alpha = 0f),
        center = AuraCenter,
        radius = AURA_RADIUS,
    ),
    radius = AURA_RADIUS,
    center = AuraCenter,
    alpha = alpha,
)

private fun DrawScope.drawParts(parts: List<Part>, art: GolemArt, paths: PathCache) = parts.forEach { part ->
    val fill = Color(
        when (part.tone) {
            Tone.Base -> art.base
            Tone.Light -> art.light
            Tone.Dark -> art.dark
            Tone.Limb -> art.limb
        },
    )
    if (part.isFacet) {
        drawPath(paths[part.path], fill)
    } else {
        drawStone(paths[part.path], fill, art.outline?.let { Color(it) } ?: fill, strokeWidth = 8f)
    }
}

/** Der Rand in gleicher Farbe rundet die Ecken ab. */
private fun DrawScope.drawStone(path: Path, fill: Color, outline: Color, strokeWidth: Float) {
    drawPath(path, fill)
    drawPath(path, outline, style = Stroke(strokeWidth, join = StrokeJoin.Round))
}

private fun DrawScope.drawShapes(shapes: List<Shape>, paths: PathCache) = shapes.forEach { shape ->
    when (shape) {
        is Fill -> drawPath(paths[shape.path], Color(shape.color))
        is Line -> drawLine(paths[shape.path], Color(shape.color), shape.width)
    }
}

private fun DrawScope.drawLine(path: Path, color: Color, width: Float, alpha: Float = 1f) =
    drawPath(path, color, alpha, Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))

/** Jeder Pfad wird nur einmal gelesen und nicht in jedem Frame. */
private class PathCache {
    private val paths = HashMap<String, Path>()

    operator fun get(data: String): Path = paths.getOrPut(data) { PathParser().parsePathString(data).toPath() }
}

@Composable
private fun InfiniteTransition.wave(halfPeriodMillis: Int): State<Float> = animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(halfPeriodMillis, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "wave",
)

@Composable
private fun InfiniteTransition.loop(periodMillis: Int): State<Float> = animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(periodMillis, easing = LinearEasing)),
    label = "loop",
)

private val AuraCenter = Offset(175f, 170f)
private const val AURA_RADIUS = 138f
private const val PARTICLE_WAY = 90f
private val Particles = listOf(Offset(82f, 262f), Offset(262f, 250f), Offset(118f, 180f), Offset(302f, 200f), Offset(52f, 170f))

private const val HEAD_SIZE = 28f
private const val HEAD = "M4 11 L9 4 L19 4 L24 11 L22 24 L6 24 Z"
private const val HEAD_FACET = "M4 11 L9 4 L15 4 L10 12 Z"
private const val HEAD_EYES = "M7.5 13 H12 V16.5 H7.5Z M16 13 H20.5 V16.5 H16Z"

@Preview
@Composable
private fun GolemScenePreview() = GolemScene(GolemForm.Star)
