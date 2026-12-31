@file:Suppress("MaxLineLength")

package at.casperzielinski.macrotracker.ui.streak

import at.casperzielinski.macrotracker.domain.DinoStage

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

/** Farbrolle eines Körperteils, die Farbe kommt aus der [DinoArt]. */
internal enum class Tone { Base, Belly, Dark, Far, Stripe, Shade, Spike, Claw, Tooth, Mouth, Tongue }

internal data class Part(val path: String, val tone: Tone)

internal enum class Aura { Glow, Bolts, Rays }

internal enum class Gait { Stand, Walk, Run }

/** Der Körper ist bei allen Stufen gleich ([Rex]), nur im Ei sieht er anders aus ([Hatchling]). */
internal class DinoArt(
    val base: Long,
    val belly: Long,
    val dark: Long,
    val far: Long,
    val stripe: Long,
    val spike: Long,
    /** Farbe für Text und Balken im Modal. */
    val accent: Long,
    val isInEgg: Boolean = false,
    /** Größe im Bild. Junge Dinos haben dazu einen größeren Kopf. */
    val scale: Float = 1f,
    val headScale: Float = 1f,
    val gait: Gait = Gait.Stand,
    /** Schmale gelbe Augen, und er brüllt. */
    val isGrown: Boolean = false,
    val hasScars: Boolean = false,
    val hasSpikes: Boolean = false,
    val skyTop: Long,
    val skyBottom: Long,
    val aura: Aura,
    val auraColor: Long,
    val particles: Long,
    val particlesFall: Boolean = false,
    val scene: List<Shape>,
    val pulsing: List<Shape> = emptyList(),
    val inFront: List<Shape> = emptyList(),
)

/** Seitenansicht nach rechts, die Füße stehen auf y = 282. */
internal object Rex {
    val legFar = listOf(
        Part("M176 148 Q206 134 226 158 Q236 184 220 204 L206 226 L216 258 L244 266 Q250 274 242 280 H196 L186 230 Q182 214 192 200 Q166 180 176 148Z", Tone.Far),
        Part("M242 280 l8 -6 l2 8Z M228 280 l8 -6 l2 8Z", Tone.Claw),
    )
    val tail = listOf(
        Part("M4 128 Q44 148 90 128 Q120 108 150 104 L150 196 Q104 190 70 164 Q34 158 4 128Z", Tone.Base),
        Part("M44 143 L58 150 L62 139Z M70 136 L82 152 L92 127Z M100 121 L112 144 L126 110Z", Tone.Stripe),
    )
    val torso = listOf(
        Part("M112 116 Q150 94 184 92 Q206 84 214 62 L262 100 Q252 128 246 150 Q238 186 204 198 Q160 210 126 192 Q100 176 112 116Z", Tone.Base),
        Part("M250 112 Q252 128 246 150 Q238 186 204 198 Q170 208 140 199 Q188 192 208 164 Q222 140 224 112Z", Tone.Belly),
        Part("M136 106 L146 134 L162 97Z M172 94 L180 120 L194 89Z M204 78 L208 100 L220 72Z", Tone.Stripe),
        Part("M236 178 l-3 10 l8 -5Z M243 178 l3 10 l4 -9Z", Tone.Claw),
    )
    val mouth = listOf(
        Part("M236 78 L322 74 L306 108 Q270 116 238 104Z", Tone.Mouth),
        Part("M252 104 Q276 90 298 100 Q288 112 262 112Z", Tone.Tongue),
    )
    val jaw = listOf(
        Part("M226 88 Q246 98 262 104 L306 104 Q320 106 316 116 Q306 128 268 128 Q236 128 220 108Z", Tone.Belly),
        Part("M274 105 l4 -9 l5 9Z M288 105 l4 -9 l5 9Z M301 105 l4 -8 l5 9Z", Tone.Tooth),
    )
    val skull = listOf(
        Part("M204 72 Q208 40 240 30 Q262 24 284 34 Q316 40 330 58 Q338 72 328 82 Q300 88 268 88 Q250 90 240 102 Q212 100 204 72Z", Tone.Base),
        Part("M328 82 Q300 88 268 88 Q262 89 256 91 L262 78 Q296 80 332 70 Q333 77 328 82Z", Tone.Dark),
        Part("M272 87 l5 12 l6 -13Z M288 86 l5 12 l6 -13Z M304 85 l5 11 l5 -13Z M318 83 l4 9 l5 -11Z", Tone.Tooth),
        Part("M315 54 A3 3 0 1 0 321 54 A3 3 0 1 0 315 54Z", Tone.Dark),
    )
    val legNear = listOf(
        Part("M112 150 Q146 122 180 152 Q196 182 178 204 L162 228 L174 260 L204 268 Q210 276 202 282 H152 L138 234 Q134 214 144 202 Q108 184 112 150Z", Tone.Base),
        Part("M112 150 Q122 138 136 136 Q122 170 152 196 L144 202 Q108 184 112 150Z", Tone.Shade),
        Part("M202 282 l9 -7 l2 9Z M186 282 l9 -7 l2 9Z M170 282 l9 -7 l2 9Z", Tone.Claw),
    )
    val spikes = listOf(
        Part("M112 122 L118 90 L132 106 L142 80 L156 100 L170 72 L182 94 L196 64 L204 84 L206 44 L222 52 L226 22 L242 34 L236 80 L180 110Z", Tone.Spike),
    )
    const val ARM = "M226 150 Q244 152 250 164 L240 178"
    const val BROW = "M248 46 Q262 38 276 46"
    const val SCARS_NECK = "M206 48 L214 70"
    const val SCARS_BODY = "M196 124 L212 148 M206 120 L220 142"
    val youngEye = listOf(
        Fill("M251 56 A11 11 0 1 0 273 56 A11 11 0 1 0 251 56Z", 0xFFFFFFFF),
        Fill("M258 57 A7 7 0 1 0 272 57 A7 7 0 1 0 258 57Z", 0xFF23303A),
        Fill("M265.5 54 A2.5 2.5 0 1 0 270.5 54 A2.5 2.5 0 1 0 265.5 54Z", 0xFFFFFFFF),
    )
    val grownEye = listOf(
        Fill("M250 50 L282 56 Q276 68 262 66 Q252 62 250 50Z", 0xFFFFD23F),
        Fill("M266 53 L270 54 L267 66 L263 66Z", 0xFF1A0D0A),
        Fill("M242 44 L286 54 L280 42 L262 34Z", 0xFF2C1518),
    )
}

/** Das Baby im Ei, von vorne. */
internal object Hatchling {
    val body = listOf(
        Fill("M124 200 Q120 150 175 146 Q230 150 226 200 Q224 250 175 252 Q126 250 124 200Z", 0xFF6CC27A),
        Fill("M144 206 Q146 176 175 174 Q204 176 206 206 Q204 246 175 248 Q146 246 144 206Z", 0xFFD5F0B8),
    )
    val head = listOf(
        Fill("M116 124 Q114 76 175 72 Q236 76 234 124 Q234 168 175 170 Q116 168 116 124Z", 0xFF7BD089),
        Fill("M132 144 Q134 122 175 122 Q216 122 218 144 Q216 172 175 172 Q134 172 132 144Z", 0xFFA4E2A4),
        Fill("M147 132 A3 3 0 1 0 153 132 A3 3 0 1 0 147 132ZM197 132 A3 3 0 1 0 203 132 A3 3 0 1 0 197 132Z", 0xFF3F7D4C),
        Line("M146 150 Q175 168 204 150", 0xFF35693F, 4f),
        Fill("M158 155 L162 163 L167 158Z M192 155 L188 163 L183 158Z", 0xFFFFFFFF),
        Fill("M116 130 A8 5 0 1 0 132 130 A8 5 0 1 0 116 130ZM218 130 A8 5 0 1 0 234 130 A8 5 0 1 0 218 130Z", 0xCCFFB0A0),
    )
    val eyes = listOf(
        Fill("M127 108 A15 15 0 1 0 157 108 A15 15 0 1 0 127 108ZM193 108 A15 15 0 1 0 223 108 A15 15 0 1 0 193 108Z", 0xFFFFFFFF),
        Fill("M134 110 A10 10 0 1 0 154 110 A10 10 0 1 0 134 110ZM196 110 A10 10 0 1 0 216 110 A10 10 0 1 0 196 110Z", 0xFF26352A),
        Fill("M144.5 105 A3.5 3.5 0 1 0 151.5 105 A3.5 3.5 0 1 0 144.5 105ZM206.5 105 A3.5 3.5 0 1 0 213.5 105 A3.5 3.5 0 1 0 206.5 105Z", 0xFFFFFFFF),
    )
    val cap = listOf(
        Fill("M134 88 Q144 48 178 46 Q212 50 218 88 L204 78 L192 92 L178 78 L162 92 L150 78Z", 0xFFFFF7E6),
        Fill("M159 64 A5 5 0 1 0 169 64 A5 5 0 1 0 159 64ZM184 68 A6 6 0 1 0 196 68 A6 6 0 1 0 184 68Z", 0xFFE6C9A0),
    )
    val shell = listOf(
        Fill("M104 206 L122 222 L140 204 L158 222 L176 204 L194 222 L212 204 L230 222 L246 206 Q252 284 175 288 Q98 284 104 206Z", 0xFFFFF7E6),
        Fill("M212 230 L230 222 L246 206 Q252 284 175 288 Q222 272 212 230Z", 0xFFEAD9BD),
        Fill("M128 248 A8 8 0 1 0 144 248 A8 8 0 1 0 128 248ZM178 262 A6 6 0 1 0 190 262 A6 6 0 1 0 178 262ZM163 236 A5 5 0 1 0 173 236 A5 5 0 1 0 163 236Z", 0xFFE6C9A0),
        Line("M136 208 Q132 196 144 194 Q154 196 152 210 M198 210 Q196 196 206 194 Q218 196 214 208", 0xFF6CC27A, 12f),
    )
}

internal const val BOLTS = "M40 70 L22 112 H40 L14 164 M108 50 L92 84 H108 L92 122 M320 150 L304 182 H322 L306 216"
internal const val RAYS = "M175 160 L160 -90 H190Z M175 160 L160 410 H190Z M175 160 L-75 145 V175Z M175 160 L425 145 V175Z M175 160 L-14 -6 L10 -30Z M175 160 L364 326 L340 350Z M175 160 L364 -6 L340 -30Z M175 160 L-14 326 L10 350Z"
internal const val SPEED_LINES = "M10 176 H48 M2 204 H56 M20 232 H64"

internal val DinoStage.art: DinoArt
    get() = arts.getValue(this)

private val arts: Map<DinoStage, DinoArt> = mapOf(
    DinoStage.Hatchling to DinoArt(
        base = 0xFF7BD089,
        belly = 0xFFD5F0B8,
        dark = 0xFF3F8550,
        far = 0xFF5AAE69,
        stripe = 0xFF3F8550,
        spike = 0xFF3F8550,
        accent = 0xFF9BE3A0,
        isInEgg = true,
        skyTop = 0xFFFFD9A0,
        skyBottom = 0xFFD7EFB8,
        aura = Aura.Glow,
        auraColor = 0xFFFFF3B0,
        particles = 0xFFFFFBD0,
        scene = listOf(
            Fill("M44 64 A26 26 0 1 0 96 64 A26 26 0 1 0 44 64Z", 0xFFFFF4CC),
            Fill("M0 176 Q70 128 150 170 T350 150 V318 H0Z", 0xFFA9D39A),
            Fill("M32.8 236 Q25.4 183.5 42.2 135.2 L52.7 137.3 Q40.1 183.5 47.5 236 Z", 0xFF8A6242),
            Fill("M46.4 135.2 Q12.8 105.8 -14.5 139.4 Q10.7 124.7 46.4 139.4 Z M46.4 135.2 Q77.9 103.7 107.3 137.3 Q80 124.7 46.4 139.4 Z M46.4 135.2 Q23.3 135.2 2.3 170.9 Q25.4 147.8 48.5 141.5 Z M46.4 135.2 Q69.5 137.3 90.5 170.9 Q67.4 147.8 44.3 141.5 Z M46.4 135.2 Q38 97.4 63.2 84.8 Q50.6 107.9 50.6 137.3 Z", 0xFF4F9A5C),
            Fill("M313.5 232 Q307.2 187 321.6 145.6 L330.6 147.4 Q319.8 187 326.1 232 Z", 0xFF8A6242),
            Fill("M325.2 145.6 Q296.4 120.4 273 149.2 Q294.6 136.6 325.2 149.2 Z M325.2 145.6 Q352.2 118.6 377.4 147.4 Q354 136.6 325.2 149.2 Z M325.2 145.6 Q305.4 145.6 287.4 176.2 Q307.2 156.4 327 151 Z M325.2 145.6 Q345 147.4 363 176.2 Q343.2 156.4 323.4 151 Z M325.2 145.6 Q318 113.2 339.6 102.4 Q328.8 122.2 328.8 147.4 Z", 0xFF4F9A5C),
            Fill("M0 226 Q170 196 350 224 V318 H0Z", 0xFF6FB268),
            Line("M92 250 Q85 226.2 64 219.2 M92 250 Q89.2 222 79.4 203.8 M92 250 Q94.8 222 104.6 203.8 M92 250 Q99 226.2 120 219.2", 0xFF3F8550, 4.9f),
            Line("M272 252 Q264.5 226.5 242 219 M272 252 Q269 222 258.5 202.5 M272 252 Q275 222 285.5 202.5 M272 252 Q279.5 226.5 302 219", 0xFF3F8550, 5.2f),
            Fill("M0 270 Q170 246 350 268 V318 H0Z", 0xFF549A53),
            Fill("M83 284 A92 16 0 1 0 267 284 A92 16 0 1 0 83 284Z", 0xFF8D6A3F),
            Line("M88 282 Q120 262 175 264 T262 282 M96 292 Q150 276 254 292 M110 272 L140 296 M240 272 L206 298", 0xFFB98F58, 6f),
        ),
    ),
    DinoStage.Nestling to DinoArt(
        base = 0xFF7BD089,
        belly = 0xFFDDF4C4,
        dark = 0xFF3F8550,
        far = 0xFF58AB67,
        stripe = 0xFF4A9A5C,
        spike = 0xFF3F8550,
        accent = 0xFFB5EC8C,
        scale = 0.56f,
        headScale = 1.32f,
        gait = Gait.Walk,
        skyTop = 0xFF8FD3E8,
        skyBottom = 0xFFE9F7D2,
        aura = Aura.Glow,
        auraColor = 0xFFFFFBD8,
        particles = 0xFFFFFFFF,
        scene = listOf(
            Fill("M260 58 A24 24 0 1 0 308 58 A24 24 0 1 0 260 58Z", 0xFFFFF4CC),
            Fill("M46 60 A34 13 0 1 0 114 60 A34 13 0 1 0 46 60ZM80 52 A28 14 0 1 0 136 52 A28 14 0 1 0 80 52ZM196 96 A30 10 0 1 0 256 96 A30 10 0 1 0 196 96Z", 0xCCFFFFFF),
            Fill("M0 182 Q90 142 180 178 T350 166 V318 H0Z", 0xFFA6D88F),
            Fill("M310 226 Q301.6 166 320.8 110.8 L332.8 113.2 Q318.4 166 326.8 226 Z", 0xFF8A6242),
            Fill("M325.6 110.8 Q287.2 77.2 256 115.6 Q284.8 98.8 325.6 115.6 Z M325.6 110.8 Q361.6 74.8 395.2 113.2 Q364 98.8 325.6 115.6 Z M325.6 110.8 Q299.2 110.8 275.2 151.6 Q301.6 125.2 328 118 Z M325.6 110.8 Q352 113.2 376 151.6 Q349.6 125.2 323.2 118 Z M325.6 110.8 Q316 67.6 344.8 53.2 Q330.4 79.6 330.4 113.2 Z", 0xFF5AA865),
            Fill("M0 226 Q170 200 350 224 V318 H0Z", 0xFF7CC36B),
            Line("M44 262 Q32.5 222.9 -2 211.4 M44 262 Q39.4 216 23.3 186.1 M44 262 Q48.6 216 64.7 186.1 M44 262 Q55.5 222.9 90 211.4", 0xFF4A9A55, 8f),
            Line("M92 248 Q84 220.8 60 212.8 M92 248 Q88.8 216 77.6 195.2 M92 248 Q95.2 216 106.4 195.2 M92 248 Q100 220.8 124 212.8", 0xFF4A9A55, 5.6f),
            Line("M290 262 Q279 224.6 246 213.6 M290 262 Q285.6 218 270.2 189.4 M290 262 Q294.4 218 309.8 189.4 M290 262 Q301 224.6 334 213.6", 0xFF4A9A55, 7.7f),
            Fill("M0 268 Q170 254 350 268 V318 H0Z", 0xFF5FAE57),
        ),
        inFront = listOf(
            Line("M16 318 Q6 284 -24 274 M16 318 Q12 278 -2 252 M16 318 Q20 278 34 252 M16 318 Q26 284 56 274", 0xFF3F8A4C, 7f),
            Line("M336 318 Q325.5 282.3 294 271.8 M336 318 Q331.8 276 317.1 248.7 M336 318 Q340.2 276 354.9 248.7 M336 318 Q346.5 282.3 378 271.8", 0xFF3F8A4C, 7.4f),
            Fill("M70 296 A4 4 0 1 0 78 296 A4 4 0 1 0 70 296Z M128 304 A4 4 0 1 0 136 304 A4 4 0 1 0 128 304Z M222 300 A4 4 0 1 0 230 300 A4 4 0 1 0 222 300Z M276 294 A4 4 0 1 0 284 294 A4 4 0 1 0 276 294Z", 0xFFFFE27A),
            Fill("M96.5 306 A3.5 3.5 0 1 0 103.5 306 A3.5 3.5 0 1 0 96.5 306Z M252.5 308 A3.5 3.5 0 1 0 259.5 308 A3.5 3.5 0 1 0 252.5 308Z", 0xFFFF9FB2),
        ),
    ),
    DinoStage.Sprinter to DinoArt(
        base = 0xFF35A7A0,
        belly = 0xFFC9F0D2,
        dark = 0xFF1F6F7A,
        far = 0xFF23817F,
        stripe = 0xFF1F6F7A,
        spike = 0xFF1F6F7A,
        accent = 0xFF6FDCD2,
        scale = 0.74f,
        headScale = 1.12f,
        gait = Gait.Run,
        skyTop = 0xFF4FB6C9,
        skyBottom = 0xFFC8F0C4,
        aura = Aura.Glow,
        auraColor = 0xFFC8FF9A,
        particles = 0xFFF0FFD0,
        scene = listOf(
            Fill("M0 60 L60 40 L92 74 V230 H0Z M350 40 L286 58 L262 96 V230 H350Z", 0xFF5F9F86),
            Fill("M20 58 L58 42 V230 H20Z", 0xFFDFF7FA),
            Line("M30 60 V226 M44 54 V226", 0xFFA9DFE8, 4f),
            Fill("M0 218 Q120 190 220 212 T350 200 V318 H0Z", 0xFF4F9D62),
            Fill("M299.2 240 Q289.8 172.5 311.4 110.4 L324.9 113.1 Q308.7 172.5 318.1 240 Z", 0xFF6D4B33),
            Fill("M316.8 110.4 Q273.6 72.6 238.5 115.8 Q270.9 96.9 316.8 115.8 Z M316.8 110.4 Q357.3 69.9 395.1 113.1 Q360 96.9 316.8 115.8 Z M316.8 110.4 Q287.1 110.4 260.1 156.3 Q289.8 126.6 319.5 118.5 Z M316.8 110.4 Q346.5 113.1 373.5 156.3 Q343.8 126.6 314.1 118.5 Z M316.8 110.4 Q306 61.8 338.4 45.6 Q322.2 75.3 322.2 113.1 Z", 0xFF2F7D4A),
            Fill("M104 226 Q98.4 186 111.2 149.2 L119.2 150.8 Q109.6 186 115.2 226 Z", 0xFF6D4B33),
            Fill("M114.4 149.2 Q88.8 126.8 68 152.4 Q87.2 141.2 114.4 152.4 Z M114.4 149.2 Q138.4 125.2 160.8 150.8 Q140 141.2 114.4 152.4 Z M114.4 149.2 Q96.8 149.2 80.8 176.4 Q98.4 158.8 116 154 Z M114.4 149.2 Q132 150.8 148 176.4 Q130.4 158.8 112.8 154 Z M114.4 149.2 Q108 120.4 127.2 110.8 Q117.6 128.4 117.6 150.8 Z", 0xFF3B8C55),
            Fill("M0 262 Q170 246 350 262 V318 H0Z", 0xFF8A6F43),
            Fill("M0 284 Q170 270 350 286 V318 H0Z", 0xFF74592F),
        ),
        inFront = listOf(
            Line("M22 318 Q13 287.4 -14 278.4 M22 318 Q18.4 282 5.8 258.6 M22 318 Q25.6 282 38.2 258.6 M22 318 Q31 287.4 58 278.4", 0xFF2F7D4A, 6.3f),
            Line("M336 318 Q326.5 285.7 298 276.2 M336 318 Q332.2 280 318.9 255.3 M336 318 Q339.8 280 353.1 255.3 M336 318 Q345.5 285.7 374 276.2", 0xFF2F7D4A, 6.6f),
        ),
    ),
    DinoStage.Hunter to DinoArt(
        base = 0xFF6E9A3F,
        belly = 0xFFE9EBB4,
        dark = 0xFF3B5A1F,
        far = 0xFF547A2E,
        stripe = 0xFF3B5A1F,
        spike = 0xFF3B5A1F,
        accent = 0xFFC5E07A,
        scale = 0.8f,
        headScale = 1.06f,
        gait = Gait.Walk,
        skyTop = 0xFFF6C98A,
        skyBottom = 0xFFFBEFC8,
        aura = Aura.Glow,
        auraColor = 0xFFF4FFB8,
        particles = 0xFFFFF6C0,
        scene = listOf(
            Fill("M36 86 A30 30 0 1 0 96 86 A30 30 0 1 0 36 86Z", 0xFFFFF1C2),
            Fill("M0 170 L50 132 L104 166 L170 124 L236 168 L296 136 L350 164 V318 H0Z", 0xFFB9B58A),
            Fill("M0 200 Q170 180 350 198 V318 H0Z", 0xFF86A866),
            Fill("M24 142 L41.6 177.2 L33.6 175.6 L48 201.2 L28.8 199.6 L28.8 214 L19.2 214 L19.2 199.6 L0 201.2 L14.4 175.6 L6.4 177.2 Z M58 154 L71.2 180.4 L65.2 179.2 L76 198.4 L61.6 197.2 L61.6 208 L54.4 208 L54.4 197.2 L40 198.4 L50.8 179.2 L44.8 180.4 Z M306 135.5 L324.7 172.9 L316.2 171.2 L331.5 198.4 L311.1 196.7 L311.1 212 L300.9 212 L300.9 196.7 L280.5 198.4 L295.8 171.2 L287.3 172.9 Z M336 126 L358 170 L348 168 L366 200 L342 198 L342 216 L330 216 L330 198 L306 200 L324 168 L314 170 Z", 0xFF4F7A4C),
            Fill("M0 216 Q170 204 350 216 V262 H0Z", 0xFF5FB3C8),
            Line("M20 230 H70 M110 240 H150 M250 228 H300 M286 246 H332 M40 250 H78", 0xFFC9EEF4, 3f),
            Fill("M0 264 Q90 244 190 262 T350 256 V318 H0Z", 0xFFA98F58),
            Fill("M0 286 Q170 274 350 288 V318 H0Z", 0xFF8E7644),
        ),
        inFront = listOf(
            Line("M18 318 V280 M28 318 V270 M38 318 V284 M320 318 V276 M332 318 V268 M342 318 V282", 0xFF5E7F3C, 4f),
            Fill("M14 276 A4 9 0 1 0 22 276 A4 9 0 1 0 14 276ZM24 266 A4 9 0 1 0 32 266 A4 9 0 1 0 24 266ZM316 272 A4 9 0 1 0 324 272 A4 9 0 1 0 316 272ZM328 264 A4 9 0 1 0 336 264 A4 9 0 1 0 328 264Z", 0xFF7A4F2C),
        ),
    ),
    DinoStage.Brawler to DinoArt(
        base = 0xFFC2703A,
        belly = 0xFFF6DEAE,
        dark = 0xFF74381A,
        far = 0xFF9C5529,
        stripe = 0xFF74381A,
        spike = 0xFF74381A,
        accent = 0xFFFFB877,
        scale = 0.85f,
        isGrown = true,
        hasScars = true,
        skyTop = 0xFF58B0D0,
        skyBottom = 0xFFFCE4B8,
        aura = Aura.Glow,
        auraColor = 0xFFFFE9B0,
        particles = 0xFFFFE2AE,
        scene = listOf(
            Fill("M254 54 A22 22 0 1 0 298 54 A22 22 0 1 0 254 54Z", 0xFFFFF4CC),
            Fill("M-10 230 V96 H46 L58 128 L84 136 L92 230Z M350 230 V80 H300 L288 112 L258 120 L250 230Z", 0xFFC4643C),
            Fill("M-10 128 H56 L58 142 H-10Z M-10 170 H88 L89 184 H-10Z M350 114 H290 L286 130 H350Z M350 166 H254 L253 182 H350Z", 0xFFE08A55),
            Fill("M124 230 L134 164 H176 L190 230Z", 0xFFD98A5C),
            Fill("M0 226 Q170 212 350 226 V318 H0Z", 0xFFD79A5C),
            Fill("M0 268 Q170 256 350 268 V318 H0Z", 0xFFB87540),
        ),
        inFront = listOf(
            Fill("M8 318 L14 296 L34 290 L50 318Z M300 318 L312 298 L334 302 L342 318Z", 0xFF8F5229),
            Line("M66 318 V286 M66 304 H54 V294 M66 298 H78 V288", 0xFF5E8A4A, 7f),
        ),
    ),
    DinoStage.Alpha to DinoArt(
        base = 0xFF7A4F98,
        belly = 0xFFF6C9A6,
        dark = 0xFF3F2659,
        far = 0xFF5B3777,
        stripe = 0xFF3F2659,
        spike = 0xFF3F2659,
        accent = 0xFFD9A8F0,
        scale = 0.9f,
        isGrown = true,
        hasScars = true,
        skyTop = 0xFF5B3A7E,
        skyBottom = 0xFFFF9E6B,
        aura = Aura.Glow,
        auraColor = 0xFFFFD9A0,
        particles = 0xFFFFD9B0,
        scene = listOf(
            Fill("M46 176 A46 46 0 1 0 138 176 A46 46 0 1 0 46 176Z", 0xFFFFE3A0),
            Fill("M-10 60 A70 8 0 1 0 130 60 A70 8 0 1 0 -10 60ZM170 42 A80 9 0 1 0 330 42 A80 9 0 1 0 170 42ZM240 84 A60 7 0 1 0 360 84 A60 7 0 1 0 240 84Z", 0xFFC76A86),
            Fill("M0 212 H350 V318 H0Z", 0xFF7E4A7E),
            Line("M60 224 H124 M72 236 H112 M50 250 H134 M80 264 H104", 0xFFFFC78A, 4f),
            Fill("M22 96 Q32 84 42 94 Q52 84 62 96 Q50 92 42 102 Q34 92 22 96Z M190 56 Q198 46 206 54 Q214 46 222 56 Q212 53 206 61 Q200 53 190 56Z", 0xFF3B2145),
            Fill("M350 236 Q250 246 150 262 Q84 268 60 282 L84 318 H350Z", 0xFF4A2A4C),
            Fill("M350 262 Q230 268 120 288 L130 318 H350Z", 0xFF38203C),
        ),
    ),
    DinoStage.Thunder to DinoArt(
        base = 0xFF4A6EB0,
        belly = 0xFFD2DFF4,
        dark = 0xFF22345C,
        far = 0xFF35528A,
        stripe = 0xFF22345C,
        spike = 0xFF22345C,
        accent = 0xFFFFE45C,
        scale = 0.94f,
        isGrown = true,
        hasScars = true,
        hasSpikes = true,
        skyTop = 0xFF141B2E,
        skyBottom = 0xFF5E7296,
        aura = Aura.Bolts,
        auraColor = 0xFFFFE45C,
        particles = 0xFFC9D8F2,
        particlesFall = true,
        scene = listOf(
            Fill("M-30 34 A90 30 0 1 0 150 34 A90 30 0 1 0 -30 34ZM70 22 A100 28 0 1 0 270 22 A100 28 0 1 0 70 22ZM190 36 A100 32 0 1 0 390 36 A100 32 0 1 0 190 36Z", 0xFF263049),
            Fill("M-50 58 A70 20 0 1 0 90 58 A70 20 0 1 0 -50 58ZM130 54 A90 18 0 1 0 310 54 A90 18 0 1 0 130 54ZM270 66 A60 18 0 1 0 390 66 A60 18 0 1 0 270 66Z", 0xFF34415F),
            Fill("M0 226 L44 176 L92 214 L132 184 L190 226 L262 178 L310 216 L350 190 V318 H0Z", 0xFF2A3650),
            Fill("M0 240 Q170 226 350 240 V318 H0Z", 0xFF36455F),
            Fill("M20 196 L33.2 222.4 L27.2 221.2 L38 240.4 L23.6 239.2 L23.6 250 L16.4 250 L16.4 239.2 L2 240.4 L12.8 221.2 L6.8 222.4 Z M46 207 L57 229 L52 228 L61 244 L49 243 L49 252 L43 252 L43 243 L31 244 L40 228 L35 229 Z M312 200.5 L324.1 224.7 L318.6 223.6 L328.5 241.2 L315.3 240.1 L315.3 250 L308.7 250 L308.7 240.1 L295.5 241.2 L305.4 223.6 L299.9 224.7 Z M338 193.5 L352.3 222.1 L345.8 220.8 L357.5 241.6 L341.9 240.3 L341.9 252 L334.1 252 L334.1 240.3 L318.5 241.6 L330.2 220.8 L323.7 222.1 Z", 0xFF1C2538),
            Fill("M0 274 Q170 262 350 274 V318 H0Z", 0xFF232D42),
        ),
        inFront = listOf(
            Fill("M46 302 A34 5 0 1 0 114 302 A34 5 0 1 0 46 302ZM218 306 A44 5 0 1 0 306 306 A44 5 0 1 0 218 306Z", 0xFF4E668F),
        ),
    ),
    DinoStage.Titan to DinoArt(
        base = 0xFF6E9BB5,
        belly = 0xFFF2FAFD,
        dark = 0xFF2F5468,
        far = 0xFF51798F,
        stripe = 0xFF2F5468,
        spike = 0xFF2F5468,
        accent = 0xFFBFEAFF,
        scale = 0.98f,
        isGrown = true,
        hasScars = true,
        hasSpikes = true,
        skyTop = 0xFF6C95C2,
        skyBottom = 0xFFE6F4FA,
        aura = Aura.Glow,
        auraColor = 0xFFFFFFFF,
        particles = 0xFFFFFFFF,
        particlesFall = true,
        scene = listOf(
            Fill("M-20 234 L60 100 L140 234Z M110 234 L200 130 L290 234Z M230 234 L320 96 L400 234Z", 0xFF8DAFD0),
            Fill("M60 100 L86 144 L72 138 L60 154 L46 136 L34 144Z M200 130 L226 160 L212 156 L200 168 L188 154 L174 160Z M320 96 L346 136 L332 132 L318 148 L304 130 L294 136Z", 0xFFFFFFFF),
            Fill("M0 228 Q90 208 180 228 T350 222 V318 H0Z", 0xFFCFE3EF),
            Fill("M16 205 L27 227 L22 226 L31 242 L19 241 L19 250 L13 250 L13 241 L1 242 L10 226 L5 227 Z M40 214.2 L49.2 232.7 L45 231.8 L52.6 245.3 L42.5 244.4 L42.5 252 L37.5 252 L37.5 244.4 L27.4 245.3 L35 231.8 L30.8 232.7 Z M66 217.6 L73.9 233.4 L70.3 232.7 L76.8 244.2 L68.2 243.5 L68.2 250 L63.8 250 L63.8 243.5 L55.2 244.2 L61.7 232.7 L58.1 233.4 Z M306 212.2 L315.2 230.7 L311 229.8 L318.6 243.3 L308.5 242.4 L308.5 250 L303.5 250 L303.5 242.4 L293.4 243.3 L301 229.8 L296.8 230.7 Z M334 207 L345 229 L340 228 L349 244 L337 243 L337 252 L331 252 L331 243 L319 244 L328 228 L323 229 Z", 0xFF4D7486),
            Fill("M0 262 Q170 248 350 262 V318 H0Z", 0xFFEEF7FC),
        ),
        inFront = listOf(
            Fill("M4 318 L14 286 L26 300 L36 276 L50 318Z M306 318 L318 284 L328 302 L340 280 L350 318Z", 0xFFA9D9EE),
        ),
    ),
    DinoStage.Inferno to DinoArt(
        base = 0xFF4A2F35,
        belly = 0xFFA0603F,
        dark = 0xFF1E1216,
        far = 0xFF33202A,
        stripe = 0xFFFF8A3C,
        spike = 0xFFFF7A26,
        accent = 0xFFFF9A4D,
        isGrown = true,
        hasSpikes = true,
        skyTop = 0xFF2A0D14,
        skyBottom = 0xFFE0532A,
        aura = Aura.Glow,
        auraColor = 0xFFFFC05C,
        particles = 0xFFFFD27A,
        scene = listOf(
            Fill("M-10 236 L70 130 L150 236Z M210 236 L290 116 L370 236Z", 0xFF4A1A20),
            Fill("M290 116 L304 138 L296 160 L304 196 L288 226 L282 178 L270 146Z M70 130 L80 148 L74 172 L82 200 L68 226 L64 180 L56 148Z", 0xFFFFB13D),
            Fill("M0 232 Q170 218 350 232 V318 H0Z", 0xFFFF6A1F),
            Line("M20 246 Q50 238 80 246 M250 242 Q284 234 318 244 M120 252 Q150 246 176 252", 0xFFFFD36B, 4f),
            Fill("M40 318 L56 272 L110 262 L240 262 L300 270 L320 318Z", 0xFF241015),
        ),
        inFront = listOf(
            Fill("M0 306 Q40 296 70 308 V318 H0Z M284 310 Q320 296 350 306 V318 H284Z", 0xFFFFB13D),
        ),
    ),
    DinoStage.Eclipse to DinoArt(
        base = 0xFF46345C,
        belly = 0xFF8E6480,
        dark = 0xFF150D1E,
        far = 0xFF30223F,
        stripe = 0xFFFF6A4A,
        spike = 0xFFFF6A4A,
        accent = 0xFFFFB08A,
        scale = 1.02f,
        isGrown = true,
        hasSpikes = true,
        skyTop = 0xFF0B0612,
        skyBottom = 0xFF6A2436,
        aura = Aura.Rays,
        auraColor = 0xFFFFA96A,
        particles = 0xFFFFC09A,
        scene = listOf(
            Fill("M22.7 30 A1.3 1.3 0 1 0 25.3 30 A1.3 1.3 0 1 0 22.7 30Z M118.3 18 A1.7 1.7 0 1 0 121.7 18 A1.7 1.7 0 1 0 118.3 18Z M58.7 70 A1.3 1.3 0 1 0 61.3 70 A1.3 1.3 0 1 0 58.7 70Z M180.3 34 A1.7 1.7 0 1 0 183.7 34 A1.7 1.7 0 1 0 180.3 34Z M334.7 22 A1.3 1.3 0 1 0 337.3 22 A1.3 1.3 0 1 0 334.7 22Z M18.3 120 A1.7 1.7 0 1 0 21.7 120 A1.7 1.7 0 1 0 18.3 120Z M88.7 44 A1.3 1.3 0 1 0 91.3 44 A1.3 1.3 0 1 0 88.7 44Z M228.3 14 A1.7 1.7 0 1 0 231.7 14 A1.7 1.7 0 1 0 228.3 14Z M148.7 64 A1.3 1.3 0 1 0 151.3 64 A1.3 1.3 0 1 0 148.7 64Z M328.3 150 A1.7 1.7 0 1 0 331.7 150 A1.7 1.7 0 1 0 328.3 150Z", 0xFFFFD9C0),
            Fill("M34 74 A48 48 0 1 0 130 74 A48 48 0 1 0 34 74Z", 0xFFFFC46B),
            Fill("M41 74 A41 41 0 1 0 123 74 A41 41 0 1 0 41 74Z", 0xFF140A1A),
            Fill("M-10 240 L30 176 L62 218 L96 192 L140 244Z M224 244 L276 186 L304 218 L334 168 L362 244Z", 0xFF25111F),
            Fill("M0 250 Q170 236 350 250 V318 H0Z", 0xFF33172A),
            Line("M20 286 L64 276 L96 288 M254 292 L296 280 L336 290", 0xFFC4553A, 3f),
        ),
        inFront = listOf(
            Fill("M17.8 318 Q14.6 295.5 21.8 274.8 L26.3 275.7 Q20.9 295.5 24.1 318 Z", 0xFF12070D),
            Fill("M23.6 274.8 Q9.2 262.2 -2.5 276.6 Q8.3 270.3 23.6 276.6 Z M23.6 274.8 Q37.1 261.3 49.7 275.7 Q38 270.3 23.6 276.6 Z M23.6 274.8 Q13.7 274.8 4.7 290.1 Q14.6 280.2 24.5 277.5 Z M23.6 274.8 Q33.5 275.7 42.5 290.1 Q32.6 280.2 22.7 277.5 Z M23.6 274.8 Q20 258.6 30.8 253.2 Q25.4 263.1 25.4 275.7 Z", 0xFF12070D),
            Fill("M52.4 318 Q50.2 302 55.3 287.3 L58.5 287.9 Q54.6 302 56.9 318 Z", 0xFF12070D),
            Fill("M56.6 287.3 Q46.3 278.3 38 288.6 Q45.7 284.1 56.6 288.6 Z M56.6 287.3 Q66.2 277.7 75.1 287.9 Q66.8 284.1 56.6 288.6 Z M56.6 287.3 Q49.5 287.3 43.1 298.2 Q50.2 291.1 57.2 289.2 Z M56.6 287.3 Q63.6 287.9 70 298.2 Q63 291.1 55.9 289.2 Z M56.6 287.3 Q54 275.8 61.7 271.9 Q57.8 279 57.8 287.9 Z", 0xFF12070D),
            Fill("M314.1 318 Q311.4 299 317.5 281.5 L321.3 282.3 Q316.8 299 319.4 318 Z", 0xFF12070D),
            Fill("M319 281.5 Q306.9 270.9 297 283 Q306.1 277.7 319 283 Z M319 281.5 Q330.4 270.1 341.1 282.3 Q331.2 277.7 319 283 Z M319 281.5 Q310.7 281.5 303.1 294.4 Q311.4 286.1 319.8 283.8 Z M319 281.5 Q327.4 282.3 335 294.4 Q326.6 286.1 318.3 283.8 Z M319 281.5 Q316 267.8 325.1 263.3 Q320.6 271.6 320.6 282.3 Z", 0xFF12070D),
            Fill("M337.5 318 Q334 293 342 270 L347 271 Q341 293 344.5 318 Z", 0xFF12070D),
            Fill("M344 270 Q328 256 315 272 Q327 265 344 272 Z M344 270 Q359 255 373 271 Q360 265 344 272 Z M344 270 Q333 270 323 287 Q334 276 345 273 Z M344 270 Q355 271 365 287 Q354 276 343 273 Z M344 270 Q340 252 352 246 Q346 257 346 271 Z", 0xFF12070D),
        ),
    ),
    DinoStage.KingRex to DinoArt(
        base = 0xFF8C3533,
        belly = 0xFFDFA66E,
        dark = 0xFF451A22,
        far = 0xFF64262B,
        stripe = 0xFF451A22,
        spike = 0xFF451A22,
        accent = 0xFFFFA06A,
        scale = 1.05f,
        isGrown = true,
        hasScars = true,
        hasSpikes = true,
        skyTop = 0xFF1A0A24,
        skyBottom = 0xFFE8703C,
        aura = Aura.Glow,
        auraColor = 0xFFFFB45C,
        particles = 0xFFFFC266,
        scene = listOf(
            Fill("M22.7 30 A1.3 1.3 0 1 0 25.3 30 A1.3 1.3 0 1 0 22.7 30Z M118.3 18 A1.7 1.7 0 1 0 121.7 18 A1.7 1.7 0 1 0 118.3 18Z M58.7 70 A1.3 1.3 0 1 0 61.3 70 A1.3 1.3 0 1 0 58.7 70Z M180.3 34 A1.7 1.7 0 1 0 183.7 34 A1.7 1.7 0 1 0 180.3 34Z M334.7 22 A1.3 1.3 0 1 0 337.3 22 A1.3 1.3 0 1 0 334.7 22Z M18.3 120 A1.7 1.7 0 1 0 21.7 120 A1.7 1.7 0 1 0 18.3 120Z M88.7 44 A1.3 1.3 0 1 0 91.3 44 A1.3 1.3 0 1 0 88.7 44Z M228.3 14 A1.7 1.7 0 1 0 231.7 14 A1.7 1.7 0 1 0 228.3 14Z M148.7 64 A1.3 1.3 0 1 0 151.3 64 A1.3 1.3 0 1 0 148.7 64Z M328.3 150 A1.7 1.7 0 1 0 331.7 150 A1.7 1.7 0 1 0 328.3 150Z", 0xFFFFE9C0),
            Fill("M-10 250 L58 140 L78 150 L98 138 L170 250Z", 0xFF35141F),
            Fill("M58 140 L78 150 L98 138 L104 150 L92 168 L96 196 L82 220 L76 182 L64 164Z", 0xFFFF7A26),
            Fill("M200 250 L300 160 L370 250Z", 0xFF2B101B),
            Fill("M0 250 Q170 232 350 250 V318 H0Z", 0xFF241019),
        ),
        pulsing = listOf(
            Fill("M66 22 L38 58 L52 60Z M150 8 L128 38 L140 40Z", 0xFFFFB35C),
            Fill("M36 60 A8 8 0 1 0 52 60 A8 8 0 1 0 36 60ZM127 40 A6 6 0 1 0 139 40 A6 6 0 1 0 127 40Z", 0xFFFFF0B8),
        ),
        inFront = listOf(
            Fill("M0 292 Q170 276 350 292 V318 H0Z", 0xFF12070D),
            Fill("M19.9 300 Q17 279 23.7 259.7 L27.9 260.5 Q22.8 279 25.8 300 Z", 0xFF12070D),
            Fill("M25.4 259.7 Q11.9 247.9 1 261.4 Q11.1 255.5 25.4 261.4 Z M25.4 259.7 Q38 247.1 49.7 260.5 Q38.8 255.5 25.4 261.4 Z M25.4 259.7 Q16.1 259.7 7.7 274 Q17 264.7 26.2 262.2 Z M25.4 259.7 Q34.6 260.5 43 274 Q33.8 264.7 24.5 262.2 Z M25.4 259.7 Q22 244.6 32.1 239.5 Q27 248.8 27 260.5 Z", 0xFF12070D),
            Fill("M56.5 302 Q54.4 287 59.2 273.2 L62.2 273.8 Q58.6 287 60.7 302 Z", 0xFF12070D),
            Fill("M60.4 273.2 Q50.8 264.8 43 274.4 Q50.2 270.2 60.4 274.4 Z M60.4 273.2 Q69.4 264.2 77.8 273.8 Q70 270.2 60.4 274.4 Z M60.4 273.2 Q53.8 273.2 47.8 283.4 Q54.4 276.8 61 275 Z M60.4 273.2 Q67 273.8 73 283.4 Q66.4 276.8 59.8 275 Z M60.4 273.2 Q58 262.4 65.2 258.8 Q61.6 265.4 61.6 273.8 Z", 0xFF12070D),
            Fill("M294.2 300 Q291.7 282 297.4 265.4 L301 266.2 Q296.7 282 299.2 300 Z", 0xFF12070D),
            Fill("M298.9 265.4 Q287.4 255.4 278 266.9 Q286.6 261.8 298.9 266.9 Z M298.9 265.4 Q309.7 254.6 319.8 266.2 Q310.4 261.8 298.9 266.9 Z M298.9 265.4 Q291 265.4 283.8 277.7 Q291.7 269.8 299.6 267.6 Z M298.9 265.4 Q306.8 266.2 314 277.7 Q306.1 269.8 298.2 267.6 Z M298.9 265.4 Q296 252.5 304.6 248.2 Q300.3 256.1 300.3 266.2 Z", 0xFF12070D),
            Fill("M327.7 302 Q324.5 279 331.8 257.8 L336.4 258.8 Q330.9 279 334.1 302 Z", 0xFF12070D),
            Fill("M333.7 257.8 Q319 245 307 259.7 Q318 253.2 333.7 259.7 Z M333.7 257.8 Q347.5 244 360.4 258.8 Q348.4 253.2 333.7 259.7 Z M333.7 257.8 Q323.6 257.8 314.4 273.5 Q324.5 263.4 334.6 260.6 Z M333.7 257.8 Q343.8 258.8 353 273.5 Q342.9 263.4 332.8 260.6 Z M333.7 257.8 Q330 241.3 341 235.8 Q335.5 245.9 335.5 258.8 Z", 0xFF12070D),
        ),
    ),
)
