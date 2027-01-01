import { useId, type CSSProperties, type ReactNode } from 'react'
import {
  ART_HEIGHT, ART_WIDTH, ARTS, ARM, BOLTS, BROW, HATCHLING, RAYS, REX, REX_EYES, SCARS_BODY, SCARS_NECK, SPEED_LINES,
  type DinoArt, type Part, type Shape, type Tone,
} from './art'
import './dino.css'
import type { DinoStage } from './streak'

const FIXED_TONES = { claw: '#FFF0CF', tooth: '#FFFBEA', mouth: '#5A1626', tongue: '#E8697A' } as const
const colorOf = (art: DinoArt, tone: Tone) =>
  tone === 'shade' ? `${art.dark}99` : tone in FIXED_TONES ? FIXED_TONES[tone as keyof typeof FIXED_TONES] : art[tone as 'base']

const Shapes = ({ shapes }: { shapes: readonly Shape[] }) =>
  shapes.map(([path, color, width], i) => (width ? <Stroke key={i} path={path} color={color} width={width} /> : <path key={i} d={path} fill={color} />))

const Parts = ({ parts, art }: { parts: readonly Part[]; art: DinoArt }) =>
  parts.map(([path, tone], i) => <path key={i} d={path} fill={colorOf(art, tone)} />)

const Stroke = ({ path, color, width, className }: { path: string; color: string; width: number; className?: string }) => (
  <path className={className} d={path} fill="none" stroke={color} strokeWidth={width} strokeLinecap="round" strokeLinejoin="round" />
)

/** Bewegte Gruppe. Die Animation steht in dino.css, der Drehpunkt in Zeichnungs-Koordinaten. */
function Move({ by, origin, vars, children }: { by: string; origin?: string; vars?: Record<`--${string}`, string>; children: ReactNode }) {
  return <g className={by} style={{ transformOrigin: origin, ...vars } as CSSProperties}>{children}</g>
}

/** Der Dino in seiner Umgebung. Er atmet, läuft oder brüllt, Aura und Funken bewegen sich. */
export function DinoScene({ stage }: { stage: DinoStage }) {
  const art = ARTS[stage]
  const id = useId()
  return (
    <svg className={`dino ${art.gait ?? 'stand'}`} viewBox={`0 0 ${ART_WIDTH} ${ART_HEIGHT}`} aria-hidden="true">
      <defs>
        <linearGradient id={`${id}sky`} x2="0" y2="1"><stop stopColor={art.skyTop} /><stop offset="1" stopColor={art.skyBottom} /></linearGradient>
        <radialGradient id={`${id}glow`} gradientUnits="userSpaceOnUse" cx="178" cy="165" r="150">
          <stop stopColor={art.auraColor} stopOpacity=".95" />
          <stop offset=".5" stopColor={art.auraColor} stopOpacity=".55" />
          <stop offset="1" stopColor={art.auraColor} stopOpacity="0" />
        </radialGradient>
      </defs>
      <rect width={ART_WIDTH} height={ART_HEIGHT} fill={`url(#${id}sky)`} />
      <Shapes shapes={art.scene} />
      <g className="dino-pulse"><Shapes shapes={art.pulsing ?? []} /></g>
      {art.aura === 'rays' && <Move by="dino-rays" origin="178px 165px"><path d={RAYS} fill={art.auraColor} opacity=".22" /></Move>}
      <circle className={art.aura === 'bolts' ? 'dino-glow faint' : 'dino-glow'} cx="178" cy="165" r="150" fill={`url(#${id}glow)`} />
      {art.aura === 'bolts' && <Stroke className="dino-bolts" path={BOLTS} color={art.auraColor} width={4} />}
      {art.isInEgg ? <Egg /> : <Rex art={art} />}
      {art.gait === 'run' && <Stroke className="dino-speed" path={SPEED_LINES} color={art.particles} width={5} />}
      <Shapes shapes={art.inFront ?? []} />
      {PARTICLES.map(([x, y], i) => (
        <circle
          key={i}
          className={art.particlesFall ? 'dino-particle falls' : 'dino-particle'}
          style={{ animationDelay: `${(-4 * i) / PARTICLES.length}s` }}
          cx={x}
          cy={y}
          r={2.5 + (i % 2)}
          fill={art.particles}
        />
      ))}
    </svg>
  )
}

const PARTICLES = [[70, 262], [286, 250], [116, 230], [312, 180], [36, 170]] as const

function Egg() {
  return (
    <>
      <Move by="dino-hop">
        <Shapes shapes={HATCHLING.body} />
        <Move by="dino-sway" origin="175px 180px" vars={{ '--from': '-3deg', '--to': '3deg' }}>
          <Shapes shapes={HATCHLING.head} />
          <Move by="dino-blink" origin="175px 108px"><Shapes shapes={HATCHLING.eyes} /></Move>
          <Shapes shapes={HATCHLING.cap} />
        </Move>
      </Move>
      <Shapes shapes={HATCHLING.shell} />
    </>
  )
}

const NECK = '226px 92px'

function Rex({ art }: { art: DinoArt }) {
  const scale = art.scale ?? 1
  const swing = art.gait === 'run' ? 20 : art.gait === 'walk' ? 9 : 0
  const head = art.headScale ?? 1
  // Erwachsene brüllen alle paar Sekunden, junge Dinos nicken nur leicht.
  const mood = art.isGrown ? 'roar' : 'sway'
  return (
    <>
      <ellipse cx="180" cy="281" rx={96 * scale} ry="9" opacity=".4" />
      {/* Die Füße bleiben bei jeder Größe am Boden. */}
      <g transform={`translate(${174 - 168 * scale} ${280 - 282 * scale}) scale(${scale})`}>
        <Move by="dino-step" origin="200px 160px" vars={{ '--from': `${swing}deg`, '--to': `${-swing}deg` }}><Parts parts={REX.legFar} art={art} /></Move>
        <Move by="dino-bob">
          {art.hasSpikes && <Parts parts={REX.spikes} art={art} />}
          <Move by="dino-sway" origin="140px 150px" vars={{ '--from': '-4deg', '--to': '4deg' }}><Parts parts={REX.tail} art={art} /></Move>
          <Parts parts={REX.torso} art={art} />
          <Stroke path={ARM} color={art.far} width={10} />
          {art.hasScars && <Stroke path={SCARS_BODY} color={art.belly} width={4} />}
          <Move by={`dino-${mood}`} origin={NECK} vars={{ '--from': '2deg', '--to': art.isGrown ? '-6deg' : '-.4deg' }}>
            <g transform={`translate(226 92) scale(${head}) translate(-226 -92)`}>
              <Parts parts={REX.mouth} art={art} />
              <Move by={`dino-${mood}`} origin={NECK} vars={{ '--from': '0deg', '--to': art.isGrown ? '9deg' : '2.7deg' }}><Parts parts={REX.jaw} art={art} /></Move>
              <Parts parts={REX.skull} art={art} />
              <Shapes shapes={art.isGrown ? REX_EYES.grownEye : REX_EYES.youngEye} />
              {!art.isGrown && <Stroke path={BROW} color={art.dark} width={5} />}
              {art.hasScars && <Stroke path={SCARS_NECK} color={art.belly} width={4} />}
            </g>
          </Move>
        </Move>
        {/* Stehend atmet nur der Oberkörper, das Bein bleibt am Boden. */}
        <g className={art.gait && 'dino-bob'}>
          <Move by="dino-step" origin="146px 160px" vars={{ '--from': `${-swing}deg`, '--to': `${swing}deg` }}><Parts parts={REX.legNear} art={art} /></Move>
        </g>
      </g>
    </>
  )
}

/** Kleiner Kopf für die Kopfzeile in den Farben der Stufe. */
export function DinoHead({ stage }: { stage: DinoStage }) {
  const art = ARTS[stage]
  return (
    <svg width="28" height="28" viewBox="0 0 28 28" aria-hidden="true">
      <path d="M3 24 V13 Q3 4 12 4 H19 Q25 5 26 11 V14 H14 L16 18 H24 V21 H15 L13 24Z" fill={art.base} stroke={art.base} strokeWidth="1.5" strokeLinejoin="round" />
      <path d="M16 14 L17.5 16.5 L19 14Z M20 14 L21.5 16.5 L23 14Z" fill="#fff" />
      <circle cx="13" cy="9.5" r="2.6" fill={art.isGrown ? '#FFD23F' : '#fff'} />
      <circle cx="13.6" cy="9.5" r="1.2" />
    </svg>
  )
}
