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
import at.casperzielinski.macrotracker.domain.DinoStage

/** Der Dino in seiner Umgebung. Er atmet, läuft oder brüllt, Aura und Funken bewegen sich. */
@Composable
fun DinoScene(stage: DinoStage, modifier: Modifier = Modifier) {
    val art = stage.art
    val paths = remember(stage) { PathCache() }
    val transition = rememberInfiniteTransition(label = "dino")
    // Erst beim Zeichnen lesen, dann löst die Animation keine Recomposition aus.
    val step = transition.wave(
        when (art.gait) {
            Gait.Run -> 320
            Gait.Walk -> 700
            Gait.Stand -> 1_500
        },
    )
    val sway = transition.wave(1_900)
    val pulse = transition.wave(1_300)
    val roar = transition.loop(5_000)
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
            drawShapes(art.pulsing, paths, alpha = 0.5f + 0.5f * pulse.value)
            drawAura(art, paths, pulse.value, spin.value)
            if (art.isInEgg) {
                drawHatchling(paths, sway.value, blink = blinkAt(drift.value))
            } else {
                drawRex(art, paths, step.value, sway.value, if (art.isGrown) roarAt(roar.value) else 0.3f * sway.value)
                if (art.gait == Gait.Run) drawLine(paths[SPEED_LINES], Color(art.particles), 5f, 0.4f + 0.6f * step.value)
            }
            drawShapes(art.inFront, paths)
            drawParticles(art, drift.value)
        }
    }
}

/** Kleiner Kopf für die TopBar in den Farben der Stufe. */
@Composable
fun DinoHead(stage: DinoStage, modifier: Modifier = Modifier) {
    val art = stage.art
    val paths = remember { PathCache() }
    val fill = Color(art.base)
    Canvas(modifier.size(28.dp)) {
        scale(size.width / HEAD_SIZE, pivot = Offset.Zero) {
            drawPath(paths[HEAD], fill)
            drawLine(paths[HEAD], fill, 1.5f)
            drawPath(paths[HEAD_TEETH], Color.White)
            drawCircle(if (art.isGrown) GrownEye else Color.White, radius = 2.6f, center = HeadEye)
            drawCircle(Color.Black, radius = 1.2f, center = HeadEye + Offset(0.6f, 0f))
        }
    }
}

private fun DrawScope.drawHatchling(paths: PathCache, sway: Float, blink: Float) {
    translate(top = -5f * sway) {
        drawShapes(Hatchling.body, paths)
        rotate(-3f + 6f * sway, pivot = Offset(175f, 180f)) {
            drawShapes(Hatchling.head, paths)
            scale(scaleX = 1f, scaleY = blink, pivot = Offset(175f, 108f)) { drawShapes(Hatchling.eyes, paths) }
            drawShapes(Hatchling.cap, paths)
        }
    }
    drawShapes(Hatchling.shell, paths)
}

private fun DrawScope.drawRex(art: DinoArt, paths: PathCache, step: Float, sway: Float, roar: Float) {
    val swing = when (art.gait) {
        Gait.Run -> 20f
        Gait.Walk -> 9f
        Gait.Stand -> 0f
    } * (2f * step - 1f)
    val shadowWidth = 192f * art.scale
    drawOval(Color.Black, Offset(180f - shadowWidth / 2, 272f), Size(shadowWidth, 18f), alpha = 0.4f)

    // Die Füße bleiben bei jeder Größe am Boden.
    translate(left = 174f - 168f * art.scale, top = GROUND - FEET * art.scale) {
        scale(art.scale, pivot = Offset.Zero) {
            rotate(-swing, pivot = Offset(200f, 160f)) { drawParts(Rex.legFar, art, paths) }
            translate(top = -4f * step) {
                if (art.hasSpikes) drawParts(Rex.spikes, art, paths)
                rotate(-4f + 8f * sway, pivot = Offset(140f, 150f)) { drawParts(Rex.tail, art, paths) }
                drawParts(Rex.torso, art, paths)
                drawLine(paths[Rex.ARM], Color(art.far), 10f)
                if (art.hasScars) drawLine(paths[Rex.SCARS_BODY], Color(art.belly), 4f)
                rotate(2f - 8f * roar, pivot = Neck) {
                    scale(art.headScale, pivot = Neck) { drawHead(art, paths, roar) }
                }
            }
            // Stehend atmet nur der Oberkörper, das Bein bleibt am Boden.
            translate(top = if (art.gait == Gait.Stand) 0f else -4f * step) {
                rotate(swing, pivot = Offset(146f, 160f)) { drawParts(Rex.legNear, art, paths) }
            }
        }
    }
}

private fun DrawScope.drawHead(art: DinoArt, paths: PathCache, roar: Float) {
    drawParts(Rex.mouth, art, paths)
    rotate(9f * roar, pivot = Neck) { drawParts(Rex.jaw, art, paths) }
    drawParts(Rex.skull, art, paths)
    if (art.isGrown) {
        drawShapes(Rex.grownEye, paths)
    } else {
        drawShapes(Rex.youngEye, paths)
        drawLine(paths[Rex.BROW], Color(art.dark), 5f)
    }
    if (art.hasScars) drawLine(paths[Rex.SCARS_NECK], Color(art.belly), 4f)
}

private fun DrawScope.drawAura(art: DinoArt, paths: PathCache, pulse: Float, spin: Float) {
    val color = Color(art.auraColor)
    when (art.aura) {
        Aura.Glow -> drawGlow(color, 0.45f + 0.35f * pulse)
        Aura.Bolts -> {
            drawGlow(color, 0.25f + 0.15f * pulse)
            // Blitze zucken nur kurz auf.
            drawLine(paths[BOLTS], color, 4f, if (pulse > 0.7f) 1f else 0.12f)
        }
        Aura.Rays -> {
            rotate(spin * 360f, AuraCenter) { drawPath(paths[RAYS], color, alpha = 0.22f) }
            drawGlow(color, 0.45f + 0.35f * pulse)
        }
    }
}

private fun DrawScope.drawParticles(art: DinoArt, drift: Float) = Particles.forEachIndexed { index, start ->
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

/** Am Ende jeder Runde kurz die Augen zu. */
private fun blinkAt(progress: Float): Float = if (progress > 0.95f) 0.1f else 1f

/** Ruhe, dann reißt er das Maul auf, hält kurz und schließt es wieder. Von 0 bis 1. */
private fun roarAt(progress: Float): Float = when {
    progress < 0.5f -> 0f
    progress < 0.6f -> (progress - 0.5f) / 0.1f
    progress < 0.85f -> 1f
    else -> (1f - progress) / 0.15f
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

private fun DrawScope.drawParts(parts: List<Part>, art: DinoArt, paths: PathCache) = parts.forEach { part ->
    drawPath(paths[part.path], art.colorOf(part.tone))
}

private fun DinoArt.colorOf(tone: Tone): Color = when (tone) {
    Tone.Base -> Color(base)
    Tone.Belly -> Color(belly)
    Tone.Dark -> Color(dark)
    Tone.Far -> Color(far)
    Tone.Stripe -> Color(stripe)
    Tone.Shade -> Color(dark).copy(alpha = 0.6f)
    Tone.Spike -> Color(spike)
    Tone.Claw -> Color(0xFFFFF0CF)
    Tone.Tooth -> Color(0xFFFFFBEA)
    Tone.Mouth -> Color(0xFF5A1626)
    Tone.Tongue -> Color(0xFFE8697A)
}

private fun DrawScope.drawShapes(shapes: List<Shape>, paths: PathCache, alpha: Float = 1f) = shapes.forEach { shape ->
    when (shape) {
        is Fill -> drawPath(paths[shape.path], Color(shape.color), alpha)
        is Line -> drawLine(paths[shape.path], Color(shape.color), shape.width, alpha)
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

private val AuraCenter = Offset(178f, 165f)
private const val AURA_RADIUS = 150f
private const val PARTICLE_WAY = 90f
private val Particles = listOf(Offset(70f, 262f), Offset(286f, 250f), Offset(116f, 230f), Offset(312f, 180f), Offset(36f, 170f))

/** Drehpunkt für Kopf und Kiefer. */
private val Neck = Offset(226f, 92f)
private const val FEET = 282f
private const val GROUND = 280f

private const val HEAD_SIZE = 28f
private const val HEAD = "M3 24 V13 Q3 4 12 4 H19 Q25 5 26 11 V14 H14 L16 18 H24 V21 H15 L13 24Z"
private const val HEAD_TEETH = "M16 14 L17.5 16.5 L19 14Z M20 14 L21.5 16.5 L23 14Z"
private val HeadEye = Offset(13f, 9.5f)
private val GrownEye = Color(0xFFFFD23F)

@Preview
@Composable
private fun DinoScenePreview() = DinoScene(DinoStage.KingRex)
