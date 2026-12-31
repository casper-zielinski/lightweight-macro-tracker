@file:Suppress("MaxLineLength")

package at.casperzielinski.macrotracker.ui.streak

import at.casperzielinski.macrotracker.domain.GolemForm

/** Größe der Zeichenfläche, auf die sich alle Pfade beziehen. */
internal const val ART_WIDTH = 350f
internal const val ART_HEIGHT = 318f

/** Ein Pfad in SVG-Schreibweise mit Farbe (ARGB). */
internal sealed interface Shape {
    val path: String
    val color: Long
}

internal data class Fill(override val path: String, override val color: Long) : Shape

internal data class Line(override val path: String, override val color: Long, val width: Float) : Shape

internal enum class Tone { Base, Light, Dark, Limb }

/** Ein Stein des Körpers. Facetten haben keinen Rand. */
internal data class Part(val path: String, val tone: Tone, val isFacet: Boolean = false)

/** Körperbau, den sich mehrere Formen teilen. */
internal class Build(
    /** Oberkante des Kopfs, dort sitzt der Kopfschmuck. */
    val headTop: Float,
    val floats: Boolean,
    val shadow: String,
    val legs: List<Part>,
    val body: List<Part>,
    val arms: List<Part>,
    val cracks: String,
    val armCracks: String,
    val core: String,
    val eyes: String,
)

internal enum class Aura { Glow, Flame, Bolts, Rings, Rays }

internal class GolemArt(
    val build: Build,
    val base: Long,
    val light: Long,
    val dark: Long,
    val limb: Long,
    val glow: Long,
    val eye: Long,
    val outline: Long? = null,
    val skyTop: Long,
    val skyBottom: Long,
    val aura: Aura,
    val auraColor: Long,
    val particles: Long,
    val particlesFall: Boolean = false,
    /** Schläft noch: geschlossene Augen, keine leuchtenden Risse. */
    val isAsleep: Boolean = false,
    val crestFlickers: Boolean = false,
    val scene: List<Shape>,
    /** Ursprung ist die Mitte der Kopfoberkante. */
    val crest: List<Shape>,
    val onBody: List<Shape> = emptyList(),
    val behind: List<Shape> = emptyList(),
    val inFront: List<Shape> = emptyList(),
)

internal const val FLAME_OUTER = "M175 14 Q196 58 226 48 Q226 84 266 92 Q252 126 294 152 Q276 186 296 226 Q268 286 175 288 Q82 286 54 226 Q74 186 56 152 Q98 126 84 92 Q124 84 124 48 Q154 58 175 14Z"
internal const val FLAME_INNER = "M175 48 Q190 84 214 80 Q216 108 246 118 Q238 146 266 170 Q250 200 264 232 Q240 280 175 282 Q110 280 86 232 Q100 200 84 170 Q112 146 104 118 Q134 108 136 80 Q160 84 175 48Z"
internal const val FLAME_INNER_COLOR = 0xFFFFB13D
internal const val BOLTS = "M64 92 L44 132 H62 L38 178 M290 100 L308 136 H292 L314 184 M108 40 L98 66 H112 L100 92 M244 34 L254 60 H240 L250 88 M40 206 L56 226 H44 L58 250"
internal const val RAYS = "M175 160 L160 -90 H190Z M175 160 L160 410 H190Z M175 160 L-75 145 V175Z M175 160 L425 145 V175Z M175 160 L-14 -6 L10 -30Z M175 160 L364 326 L340 350Z M175 160 L364 -6 L340 -30Z M175 160 L-14 326 L10 350Z"
internal val RINGS = listOf(
    "M57 262 A118 18 0 1 0 293 262 A118 18 0 1 0 57 262Z",
    "M43 222 A132 20 0 1 0 307 222 A132 20 0 1 0 43 222Z",
    "M49 170 A126 18 0 1 0 301 170 A126 18 0 1 0 49 170Z",
)
internal const val CLOSED_EYES = "M158 118 Q165 124 172 118 M182 118 Q189 124 196 118"

private val smallBuild = Build(
    headTop = 86f,
    floats = false,
    shadow = "M93 280 A82 12 0 1 0 257 280 A82 12 0 1 0 93 280Z",
    legs = listOf(
        Part("M136 242 H164 L166 276 H130Z", Tone.Limb),
        Part("M186 242 H214 L220 276 H184Z", Tone.Dark),
    ),
    body = listOf(
        Part("M124 164 L148 142 H202 L226 164 L220 226 L198 248 H152 L130 226Z", Tone.Base),
        Part("M124 164 L148 142 H178 L158 188 L132 206Z", Tone.Light, isFacet = true),
        Part("M220 226 L198 248 H166 L206 196Z", Tone.Dark, isFacet = true),
        Part("M146 104 L160 86 H192 L206 104 L200 134 H152Z", Tone.Base),
        Part("M146 104 L160 86 H180 L164 112Z", Tone.Light, isFacet = true),
    ),
    arms = listOf(
        Part("M88 170 L112 158 L118 188 L100 200 L86 190Z", Tone.Limb),
        Part("M80 212 L106 208 L114 232 L98 252 L78 240Z", Tone.Base),
        Part("M262 170 L238 158 L232 188 L250 200 L264 190Z", Tone.Dark),
        Part("M270 212 L244 208 L236 232 L252 252 L272 240Z", Tone.Limb),
    ),
    cracks = "M140 172 L156 186 L150 206 M210 172 L194 186 L200 206 M164 222 L176 210 L188 222",
    armCracks = "M94 174 L104 180 L102 190 M88 224 L98 230 L96 240 M256 174 L246 180 L248 190 M262 224 L252 230 L254 240",
    core = "M175 178 L187 191 L175 206 L163 191Z",
    eyes = "M157 110 H170 V118 H157Z M182 110 H195 V118 H182Z",
)

private val bigBuild = Build(
    headTop = 68f,
    floats = false,
    shadow = "M87 284 A88 11 0 1 0 263 284 A88 11 0 1 0 87 284Z",
    legs = listOf(
        Part("M126 238 H162 L164 278 H118Z", Tone.Limb),
        Part("M188 238 H224 L232 278 H186Z", Tone.Dark),
    ),
    body = listOf(
        Part("M112 148 L142 126 H208 L238 148 L226 222 L202 246 H148 L124 222Z", Tone.Base),
        Part("M112 148 L142 126 H178 L152 178 L120 196Z", Tone.Light, isFacet = true),
        Part("M226 222 L202 246 H168 L212 192Z", Tone.Dark, isFacet = true),
        Part("M108 140 L92 98 L134 122Z M242 140 L258 98 L216 122Z", Tone.Light),
        Part("M140 88 L156 68 H194 L210 88 L202 120 H148Z", Tone.Base),
        Part("M140 88 L156 68 H180 L160 98Z", Tone.Light, isFacet = true),
    ),
    arms = listOf(
        Part("M70 158 L102 146 L110 182 L88 196 L68 184Z", Tone.Limb),
        Part("M58 212 L96 206 L106 238 L86 262 L56 246Z", Tone.Base),
        Part("M280 158 L248 146 L240 182 L262 196 L282 184Z", Tone.Dark),
        Part("M292 212 L254 206 L244 238 L264 262 L294 246Z", Tone.Limb),
    ),
    cracks = "M130 158 L150 170 L160 186 M220 158 L200 170 L190 186 M160 206 L146 222 L154 240 M190 206 L206 220 L198 240",
    armCracks = "M72 170 L88 174 L98 164 M66 232 L82 228 L88 244 M278 170 L262 174 L252 164 M284 232 L268 228 L262 244",
    core = "M175 172 L193 190 L175 214 L157 190Z",
    eyes = "M152 94 L170 101 V108 H154Z M198 94 L180 101 V108 H196Z",
)

private val floatingBuild = Build(
    headTop = 62f,
    floats = true,
    shadow = "M109 284 A66 8 0 1 0 241 284 A66 8 0 1 0 109 284Z",
    legs = listOf(
        Part("M142 236 H164 L162 262 L148 270 L138 258Z", Tone.Limb),
        Part("M186 236 H208 L212 258 L202 270 L188 262Z", Tone.Dark),
    ),
    body = listOf(
        Part("M112 142 L142 122 H208 L238 142 L222 200 L198 222 H152 L128 200Z", Tone.Base),
        Part("M112 142 L142 122 H178 L152 168 L120 178Z", Tone.Light, isFacet = true),
        Part("M102 126 L84 78 L132 112Z M248 126 L266 78 L218 112Z", Tone.Light),
        Part("M142 82 L158 62 H192 L208 82 L200 112 H150Z", Tone.Base),
        Part("M142 82 L158 62 H180 L162 90Z", Tone.Light, isFacet = true),
    ),
    arms = listOf(
        Part("M66 140 L94 130 L100 158 L82 170 L64 160Z", Tone.Limb),
        Part("M50 190 L82 186 L88 212 L70 230 L48 218Z", Tone.Base),
        Part("M284 140 L256 130 L250 158 L268 170 L286 160Z", Tone.Dark),
        Part("M300 190 L268 186 L262 212 L280 230 L302 218Z", Tone.Limb),
    ),
    cracks = "M130 146 L156 160 L148 194 L175 176 L204 196 L198 158 L222 146",
    armCracks = "M70 148 L82 152 L90 144 M58 204 L70 200 L78 212 M280 148 L268 152 L260 144 M292 204 L280 200 L272 212",
    core = "M175 156 L180 171 L195 176 L180 181 L175 196 L170 181 L155 176 L170 171Z",
    eyes = "M154 88 H170 V97 H154Z M180 88 H196 V97 H180Z",
)

internal val GolemForm.art: GolemArt
    get() = arts.getValue(this)

private val arts: Map<GolemForm, GolemArt> = mapOf(
    GolemForm.Stone to GolemArt(
        build = smallBuild,
        base = 0xFF858B92,
        light = 0xFFA8AEB4,
        dark = 0xFF666C73,
        limb = 0xFF777D84,
        glow = 0xFFA8D88C,
        eye = 0xFF33383D,
        skyTop = 0xFF8FC7D8,
        skyBottom = 0xFFE4EFD0,
        aura = Aura.Glow,
        auraColor = 0xFFF6FFD8,
        particles = 0xFFF7FFB0,
        isAsleep = true,
        scene = listOf(
            Fill("M262 58 A24 24 0 1 0 310 58 A24 24 0 1 0 262 58Z", 0xFFFFF6CF),
            Fill("M0 190 Q60 128 132 176 T262 160 T350 182 V318 H0Z", 0xFF9CC7A0),
            Fill("M0 218 Q90 176 178 212 T350 204 V318 H0Z", 0xFF74AD78),
            Line("M44 226 V176", 0xFF6B5138, 9f),
            Fill("M14 158 A30 30 0 1 0 74 158 A30 30 0 1 0 14 158Z", 0xFF4C8A58),
            Fill("M5 174 A19 19 0 1 0 43 174 A19 19 0 1 0 5 174ZM46 172 A20 20 0 1 0 86 172 A20 20 0 1 0 46 172Z", 0xFF5A9A63),
            Fill("M0 252 Q170 226 350 250 V318 H0Z", 0xFF558F55),
            Fill("M240 282 A58 15 0 1 0 356 282 A58 15 0 1 0 240 282Z", 0xFF7CC3D6),
            Line("M266 280 H300 M290 287 H326", 0xFFD3EFF5, 2.5f),
        ),
        crest = listOf(
            Line("M1 0 V-22", 0xFF4F8340, 3.5f),
            Fill("M1 -20 Q-15 -22 -17 -36 Q-1 -36 1 -20Z", 0xFF83C063),
            Fill("M1 -22 Q15 -24 19 -38 Q3 -38 1 -22Z", 0xFF97D174),
        ),
        onBody = listOf(
            Fill("M148 142 H202 L214 154 Q198 164 188 154 Q176 170 164 154 Q152 162 142 150Z", 0xFF6DA553),
            Fill("M156 84 H194 L202 95 Q190 104 182 94 Q172 106 162 94Z", 0xFF6DA553),
        ),
    ),
    GolemForm.Ember to GolemArt(
        build = smallBuild,
        base = 0xFF5B4A45,
        light = 0xFF7A655D,
        dark = 0xFF41332F,
        limb = 0xFF4E3F3A,
        glow = 0xFFFF9A4D,
        eye = 0xFFFFC27A,
        skyTop = 0xFF2B1B3A,
        skyBottom = 0xFFD9704A,
        aura = Aura.Glow,
        auraColor = 0xFFFFB066,
        particles = 0xFFFFB45E,
        crestFlickers = true,
        scene = listOf(
            Fill("M230 150 A40 40 0 1 0 310 150 A40 40 0 1 0 230 150Z", 0xFFFFC27A),
            Fill("M0 206 L40 176 L84 202 L136 168 L196 204 L252 176 L304 204 L350 182 V318 H0Z", 0xFF7C3B45),
            Fill("M14 246 L36 150 L58 246Z M-14 252 L10 170 L34 252Z M290 250 L316 146 L342 250Z M322 254 L344 178 L368 254Z", 0xFF3B2136),
            Fill("M0 244 Q170 228 350 246 V318 H0Z", 0xFF2C1A2B),
            Line("M46 292 L86 280 M50 280 L84 293", 0xFF7A4B33, 7f),
            Fill("M66 284 Q46 266 60 250 Q62 260 68 256 Q64 240 76 230 Q78 246 84 252 Q90 270 66 284Z", 0xFFFF8A3C),
            Fill("M67 283 Q58 272 66 262 Q74 270 72 280Z", 0xFFFFD98A),
        ),
        crest = listOf(
            Fill("M-15 0 Q-19 -14 -9 -22 Q-8 -12 -2 -15 Q-5 -28 5 -36 Q6 -22 13 -19 Q18 -11 14 0Z", 0xFFFF8A3C),
            Fill("M-6 0 Q-8 -9 1 -18 Q9 -9 6 0Z", 0xFFFFD98A),
        ),
    ),
    GolemForm.Magma to GolemArt(
        build = bigBuild,
        base = 0xFF40303A,
        light = 0xFF5D4655,
        dark = 0xFF2B1F27,
        limb = 0xFF37292F,
        glow = 0xFFFF9A35,
        eye = 0xFFFFE08A,
        skyTop = 0xFF1D0D1A,
        skyBottom = 0xFFA3351C,
        aura = Aura.Flame,
        auraColor = 0xFFFF4A1F,
        particles = 0xFFFFC266,
        crestFlickers = true,
        scene = listOf(
            Fill("M-10 240 L58 104 L78 116 L96 100 L172 240Z", 0xFF321519),
            Fill("M58 104 L78 116 L96 100 L104 116 L92 134 L98 166 L84 200 L78 152 L66 134Z", 0xFFFF7A26),
            Fill("M50 80 A20 20 0 1 0 90 80 A20 20 0 1 0 50 80ZM67 62 A25 25 0 1 0 117 62 A25 25 0 1 0 67 62ZM42 46 A22 22 0 1 0 86 46 A22 22 0 1 0 42 46ZM78 28 A24 24 0 1 0 126 28 A24 24 0 1 0 78 28Z", 0xFF4A2A30),
            Fill("M214 240 L282 150 L312 176 L360 128 V240Z", 0xFF28111A),
            Fill("M0 246 L48 232 L112 248 L176 236 L250 250 L350 234 V318 H0Z", 0xFF1C0E14),
            Fill("M0 294 Q70 276 130 296 T260 294 T350 288 V318 H0Z", 0xFFFF6A1F),
            Fill("M0 306 Q80 292 160 308 T350 302 V318 H0Z", 0xFFFFC04A),
        ),
        crest = listOf(
            Fill("M-22 0 Q-28 -20 -14 -32 Q-12 -18 -3 -22 Q-7 -40 7 -52 Q9 -32 19 -28 Q27 -16 21 0Z", 0xFFFFB13D),
        ),
    ),
    GolemForm.Storm to GolemArt(
        build = bigBuild,
        base = 0xFF3E4C66,
        light = 0xFF5E7093,
        dark = 0xFF28334A,
        limb = 0xFF344058,
        glow = 0xFFFFE45C,
        eye = 0xFFFFF3A8,
        skyTop = 0xFF141B2E,
        skyBottom = 0xFF56688A,
        aura = Aura.Bolts,
        auraColor = 0xFFFFE45C,
        particles = 0xFFC9D8F2,
        particlesFall = true,
        scene = listOf(
            Fill("M0 200 L38 150 L74 188 L104 160 L150 204 H350 V318 H0Z", 0xFF2C3A55),
            Fill("M-20 40 A80 28 0 1 0 140 40 A80 28 0 1 0 -20 40ZM60 26 A90 30 0 1 0 240 26 A90 30 0 1 0 60 26ZM170 44 A100 30 0 1 0 370 44 A100 30 0 1 0 170 44ZM280 24 A60 28 0 1 0 400 24 A60 28 0 1 0 280 24Z", 0xFF263049),
            Fill("M-40 62 A60 20 0 1 0 80 62 A60 20 0 1 0 -40 62ZM130 56 A80 20 0 1 0 290 56 A80 20 0 1 0 130 56ZM260 70 A60 18 0 1 0 380 70 A60 18 0 1 0 260 70Z", 0xFF34415F),
            Line("M296 74 L276 118 H296 L272 166", 0xFFFFF3A8, 4f),
            Fill("M0 226 Q40 214 80 226 T160 226 T240 226 T350 224 V318 H0Z", 0xFF33507A),
            Line("M10 244 Q30 236 50 244 M262 240 Q284 232 306 240", 0xFF7FA0CC, 3f),
            Fill("M36 318 L52 266 L110 254 L240 254 L300 268 L322 318Z", 0xFF1E2638),
        ),
        crest = listOf(
            Fill("M4 -48 L-14 -18 H-2 L-8 2 L14 -26 H2 L12 -48Z", 0xFFFFE45C),
        ),
    ),
    GolemForm.Crystal to GolemArt(
        build = bigBuild,
        base = 0xFF6A3F8E,
        light = 0xFF9C6BC4,
        dark = 0xFF472763,
        limb = 0xFF583478,
        glow = 0xFFFF9BE8,
        eye = 0xFFFFE3FA,
        skyTop = 0xFF1A1030,
        skyBottom = 0xFF4B2A6E,
        aura = Aura.Glow,
        auraColor = 0xFFF0A5FF,
        particles = 0xFFFFC9F4,
        scene = listOf(
            Fill("M0 0 H350 V60 L322 96 L300 52 L268 84 L240 34 L196 58 L160 30 L118 62 L84 36 L52 92 L26 50 L0 86Z", 0xFF2A1846),
            Fill("M8 262 L22 176 L42 164 L52 262Z M48 262 L70 206 L86 214 L84 262Z M292 262 L300 160 L320 146 L336 262Z M266 262 L272 214 L286 206 L298 262Z", 0xFFB26BE0),
            Fill("M22 176 L42 164 L36 262 H26Z M300 160 L320 146 L314 262 H304Z M70 206 L86 214 L72 262Z", 0xFFE3A8FF),
            Fill("M0 254 L70 246 L180 258 L280 246 L350 256 V318 H0Z", 0xFF2F1B4C),
            Fill("M60 300 L70 282 L80 300Z M280 304 L292 280 L304 304Z", 0xFFD58CF5),
        ),
        crest = listOf(
            Fill("M-10 2 L-16 -26 L-6 -38 L2 2Z M-2 2 L2 -50 L12 -40 L10 2Z M8 2 L18 -28 L24 -20 L16 2Z", 0xFFE3A8FF),
            Fill("M-10 2 L-6 -38 L2 2Z M-2 2 L2 -50 L6 2Z", 0x66FFFFFF),
        ),
    ),
    GolemForm.Frost to GolemArt(
        build = bigBuild,
        base = 0xFF6FA6CC,
        light = 0xFFC4E4F5,
        dark = 0xFF4377A0,
        limb = 0xFF5A90B8,
        glow = 0xFFEAFBFF,
        eye = 0xFFFFFFFF,
        skyTop = 0xFF5C86B4,
        skyBottom = 0xFFDCEFF8,
        aura = Aura.Glow,
        auraColor = 0xFFFFFFFF,
        particles = 0xFFFFFFFF,
        particlesFall = true,
        scene = listOf(
            Fill("M-20 234 L70 90 L150 234Z M120 234 L216 118 L300 234Z M240 234 L322 100 L400 234Z", 0xFF7D9FC4),
            Fill("M70 90 L98 140 L84 134 L72 150 L58 132 L44 134Z M216 118 L240 152 L226 148 L214 160 L202 146 L190 150Z M322 100 L344 142 L330 136 L318 150 L306 134 L300 138Z", 0xFFFFFFFF),
            Fill("M0 226 Q90 206 180 226 T350 220 V318 H0Z", 0xFFC9E0EE),
            Fill("M18 246 L34 196 L50 246Z M294 250 L312 190 L330 250Z", 0xFF4D7F8F),
            Fill("M24 226 L34 196 L44 226 L34 220Z M302 226 L312 190 L322 226 L312 218Z", 0xFFF4FBFF),
            Fill("M0 258 Q170 238 350 256 V318 H0Z", 0xFFEEF7FC),
        ),
        crest = listOf(
            Fill("M-18 2 L-22 -22 L-8 -6 L-6 -34 L2 -10 L8 -44 L14 -10 L24 -26 L20 2Z", 0xFFEAFBFF),
        ),
    ),
    GolemForm.Tide to GolemArt(
        build = bigBuild,
        base = 0xFF1F7F8C,
        light = 0xFF4DB8BE,
        dark = 0xFF11545F,
        limb = 0xFF196A76,
        glow = 0xFF9BFFE9,
        eye = 0xFFDFFFF8,
        skyTop = 0xFF2FA3C4,
        skyBottom = 0xFF07304F,
        aura = Aura.Rings,
        auraColor = 0xFF9BFFE9,
        particles = 0xFFD6FBFF,
        scene = listOf(
            Fill("M60 0 L20 318 H70 L100 0Z M170 0 L150 318 H210 L204 0Z M280 0 L300 318 H350 L316 0Z", 0x1AFFFFFF),
            Fill("M0 230 Q60 190 120 224 T250 214 T350 226 V318 H0Z", 0xFF0C3D5C),
            Line("M28 262 Q14 232 30 206 Q42 184 30 160 M44 262 Q58 236 46 210 M312 262 Q328 234 314 206 Q302 184 316 156", 0xFF2E8F6E, 8f),
            Line("M280 262 V232 M280 246 L266 232 M280 240 L294 226", 0xFFFF7F7A, 8f),
            Fill("M0 260 Q170 242 350 260 V318 H0Z", 0xFFC9B27A),
            Fill("M44 286 A16 6 0 1 0 76 286 A16 6 0 1 0 44 286ZM270 294 A20 7 0 1 0 310 294 A20 7 0 1 0 270 294Z", 0xFFA8925F),
            Fill("M60 92 Q76 78 94 92 L104 82 V102 L94 92 Q76 106 60 92Z", 0xFFFFC25C),
            Fill("M262 74 Q276 62 292 74 L302 66 V84 L292 76 Q276 88 262 74Z", 0xFFFF9A8A),
        ),
        crest = listOf(
            Fill("M-20 2 Q-18 -30 14 -44 Q6 -30 16 -22 Q8 -18 20 2Z", 0xFF4DE0D0),
        ),
    ),
    GolemForm.Sand to GolemArt(
        build = bigBuild,
        base = 0xFFC08A4A,
        light = 0xFFE8BE7E,
        dark = 0xFF8A5D2C,
        limb = 0xFFA8763C,
        glow = 0xFF4FE3D0,
        eye = 0xFFC8FFF6,
        skyTop = 0xFFF2A65A,
        skyBottom = 0xFFFBE3B0,
        aura = Aura.Rings,
        auraColor = 0xFFFFF0C4,
        particles = 0xFFFFE9B8,
        scene = listOf(
            Fill("M40 70 A30 30 0 1 0 100 70 A30 30 0 1 0 40 70Z", 0xFFFFF6DA),
            Fill("M196 224 L268 122 L340 224Z", 0xFFD99A55),
            Fill("M268 122 L340 224 H286Z", 0xFFB87A3E),
            Fill("M0 224 Q70 186 150 218 T350 206 V318 H0Z", 0xFFE5B36B),
            Fill("M22 240 V166 H36 V240Z M50 240 V186 H64 V240Z M16 166 H70 V156 H16Z", 0xFFB9814A),
            Fill("M0 252 Q120 226 220 252 T350 244 V318 H0Z", 0xFFD49C55),
            Line("M20 282 Q60 272 100 282 M246 288 Q286 278 326 288", 0xFFB9814A, 3f),
        ),
        crest = listOf(
            Fill("M-24 0 L-28 -18 L-14 -10 L0 -40 L14 -10 L28 -18 L24 0Z", 0xFFFFD36B),
            Fill("M-6 -14 A6 6 0 1 0 6 -14 A6 6 0 1 0 -6 -14Z", 0xFF4FE3D0),
        ),
    ),
    GolemForm.Aurora to GolemArt(
        build = floatingBuild,
        base = 0xFF1D5A5E,
        light = 0xFF4FA79A,
        dark = 0xFF103A44,
        limb = 0xFF174A52,
        glow = 0xFF8DFFC4,
        eye = 0xFFE6FFF2,
        outline = 0xFF5FD6B4,
        skyTop = 0xFF071426,
        skyBottom = 0xFF12384A,
        aura = Aura.Glow,
        auraColor = 0xFF8DFFC4,
        particles = 0xFFC2FFE0,
        scene = listOf(
            Fill("M28.8 34 A1.2 1.2 0 1 0 31.2 34 A1.2 1.2 0 1 0 28.8 34Z M90.4 22 A1.6 1.6 0 1 0 93.6 22 A1.6 1.6 0 1 0 90.4 22Z M316 112 A2 2 0 1 0 320 112 A2 2 0 1 0 316 112Z M22.8 180 A1.2 1.2 0 1 0 25.2 180 A1.2 1.2 0 1 0 22.8 180Z M328.4 28 A1.6 1.6 0 1 0 331.6 28 A1.6 1.6 0 1 0 328.4 28Z M52 128 A2 2 0 1 0 56 128 A2 2 0 1 0 52 128Z M246.8 24 A1.2 1.2 0 1 0 249.2 24 A1.2 1.2 0 1 0 246.8 24Z M324.4 222 A1.6 1.6 0 1 0 327.6 222 A1.6 1.6 0 1 0 324.4 222Z M198 14 A2 2 0 1 0 202 14 A2 2 0 1 0 198 14Z M138.8 40 A1.2 1.2 0 1 0 141.2 40 A1.2 1.2 0 1 0 138.8 40Z M288.4 20 A1.6 1.6 0 1 0 291.6 20 A1.6 1.6 0 1 0 288.4 20Z M14 90 A2 2 0 1 0 18 90 A2 2 0 1 0 14 90Z", 0xFFFFFFFF),
            Fill("M-10 120 Q60 40 130 92 T270 60 T370 86 V34 Q300 10 236 26 T100 40 T-10 60Z", 0x555CF0A8),
            Fill("M-10 160 Q90 90 170 130 T370 112 V78 Q280 100 200 88 T-10 124Z", 0x44B06BFF),
            Fill("M-10 250 L50 186 L96 226 L142 196 L200 236 L262 180 L306 222 L360 190 V318 H-10Z", 0xFF0E2C3E),
            Fill("M50 186 L68 202 L52 212 L38 200Z M262 180 L280 198 L262 208 L248 194Z", 0xFFCFEFF2),
            Fill("M-10 270 Q175 246 360 270 V318 H-10Z", 0xFFCDE9EE),
            Fill("M-10 290 Q175 268 360 292 V318 H-10Z", 0xFF9CC7D4),
        ),
        crest = listOf(
            Line("M-10 0 Q-24 -14 -20 -34 M-20 -18 L-34 -26 M10 0 Q24 -14 20 -34 M20 -18 L34 -26", 0xFFC2FFE0, 5f),
        ),
    ),
    GolemForm.Eclipse to GolemArt(
        build = floatingBuild,
        base = 0xFF241A2E,
        light = 0xFF4A3658,
        dark = 0xFF140E1C,
        limb = 0xFF1C1426,
        glow = 0xFFFF7A4A,
        eye = 0xFFFFD9A0,
        outline = 0xFFC4553A,
        skyTop = 0xFF0B0612,
        skyBottom = 0xFF5A1E2C,
        aura = Aura.Rays,
        auraColor = 0xFFFF9A5C,
        particles = 0xFFFFB08A,
        scene = listOf(
            Fill("M28.8 34 A1.2 1.2 0 1 0 31.2 34 A1.2 1.2 0 1 0 28.8 34Z M90.4 22 A1.6 1.6 0 1 0 93.6 22 A1.6 1.6 0 1 0 90.4 22Z M316 112 A2 2 0 1 0 320 112 A2 2 0 1 0 316 112Z M22.8 180 A1.2 1.2 0 1 0 25.2 180 A1.2 1.2 0 1 0 22.8 180Z M328.4 28 A1.6 1.6 0 1 0 331.6 28 A1.6 1.6 0 1 0 328.4 28Z M52 128 A2 2 0 1 0 56 128 A2 2 0 1 0 52 128Z M246.8 24 A1.2 1.2 0 1 0 249.2 24 A1.2 1.2 0 1 0 246.8 24Z M324.4 222 A1.6 1.6 0 1 0 327.6 222 A1.6 1.6 0 1 0 324.4 222Z M198 14 A2 2 0 1 0 202 14 A2 2 0 1 0 198 14Z M138.8 40 A1.2 1.2 0 1 0 141.2 40 A1.2 1.2 0 1 0 138.8 40Z M288.4 20 A1.6 1.6 0 1 0 291.6 20 A1.6 1.6 0 1 0 288.4 20Z M14 90 A2 2 0 1 0 18 90 A2 2 0 1 0 14 90Z", 0xFFFFD9C0),
            Fill("M222 72 A46 46 0 1 0 314 72 A46 46 0 1 0 222 72Z", 0xFFFFB35C),
            Fill("M228 72 A40 40 0 1 0 308 72 A40 40 0 1 0 228 72Z", 0xFF120A18),
            Fill("M-10 236 L30 170 L58 214 L88 188 L130 240Z M230 240 L276 186 L300 214 L330 160 L362 240Z", 0xFF1E0F1C),
            Fill("M-10 262 Q175 238 360 262 V318 H-10Z", 0xFF2C1420),
            Line("M20 290 L60 280 L90 292 M250 294 L290 282 L330 292", 0xFFC4553A, 3f),
            Fill("M40 252 L52 226 L70 248Z M280 250 L300 222 L312 252Z", 0xFF3A1C2A),
        ),
        crest = listOf(
            Line("M-24 -4 A26 26 0 1 1 24 -4", 0xFFFFB35C, 5f),
            Fill("M-4 0 L0 -22 L4 0Z", 0xFFFF7A4A),
        ),
    ),
    GolemForm.Star to GolemArt(
        build = floatingBuild,
        base = 0xFF3D50C4,
        light = 0xFF7F92FF,
        dark = 0xFF2C3498,
        limb = 0xFF4458CC,
        glow = 0xFFDFE6FF,
        eye = 0xFFFFFFFF,
        outline = 0xFF5F74EA,
        skyTop = 0xFF070A24,
        skyBottom = 0xFF1D1150,
        aura = Aura.Rays,
        auraColor = 0xFFC9D4FF,
        particles = 0xFFFFF3C2,
        scene = listOf(
            Fill("M-70 90 A130 60 0 1 0 190 90 A130 60 0 1 0 -70 90Z", 0x33C05BD8),
            Fill("M-20 90 A80 34 0 1 0 140 90 A80 34 0 1 0 -20 90Z", 0x33C05BD8),
            Fill("M210 190 A100 70 0 1 0 410 190 A100 70 0 1 0 210 190Z", 0x33C05BD8),
            Fill("M28.8 34 A1.2 1.2 0 1 0 31.2 34 A1.2 1.2 0 1 0 28.8 34Z M90.4 22 A1.6 1.6 0 1 0 93.6 22 A1.6 1.6 0 1 0 90.4 22Z M316 112 A2 2 0 1 0 320 112 A2 2 0 1 0 316 112Z M22.8 180 A1.2 1.2 0 1 0 25.2 180 A1.2 1.2 0 1 0 22.8 180Z M328.4 28 A1.6 1.6 0 1 0 331.6 28 A1.6 1.6 0 1 0 328.4 28Z M52 128 A2 2 0 1 0 56 128 A2 2 0 1 0 52 128Z M246.8 24 A1.2 1.2 0 1 0 249.2 24 A1.2 1.2 0 1 0 246.8 24Z M324.4 222 A1.6 1.6 0 1 0 327.6 222 A1.6 1.6 0 1 0 324.4 222Z M198 14 A2 2 0 1 0 202 14 A2 2 0 1 0 198 14Z M138.8 40 A1.2 1.2 0 1 0 141.2 40 A1.2 1.2 0 1 0 138.8 40Z M288.4 20 A1.6 1.6 0 1 0 291.6 20 A1.6 1.6 0 1 0 288.4 20Z M14 90 A2 2 0 1 0 18 90 A2 2 0 1 0 14 90Z", 0xFFFFFFFF),
            Fill("M274 60 A22 22 0 1 0 318 60 A22 22 0 1 0 274 60Z", 0xFFE9A86A),
            Line("M260 71 Q296 72 332 48", 0xFFF3D3A8, 4f),
            Fill("M-10 318 V290 Q175 250 360 290 V318Z", 0xFFB7BCD6),
            Fill("M-10 318 V300 Q175 266 360 300 V318Z", 0xFF8D93B8),
            Fill("M60 294 A20 5 0 1 0 100 294 A20 5 0 1 0 60 294ZM244 298 A26 6 0 1 0 296 298 A26 6 0 1 0 244 298Z", 0xFF747AA3),
        ),
        crest = listOf(
            Fill("M0 -40 L4 -28 L16 -24 L4 -20 L0 -8 L-4 -20 L-16 -24 L-4 -28Z", 0xFFFFF3C2),
        ),
        behind = listOf(
            Line("M63 188 A113 26 -8 0 1 287 156", 0xFFFFE9A8, 4f),
        ),
        inFront = listOf(
            Line("M63 188 A113 26 -8 0 0 287 156", 0xFFFFE9A8, 4f),
        ),
    ),
)
