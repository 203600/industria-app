// The running game with someone's own figure, on a street in Leuven or up the spiral of Campus Groep T. The rules are in run.js.
import * as THREE from 'three'
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js'
import { buildFigure } from './figure.js'
import { JETON, KEG, LANE, jump, move, newRun, score, slide, step } from './run.js'
import { Shapes, drawn } from './shapes.js'
import { Spiral } from './spiral.js'
import { COUNT, bubbles, student } from './students.js'

const WORDS = {
  en: {
    title: 'Praesidium Run', play: 'Play', again: 'Play again', best: 'Best', points: 'points', record: 'New record!', over: 'Ouch!', paused: 'Paused', on: 'Go on', street: 'Street', spiral: 'Spiral', route: 'Route', floor: 'Floor',
    how: ['Swipe left or right to change lanes', 'Swipe up to jump over the books', 'Swipe down to slide under BLOK', `Each Recup jeton is worth ${JETON} points`, `${KEG} jetons give you a keg: an extra life`],
    keg: 'A keg! You have an extra life', lost: 'Your keg is gone!',
  },
  nl: {
    title: 'Praesidium Run', play: 'Spelen', again: 'Opnieuw', best: 'Record', points: 'punten', record: 'Nieuw record!', over: 'Au!', paused: 'Gepauzeerd', on: 'Verder', street: 'Straat', spiral: 'Spiraal', route: 'Route', floor: 'Verdieping',
    how: ['Veeg naar links of rechts om opzij te gaan', 'Veeg omhoog om over de boeken te springen', 'Veeg omlaag om onder BLOK door te glijden', `Elke jeton van de Recup is ${JETON} punten waard`, `${KEG} jetons geven je een vat: een extra leven`],
    keg: 'Een vat! Je hebt een extra leven', lost: 'Je vat is weg!',
  },
  fr: {
    title: 'Praesidium Run', play: 'Jouer', again: 'Rejouer', best: 'Record', points: 'points', record: 'Nouveau record !', over: 'Aïe !', paused: 'En pause', on: 'Continuer', street: 'Rue', spiral: 'Spirale', route: 'Parcours', floor: 'Étage',
    how: ['Glisse à gauche ou à droite pour changer de voie', 'Glisse vers le haut pour sauter par-dessus les livres', 'Glisse vers le bas pour passer sous BLOK', `Chaque jeton du Recup vaut ${JETON} points`, `${KEG} jetons donnent un fût : une vie en plus`],
    keg: 'Un fût ! Tu as une vie en plus', lost: 'Ton fût est parti !',
  },
}

const STYLE = `
body { background: none; font: 16px system-ui, -apple-system, Roboto, sans-serif; color: #fff; -webkit-user-select: none; user-select: none; -webkit-tap-highlight-color: transparent }
canvas { position: fixed; inset: 0; touch-action: none }
#top { position: fixed; top: 14px; left: 16px; right: 16px; display: flex; justify-content: space-between; align-items: start; pointer-events: none; text-shadow: 0 1px 4px #000a }
#score { font-size: 38px; font-weight: 800; line-height: 1; font-variant-numeric: tabular-nums }
#jetons { display: flex; align-items: center; gap: 6px; font-size: 22px; font-weight: 700; font-variant-numeric: tabular-nums }
#jetons::before { content: ''; width: 20px; height: 20px; border-radius: 50%; background: radial-gradient(circle, transparent 0 2.5px, #e3170d 3.5px 7px, #ff6a55 7.5px) }
#news { position: fixed; top: 76px; left: 0; right: 0; margin: 0 auto; width: fit-content; max-width: 80%; padding: 10px 20px; border-radius: 24px; background: #c62a3f; font-weight: 700; text-align: center; pointer-events: none; opacity: 0; transition: opacity .25s }
#news.on { opacity: 1 }
#card { position: fixed; left: 16px; right: 16px; bottom: 16px; max-width: 420px; margin: 0 auto; box-sizing: border-box; padding: 18px 20px 20px; border-radius: 20px; background: #0b1020e6; text-align: center }
#card h1 { margin: 0 0 6px; font-size: 26px } #card p { margin: 0 0 14px; line-height: 1.5 } #card ul { list-style: none; margin: 0 0 14px; padding: 0; line-height: 1.6; font-size: 15px }
#card strong { font-size: 44px; line-height: 1.1; display: block; font-variant-numeric: tabular-nums }
#routes { display: flex; gap: 6px; margin: 0 0 12px; padding: 4px; border-radius: 26px; background: #ffffff1f }
#card #routes button { min-height: 44px; font-size: 16px; border-radius: 22px; background: none }
#card #routes button[aria-pressed=true] { background: #fff; color: #0b1020 }
#card button { font: inherit; font-weight: 700; font-size: 18px; width: 100%; min-height: 52px; border: 0; border-radius: 26px; background: #d23850; color: #fff }
[hidden] { display: none !important }`

const SCALE = 0.43, FAR = 70
const smooth = (a, b, x) => { const t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t) }

// ---- Things in the way, and the jeton ----

/** The face of a real Recup jeton: their logo twice, the lower one upside down. */
function jetonFace(pen, w) {
  pen.fillStyle = '#d10d06'
  pen.fillRect(0, 0, w, w)
  pen.strokeStyle = pen.fillStyle = '#ffc9b8'
  pen.lineCap = pen.lineJoin = 'round'
  pen.lineWidth = 11
  // The logo is traced from a photo, from the middle of the hole. The jeton there is 746 wide inside its edge.
  pen.scale(w / 746, w / 746)
  for (const turn of [0, Math.PI]) {
    pen.save()
    pen.translate(373, 373)
    pen.rotate(turn - 0.04)
    const line = (...points) => { pen.beginPath(); points.forEach(([x, y]) => pen.lineTo(x, y)); pen.stroke() }
    // The two bars and the big R.
    line([-158, -290], [-160, -132])
    line([-158, -262], [-186, -262], [-188, -152], [-160, -152])
    pen.beginPath(); pen.moveTo(-132, -288); pen.bezierCurveTo(-52, -298, -40, -196, -134, -196); pen.lineTo(-32, -134); pen.stroke()
    line([-62, -262], [222, -262], [222, -152], [-56, -152])
    pen.font = '700 92px system-ui, sans-serif'
    pen.textAlign = 'center'
    pen.textBaseline = 'middle'
    pen.fillText('e', -18, -212)
    pen.fillText('c', 42, -212)
    pen.fillText('P', 176, -205, 52)
    // Their A stands on its head.
    pen.save(); pen.translate(108, -208); pen.rotate(Math.PI); pen.fillText('A', 0, 4, 62); pen.restore()
    pen.restore()
  }
}

function models(night) {
  const solid = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.8 })
  const crates = new Shapes()
  for (const [y, color, x] of [[0.24, '#b3202f', 0], [0.72, '#1f3f94', 0.03], [1.2, '#b3202f', -0.02]]) {
    crates.box(0.98, 0.42, 0.66, color, [x, y, 0]).box(1.02, 0.05, 0.7, color, [x, y + 0.2, 0]).box(1.02, 0.05, 0.7, color, [x, y - 0.2, 0])
    crates.box(0.4, 0.11, 0.68, '#14161d', [x, y + 0.08, 0]).box(0.8, 0.02, 0.02, '#f3f3ef', [x, y - 0.09, 0.335])
  }
  for (let i = 0; i < 4; i++) for (let k = 0; k < 3; k++) crates.rod(0.05, 0.2, '#3f5a2c', [-0.36 + i * 0.24, 1.48, -0.2 + k * 0.2]).rod(0.054, 0.03, '#e8e4d2', [-0.36 + i * 0.24, 1.59, -0.2 + k * 0.2])

  const books = new Shapes()
  for (const [y, w, color, turn] of [[0.09, 1.04, '#1f3f94', 0.05], [0.27, 0.96, '#15803d', -0.08], [0.44, 0.9, '#b3202f', 0.12]]) {
    const at = (px, pz) => [px * Math.cos(turn) + pz * Math.sin(turn), pz * Math.cos(turn) - px * Math.sin(turn)]
    const [px, pz] = at(0.02, 0)
    books.box(w - 0.06, 0.12, 0.6, '#f4efe0', [px, y, pz], [0, turn, 0])
    for (const s of [-1, 1]) books.box(w, 0.025, 0.68, color, [0, y + s * 0.07, 0], [0, turn, 0])
    const [sx, sz] = at(0, 0.335)
    books.box(w, 0.165, 0.025, color, [sx, y, sz], [0, turn, 0]).box(w * 0.5, 0.05, 0.03, '#f4efe0', [sx, y, sz], [0, turn, 0])
  }

  const bike = new Shapes(), frame = '#2348b5', dark = '#1b1d24'
  for (const x of [-0.42, 0.42]) {
    bike.add(new THREE.TorusGeometry(0.31, 0.03, 8, 28), dark, [x, 0.34, 0]).add(new THREE.TorusGeometry(0.285, 0.012, 6, 28), '#c9ccd3', [x, 0.34, 0])
    for (let i = 0; i < 5; i++) bike.rod(0.006, 0.57, '#c9ccd3', [x, 0.34, 0], [0, 0, i * Math.PI / 5], 5)
    bike.add(new THREE.TorusGeometry(0.37, 0.018, 6, 20, Math.PI * 0.8), frame, [x, 0.34, 0], [0, 0, x < 0 ? 0.5 : 0.1])
  }
  bike.link([-0.42, 0.34, 0], [-0.16, 0.82, 0], 0.024, frame).link([-0.42, 0.34, 0], [-0.06, 0.32, 0], 0.024, frame).link([-0.06, 0.32, 0], [-0.17, 0.95, 0], 0.028, frame)
    .link([-0.06, 0.32, 0], [0.29, 0.78, 0], 0.03, frame).link([-0.14, 0.72, 0], [0.28, 0.84, 0], 0.028, frame).link([0.42, 0.34, 0], [0.24, 1.02, 0], 0.028, frame)
    .link([0.24, 1.02, -0.2], [0.24, 1.02, 0.2], 0.018, '#c9ccd3').box(0.26, 0.06, 0.15, dark, [-0.19, 0.98, 0]).box(0.4, 0.02, 0.16, dark, [-0.45, 0.76, 0])
    .box(0.34, 0.22, 0.26, '#8a6a45', [0.48, 0.92, 0]).box(0.3, 0.02, 0.22, '#5c452b', [0.48, 1.035, 0]).rod(0.09, 0.03, '#c9ccd3', [-0.06, 0.32, 0.03], [Math.PI / 2, 0, 0], 16)
    .box(0.13, 0.03, 0.08, dark, [-0.06, 0.18, 0.1]).add(new THREE.SphereGeometry(0.045, 10, 8), '#fff6c9', [0.36, 0.76, 0])

  const gate = new Shapes()
  for (const x of [-0.6, 0.6]) gate.rod(0.045, 1.95, '#e9ebf0', [x, 0.97, 0]).box(0.24, 0.06, 0.5, '#3a3f4d', [x, 0.03, 0])
  gate.box(1.24, 0.06, 0.1, '#b3202f', [0, 1.93, 0]).box(1.24, 0.06, 0.1, '#b3202f', [0, 1.13, 0])
  const board = drawn(512, 320, (pen, w, h) => {
    pen.fillStyle = '#f7f7f5'; pen.fillRect(0, 0, w, h)
    pen.fillStyle = '#c62a3f'
    for (const y of [0, h - 52]) for (let x = -60; x < w; x += 96) { pen.beginPath(); pen.moveTo(x, y + 52); pen.lineTo(x + 48, y + 52); pen.lineTo(x + 92, y); pen.lineTo(x + 44, y); pen.fill() }
    pen.fillStyle = '#14161d'; pen.font = '900 170px system-ui, sans-serif'; pen.textAlign = 'center'; pen.textBaseline = 'middle'; pen.fillText('BLOK', w / 2, h / 2 + 8, w - 40)
  })
  const gates = new THREE.Group(), sign = new THREE.Mesh(new THREE.PlaneGeometry(1.2, 0.75), new THREE.MeshStandardMaterial({ map: board, roughness: 0.7, emissive: '#ffffff', emissiveMap: board, emissiveIntensity: night ? 0.35 : 0.1, side: THREE.DoubleSide }))
  sign.position.set(0, 1.53, 0.02)
  gates.add(new THREE.Mesh(gate.geometry(), solid), sign)

  // A steel keg on its side, with the colours of Industria around it. It rolls around x.
  const steel = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.32, metalness: 0.55 }), keg = new Shapes(), outline = [[0, 0.33], [0.2, 0.33], [0.21, 0.37], [0.255, 0.37], [0.26, 0.31], [0.275, 0.27], [0.275, 0.14], [0.29, 0.12], [0.29, 0.08], [0.275, 0.06]]
  keg.add(new THREE.LatheGeometry([...outline.map(([r, x]) => new THREE.Vector2(r, -x)), ...outline.map(([r, x]) => new THREE.Vector2(r, x)).reverse()], 32), '#cdd2da', [0, 0, 0], [0, 0, Math.PI / 2])
  for (const [x, color] of [[-0.2, '#c62a3f'], [0.2, '#2348b5']]) keg.add(new THREE.CylinderGeometry(0.278, 0.278, 0.09, 32, 1, true), color, [x, 0, 0], [0, 0, Math.PI / 2])
  for (const s of [-1, 1]) {
    keg.rod(0.05, 0.02, '#5a606c', [s * 0.335, 0, 0], [0, 0, Math.PI / 2], 14)
    // The holes to hold it, so you can see it roll.
    for (const a of [0, Math.PI]) keg.box(0.012, 0.045, 0.15, '#2a2e38', [s * 0.333, 0.17 * Math.cos(a), 0.17 * Math.sin(a)], [a, 0, 0])
  }
  for (const a of [0, 2.1, 4.2]) keg.box(0.1, 0.012, 0.1, '#f4f5f8', [0, 0.277 * Math.cos(a), 0.277 * Math.sin(a)], [a, 0, 0])

  const jeton = new THREE.Group(), R = 0.3, red = { color: '#d10d06', roughness: 0.35, emissive: '#d10d06', emissiveIntensity: 0.12 }
  // A thin disc with a raised edge and a hole, around y, and then upright.
  const side = [[0.18, 0.014], [0.83, 0.014], [0.86, 0.03], [0.97, 0.03], [1, 0.015]], edge = [...side, ...side.map(([r, y]) => [r, -y]).reverse(), side[0]]
  jeton.add(new THREE.Mesh(new THREE.LatheGeometry(edge.map(([r, y]) => new THREE.Vector2(r * R, -y)), 40).rotateX(Math.PI / 2), new THREE.MeshStandardMaterial({ ...red, side: THREE.DoubleSide })))
  const face = drawn(512, 512, jetonFace), print = new THREE.MeshStandardMaterial({ map: face, roughness: 0.35, emissive: '#ffffff', emissiveMap: face, emissiveIntensity: 0.12 })
  for (const turn of [0, Math.PI]) jeton.add(new THREE.Mesh(new THREE.RingGeometry(R * 0.18, R * 0.84, 40).translate(0, 0, 0.0155).rotateY(turn), print))
  const coin = new THREE.Group()
  coin.add(jeton)
  const one = (shapes) => new THREE.Mesh(shapes.geometry(), solid)
  return { crates: one(crates), books: one(books), bike: one(bike), keg: new THREE.Mesh(keg.geometry(), steel), gate: gates, coin }
}

// ---- The street ----

const WALLS = ['#8f3b34', '#e6dcc6', '#7b2f2f', '#cfd6df', '#a34b42', '#efe9da', '#5d6f86', '#d8c9a8']

/** A house with a stepped or pointed gable, like in the old streets of Leuven. Faces +x. */
function house(i, random, material, glass) {
  const wide = 4.6 + random() * 1.6, high = 5 + random() * 2.4, wall = WALLS[i % WALLS.length], trim = '#f1ede2', body = new Shapes(), panes = new Shapes()
  body.box(4, high, wide, wall, [-2, high / 2, 0]).box(0.12, 0.5, wide, '#6b7078', [0.02, 0.25, 0])
  if (i % 2) for (let k = 0; k < 5; k++) body.box(0.5, 0.55, wide * (1 - k * 0.2), wall, [-0.25, high + 0.27 + k * 0.55, 0]).box(0.6, 0.09, wide * (1 - k * 0.2) + 0.1, trim, [-0.25, high + 0.55 + k * 0.55, 0])
  else {
    const gable = new THREE.Shape([new THREE.Vector2(-wide / 2, 0), new THREE.Vector2(wide / 2, 0), new THREE.Vector2(0, 2.6)])
    body.add(new THREE.ExtrudeGeometry(gable, { depth: 0.5, bevelEnabled: false }), wall, [-0.5, high, 0], [0, Math.PI / 2, 0])
    for (const s of [-1, 1]) body.link([-0.2, high, s * wide / 2], [-0.2, high + 2.7, 0], 0.11, trim)
  }
  for (const s of [-1, 1]) body.box(3.6, 0.12, Math.hypot(wide / 2, 2.4), '#3b4252', [-2.2, high + 1.2, s * wide / 4], [s * Math.atan2(2.4, wide / 2), 0, 0])
  const floors = Math.floor((high - 0.4) / 2.1), across = 3
  for (let f = 0; f < floors; f++) for (let k = 0; k < across; k++) {
    const z = (k - 1) * wide * 0.3, y = 1.55 + f * 2.15
    if (!f && k === i % 3) {
      body.box(0.12, 2.1, 1.1, trim, [0.02, 1.05, z]).box(0.14, 1.95, 0.88, ['#14532d', '#1f3f94', '#7f1d2d', '#26303f'][i % 4], [0.04, 0.98, z]).box(0.4, 0.14, 1.2, '#8b9099', [0.15, 0.07, z])
      continue
    }
    body.box(0.1, 1.5, 0.95, trim, [0.02, y, z]).box(0.22, 0.1, 1.1, trim, [0.06, y - 0.78, z])
    ;(random() < 0.6 ? panes : body).box(0.12, 1.3, 0.75, '#6f8bad', [0.035, y, z])
    body.box(0.14, 1.3, 0.05, trim, [0.04, y, z]).box(0.14, 0.05, 0.75, trim, [0.04, y + 0.2, z])
    if (f && i % 3 === 0) body.box(0.26, 0.2, 0.8, '#5c452b', [0.16, y - 0.72, z]).box(0.24, 0.16, 0.76, '#3f7d3a', [0.16, y - 0.56, z]).box(0.1, 0.12, 0.6, '#d23850', [0.24, y - 0.47, z])
  }
  const group = new THREE.Group()
  group.add(new THREE.Mesh(body.geometry(), material))
  if (panes.parts.length) group.add(new THREE.Mesh(panes.geometry(), glass))
  return { group, wide }
}

/** The street. Like the spiral, it says where something on the way is, and moves along with the runner. */
class Street {
  constructor(night) {
    const scene = this.root = new THREE.Group()
    this.sky = night ? '#141a33' : '#bcd3f2'
    this.above = night ? '#070a18' : '#5b93e0'
    this.fog = [28, FAR]
    this.climb = 0
    this.bounce = night ? '#2b2f45' : '#b8a99a'
    this.turnIn = 1
    this.follow = 0.62
    this.stand = { x: null, side: 0, eye: 1.5, look: 0.25 }
    this.looks = {}
    this.parts = []
    let seed = 11
    const random = () => { seed = (seed * 16807) % 2147483647; return seed / 2147483647 }
    const solid = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.92 })
    const glass = night ? new THREE.MeshBasicMaterial({ color: '#ffd98a' }) : new THREE.MeshStandardMaterial({ color: '#8fb0d4', roughness: 0.15, metalness: 0.3 })

    // Cobbles, a little darker between the lanes.
    this.stones = drawn(512, 512, (pen, w) => {
      pen.fillStyle = '#6d7078'; pen.fillRect(0, 0, w, w)
      for (let y = 0; y < 16; y++) for (let x = -1; x < 12; x++) {
        const tone = 128 + random() * 38
        pen.fillStyle = `rgb(${tone}, ${tone + 2}, ${tone + 9})`
        pen.beginPath(); pen.roundRect(x * 46 + (y % 2) * 23 + 2, y * 32 + 2, 42, 28, 8); pen.fill()
      }
    })
    this.stones.wrapS = this.stones.wrapT = THREE.RepeatWrapping
    const long = 110, road = LANE * 3 + 0.5
    this.stones.repeat.set(road / 2, long / 2)
    const ground = new THREE.Mesh(new THREE.PlaneGeometry(road, long), new THREE.MeshStandardMaterial({ map: this.stones, roughness: 0.95 }))
    ground.rotation.x = -Math.PI / 2
    ground.position.z = -long / 2 + 12
    scene.add(ground)
    const sides = new Shapes()
    for (const s of [-1, 1]) {
      sides.box(2.6, 0.14, long, '#a9adb5', [s * (road / 2 + 1.3), 0.02, -long / 2 + 12]).box(0.16, 0.18, long, '#dfe1e6', [s * (road / 2 + 0.06), 0.02, -long / 2 + 12])
      sides.box(0.05, 0.012, long, '#eceef2', [s * LANE / 2, 0.003, -long / 2 + 12])
    }
    scene.add(new THREE.Mesh(sides.geometry(), solid))

    // Houses on both sides. A house that is behind the camera comes back at the end.
    for (const s of [-1, 1]) {
      let z = 10
      const row = []
      for (let i = 0; z > -88; i++) {
        const { group, wide } = house(i + (s > 0 ? 3 : 0), random, solid, glass)
        group.rotation.y = s > 0 ? Math.PI : 0
        group.position.set(s * (road / 2 + 2.55), 0, z - wide / 2)
        z -= wide + 0.06
        row.push(group)
      }
      this.parts.push({ things: row, long: 10 - z })
    }

    const lamp = new Shapes(), bulb = new Shapes(), tree = new Shapes()
    lamp.rod(0.055, 3.1, '#1d2330', [0, 1.6, 0]).rod(0.11, 0.35, '#1d2330', [0, 0.25, 0]).box(0.34, 0.05, 0.34, '#1d2330', [0, 3.55, 0]).add(new THREE.ConeGeometry(0.26, 0.22, 4), '#1d2330', [0, 3.68, 0], [0, Math.PI / 4, 0]).box(0.24, 0.04, 0.24, '#1d2330', [0, 3.15, 0])
    bulb.box(0.22, 0.34, 0.22, '#ffffff', [0, 3.35, 0])
    tree.rod(0.09, 1.7, '#5c452b', [0, 0.9, 0]).box(0.8, 0.16, 0.8, '#5b5f68', [0, 0.1, 0])
    for (const [x, y, z, r] of [[0, 2.3, 0, 0.75], [0.35, 2.75, 0.2, 0.55], [-0.35, 2.7, -0.2, 0.6], [0, 3.15, 0, 0.5]]) tree.add(new THREE.IcosahedronGeometry(r, 1), ['#2f6b34', '#3f8443', '#377a3d', '#4b9450'][Math.round(y * 7) % 4], [x, y, z])
    const lamps = lamp.geometry(), bulbs = bulb.geometry(), trees = tree.geometry(), light = new THREE.MeshBasicMaterial({ color: night ? '#ffe9b0' : '#f3f1e6' })
    const side = []
    for (let i = 0; i < 12; i++) {
      const thing = new THREE.Group(), s = i % 2 ? 1 : -1
      if (i % 4 < 2) thing.add(new THREE.Mesh(lamps, solid), new THREE.Mesh(bulbs, light))
      else thing.add(new THREE.Mesh(trees, solid))
      thing.position.set(s * (road / 2 + 0.55), 0.08, 6 - i * 7.5)
      side.push(thing)
    }
    this.parts.push({ things: side, long: 90 })

    // Little flags in the colours of Industria across the street.
    const flags = new Shapes(), wide = road + 5
    for (let k = 0; k < 17; k++) {
      const u = k / 16, x = (u - 0.5) * wide, y = 5.4 - 0.9 * Math.sin(u * Math.PI), cloth = new THREE.Shape([new THREE.Vector2(-0.17, 0), new THREE.Vector2(0.17, 0), new THREE.Vector2(0, -0.42)])
      flags.add(new THREE.ShapeGeometry(cloth), ['#d23850', '#f4f5f8', '#2348b5'][k % 3], [x, y, 0])
      if (k) flags.link([x - wide / 16, 5.4 - 0.9 * Math.sin((u - 1 / 16) * Math.PI), 0], [x, y, 0], 0.012, '#e9ebf0')
    }
    const flying = flags.geometry(), both = new THREE.MeshStandardMaterial({ vertexColors: true, side: THREE.DoubleSide, roughness: 0.9, emissive: '#ffffff', emissiveIntensity: 0.06 })
    this.parts.push({ things: [0, 1, 2, 3].map((i) => { const m = new THREE.Mesh(flying, both); m.position.z = -8 - i * 22; return m }), long: 88 })
    for (const { things } of this.parts) scene.add(...things)

    // The tower of the university library, far away.
    const tower = new Shapes(), brick = night ? '#262c42' : '#a9b4cc', edge = night ? '#39415e' : '#c6cede'
    tower.box(5, 22, 5, brick, [0, 11, 0]).box(5.8, 0.6, 5.8, edge, [0, 22, 0]).box(3.8, 5, 3.8, brick, [0, 24.6, 0]).box(4.4, 0.4, 4.4, edge, [0, 27.2, 0]).add(new THREE.CylinderGeometry(0.4, 1.9, 4.5, 8), edge, [0, 29.6, 0]).rod(0.09, 3, edge, [0, 33, 0])
    tower.box(30, 9, 5, brick, [0, 4.5, 0]).box(31, 0.6, 5.6, edge, [0, 9, 0])
    for (const s of [-1, 1]) tower.rod(1.5, 0.2, night ? '#ffe9b0' : '#f4f5f8', [0, 18.6, 2.55], [Math.PI / 2, 0, 0], 24)
    const far = new THREE.Mesh(tower.geometry(), new THREE.MeshBasicMaterial({ vertexColors: true, fog: false }))
    far.position.set(0, -1.5, -FAR - 14)
    scene.add(far)
  }

  at(ahead, across, up) { return { x: across, y: up, z: -ahead, turn: 0 } }

  go(metres) {
    this.stones.offset.y += metres / 2
    for (const { things, long } of this.parts) for (const thing of things) {
      thing.position.z += metres
      if (thing.position.z > 14) thing.position.z -= long
    }
  }
}

// ---- The game ----

/** Shows the game. `best` is the record so far; the app hears about a new one. False when this phone can't show 3D. */
window.play = ({ look, best = 0, lang = 'en', night = false }) => {
  const words = WORDS[lang] ?? WORDS.en
  let renderer
  try { renderer = new THREE.WebGLRenderer({ antialias: true, powerPreference: 'high-performance' }) } catch { return false }
  let sharp = Math.min(window.devicePixelRatio, 2)
  renderer.setPixelRatio(sharp)
  renderer.toneMapping = THREE.NeutralToneMapping
  document.documentElement.lang = lang
  const page = (name, inside = {}) => Object.assign(document.createElement(name), inside)
  const canvas = renderer.domElement, top = page('div', { id: 'top', hidden: true }), points = page('div', { id: 'score' }), jetons = page('div', { id: 'jetons' }), card = page('div', { id: 'card' }), news = page('div', { id: 'news', role: 'status' })
  top.append(points, jetons)
  document.head.append(page('style', { textContent: STYLE }))
  document.body.append(canvas, top, news, card)

  const scene = new THREE.Scene()
  scene.fog = new THREE.Fog('#fff', 28, FAR)
  const room = new THREE.PMREMGenerator(renderer)
  scene.environment = room.fromScene(new RoomEnvironment(), 0.04).texture
  scene.environmentIntensity = night ? 0.3 : 0.5
  room.dispose()
  const sun = new THREE.DirectionalLight(night ? '#aebcf5' : '#fff1dc', night ? 1.3 : 2.3), front = new THREE.DirectionalLight('#ffffff', night ? 0.9 : 0.7)
  sun.position.set(5, 9, 6)
  front.position.set(-3, 3, 8)
  const around = new THREE.HemisphereLight(night ? '#7f8cc8' : '#e6f0ff', '#fff', night ? 0.9 : 1.1)
  scene.add(sun, front, around)
  const camera = new THREE.PerspectiveCamera(60, 1, 0.1, 160), made = models(night), routes = {}
  let route, name

  // The feet of the figure are on the ground of `runner`.
  const runner = new THREE.Group(), figure = buildFigure(look, { simple: true }), part = (name) => figure.getObjectByName(name)
  figure.traverse((o) => { o.castShadow = o.receiveShadow = false })
  figure.scale.setScalar(SCALE)
  figure.position.y = 3.6 * SCALE
  runner.add(figure)
  scene.add(runner)
  const [arm, armLeft, forearm, forearmLeft, hand, leg, legLeft, head] = ['arm', 'armLeft', 'forearm', 'forearmLeft', 'hand', 'leg', 'legLeft', 'head'].map(part), eyes = []
  figure.traverse((o) => { if (o.name === 'eye') eyes.push(o) })
  const dot = drawn(64, 64, (pen) => { const f = pen.createRadialGradient(32, 32, 4, 32, 32, 32); f.addColorStop(0, 'rgba(10,12,25,.6)'); f.addColorStop(1, 'rgba(10,12,25,0)'); pen.fillStyle = f; pen.fillRect(0, 0, 64, 64) })
  const shade = new THREE.MeshBasicMaterial({ map: dot, transparent: true, depthWrite: false }), shadow = (w, d) => {
    const m = new THREE.Mesh(new THREE.PlaneGeometry(w, d).rotateX(-Math.PI / 2), shade)
    m.position.y = 0.012
    return m
  }
  // The keg under the feet. When it's lost, it flies off.
  const keg = made.keg
  keg.visible = false
  scene.add(keg)
  const below = shadow(1.1, 0.9)
  scene.add(below)

  // Two students who stand talking, others each time. They're made one by one while the start card is open.
  const students = [], said = [], pick = (list) => list[Math.floor(Math.random() * list.length)]
  const meet = () => { if (students.length < COUNT) students.push(student(students.length)) }
  const talk = () => {
    const pair = new THREE.Group()
    pair.places = [-1, 1].map((s) => {
      const place = new THREE.Group()
      place.position.set(s * 0.45, 3.6 * 0.38, s * 0.16)
      place.rotation.y = -s * 0.95
      place.scale.setScalar(0.38)
      pair.add(place)
      return place
    })
    pair.bubble = new THREE.Sprite()
    pair.bubble.scale.set(1.35, 0.42, 1)
    pair.add(pair.bubble, shadow(1.9, 1.6))
    return pair
  }
  const chat = (pair) => {
    while (students.length < 2) meet()
    if (!said.length) said.push(...bubbles(lang))
    const one = pick(students), two = pick(students.filter((other) => other !== one))
    pair.places.forEach((place, i) => { place.clear(); place.add(...[one, two][i].children.map((mesh) => mesh.clone())) })
    pair.bubble.material = pick(said)
    pair.start = Math.random() * 9
  }
  /** Nodding, and a hand that goes along with the story. They take turns. */
  const gesture = (pair) => pair.places.forEach((place, i) => {
    const [, head, arm] = place.children, t = clock + pair.start, busy = Math.sin(t * 0.9 + i * Math.PI) > 0
    head.rotation.x = Math.sin(t * (busy ? 7 : 3)) * 0.05
    head.rotation.z = Math.sin(t * 1.3 + i) * 0.06
    arm.rotation.x = busy ? Math.sin(t * 6) * 0.22 - 0.25 : 0
    if (busy) pair.bubble.position.set(place.position.x, 2.2 + Math.sin(t * 3) * 0.02, place.position.z)
  })

  // Things in the way are used again after they're gone.
  const spare = {}, shown = new Map()
  const place = (thing, kind) => {
    let object = shown.get(thing)
    if (!object) {
      object = spare[kind]?.pop()
      if (!object) { object = kind === 'talk' ? talk() : new THREE.Group(); if (made[kind]) object.add(made[kind].clone()); if (made[kind] && kind !== 'coin') object.add(shadow(1.5, kind === 'gate' ? 0.6 : 1.3)); object.rotation.order = 'YXZ'; scene.add(object) }
      object.userData.kind = kind
      if (kind === 'talk') chat(object)
      shown.set(thing, object)
    }
    const ahead = thing.z - run.z, spot = route.at(ahead, thing.lane * LANE, kind === 'coin' ? thing.y : 0)
    object.position.copy(spot)
    object.rotation.set(route.climb, spot.turn + (kind === 'coin' ? clock * 3 + thing.z * 0.4 : 0), 0)
    if (kind === 'talk') gesture(object)
    // Out of the way of the camera.
    object.visible = ahead > -1.6
    return object
  }

  let lift = 0, flying = 0, told = 0
  const tell = (text) => { news.textContent = text; news.classList.add('on'); told = 2.2 }
  let run = newRun(), mode = 'ready', since = 0, clock = 0, stride = 0, facing = 0, lie = 0, shake = 0, bent = 0, aside = 0, slow = 0, seen = ''
  const show = (title, inside, button) => {
    card.replaceChildren(page('h1', { textContent: title }), ...inside, Object.assign(page('button', { textContent: button }), { onclick: go }))
    card.hidden = false
  }
  const ready = () => show(words.title, [list(words.how), ...(best ? [page('p', { textContent: `${words.best}: ${best}` })] : []), choice()], words.play)
  /** The two buttons to choose where to run. */
  const choice = () => {
    const row = page('div', { id: 'routes', role: 'group', ariaLabel: words.route }), buttons = ['spiral', 'street'].map((to) => page('button', { textContent: words[to], ariaPressed: String(to === name), onclick: () => {
      take(to)
      for (const b of buttons) b.ariaPressed = String(b.textContent === words[to])
    } }))
    row.append(...buttons)
    return row
  }
  /** Goes to a route. Each one is made the first time it's needed. */
  function take(to) {
    if (route) scene.remove(route.root)
    name = to
    route = routes[to] ??= to === 'street' ? new Street(night) : new Spiral(night, words.floor)
    scene.add(route.root)
    scene.background?.dispose()
    scene.background = drawn(4, 256, (pen, w, h) => {
      const fade = pen.createLinearGradient(0, 0, 0, h)
      for (const [at, color] of [[0, route.above], [0.58, route.sky], [1, route.sky]]) fade.addColorStop(at, color)
      pen.fillStyle = fade; pen.fillRect(0, 0, w, h)
    })
    around.groundColor.set(route.bounce)
    scene.fog.color.set(route.sky);
    [scene.fog.near, scene.fog.far] = route.fog
  }
  const list = (lines) => { const l = page('ul'); l.append(...lines.map((textContent) => page('li', { textContent }))); return l }
  function go() {
    if (mode !== 'paused') { run = newRun(); since = 0; route.go(0, 0) }
    mode = 'run'
    card.hidden = true
    top.hidden = false
  }
  function pause() {
    if (mode !== 'run') return
    mode = 'paused'
    show(words.paused, [], words.on)
  }
  function finish() {
    const result = score(run), record = result > best
    if (record) {
      best = result
      if (window.app) window.app.best(best)
      else window.webkit?.messageHandlers?.best?.postMessage(best)
    }
    mode = record ? 'record' : 'over'
    // Room to stand up again.
    run.things = []
    run.coins = []
    top.hidden = true
    show(record ? words.record : words.over, [page('strong', { textContent: result }), page('p', { textContent: `${words.points}, ${words.best.toLowerCase()} ${best}` }), choice()], words.again)
  }

  const act = { ArrowLeft: () => move(run, -1), ArrowRight: () => move(run, 1), ArrowUp: () => jump(run), ArrowDown: () => slide(run) }
  addEventListener('keydown', (e) => { if (mode === 'run' && act[e.key]) { act[e.key](); e.preventDefault() } })
  // A swipe counts as soon as it's clear where it goes, and only once until the finger is lifted.
  let from = null
  canvas.addEventListener('pointerdown', (e) => { from = [e.clientX, e.clientY]; canvas.setPointerCapture(e.pointerId) })
  canvas.addEventListener('pointermove', (e) => {
    if (!from || mode !== 'run') return
    const x = e.clientX - from[0], y = e.clientY - from[1]
    if (Math.max(Math.abs(x), Math.abs(y)) < 26) return
    act[Math.abs(x) > Math.abs(y) ? (x < 0 ? 'ArrowLeft' : 'ArrowRight') : y < 0 ? 'ArrowUp' : 'ArrowDown']()
    from = null
  })
  for (const name of ['pointerup', 'pointercancel']) canvas.addEventListener(name, () => { from = null })
  document.addEventListener('visibilitychange', () => { if (document.hidden) pause() })

  function fit() {
    renderer.setSize(innerWidth || 300, innerHeight || 300)
    camera.aspect = (innerWidth || 300) / (innerHeight || 300)
    // All three lanes fit on a narrow phone.
    camera.fov = Math.max(52, Math.min(80, 2 * Math.atan(0.37 / camera.aspect) * 180 / Math.PI))
    camera.updateProjectionMatrix()
  }
  addEventListener('resize', fit)
  fit()

  const near = (value, to, speed, time) => value + (to - value) * (1 - Math.exp(-speed * time))
  function draw(time) {
    clock += time
    if (mode === 'ready' && route.looks.bike === 'talk' && clock > 0.6 + students.length * 0.5) meet()
    if (mode === 'run') {
      const before = run.z, events = step(run, time)
      route.go(run.z - before, run.z)
      stride += (run.z - before) * 1.75
      if (events.includes('keg')) { tell(words.keg); flying = 0 }
      if (events.includes('lost')) { tell(words.lost); flying = 0.001; shake = 1 }
      if (events.includes('hit')) { mode = 'fallen'; since = 0; shake = 1 }
      const text = `${score(run)} ${run.jetons}`
      if (text !== seen) { seen = text; points.textContent = score(run); jetons.textContent = run.jetons }
    } else since += time
    if (mode === 'fallen' && since > 0.9) finish()

    const running = mode === 'run' || mode === 'paused', still = mode === 'ready' || mode === 'over' || mode === 'record'
    // Turns to the player before and after the game.
    facing = near(facing, still ? route.stand.side * 0.9 + 0.25 * Math.sin(clock * 0.6) : Math.PI, 9, time)
    const sliding = running && run.slide > 0 && run.y < 0.3
    lie = near(lie, mode === 'fallen' ? 1.35 : sliding ? 1.2 : 0, sliding ? 22 : 12, time)
    const cheer = mode === 'record' ? Math.abs(Math.sin(since * 5)) * 0.35 : 0, step2 = running && run.y === 0 && !sliding ? Math.abs(Math.sin(stride)) * 0.07 : 0
    // Where the figure is seen: in its lane, or before and after the game at its own spot.
    standing = near(standing, still ? 1 : 0, still ? 4 : 9, time)
    const x = run.x + ((route.stand.x ?? run.x) - run.x) * standing
    runner.position.set(x, run.y + lift + step2 + cheer + Math.sin(Math.min(lie, 1.57)) * 0.36, sliding || mode === 'fallen' ? -0.35 * lie : 0)
    // A little sideways while sliding, so that more than the hair shows.
    aside = near(aside, sliding ? 0.75 : 0, 14, time)
    runner.rotation.set(lie, facing + aside, 0)
    bent = near(bent, running ? (run.lane * LANE - run.x) * -0.22 : 0, 14, time)
    runner.rotation.z = bent
    const swing = running && !sliding ? (run.y > 0 ? 0.6 : Math.sin(stride)) : mode === 'fallen' ? 0.5 : 0
    leg.rotation.x = swing * 0.95; legLeft.rotation.x = run.y > 0 && running ? 0.5 : -swing * 0.95
    arm.rotation.x = -swing * 0.9; armLeft.rotation.x = running && run.y > 0 ? -1.6 : swing * 0.9
    const bend = running ? -1.25 : 0
    forearm.rotation.x = forearmLeft.rotation.x = bend
    // Waves at the start and after a record.
    const wave = mode === 'ready' ? smooth(0.4, 0.8, clock % 5) * smooth(2.4, 2, clock % 5) : mode === 'record' ? 1 : 0
    arm.rotation.z = -0.24 - wave * 1.45 - (sliding ? 0.8 : 0)
    armLeft.rotation.z = 0.24 + (mode === 'record' ? 1.45 : 0) + (sliding ? 0.8 : 0)
    forearm.rotation.z = 0.12 - wave * (1.05 + 0.32 * Math.sin(clock * 12))
    hand.rotation.y = wave * Math.PI
    head.rotation.z = Math.sin(running ? stride : clock * 0.8) * 0.03
    head.rotation.y = mode === 'over' ? Math.sin(since * 7) * 0.3 * Math.max(0, 1 - since / 1.6) : 0
    const blink = Math.max(0, 1 - Math.abs((clock * 1000 % 3700) - 110) / 90)
    for (const eye of eyes) eye.scale.y = mode === 'fallen' ? 0.12 : 1 - blink * 0.88
    below.position.x = x
    // Low enough to pass under BLOK.
    lift = near(lift, run.keg && !still ? (sliding ? 0.3 : 0.55) : 0, 14, time)
    if (flying) flying += time
    if (flying > 1.2 || still) flying = 0
    keg.visible = run.keg && !still || flying > 0
    if (flying) { const spot = route.at(flying * 9, x + flying * 1.4, 0.28 + flying * 5 - flying * flying * 6); keg.position.copy(spot); keg.rotation.x -= time * 16; keg.rotation.z += time * 5 }
    else { keg.position.set(x, run.y + 0.28, 0); keg.rotation.set(-stride / 1.75 / 0.28, 0, 0) }
    runner.visible = !run.safe || mode !== 'run' || Math.sin(clock * 38) > -0.3
    if (told && (told -= time) <= 0) { told = 0; news.classList.remove('on') }
    below.rotation.x = route.climb
    below.scale.setScalar(1 - Math.min(0.5, run.y * 0.35))

    const used = new Set()
    for (const thing of run.things) used.add(place(thing, route.looks[thing.kind] ?? thing.kind))
    for (const coin of run.coins) if (!coin.taken) used.add(place(coin, 'coin'))
    for (const [thing, object] of shown) if (!used.has(object)) { object.visible = false; (spare[object.userData.kind] ??= []).push(object); shown.delete(thing) }

    shake = Math.max(0, shake - time * 2.5)
    // Close by to look at the figure, and from behind and above to run. The card covers the lower part of the page.
    const [y, z, ahead] = still ? [route.stand.eye, 4.6, route.stand.look] : [3.05, 5.3, 1.25], quick = still ? 3 : 5
    eye2.set(near(eye2.x, x * (still ? 1 : route.follow), 9, time), near(eye2.y, y + lift * 0.5, quick, time), near(eye2.z, z, quick, time))
    look2.y = near(look2.y, ahead, quick, time)
    look2.z = near(look2.z, still ? 0 : -3.2, quick, time)
    // On the spiral the camera follows the bend. Standing still, it looks straight at the figure.
    turned = near(turned, still ? 0 : 1, quick, time)
    const on = (ahead, along, up) => {
      const spot = route.at(ahead, along, up), side = route.stand.side
      return new THREE.Vector3(along - ahead * Math.sin(side), up, -ahead * Math.cos(side)).lerp(new THREE.Vector3(spot.x, spot.y, spot.z), turned)
    }
    camera.position.copy(on(-eye2.z, eye2.x, eye2.y)).add(new THREE.Vector3(Math.random() - 0.5, Math.random() - 0.5, 0).multiplyScalar(shake * 0.12))
    camera.lookAt(on(-look2.z * route.turnIn, eye2.x, look2.y - (route.turnIn - 1) * turned * 0.75))
    renderer.render(scene, camera)
  }
  const eye2 = new THREE.Vector3(0, 1.5, 4.6), look2 = new THREE.Vector3(0, 0.25, 0)
  let turned = 0, standing = 1

  let before = performance.now()
  if (!window.still) renderer.setAnimationLoop((now) => {
    const time = (now - before) / 1000
    before = now
    // A slow phone gets a less sharp picture, so the game stays smooth.
    if (mode === 'run' && time < 0.25) slow = slow * 0.97 + time * 0.03
    if (slow > 0.026 && sharp > 1) { sharp = Math.max(1, sharp * 0.75); slow = 0.016; renderer.setPixelRatio(sharp) }
    draw(Math.min(0.05, time))
  })
  if (window.still) window.game = { draw, go, act, pause, take, get run() { return run }, get mode() { return mode }, renderer }
  take('spiral')
  ready()
  return true
}
