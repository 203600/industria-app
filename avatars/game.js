// The running game with someone's own figure, in the 24-hour run or up the spiral of Campus Groep T. The rules are in run.js.
import * as THREE from 'three'
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js'
import { building } from './figure.js'
import { Course, RIBBONS, barrier } from './course.js'
import { JETON, KEG, LANE, SKY, ahead, dodge, jump, laps, move, newRun, score, slide, step } from './run.js'
import { Shapes, drawn, finished, forget, joining } from './shapes.js'
import { Skye } from './skye.js'
import { Spiral } from './spiral.js'
import { COUNT, PICKER, RACERS, bubbles, characters, firstOf, picker, racer, student, tellApp } from './students.js'

const WORDS = {
  en: {
    title: 'Praesidium Run', play: 'Play', again: 'Play again', best: 'Best', points: 'points', record: 'New record!', over: 'Ouch!', paused: 'Paused', pause: 'Pause', on: 'Go on', stop: 'Stop', done: 'Well run!', course: '24-hour run', spiral: 'Spiral', route: 'Route', floor: 'Floor', now: 'Lap', laps: 'laps',
    side: { spiral: 'Swipe left or right to change lanes', course: 'Swipe left or right to pass the other runners' }, up: { spiral: 'Swipe up to jump over the books', course: 'Swipe up to jump over the barriers' }, down: { spiral: 'Swipe down to slide under the whiteboard', course: 'Swipe down to slide under the banner' },
    how: { spiral: `${KEG} jetons give you a keg: an extra life`, course: 'Every lap, the next runner gets the baton' }, worth: `Each Recup jeton is worth ${JETON} points`, dog: 'Pick up Skye the dog to clear the way for a while',
    lap: (n, who) => `Lap ${n}: ${who} takes over!`, keg: 'A keg! You have an extra life', lost: 'Your keg is gone!', sky: 'Skye clears the way!',
  },
  nl: {
    title: 'Praesidium Run', play: 'Spelen', again: 'Opnieuw', best: 'Record', points: 'punten', record: 'Nieuw record!', over: 'Au!', paused: 'Gepauzeerd', pause: 'Pauze', on: 'Verder', stop: 'Stoppen', done: 'Goed gelopen!', course: '24 urenloop', spiral: 'Spiraal', route: 'Route', floor: 'Verdieping', now: 'Ronde', laps: 'ronden',
    side: { spiral: 'Veeg opzij om van baan te wisselen', course: 'Veeg opzij om lopers in te halen' }, up: { spiral: 'Veeg omhoog om over boeken te springen', course: 'Veeg omhoog om over hekken te springen' }, down: { spiral: 'Veeg omlaag om onder het bord te glijden', course: 'Veeg omlaag om onder het doek te glijden' },
    how: { spiral: `${KEG} jetons geven je een vat: een extra leven`, course: 'Elke ronde neemt iemand de stok over' }, worth: `Elke jeton van de Recup is ${JETON} punten waard`, dog: 'Neem Skye de hond mee en Skye ruimt even de weg vrij',
    lap: (n, who) => `Ronde ${n}: ${who} neemt over!`, keg: 'Een vat! Je hebt een extra leven', lost: 'Je vat is weg!', sky: 'Skye ruimt de weg vrij!',
  },
  fr: {
    title: 'Praesidium Run', play: 'Jouer', again: 'Rejouer', best: 'Record', points: 'points', record: 'Nouveau record !', over: 'Aïe !', paused: 'En pause', pause: 'Pause', on: 'Continuer', stop: 'Arrêter', done: 'Bien couru !', course: '24 heures', spiral: 'Spirale', route: 'Parcours', floor: 'Étage', now: 'Tour', laps: 'tours',
    side: { spiral: 'Glisse de côté pour changer de voie', course: 'Glisse de côté pour dépasser les coureurs' }, up: { spiral: 'Glisse vers le haut pour sauter les livres', course: 'Glisse vers le haut pour les barrières' }, down: { spiral: 'Glisse vers le bas sous le tableau blanc', course: 'Glisse vers le bas sous la bannière' },
    how: { spiral: `${KEG} jetons donnent un fût : une vie en plus`, course: 'À chaque tour, un autre prend le témoin' }, worth: `Chaque jeton du Recup vaut ${JETON} points`, dog: 'Prends Skye le chien pour dégager la voie un moment',
    lap: (n, who) => `Tour ${n} : relais à ${who} !`, keg: 'Un fût ! Tu as une vie en plus', lost: 'Ton fût est parti !', sky: 'Skye dégage la voie !',
  },
}

const STYLE = `${PICKER}
body { background: none; font: 16px system-ui, -apple-system, Roboto, sans-serif; color: #fff; -webkit-user-select: none; user-select: none; -webkit-tap-highlight-color: transparent }
canvas { position: fixed; inset: 0; touch-action: none }
#top { position: fixed; top: 14px; left: 16px; right: 16px; display: flex; justify-content: space-between; align-items: start; pointer-events: none; text-shadow: 0 1px 4px #000a }
#score { font-size: 38px; font-weight: 800; line-height: 1; font-variant-numeric: tabular-nums }
#helped { width: 96px; height: 12px; margin-top: 10px; border-radius: 6px; background: #0b1020a0; overflow: hidden } #helped i { display: block; height: 100%; border-radius: 6px; background: #57a5ff }
#pause { position: absolute; top: -4px; right: -4px; width: 48px; height: 48px; padding: 0; border: 0; border-radius: 50%; background: #0b1020cc; pointer-events: auto } #pause::before { content: ''; display: block; width: 6px; height: 18px; margin: auto; border: solid #fff; border-width: 0 5px }
#jetons { margin: 5px 58px 0 0; display: flex; align-items: center; gap: 6px; font-size: 22px; font-weight: 700; font-variant-numeric: tabular-nums }
#who { margin-top: 8px; padding: 0 16px; border-radius: 22px; background: #0b1020cc; font-size: 26px; font-weight: 700; line-height: 44px; width: fit-content }
#jetons::before { content: ''; width: 20px; height: 20px; border-radius: 50%; background: radial-gradient(circle, transparent 0 2.5px, #e3170d 3.5px 7px, #ff6a55 7.5px) }
#news { position: fixed; top: 116px; left: 0; right: 0; margin: 0 auto; width: fit-content; max-width: 80%; padding: 10px 20px; border-radius: 24px; background: #c62a3f; font-weight: 700; text-align: center; pointer-events: none; opacity: 0; transition: opacity .25s }
#news.on { opacity: 1 }
#card { position: fixed; left: 16px; right: 16px; bottom: 16px; max-width: 420px; margin: 0 auto; box-sizing: border-box; padding: 18px 20px 20px; border-radius: 20px; background: #0b1020e6; text-align: center }
#card h1 { margin: 0 0 6px; font-size: 26px } #card p { margin: 0 0 14px; line-height: 1.5 } #card ul { list-style: none; margin: 0 0 14px; padding: 0; line-height: 1.55; font-size: 14.5px }
#card strong { font-size: 44px; line-height: 1.1; display: block; font-variant-numeric: tabular-nums }
#routes { display: flex; gap: 6px; margin: 0 0 12px; padding: 4px; border-radius: 26px; background: #ffffff1f }
#card #routes button { min-height: 44px; font-size: 16px; border-radius: 22px; background: none }
#card #routes button[aria-pressed=true] { background: #fff; color: #0b1020 }
#card button { font: inherit; font-weight: 700; font-size: 18px; width: 100%; min-height: 52px; border: 0; border-radius: 26px; background: #d23850; color: #fff }
#card .plain { margin-top: 8px; background: #ffffff26 }
[hidden] { display: none !important }`

/** So many others are ready to take over in the relay. */
const MATES = 3
const SCALE = 0.43, FAR = 70
/** Industria's running shirt: grey, darker towards the hem, with number 11 and the logo in white. */
const KIT = { color: '#646b6f', low: '#26282b', number: '11', logo: true, paint: RIBBONS[11] }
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
  // A big plant in a pot.
  const plant = new Shapes(), leaf = new THREE.SphereGeometry(1, 7, 5), greens = ['#2f6b34', '#3f8443', '#377a3d', '#4b9450', '#5aa35a']
  plant.add(new THREE.CylinderGeometry(0.34, 0.25, 0.5, 20), '#eceae4', [0, 0.25, 0]).rod(0.35, 0.05, '#d8d5cc', [0, 0.5, 0], [0, 0, 0], 20).rod(0.31, 0.02, '#4b3a2a', [0, 0.525, 0], [0, 0, 0], 16)
  for (const [x, z, high] of [[0, 0, 1.25], [0.08, 0.05, 1], [-0.09, 0.03, 0.85]]) plant.link([x, 0.5, z], [x * 2.4, high, z * 2.4], 0.022, '#6b5a35', 6)
  for (let i = 0; i < 34; i++) {
    const a = i * 2.4, up = i / 34, out = 0.16 + 0.32 * Math.sin(Math.PI * (0.18 + up * 0.75)), y = 0.78 + up * 0.92
    plant.add(leaf.clone().scale(0.075, 0.022, 0.24).translate(0, 0, 0.16), greens[i % 5], [Math.sin(a) * out * 0.55, y, Math.cos(a) * out * 0.55], [0.5 - up * 1.3, 0, 0].map((v, k) => k === 1 ? a : v))
  }

  const books = new Shapes()
  for (const [y, w, color, turn] of [[0.09, 1.04, '#1f3f94', 0.05], [0.27, 0.96, '#15803d', -0.08], [0.44, 0.9, '#b3202f', 0.12]]) {
    const at = (px, pz) => [px * Math.cos(turn) + pz * Math.sin(turn), pz * Math.cos(turn) - px * Math.sin(turn)]
    const [px, pz] = at(0.02, 0)
    books.box(w - 0.06, 0.12, 0.6, '#f4efe0', [px, y, pz], [0, turn, 0])
    for (const s of [-1, 1]) books.box(w, 0.025, 0.68, color, [0, y + s * 0.07, 0], [0, turn, 0])
    const [sx, sz] = at(0, 0.335)
    books.box(w, 0.165, 0.025, color, [sx, y, sz], [0, turn, 0]).box(w * 0.5, 0.05, 0.03, '#f4efe0', [sx, y, sz], [0, turn, 0])
  }

  // Things to slide under: the banner of the 24-hour run, and a whiteboard on wheels.
  const over = (frame, map) => {
    const group = new THREE.Group(), sign = new THREE.Mesh(new THREE.PlaneGeometry(1.2, 0.75), new THREE.MeshStandardMaterial({ map, roughness: 0.6, emissive: '#ffffff', emissiveMap: map, emissiveIntensity: night ? 0.35 : 0.1, side: THREE.DoubleSide }))
    sign.position.set(0, 1.53, 0.02)
    group.add(new THREE.Mesh(frame.geometry(), solid), sign)
    return group
  }
  const gate = new Shapes(), wheels = new Shapes(), grey = '#c3c8d0'
  for (const x of [-0.6, 0.6]) {
    gate.rod(0.045, 1.95, '#e9ebf0', [x, 0.97, 0]).box(0.24, 0.06, 0.5, '#3a3f4d', [x, 0.03, 0])
    wheels.box(0.05, 1.9, 0.05, grey, [x, 1.03, 0]).box(0.06, 0.05, 0.62, grey, [x, 0.12, 0])
    for (const z of [-0.27, 0.27]) wheels.rod(0.055, 0.05, '#23262f', [x, 0.055, z], [0, 0, Math.PI / 2], 14)
  }
  for (const y of [1.13, 1.93]) { gate.box(1.24, 0.06, 0.1, '#b3202f', [0, y, 0]); wheels.box(1.26, 0.045, 0.06, grey, [0, y, 0]) }
  // The tray with pens and an eraser.
  wheels.box(0.8, 0.025, 0.11, grey, [0, 1.13, 0.075]).box(0.16, 0.05, 0.06, '#23262f', [0.24, 1.165, 0.08])
  for (const [x, color] of [[-0.25, '#c62a3f'], [-0.08, '#2348b5'], [0.07, '#15803d']]) wheels.rod(0.014, 0.13, color, [x, 1.155, 0.085], [0, 0, Math.PI / 2], 8)
  const banner = drawn(512, 320, (pen, w, h) => {
    pen.fillStyle = '#f7f7f5'; pen.fillRect(0, 0, w, h)
    pen.fillStyle = '#2348b5'
    for (const y of [0, h - 52]) for (let x = -60; x < w; x += 96) { pen.beginPath(); pen.moveTo(x, y + 52); pen.lineTo(x + 48, y + 52); pen.lineTo(x + 92, y); pen.lineTo(x + 44, y); pen.fill() }
    pen.fillStyle = '#14161d'; pen.font = '900 170px system-ui, sans-serif'; pen.textAlign = 'center'; pen.textBaseline = 'middle'; pen.fillText('24 UREN', w / 2, h / 2 + 8, w - 40)
  })
  // Written on by a student: a formula, a graph and a circuit.
  const lesson = drawn(768, 480, (pen, w, h) => {
    pen.fillStyle = '#fbfcfd'; pen.fillRect(0, 0, w, h)
    pen.lineWidth = 7; pen.lineCap = pen.lineJoin = 'round'
    const line = (color, ...points) => { pen.strokeStyle = color; pen.beginPath(); points.forEach(([x, y]) => pen.lineTo(x, y)); pen.stroke() }
    pen.textBaseline = 'middle'; pen.fillStyle = '#2348b5'; pen.font = 'italic 700 82px Georgia, "Noto Serif", serif'
    pen.save(); pen.translate(40, 88); pen.rotate(-0.03); pen.fillText('F = m · a', 0, 0); pen.restore()
    pen.fillStyle = '#c62a3f'; pen.font = 'italic 700 66px Georgia, "Noto Serif", serif'
    pen.save(); pen.translate(430, 96); pen.rotate(0.02); pen.fillText('U = R · I', 0, 0); pen.restore()
    line('#14161d', [70, 190], [70, 420], [350, 420])
    line('#c62a3f', ...Array.from({ length: 40 }, (_, i) => [74 + i * 6.8, 310 - Math.sin(i / 39 * Math.PI * 3) * 84 * Math.exp(-i / 34)]))
    line('#14161d', [430, 230], [500, 230], [512, 204], [530, 256], [548, 204], [566, 256], [584, 204], [596, 230], [690, 230], [690, 300])
    line('#14161d', [660, 300], [720, 300]); line('#14161d', [672, 324], [708, 324]); line('#14161d', [690, 324], [690, 410], [430, 410], [430, 230])
    pen.fillStyle = '#15803d'; pen.font = '700 58px system-ui, sans-serif'; pen.textAlign = 'center'; pen.fillText('OK!', 560, 335)
  })

  // A crowd barrier that fell on its side, across the lane.
  const fallen = new Shapes()
  barrier(fallen, 1.1)
  const flat = new THREE.Group(), fence = new THREE.Mesh(fallen.geometry(), solid)
  fence.rotation.set(0, Math.PI / 2, 0)
  flat.add(fence)
  flat.rotation.x = 1.15
  flat.position.set(0, 0.06, -0.45)
  const barriers = new THREE.Group()
  barriers.add(flat)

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
  return { plant: one(plant), books: one(books), keg: new THREE.Mesh(keg.geometry(), steel), whiteboard: over(wheels, lesson), finish: over(gate, banner), barrier: barriers, coin }
}

// ---- The game ----

/** Shows the game. `look` is the own figure of a praesidium member, and `team` are the looks of the whole praesidium. `who` is the id of the last one that was chosen. `best` is the record in points so far, and `bestLaps` the one of the 24-hour run in tenths of a lap; the app hears about a new one. False when this phone can't show 3D. */
window.play = ({ look = null, team = [], who: last = -1, best = 0, bestLaps = 0, lang = 'en', night = false }) => {
  const words = WORDS[lang] ?? WORDS.en
  let renderer
  try { renderer = new THREE.WebGLRenderer({ antialias: true, powerPreference: 'high-performance' }) } catch { return false }
  let sharp = Math.min(window.devicePixelRatio, 2)
  renderer.setPixelRatio(sharp)
  renderer.toneMapping = THREE.NeutralToneMapping
  document.documentElement.lang = lang
  const page = (name, inside = {}) => Object.assign(document.createElement(name), inside)
  const canvas = renderer.domElement, top = page('div', { id: 'top', hidden: true }), points = page('div', { id: 'score' }), jetons = page('div', { id: 'jetons' }), who = page('div', { id: 'who' }), card = page('div', { id: 'card' }), news = page('div', { id: 'news', role: 'status' })
  const left = page('div')
  const hold = page('button', { id: 'pause', ariaLabel: words.pause, onclick: () => pause() })
  // How long Skye still helps.
  const helped = page('div', { id: 'helped', hidden: true })
  helped.append(page('i'))
  left.append(points, who, helped)
  top.append(left, jetons, hold)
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

  // Figures that weren't drawn yet, and the one that is being made, bit by bit.
  const fresh = []
  let job = null
  /** Goes on for so many milliseconds with making the others. */
  const work = (time) => {
    for (const until = performance.now() + time; performance.now() < until;) {
      if (route.kit) job ??= mates.length < MATES && queue.length && entered > 3 * mates.length ? join() : entered < RACERS ? enter() : null
      else job ??= met < COUNT ? meet() : null
      if (!job) return
      if (job.next().done) job = null
    }
  }

  // The feet of the figure are on the ground of `runner`.
  const runner = new THREE.Group(), closet = new Map()
  let parts
  scene.add(runner)
  /** A figure in its own shirt or in the running shirt. Keeps the last ones, so swiping back and forth is smooth. */
  const suited = (one, kit) => {
    const key = `${one.id} ${kit}`, found = closet.get(key) ?? finished(fitted(kit ? { ...one.look, run: KIT } : one.look, one.name, { simple: true }))
    closet.delete(key)
    closet.set(key, found)
    if (closet.size > 6) { const [old, { figure }] = closet.entries().next().value; closet.delete(old); if (figure !== parts?.figure) forget(figure) }
    return found
  }
  /** The figure in its own shirt, or in Industria's grey running shirt. */
  const dress = (kit) => {
    // Whoever took over in the last game goes back in the queue.
    gone()
    if (parts) quit(parts)
    queue = [...queue, parts?.one].filter((one) => one && one !== me)
    for (const mate of mates.splice(0)) if (mate.one && mate.one !== me) mates.push(mate); else quit(mate)
    parts = suited(me, kit)
    runner.add(parts.figure)
  }
  // The others of Industria in the relay. A few wait in front of the stand, and the next ones are made while you run. Whoever has run goes to the back of the queue, so everyone gets a turn.
  const all = characters(look, team), mates = []
  let me = firstOf(all, last), queue = all.filter((one) => one !== me).map((one) => [Math.random(), one]).sort(([a], [b]) => a - b).map(([, one]) => one)
  /** Without `one`, it's the figure that was chosen to play with. That one stays. */
  const quit = (mate) => { mate.figure.removeFromParent(); if (mate.one) forget(mate.figure) }
  function* join() {
    const one = queue.shift(), mate = one === me ? suited(me, true) : { ...yield* fitted({ ...one.look, run: KIT }, one.name, { rough: true }), one }
    // Meanwhile someone may have swiped to this one.
    if (one === me && mate.one) return forget(mate.figure)
    fresh.push(mate.figure)
    mates.push(mate)
  }
  /** Someone else runs. */
  const become = (one, by) => {
    queue.push(me)
    me = one
    tellApp('who', one.id)
    // The next one comes in from the side.
    drag = by * 2.2
    latest = clock
    dress(!!route.kit)
  }
  const waiting = new THREE.Group(), leaving = new THREE.Group()
  scene.add(waiting, leaving)
  let swapped = -99, beside = 0.8, leaver = null
  /** The one who has run is out of sight. */
  const gone = () => { if (leaver) { quit(leaver); leaver = null } }
  /** The next runner has the baton and is the one to play with. */
  const handOver = () => {
    gone()
    leaver = parts
    leaving.add(leaver.figure)
    queue.push(leaver.one ?? me)
    parts = mates.shift()
    runner.add(parts.figure)
    swapped = run.z
  }
  const running = (one, swing, reach) => {
    one.leg.rotation.x = swing * 0.95; one.legLeft.rotation.x = -swing * 0.95
    one.arm.rotation.set(-swing * 0.9 * (1 - Math.abs(reach)) - reach * 1.5, 0, -0.1); one.armLeft.rotation.set(swing * 0.9, 0, 0.24)
    one.forearm.rotation.set(-1.25 * (1 - Math.abs(reach)), 0, 0.12); one.forearmLeft.rotation.x = -1.25 * Math.min(1, Math.abs(swing) * 9)
    one.head.rotation.set(0, 0, 0); one.hand.rotation.y = 0
    one.figure.position.y = 3.6 * SCALE + Math.abs(swing) * 0.07
  }
  /** The one who waits starts to run and holds a hand out, and the one who's done slows down at the side. Gives how much of the way to its place the new runner still has to go. */
  const relay = () => {
    const live = mode === 'run' || mode === 'paused' || mode === 'fallen', laps = Math.max(1, Math.ceil((run.z - route.line) / route.lap)), left = route.line + laps * route.lap - run.z, next = mates[0]
    waiting.visible = !!route.kit && !!mates.length && live && left < 75
    if (waiting.visible) {
      // Next to the lane of the other, where the baton can be seen.
      if (left > 9) beside = run.lane > 0 ? -0.8 : 0.8
      if (next.figure.parent !== waiting) { waiting.clear(); waiting.add(next.figure) }
      // Stands still 6 metres before the line, and runs once the other is close.
      const away = left > 10 ? left - 6 : 1 + 3 * left / 10, go = smooth(10, 7, left), side = 1.85 + (run.x + beside - 1.85) * smooth(9, 3, left), spot = route.at(away, side, 0)
      waiting.position.copy(spot)
      waiting.rotation.y = spot.turn + Math.PI
      running(next, go * Math.sin(stride + 1), -smooth(6, 2, left))
      next.baton.visible = false
      parts.baton.visible = true
    }
    const since = run.z - swapped
    if (since >= 9) gone()
    leaving.visible = !!route.kit && live && !!leaver
    if (leaving.visible) {
      const spot = route.at(-since * 0.75, run.x + (-Math.sign(beside) * 2 - run.x) * smooth(0, 5, since), 0)
      leaving.position.copy(spot)
      leaving.rotation.y = spot.turn + Math.PI
      running(leaver, Math.sin(stride) * 0.7, 0.8 * (1 - smooth(0, 3, since)))
      leaver.baton.visible = false
      parts.baton.visible = true
    }
    return since < 6 && live ? 1 - smooth(0, 6, since) : 0
  }
  function* fitted(look, name, detail) {
    const figure = yield* joining(yield* building(look, detail)), eyes = []
    figure.traverse((o) => { o.castShadow = o.receiveShadow = false; if (o.name === 'eye') eyes.push(o) })
    figure.scale.setScalar(SCALE)
    figure.position.y = 3.6 * SCALE
    return { name, figure, eyes, ...Object.fromEntries(['arm', 'armLeft', 'forearm', 'forearmLeft', 'hand', 'leg', 'legLeft', 'head', 'baton'].map((name) => [name, figure.getObjectByName(name)])) }
  }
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
  const sky = new Skye('Skye')
  sky.dog.add(shadow(0.75, 1.1))
  scene.add(sky.root)
  const below = shadow(1.1, 0.9)
  scene.add(below)

  // The other runners in the 24-hour run. Each team has only one on the course.
  let entered = 0
  const racers = [], enter = function* () { const one = yield* racer(entered++); racers.push(one); fresh.push(one) }
  const race = () => {
    const one = new THREE.Group(), place = one.place = new THREE.Group()
    place.scale.setScalar(0.4)
    one.add(place, shadow(1, 0.85))
    return one
  }
  const start = (one) => {
    const busy = new Set([...shown.values()].map((other) => other.runner)), free = () => racers.filter((other) => !busy.has(other))
    while (!free().length && entered < RACERS) finished(enter())
    // Someone who has a reason to look around, or one of those who weren't seen for the longest time.
    one.runner = free().find(({ userData, seen = -99 }) => userData.likes === parts.name && clock - seen > 40) ?? pick(free().sort((a, b) => (a.seen ?? 0) - (b.seen ?? 0)).slice(0, 3))
    one.runner.seen = clock
    one.place.clear()
    one.place.add(one.runner)
    one.start = Math.random() * 6
    one.out = undefined
  }
  /** The side of the figure where the one who gets a kiss runs: where there's a lane. */
  const kissSide = (thing) => -run.lane || (thing.z % 2 < 1 ? -1 : 1)
  /** How close they are, from 0 to 1. */
  const kissing = ({ kissed }) => smooth(0.1, 0.35, kissed) * (1 - smooth(0.7, 0.95, kissed))
  const hearts = new THREE.Group(), heart = drawn(128, 128, (pen) => {
    pen.fillStyle = '#e5304f'
    pen.beginPath(); pen.moveTo(64, 112); pen.bezierCurveTo(-24, 52, 26, -8, 64, 34); pen.bezierCurveTo(102, -8, 152, 52, 64, 112); pen.fill()
  })
  hearts.visible = false
  for (let i = 0; i < 5; i++) hearts.add(new THREE.Sprite(new THREE.SpriteMaterial({ map: heart, transparent: true, depthWrite: false })))
  scene.add(hearts)
  /** Hearts that rise from between the two. */
  const love = (thing) => {
    hearts.visible = !!thing
    if (thing) hearts.children.forEach((one, i) => {
      const t = (thing.kissed - 0.25 - i * 0.12) / 0.9, size = 0.3 * smooth(0, 0.25, t) * (1 - i % 3 * 0.18)
      one.visible = t > 0 && t < 1
      one.scale.setScalar(size)
      one.material.opacity = 1 - smooth(0.6, 1, t)
      one.position.copy(route.at(0, run.x + kissSide(thing) * 0.31 + Math.sin(i * 2.4 + t * 4) * 0.22, 1.75 + t * 0.95))
    })
  }
  /** Runs along and goes around what's in the way, or jumps over a barrier and slides under the banner if there's no room. After a fall the others run on. */
  const jog = (one, thing, on) => {
    const [, arm, armLeft, leg, legLeft] = one.runner.children, t = (run.z * run.pace + on) * 1.9 + one.start, swing = Math.sin(t)
    const way = dodge(run, thing), apart = way ? way.far - on : 0, near = way && !way.side ? Math.max(0, 1 - (apart / 1.7) ** 2) : 0
    const hop = way?.still.kind === 'low' ? near : 0, low = way?.still.kind === 'high' ? Math.min(1, near * 2.5) : 0
    // To the lane next to it and back.
    const out = way ? way.side * smooth(5.5, 1.8, Math.abs(apart)) : 0
    one.position.copy(route.at(ahead(run, thing) + on, (thing.lane + out) * LANE, 0))
    one.rotation.z = (out - (one.out ?? out)) * -1.2
    one.out = out
    leg.rotation.x = swing * 0.95; legLeft.rotation.x = -swing * 0.95
    arm.rotation.set(-swing * 0.9, 0, 0); armLeft.rotation.set(swing * 0.9, 0, 0)
    // An easter egg: some runners watch one member of the praesidium go by, and get a kiss when they meet.
    const { head, likes } = one.runner.userData
    thing.fan = !!likes && parts.name === likes
    if (thing.kissed !== undefined) {
      // Next to the figure for a moment, and then left behind.
      const side = kissSide(thing), close = smooth(0, 0.22, thing.kissed), x = thing.lane * LANE + (run.x + side * 0.62 - thing.lane * LANE) * close
      one.position.copy(route.at(-Math.max(0, thing.kissed - 0.95) * 7, x, 0))
      one.rotation.z = side * 0.1 * kissing(thing)
      head.rotation.y += (side * 0.3 - head.rotation.y) * 0.3
      one.place.rotation.set(0, Math.PI, 0)
      one.place.position.y = 3.6 * 0.4 + Math.abs(swing) * 0.07
      return
    }
    const far = ahead(run, thing) + on, beside = (thing.lane - run.lane) * LANE
    if (head) {
      const look = parts.name === likes ? Math.sign(beside || 1) * Math.min(2.4, Math.PI - Math.atan2(Math.abs(beside), far)) * smooth(16, 12, far) : 0
      head.rotation.y += (look - head.rotation.y) * 0.16
    }
    one.place.rotation.set(low * 1.2, Math.PI + low * 0.7, 0)
    one.place.position.y = 3.6 * 0.4 * Math.cos(low * 1.2) + low * 0.36 + hop * 0.95 + Math.abs(swing) * 0.07 * (1 - low)
  }

  // Two students who stand talking, others each time. They're made one by one.
  const students = [], said = [], pick = (list) => list[Math.floor(Math.random() * list.length)]
  let met = 0
  const meet = function* () { students.push(yield* student(met++)) }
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
    while (students.length < 2) finished(meet())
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

  const alive = { talk: { make: talk, fill: chat }, racer: { make: race, fill: start } }

  // Things in the way are used again after they're gone.
  const spare = {}, shown = new Map()
  const place = (thing, kind) => {
    let object = shown.get(thing)
    if (!object) {
      object = spare[kind]?.pop()
      if (!object) { object = alive[kind]?.make() ?? new THREE.Group(); if (made[kind]) object.add(made[kind].clone()); if (made[kind] && kind !== 'coin') object.add(shadow(1.5, kind === 'whiteboard' || kind === 'finish' ? 0.6 : 1.3)); object.rotation.order = 'YXZ'; scene.add(object) }
      object.userData.kind = kind
      alive[kind]?.fill(object)
      shown.set(thing, object)
    }
    const on = thing.pace && mode === 'fallen' ? since * 4 : 0, away = ahead(run, thing) + on, spot = route.at(away, thing.lane * LANE, kind === 'coin' ? thing.y : 0)
    object.position.copy(spot)
    object.rotation.set(route.climb, spot.turn + (kind === 'coin' ? clock * 3 + thing.z * 0.4 : 0), 0)
    if (kind === 'talk') gesture(object)
    if (kind === 'racer') jog(object, thing, on)
    // Skye took it away: it flies off to the side. People only jump aside.
    if (thing.gone !== undefined) {
      const { gone } = thing, side = thing.lane || (thing.z % 2 < 1 ? -1 : 1)
      object.position.copy(route.at(away, thing.lane * LANE + side * gone * 5, gone * 6 - gone * gone * 7))
      if (kind !== 'talk') { object.rotation.z = -side * gone * 5; object.rotation.x += gone * 3 }
    }
    // Out of the way of the camera.
    object.visible = (thing.kissed < 1.17 || away > -1.6) && !(thing.gone > 0.85)
    return object
  }

  const choosing = () => mode === 'ready' || mode === 'over' || mode === 'record'
  /** How many pixels are free above the card. */
  const measure = () => { free = Math.max(120, (innerHeight || 300) - (card.hidden ? 0 : card.offsetHeight + 16 + 74)) }
  let free = 300, swiping, drag = 0, lift = 0, rolled = 0, flying = 0, told = 0
  const tell = (text) => { news.textContent = text; news.classList.add('on'); told = 2.2 }
  let run = newRun(), mode = 'ready', since = 0, clock = 0, stride = 0, facing = 0, lie = 0, shake = 0, bent = 0, aside = 0, slow = 0, latest = 0, seen = ''
  const show = (title, inside, button) => {
    card.replaceChildren(page('h1', { textContent: title }), ...inside, Object.assign(page('button', { textContent: button }), { onclick: go }))
    card.hidden = false
    measure()
  }
  // Once you know the route, there's more room for the figure.
  const ready = () => show(words.title, [...(record() ? [] : [list(how())]), ...(record() ? [page('p', { textContent: `${words.best}: ${result(record())}` })] : []), choice()], words.play)
  const how = () => [words.side[name], words.up[name], words.down[name], ...(route.kit ? [] : [words.worth]), words.how[name], ...(route.kit ? [] : [words.dog])]
  /** The record of this route. The 24-hour run counts laps, in tenths. */
  const record = () => route.kit ? bestLaps : best
  const result = (count) => route.kit ? `${(count / 10).toLocaleString(lang, { minimumFractionDigits: 1 })} ${words.laps}` : `${count}`
  /** The two buttons to choose where to run. */
  const choice = () => {
    const row = page('div', { id: 'routes', role: 'group', ariaLabel: words.route }), buttons = ['spiral', 'course'].map((to) => page('button', { textContent: words[to], ariaPressed: String(to === name), onclick: () => {
      take(to)
      if (mode === 'ready') ready()
      else for (const b of buttons) b.ariaPressed = String(b.textContent === words[to])
    } }))
    row.append(...buttons)
    const both = page('div')
    swiping = picker(all, me, lang, become)
    both.append(row, swiping.element)
    return both
  }
  /** Goes to a route. Each one is made the first time it's needed. */
  function take(to) {
    if (route) scene.remove(route.root)
    name = to
    route = routes[to] ??= to === 'course' ? new Course(night) : new Spiral(night, words.floor)
    scene.add(route.root)
    dress(!!route.kit)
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
    if (mode !== 'paused') { run = newRun(Math.random, { pace: route.pace, jetons: !route.kit, relay: route.kit ? { at: route.line, every: route.lap } : null }); swapped = -99; seen = ''; jetons.hidden = !!route.kit; who.hidden = !route.kit; dress(!!route.kit); who.textContent = parts.name; since = 0; route.go(0, 0) }
    mode = 'run'
    card.hidden = true
    top.hidden = hold.hidden = false
  }
  function pause() {
    if (mode !== 'run') return
    mode = 'paused'
    hold.hidden = true
    show(words.paused, [], words.on)
    card.append(page('button', { className: 'plain', textContent: words.stop, onclick: () => finish(words.done) }))
    measure()
  }
  function finish(title = words.over) {
    const count = route.kit ? laps(run) : score(run), better = count > record(), event = route.kit ? 'laps' : 'best'
    if (better) {
      if (route.kit) bestLaps = count; else best = count
      tellApp(event, count)
    }
    mode = better ? 'record' : 'over'
    // Room to stand up again.
    run.things = []
    run.coins = []
    run.sky = null
    top.hidden = true
    show(better ? words.record : title, [page('strong', { textContent: result(count) }), page('p', { textContent: route.kit ? `${words.best}: ${result(bestLaps)}` : `${words.points}, ${words.best.toLowerCase()} ${best}` }), choice()], words.again)
  }

  const act = { ArrowLeft: () => move(run, -1), ArrowRight: () => move(run, 1), ArrowUp: () => jump(run), ArrowDown: () => slide(run) }
  addEventListener('keydown', (e) => { if (mode === 'run' && act[e.key]) { act[e.key](); e.preventDefault() } })
  // A swipe counts as soon as it's clear where it goes, and only once until the finger is lifted.
  let from = null, held = 0
  canvas.addEventListener('pointerdown', (e) => { from = [e.clientX, e.clientY]; canvas.setPointerCapture(e.pointerId) })
  canvas.addEventListener('pointermove', (e) => {
    if (!from) return
    const x = e.clientX - from[0], y = e.clientY - from[1]
    if (choosing()) { held = x; drag = x / 80; return }
    if (mode !== 'run') return
    if (Math.max(Math.abs(x), Math.abs(y)) < 26) return
    act[Math.abs(x) > Math.abs(y) ? (x < 0 ? 'ArrowLeft' : 'ArrowRight') : y < 0 ? 'ArrowUp' : 'ArrowDown']()
    from = null
  })
  for (const name of ['pointerup', 'pointercancel']) canvas.addEventListener(name, () => { if (from && choosing() && Math.abs(held) > 40) swiping.turn(held < 0 ? 1 : -1); from = null; held = 0 })
  document.addEventListener('visibilitychange', () => { if (document.hidden) pause() })

  function fit() {
    renderer.setSize(innerWidth || 300, innerHeight || 300)
    camera.aspect = (innerWidth || 300) / (innerHeight || 300)
    // All three lanes fit on a narrow phone.
    camera.fov = Math.max(52, Math.min(80, 2 * Math.atan(0.37 / camera.aspect) * 180 / Math.PI))
    camera.updateProjectionMatrix()
    measure()
  }
  addEventListener('resize', fit)
  fit()

  const near = (value, to, speed, time) => value + (to - value) * (1 - Math.exp(-speed * time))
  function draw(time) {
    clock += time
    let moved = 0
    const crew = route.kit ? racers : students
    // Swiping to the next one is smooth when that figure is already there.
    const busy = mode === 'run' || mode === 'fallen'
    if (!busy && clock > 0.6 && clock - latest > 0.4) {
      latest = clock
      const next = [1, -1].map((by) => all[(all.indexOf(me) + by + all.length) % all.length]).find((one) => !closet.has(`${one.id} ${!!route.kit}`))
      if (next) suited(next, !!route.kit)
    }
    if (busy || clock > 0.6) work(busy ? 2.5 : 8)
    route.live?.(clock)
    const lead = relay()
    const { arm, armLeft, forearm, forearmLeft, hand, leg, legLeft, head, eyes } = parts
    if (mode === 'run') {
      const before = run.z, events = step(run, time)
      route.go(run.z - before, run.z)
      stride += (run.z - before) * 1.75
      const lap = (z) => Math.floor((z - route.line) / route.lap) + 1
      if (route.kit && lap(run.z) > lap(before) && lap(before) > 0) {
        // Without the others you run on yourself.
        if (mates.length) handOver()
        who.textContent = parts.name
        tell(mates.length ? words.lap(lap(run.z), parts.name) : `${words.now} ${lap(run.z)}`)
      }
      if (events.includes('keg')) { tell(words.keg); flying = 0 }
      if (events.includes('sky')) tell(words.sky)
      if (events.includes('lost')) { tell(words.lost); flying = 0.001; shake = 1 }
      if (events.includes('hit')) { mode = 'fallen'; since = 0; shake = 1 }
      const text = route.kit ? `${words.now} ${Math.max(1, lap(run.z))}` : `${score(run)} ${run.jetons}`
      if (text !== seen) { seen = text; points.textContent = route.kit ? text : score(run); jetons.textContent = run.jetons }
      moved = run.z - before
      helped.hidden = !run.help
      helped.firstChild.style.width = `${run.help / SKY * 100}%`
    } else since += time
    if (mode === 'fallen' && since > 0.9) finish()

    const running = mode === 'run' || mode === 'paused', still = choosing()
    // Turns to the player before and after the game.
    facing = near(facing, still ? route.stand.side * 0.9 + 0.25 * Math.sin(clock * 0.6) : Math.PI, 9, time)
    const sliding = running && run.slide > 0 && run.y < 0.3
    lie = near(lie, mode === 'fallen' ? 1.35 : sliding ? 1.5 : 0, sliding ? 22 : 12, time)
    const cheer = mode === 'record' ? Math.abs(Math.sin(since * 5)) * 0.35 : 0, step2 = running && run.y === 0 && !sliding ? Math.abs(Math.sin(stride)) * 0.07 : 0
    // Where the figure is seen: in its lane, or before and after the game at its own spot.
    standing = near(standing, still ? 1 : 0, still ? 4 : 9, time)
    if (!from || !still) drag = near(drag, 0, 9, time)
    const x = run.x + ((route.stand.x ?? run.x) - run.x) * standing + lead * beside
    runner.position.set(x + (still ? drag : 0), run.y + lift + step2 + cheer + Math.sin(Math.min(lie, 1.57)) * 0.42, (sliding || mode === 'fallen' ? -0.35 * lie : 0) - lead)
    parts.figure.position.y = 3.6 * SCALE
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
    const kissed = running ? run.things.find((thing) => thing.kissed < 1.4) : null, peck = kissed ? kissing(kissed) * kissSide(kissed) : 0
    head.rotation.y -= peck * 1.25
    runner.position.x += peck * 0.1
    love(kissed)
    const blink = Math.max(0, 1 - Math.abs((clock * 1000 % 3700) - 110) / 90)
    for (const eye of eyes) eye.scale.y = mode === 'fallen' ? 0.12 : 1 - blink * 0.88
    below.position.set(x + (still ? drag : 0), below.position.y, -lead)
    // Holds the baton out to the next runner.
    const reach = route.kit && mates.length && mode === 'run' ? smooth(5, 1.5, (route.line - run.z) % route.lap + (run.z > route.line ? route.lap : 1e3)) : 0
    if (reach && !sliding) { arm.rotation.x += (-1.5 - arm.rotation.x) * reach; forearm.rotation.x *= 1 - reach }
    // To pass under the whiteboard, the figure slides down behind the keg and pushes it along with its feet. Then it hops back on.
    lift = near(lift, run.keg && !still && !sliding ? 0.55 : 0, sliding ? 16 : 18, time)
    rolled = near(rolled, run.keg && sliding ? 0.95 : 0, sliding ? 20 : 8, time)
    if (flying) flying += time
    if (flying > 1.2 || still) flying = 0
    keg.visible = run.keg && !still || flying > 0
    if (flying) { const spot = route.at(flying * 9, x + flying * 1.4, 0.28 + flying * 5 - flying * flying * 6); keg.position.copy(spot); keg.rotation.x -= time * 16; keg.rotation.z += time * 5 }
    else { keg.position.set(x, (sliding ? 0 : run.y) + 0.28, -rolled); keg.rotation.set(-(stride / 1.75 + rolled) / 0.28, 0, 0) }
    runner.visible = !run.safe || !!kissed || mode !== 'run' || Math.sin(clock * 38) > -0.3
    if (told && (told -= time) <= 0) { told = 0; news.classList.remove('on') }
    below.rotation.x = route.climb
    below.scale.setScalar(1 - Math.min(0.5, run.y * 0.35))

    if (!route.kit) sky.live(run, route, { time, clock, x, stride, moved, busy: !still })
    else sky.root.visible = false
    const used = new Set()
    for (const thing of run.things) used.add(place(thing, route.looks[thing.kind] ?? thing.kind))
    for (const coin of run.coins) if (!coin.taken) used.add(place(coin, 'coin'))
    for (const [thing, object] of shown) if (!used.has(object)) { object.visible = false; (spare[object.userData.kind] ??= []).push(object); shown.delete(thing) }

    shake = Math.max(0, shake - time * 2.5)
    // Close by to look at the figure, and from behind and above to run. The card covers the lower part of the page.
    const [y, z, ahead] = still ? [route.stand.eye, Math.max(4.4, 2.35 * innerHeight / free), 1.25] : [3.05, 5.3, 1.25], quick = still ? 3 : 5
    eye2.set(near(eye2.x, (x - lead * beside) * (still ? 1 : route.follow), 9, time), near(eye2.y, y + lift * 0.5, quick, time), near(eye2.z, z, quick, time))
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
    // The figure stands in the middle of the room above the card.
    up2 = near(up2, still ? (innerHeight - free) / 2 : 0, quick, time)
    if (Math.abs(up2) > 0.5) camera.setViewOffset(innerWidth, innerHeight, 0, up2, innerWidth, innerHeight); else camera.clearViewOffset()
    // Sends a new figure to the graphics chip ahead of time, behind the camera, so it doesn't stutter when it appears.
    const early = fresh.shift(), hidden = early && !early.parent, seenAnyway = (on) => early.traverse((o) => { o.frustumCulled = !on })
    const { y: height } = early?.position ?? {}
    if (hidden) { seenAnyway(true); early.position.y = -40; scene.add(early) }
    renderer.render(scene, camera)
    if (hidden) { seenAnyway(false); scene.remove(early); early.position.y = height }
  }
  const eye2 = new THREE.Vector3(0, 1.5, 4.6), look2 = new THREE.Vector3(0, 0.25, 0)
  let turned = 0, standing = 1, up2 = 0

  let before = performance.now()
  if (!window.still) renderer.setAnimationLoop((now) => {
    const time = (now - before) / 1000
    before = now
    // A slow phone gets a less sharp picture, so the game stays smooth.
    if (mode === 'run' && time < 0.25) slow = slow * 0.97 + time * 0.03
    if (slow > 0.021 && sharp > 0.75) { sharp = Math.max(0.75, sharp * 0.8); slow = 0.016; renderer.setPixelRatio(sharp) }
    draw(Math.min(0.05, time))
  })
  if (window.still) window.game = { draw, go, act, pause, take, get run() { return run }, get mode() { return mode }, renderer }
  take('spiral')
  ready()
  return true
}
