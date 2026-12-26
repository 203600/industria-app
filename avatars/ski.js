// The ski area of Les Sybelles, to get to know it: you start at the hotel, ski down the real slopes, choose where to go where they part, and take the real lifts up.
// The rules are in slope.js, the mountain in resort.js and the map in skimap.js.
import * as THREE from 'three'
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js'
import { buildFigure } from './figure.js'
import { COLORS, GAPS, Mountain, chalets, height, hotel, labels, lifts, load, runs } from './resort.js'
import { Shapes, drawn, forget, joined } from './shapes.js'
import { PLANNER, planner } from './planner.js'
import { SkiMap } from './skimap.js'
import { change, newRide, step } from './slope.js'
import { PICKER, characters, firstOf, inSuit, picker, tellApp } from './students.js'

const WORDS = {
  en: {
    hotel: 'Résidence Les Fermes', here: (y) => `Your hotel in Saint-Sorlin-d’Arves, at ${y} m. Where do you go?`, look: 'Ski map', slope: 'Slope', begin: 'Start here', back: 'Go back', home: 'To the hotel', homeward: 'Hotel',
    colors: { green: 'Green slopes', blue: 'Blue slopes', red: 'Red slopes', black: 'Black slopes' }, done: (n, all) => `${n} of ${all} slopes done`,
    skis: 'Skis', board: 'Snowboard', brake: 'Brake', fast: 'Faster', how: 'Hold left or right to turn, and use the buttons to brake or go faster. Where slopes part, tap where you want to go.', in: (m) => `In ${m} m`, end: (name) => `At the end of ${name}`, top: (name) => `At the top of ${name}`, where: (y) => `${y} m high. Where do you go?`, down: 'Slopes', up: 'Lifts', min: 'min', skip: 'Skip', to: 'to', link: 'Connection',
    paused: 'Paused', pause: 'Pause', go: 'Go on', loading: 'The snow is falling…', nowhere: 'No slope or lift close by. Choose one on the map.',
    kinds: { park: 'Snowpark with jumps, boxes and rails. How many there are is real, where each one stands is made up.', cross: 'Boardercross with banked turns.', moguls: 'With moguls.' }, short: { park: 'snowpark', cross: 'boardercross', moguls: 'moguls' }, jump: (m) => `Jump of ${m} m!`, game: 'Game', gameText: 'Ski from your hotel and get to know the slopes.', navigator: 'Navigator', navigatorText: 'Find your way to a slope, a lift or a village, also on the mountain.', plan: 'Plan a route', here2: 'Route here', then: 'Then', arrived: (name) => `You’re there: ${name}`, newWay: 'New route', noWay: 'No route from here. Choose your own way.', choose: 'Game or navigator', open: 'The game doesn’t show what’s open or closed. On the mountain, always follow the signs and the resort’s own map.', credit: 'Slopes, lifts and buildings: © OpenStreetMap contributors. Heights: Copernicus EU-DEM.',
  },
  nl: {
    hotel: 'Résidence Les Fermes', here: (y) => `Jullie hotel in Saint-Sorlin-d’Arves, op ${y} m. Waar ga je heen?`, look: 'Pistekaart', slope: 'Piste', begin: 'Begin hier', back: 'Terug', home: 'Naar het hotel', homeward: 'Hotel',
    colors: { green: 'Groene pistes', blue: 'Blauwe pistes', red: 'Rode pistes', black: 'Zwarte pistes' }, done: (n, all) => `${n} van ${all} pistes gedaan`,
    skis: 'Ski’s', board: 'Snowboard', brake: 'Remmen', fast: 'Sneller', how: 'Houd links of rechts vast om te draaien, en rem of versnel met de knoppen. Tik bij een splitsing op waar je heen wilt.', in: (m) => `Over ${m} m`, end: (name) => `Aan het einde van ${name}`, top: (name) => `Boven aan ${name}`, where: (y) => `Op ${y} m. Waar ga je heen?`, down: 'Pistes', up: 'Liften', min: 'min', skip: 'Overslaan', to: 'naar', link: 'Verbinding',
    paused: 'Gepauzeerd', pause: 'Pauze', go: 'Verder', loading: 'De sneeuw valt…', nowhere: 'Geen piste of lift dichtbij. Kies er een op de kaart.',
    kinds: { park: 'Snowpark met schansen, boxen en rails. Hoeveel er zijn klopt, waar ze precies staan is verzonnen.', cross: 'Boardercross met kombochten.', moguls: 'Met buckels.' }, short: { park: 'snowpark', cross: 'boardercross', moguls: 'buckels' }, jump: (m) => `Sprong van ${m} m!`, game: 'Spel', gameText: 'Ski vanaf jullie hotel en leer de pistes kennen.', navigator: 'Navigator', navigatorText: 'Vind je weg naar een piste, een lift of een dorp, ook op de berg.', plan: 'Plan een route', here2: 'Route hierheen', then: 'Daarna', arrived: (name) => `Je bent er: ${name}`, newWay: 'Nieuwe route', noWay: 'Geen route vanaf hier. Kies zelf je weg.', choose: 'Spel of navigator', open: 'Het spel toont niet wat open of dicht is. Volg op de berg altijd de borden en de kaart van het skigebied zelf.', credit: 'Pistes, liften en gebouwen: © OpenStreetMap-bijdragers. Hoogtes: Copernicus EU-DEM.',
  },
  fr: {
    hotel: 'Résidence Les Fermes', here: (y) => `Votre hôtel à Saint-Sorlin-d’Arves, à ${y} m. Où vas-tu ?`, look: 'Plan des pistes', slope: 'Piste', begin: 'Commencer ici', back: 'Retour', home: 'À l’hôtel', homeward: 'Hôtel',
    colors: { green: 'Pistes vertes', blue: 'Pistes bleues', red: 'Pistes rouges', black: 'Pistes noires' }, done: (n, all) => `${n} pistes descendues sur ${all}`,
    skis: 'Skis', board: 'Snowboard', brake: 'Freiner', fast: 'Plus vite', how: 'Appuie à gauche ou à droite pour tourner, et freine ou accélère avec les boutons. Aux croisements, touche où tu veux aller.', in: (m) => `Dans ${m} m`, end: (name) => `Au bout de ${name}`, top: (name) => `En haut de ${name}`, where: (y) => `À ${y} m. Où vas-tu ?`, down: 'Pistes', up: 'Remontées', min: 'min', skip: 'Passer', to: 'vers', link: 'Liaison',
    paused: 'En pause', pause: 'Pause', go: 'Continuer', loading: 'La neige tombe…', nowhere: 'Ni piste ni remontée tout près. Choisis sur le plan.',
    kinds: { park: 'Snowpark avec sauts, box et rails. Leur nombre est réel, leur emplacement exact est inventé.', cross: 'Boardercross avec virages relevés.', moguls: 'Avec des bosses.' }, short: { park: 'snowpark', cross: 'boardercross', moguls: 'bosses' }, jump: (m) => `Saut de ${m} m !`, game: 'Jeu', gameText: 'Skie depuis votre hôtel et découvre les pistes.', navigator: 'Navigateur', navigatorText: 'Trouve ton chemin vers une piste, une remontée ou un village, aussi en montagne.', plan: 'Planifier un itinéraire', here2: 'Itinéraire ici', then: 'Ensuite', arrived: (name) => `Tu y es : ${name}`, newWay: 'Nouvel itinéraire', noWay: 'Pas d’itinéraire d’ici. Choisis ton chemin.', choose: 'Jeu ou navigateur', open: 'Le jeu ne montre pas ce qui est ouvert ou fermé. En montagne, suis toujours les panneaux et le plan de la station.', credit: 'Pistes, remontées et bâtiments : © contributeurs OpenStreetMap. Altitudes : Copernicus EU-DEM.',
  },
}

const STYLE = `${PICKER}${PLANNER}
body { background: #dfe8f6; font: 16px system-ui, -apple-system, Roboto, sans-serif; color: #fff; -webkit-user-select: none; user-select: none; -webkit-tap-highlight-color: transparent }
canvas { position: fixed; inset: 0; width: 100%; height: 100%; touch-action: none }
#top { position: fixed; top: 14px; left: 14px; right: 14px; display: flex; justify-content: space-between; align-items: start; gap: 10px; pointer-events: none; font-variant-numeric: tabular-nums }
#top > div { padding: 8px 16px; border-radius: 18px; background: #0b1020cc; font-size: 15px; font-weight: 700 }
#name { display: flex; align-items: center; gap: 8px; font-size: 20px; font-weight: 800; line-height: 1.25 }
#top button { flex: none; position: relative; width: 122px; height: 122px; padding: 0; border: 3px solid #fff; border-radius: 22px; overflow: hidden; background: #dfe8f6; pointer-events: auto } #top button canvas { position: absolute }
.dot { flex: none; width: 13px; height: 13px; border-radius: 50%; border: 2px solid #fff; box-sizing: border-box } .dot.lift { width: 20px; height: 20px; border: 0; background: #fff; color: #23262f; font-size: 14px; font-weight: 800; line-height: 20px; text-align: center }
#news { position: fixed; top: 150px; left: 0; right: 0; margin: 0 auto; width: fit-content; max-width: calc(100% - 156px); box-sizing: border-box; padding: 10px 20px; border-radius: 22px; background: #c62a3f; font-weight: 700; font-size: 16px; line-height: 1.35; text-align: center; pointer-events: none; opacity: 0; transition: opacity .2s } #news.on { opacity: 1 }
#pause { position: fixed; top: 146px; right: 14px; width: 52px; height: 52px; padding: 0; border: 0; border-radius: 50%; background: #0b1020cc; pointer-events: auto } #pause::before { content: ''; display: block; width: 6px; height: 18px; margin: auto; border: solid #fff; border-width: 0 5px }
#ways { position: fixed; left: 12px; right: 12px; bottom: 20px; display: flex; flex-wrap: wrap; justify-content: center; align-items: center; gap: 8px; pointer-events: none }
.pedal { position: fixed; bottom: 200px; width: 82px; height: 82px; padding: 0; border: 2px solid #ffffffb0; border-radius: 50%; background: #0b1020c4; color: #fff; font: inherit; font-weight: 700; font-size: 14px; line-height: 1.15; touch-action: none } .pedal b { display: block; font-size: 24px; line-height: 1 }
.pedal[aria-pressed=true] { background: #d23850; border-color: #fff } #brake { left: 14px } #fast { right: 14px }
#ways small { flex-basis: 100%; text-align: center; font-size: 15px; font-weight: 700; text-shadow: 0 1px 5px #0b1020 }
.chip { font: inherit; font-weight: 700; font-size: 16px; min-height: 48px; display: flex; align-items: center; gap: 8px; padding: 4px 16px; border: 0; border-radius: 24px; background: #ffffff26; color: #fff; text-align: left } .chip small { font-size: 13px; font-weight: 500; color: #d5dbea }
#ways .chip { background: #0b1020d9; pointer-events: auto } #ways .chip[aria-pressed=true] { background: #fff; color: #14161d; } #ways .chip[aria-pressed=true] .dot { border-color: #0003 }
#card { position: fixed; left: 12px; right: 12px; bottom: 12px; max-width: 440px; margin: 0 auto; border-radius: 20px; background: #0b1020fa }
#inside { max-height: 56vh; overflow-y: auto; box-sizing: border-box; padding: 14px 16px 16px }
header { display: flex; justify-content: space-between; align-items: center; gap: 8px; margin-bottom: 6px } #card header h1 { margin: 0; font-size: 20px } #gear { flex: none; display: flex; gap: 3px; padding: 3px; border-radius: 24px; background: #ffffff1f } #gear button { width: 46px; height: 42px; padding: 0; border: 0; border-radius: 21px; background: none; font-size: 24px; line-height: 1 } #gear button[aria-pressed=true] { background: #fff }
#card h1 { display: flex; align-items: center; gap: 9px; margin: 0 0 4px; font-size: 22px } #card h2 { margin: 12px 0 8px; font-size: 15px }
#card p { margin: 0 0 10px; line-height: 1.4; font-size: 15px } #card p.small { margin: 10px 0 0; font-size: 12px; color: #c3cadb }
#card label { display: grid; grid-template-columns: 62px 1fr; align-items: center; gap: 8px; margin: 0 0 10px; font-size: 15px }
#card select { font: inherit; min-height: 46px; width: 100%; border-radius: 14px; border: 0; padding: 0 12px; background: #fff; color: #14161d }
.big { font: inherit; font-weight: 700; font-size: 17px; width: 100%; min-height: 50px; border: 0; border-radius: 25px; background: #d23850; color: #fff } .plain { background: #ffffff26 }
.row { display: flex; gap: 8px; margin-top: 8px } .list { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 10px }
#then { display: flex; align-items: center; gap: 7px; margin-top: 4px; font-size: 14px }
.chip.route { box-shadow: 0 0 0 3px #b45cf0 }
.door { font: inherit; display: grid; grid-template-columns: 44px 1fr; align-items: center; column-gap: 12px; width: 100%; min-height: 84px; margin-top: 10px; padding: 12px 16px; border: 0; border-radius: 18px; background: #ffffff1f; color: #fff; text-align: left } .door i { grid-row: span 2; font-style: normal; font-size: 34px; line-height: 1 } .door b { font-size: 20px; align-self: end } .door span { font-size: 14px; line-height: 1.35; color: #d5dbea; align-self: start }
[hidden] { display: none !important }`

const SCALE = 0.46, FEET = 3.6 * SCALE
const near = (value, to, speed, time) => value + (to - value) * (1 - Math.exp(-speed * time))
const smooth = (a, b, x) => { const t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t) }
const angle = (a) => Math.atan2(Math.sin(a), Math.cos(a))

// Slopes with the same name get a number.
// What someone rides is kept with the slopes that are done.
const BOARD = '(snowboard)'
const seen = {}, keys = runs.map(({ name }) => { seen[name] = (seen[name] ?? 0) + 1; return seen[name] > 1 ? `${name} ${seen[name]}` : name }), named = new Set(runs.map(({ name }) => name).filter(Boolean)).size

/** One ski, in the size of the figure. */
function skis(color, side) {
  const one = new Shapes(), x = side * 0.3
  one.box(0.25, 0.05, 3.3, color, [x, -3.57, 0.25]).box(0.25, 0.05, 0.5, color, [x, -3.48, 2.12], [-0.42, 0, 0]).box(0.06, 0.055, 2.6, '#f4f5f8', [x, -3.565, 0.25]).box(0.27, 0.12, 0.75, '#23262f', [x, -3.52, 0.1])
  return one.geometry()
}

/** A snowboard, in the size of the figure. */
function snowboard(color) {
  const one = new Shapes()
  one.box(0.72, 0.06, 2.7, color, [0, -3.57, 0]).box(0.4, 0.065, 2.2, '#f4f5f8', [0, -3.569, 0])
  for (const end of [-1, 1]) {
    one.box(0.72, 0.06, 0.34, color, [0, -3.52, end * 1.48], [-end * 0.32, 0, 0]).box(0.5, 0.06, 0.26, color, [0, -3.43, end * 1.72], [-end * 0.42, 0, 0])
    one.box(0.66, 0.12, 0.34, '#23262f', [0, -3.51, end * 0.62], [0, end * 0.2, 0])
  }
  return one.geometry()
}

/** The sign with the name of the slope. */
function plate({ name, color }) {
  const group = new THREE.Group(), map = drawn(512, 256, (pen, w, h) => {
    pen.fillStyle = '#fff'; pen.fillRect(0, 0, w, h)
    pen.fillStyle = COLORS[color]; pen.fillRect(12, 12, w - 24, h - 24)
    let size = 92
    pen.fillStyle = '#fff'; pen.textAlign = 'center'; pen.textBaseline = 'middle'
    do pen.font = `800 ${size -= 4}px system-ui, sans-serif`; while (pen.measureText(name).width > w - 60)
    pen.fillText(name, w / 2, h / 2)
  })
  const board = new THREE.Mesh(new THREE.BoxGeometry(3, 1.5, 0.1), new THREE.MeshStandardMaterial({ map, roughness: 0.7 }))
  board.position.y = 2.9
  const poles = new Shapes()
  for (const x of [-1.1, 1.1]) poles.rod(0.06, 3.6, '#8d95a3', [x, 1.4, -0.1], [0, 0, 0], 8)
  group.add(board, new THREE.Mesh(poles.geometry(), new THREE.MeshStandardMaterial({ vertexColors: true })))
  return group
}

/** Shows the game. `look` is the own figure of a praesidium member, and `team` are the figures of everyone else. `times` has the slopes that were skied; the app hears about a new one. False when this phone can't show 3D. */
window.ski = ({ look = null, team = [], times = {}, who = -1, lang = 'en', night = false }) => {
  const words = WORDS[lang] ?? WORDS.en
  let renderer
  try { renderer = new THREE.WebGLRenderer({ antialias: true, powerPreference: 'high-performance' }) } catch { return false }
  let sharp = Math.min(window.devicePixelRatio, 2)
  renderer.setPixelRatio(sharp)
  renderer.toneMapping = THREE.NeutralToneMapping
  document.documentElement.lang = lang
  const page = (name, inside = {}, ...children) => { const e = Object.assign(document.createElement(name), inside); e.append(...children); return e }
  const canvas = renderer.domElement, chart = page('canvas'), title = page('div', { id: 'name' }), facts = page('div'), then = page('div', { id: 'then', hidden: true }), mini = page('canvas'), news = page('div', { id: 'news', role: 'status' }), ways = page('div', { id: 'ways' }), inside = page('div', { id: 'inside' }, page('p', { textContent: words.loading })), card = page('div', { id: 'card' }, inside)
  const top = page('div', { id: 'top', hidden: true }, page('div', {}, title, facts, then), page('button', { ariaLabel: words.look, onclick: () => openMap() }, mini))
  const halt = page('button', { id: 'pause', ariaLabel: words.pause, hidden: true, onclick: () => pause() })
  // Hold a button to brake or to go faster. Sliding the same finger sideways also turns.
  const pedals = page('div', { id: 'pedals', hidden: true }), pedal = (id, sign, way) => {
    const one = page('button', { id, className: 'pedal', ariaPressed: 'false' }, page('b', { textContent: sign, ariaHidden: 'true' }), words[id])
    let start = null
    one.onpointerdown = (e) => { start = e.clientX; push = way; one.ariaPressed = 'true'; one.setPointerCapture(e.pointerId) }
    one.onpointermove = (e) => { const far = e.clientX - (start ?? e.clientX); if (start !== null && finger === null) wanted = Math.abs(far) < 14 ? 0 : Math.max(-1, Math.min(1, far / 80)) }
    one.onpointerup = one.onpointercancel = one.onlostpointercapture = () => { if (start === null) return; start = null; one.ariaPressed = 'false'; if (push === way) push = 0; if (finger === null) wanted = 0 }
    one.oncontextmenu = (e) => e.preventDefault()
    pedals.append(one)
  }
  let push = 0, finger = null, wanted = 0, lens = 62, wide = 0
  pedal('brake', '▼', -1)
  pedal('fast', '▲', 1)
  document.head.append(page('style', { textContent: STYLE }))
  document.body.append(canvas, chart, top, halt, pedals, ways, news, card)
  const dot = (color) => { const d = page('span', { className: 'dot' }); d.style.background = COLORS[color]; return d }

  const scene = new THREE.Scene(), sky = night ? '#3a4a78' : '#cfe0f5', camera = new THREE.PerspectiveCamera(62, 1, 0.4, 14000)
  scene.background = drawn(4, 256, (pen, w, h) => {
    const fade = pen.createLinearGradient(0, 0, 0, h)
    for (const [at, color] of [[0, night ? '#0a1230' : '#3f7fd0'], [0.5, sky], [1, sky]]) fade.addColorStop(at, color)
    pen.fillStyle = fade; pen.fillRect(0, 0, w, h)
  })
  scene.fog = new THREE.Fog(sky, 250, 9000)
  const room = new THREE.PMREMGenerator(renderer)
  scene.environment = room.fromScene(new RoomEnvironment(), 0.04).texture
  scene.environmentIntensity = night ? 0.14 : 0.2
  room.dispose()
  const sun = new THREE.DirectionalLight(night ? '#b9c8ff' : '#fff3df', night ? 1.5 : 2.5)
  sun.position.set(-6, 5, -3)
  scene.add(sun, new THREE.HemisphereLight(night ? '#8fa2e0' : '#dbe9ff', night ? '#5b6796' : '#c3d2ea', night ? 1 : 1.15))

  const choices = characters(look, team).map((one) => ({ ...one, look: inSuit(one.look, one.id) }))
  let chosen = firstOf(choices, who), dressed = null, parts, boarding = !!times[BOARD]

  const player = new THREE.Group(), body = new THREE.Group(), rider = new THREE.Group(), solid = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.6 })
  player.rotation.order = 'YXZ'
  player.add(body)
  scene.add(player)
  const dress = () => {
    if (dressed === chosen.id + boarding) return
    dressed = chosen.id + boarding
    if (parts) forget(parts.figure)
    body.clear()
    rider.clear()
    const figure = joined(buildFigure(chosen.look, { simple: true })), eyes = []
    figure.traverse((o) => { o.castShadow = o.receiveShadow = false; if (o.name === 'eye') eyes.push(o) })
    figure.scale.setScalar(SCALE)
    parts = { figure, eyes, ...Object.fromEntries(['arm', 'armLeft', 'forearm', 'forearmLeft', 'hand', 'handLeft', 'leg', 'legLeft', 'head'].map((name) => [name, figure.getObjectByName(name)])) }
    // Skis on the feet, and poles in the hands. Or a snowboard.
    const on = new THREE.Group().add(...(boarding ? [snowboard(chosen.look.ski.jacket)] : [-1, 1].map((at) => skis(chosen.look.ski.jacket, at))).map((shape) => new THREE.Mesh(shape, solid)))
    on.scale.setScalar(SCALE)
    parts.skis = on
    if (!boarding) for (const hand of [parts.hand, parts.handLeft]) hand.add(new THREE.Mesh(new Shapes().rod(0.03, 2.5, '#c9ced8', [0, -0.15, -1], [Math.PI / 2, 0, 0], 6).rod(0.05, 0.3, '#1c1f27', [0, -0.15, 0.2], [Math.PI / 2, 0, 0], 8).rod(0.13, 0.03, '#1c1f27', [0, -0.15, -2.1], [Math.PI / 2, 0, 0], 12).geometry(), solid))
    rider.add(figure)
    body.add(rider, on)
  }

  const blob = drawn(64, 64, (pen) => { const f = pen.createRadialGradient(32, 32, 3, 32, 32, 32); f.addColorStop(0, 'rgba(40,60,110,.5)'); f.addColorStop(1, 'rgba(40,60,110,0)'); pen.fillStyle = f; pen.fillRect(0, 0, 64, 64) })
  const shade = new THREE.MeshBasicMaterial({ map: blob, transparent: true, depthWrite: false, polygonOffset: true, polygonOffsetFactor: -2, polygonOffsetUnits: -4 }), shadow = (w, d) => new THREE.Mesh(new THREE.PlaneGeometry(w, d).rotateX(-Math.PI / 2).translate(0, 0.05, 0), shade)
  const below = shadow(1.5, 2.6)
  below.rotation.order = 'YXZ'
  scene.add(below)

  // Snow that flies up behind the skis.
  const FLAKES = 140, flakes = Array.from({ length: FLAKES }, () => ({ life: 0, at: new THREE.Vector3(0, -1e4, 0), go: new THREE.Vector3() })), cloud = new THREE.Points(new THREE.BufferGeometry().setAttribute('position', new THREE.BufferAttribute(new Float32Array(FLAKES * 3).fill(-1e4), 3)), new THREE.PointsMaterial({ map: drawn(32, 32, (pen) => { const f = pen.createRadialGradient(16, 16, 2, 16, 16, 16); f.addColorStop(0, '#fff'); f.addColorStop(1, '#fff0'); pen.fillStyle = f; pen.fillRect(0, 0, 32, 32) }), color: '#ffffff', size: 0.32, transparent: true, opacity: 0.9, depthWrite: false }))
  cloud.frustumCulled = false
  scene.add(cloud)
  let flake = 0
  const spray = (n, x, y, z, vx, vz, wild) => { while (n-- > 0) { const f = flakes[flake++ % FLAKES]; f.life = 0.5 + Math.random() * 0.4; f.at.set(x + (Math.random() - 0.5) * 0.7, y + 0.1, z + (Math.random() - 0.5) * 0.7); f.go.set(vx + (Math.random() - 0.5) * wild, 1.4 + Math.random() * wild * 0.8, vz + (Math.random() - 0.5) * wild) } }
  // The tracks of the skis.
  const TRACK = 260, track = new THREE.Mesh(new THREE.BufferGeometry(), new THREE.MeshBasicMaterial({ color: night ? '#8694c4' : '#b4c6e6', transparent: true, opacity: 0.75, polygonOffset: true, polygonOffsetFactor: -2, polygonOffsetUnits: -4 })), prints = []
  track.geometry.setAttribute('position', new THREE.BufferAttribute(new Float32Array(TRACK * 12), 3))
  track.geometry.setIndex(Array.from({ length: TRACK - 1 }, (_, i) => [0, 2].flatMap((k) => { const a = i * 4 + k; return [a, a + 1, a + 4, a + 1, a + 5, a + 4] })).flat())
  track.material.side = THREE.DoubleSide
  track.frustumCulled = false
  scene.add(track)
  const print = (x, y, z, turn, up) => {
    prints.unshift([x, y, z, turn, up])
    prints.length = Math.min(prints.length, TRACK)
    const at = track.geometry.attributes.position
    prints.forEach(([px, py, pz, pt, air], i) => (boarding ? [-0.15, 0, 0, 0.15] : [-0.2, -0.08, 0.08, 0.2]).forEach((side, k) => at.setXYZ(i * 4 + k, px - Math.cos(pt) * side, air ? py - 60 : py + 0.04, pz + Math.sin(pt) * side)))
    at.needsUpdate = true
    track.geometry.setDrawRange(0, Math.max(0, prints.length - 1) * 12)
  }

  // `spot` is where the figure is: its place, the direction it looks in, and how fast it goes.
  let mountain, map, net, way, ride, rope, along = 0, mode = 'loading', at = -1, skied = 0, target = null, offered = '', clocks = 0, since = 0, steer = 0, slow = 0, told = 0, lean = 0, drag = 0, swiping, free = 300, up2 = 0, text = '', back = null, drawnAt = 0
  let side = 1, stopping = 0, plough = 0, tuck = 0, pushing = 0, stance = 0, tilt = 0, slant = 0, view = 0, far = 0
  const spot = { x: hotel[0], z: hotel[1], turn: 0, v: 0 }, from = new THREE.Vector3(0, 1e9, 0), to = new THREE.Vector3(), plates = new Map()
  // In the snowpark and on bumps: how high the figure is, how fast it goes up, where it jumped, and the snow without the bumps for the knees.
  let high = 0, rise = 0, bob = 0, soft = 0, jumped = null, tipped = 0
  let hinted = false, door = null, plan = null, guide = null, closing = null

  // ---- Where you can go ----
  const done = (i) => times[keys[i]] !== undefined
  /** Slopes and lifts close to a place: which one, how far away, and how far down that slope. */
  function around(x, z, far, not = -1) {
    const slopes = net.ways.map((one, i) => ({ run: i, ...one.project(x, z) })).filter(({ run, far: d, s }) => run !== not && d < far && net.ways[run].long - s > 45), ups = lifts.map(({ line }, i) => ({ lift: i, far: Math.hypot(line[0] - x, line[1] - z), s: 0 })).filter(({ far: d }) => d < far + 40)
    return [...slopes, ...ups].sort((a, b) => a.far - b.far)
  }
  /** What a slope is called. A short connection is called after where it goes. */
  const called = (i) => {
    if (runs[i].name) return runs[i].name
    const end = net.ways[i].at(net.ways[i].long), next = around(end.x, end.z, 60, i).find(({ run, lift }) => lift !== undefined || runs[run].name)
    return next ? `${words.link} ${words.to} ${next.lift !== undefined ? lifts[next.lift].name : runs[next.run].name}` : words.link
  }
  const names = new Map(), nameOf = (i) => names.get(i) ?? names.set(i, called(i)).get(i)
  const metres = (far) => far > 60 ? `${Math.round(far / 10) * 10} m` : ''
  const chip = (icon, label, detail, onclick) => page('button', { className: 'chip', onclick }, icon, page('span', {}, label, ...(detail ? [' ', page('small', { textContent: detail })] : [])))
  const goal = ({ run, lift, far = 0, s }, act) => run !== undefined ? chip(dot(runs[run].color), nameOf(run), metres(far), act ?? (() => begin(run, s))) : chip(page('span', { className: 'dot lift', textContent: '↑' }), lifts[lift].name, [metres(far), lifts[lift].minutes ? `${lifts[lift].minutes} ${words.min}` : ''].filter(Boolean).join(' · '), act ?? (() => board(lift)))
  /** The buttons for a list of slopes and lifts. Each name once, and the ones with a name first. */
  function offers(list, most = 5, heads = true) {
    const once = (all) => all.filter((one, i) => all.findIndex((other) => (other.run !== undefined ? nameOf(other.run) : lifts[other.lift].name) === (one.run !== undefined ? nameOf(one.run) : lifts[one.lift].name)) === i)
    const slopes = once(list.filter(({ run }) => run !== undefined)).sort((a, b) => !runs[a.run].name - !runs[b.run].name).slice(0, most), ups = once(list.filter(({ lift }) => lift !== undefined)).slice(0, 4)
    return [...(ups.length ? [...(heads ? [page('h2', { textContent: words.up })] : []), page('div', { className: 'list' }, ...ups.map((one) => goal(one)))] : []), ...(slopes.length ? [...(heads ? [page('h2', { textContent: words.down })] : []), page('div', { className: 'list' }, ...slopes.map((one) => goal(one)))] : [])]
  }

  // ---- The cards ----
  const say = (message, time) => { news.textContent = message; news.className = 'on'; told = time }
  const button = (textContent, onclick, className = 'big') => page('button', { textContent, onclick, className })
  const small = () => page('p', { className: 'small', textContent: `${words.done(new Set(runs.filter((run, k) => run.name && done(k)).map(({ name }) => name)).size, named)}. ${words.open} ${words.credit}` })
  function show(...children) {
    inside.replaceChildren(...children)
    inside.scrollTop = 0
    for (const old of card.querySelectorAll('#pick')) old.remove()
    card.hidden = false
    ways.replaceChildren()
    offered = ''
    news.className = ''
    measure()
  }
  const measure = () => { free = Math.max(120, (innerHeight || 300) - (card.hidden ? 0 : card.offsetHeight + 84)) }
  /** At the hotel, where every ski day starts. */
  function start() {
    guide = map.route = null
    arriveHome()
    show(page('header', {}, page('h1', { textContent: words.hotel }), page('div', { id: 'gear' }, ...gears())), page('p', { textContent: words.here(Math.round(height(...hotel))) }),
      ...offers(firsts(), 5, false), page('div', { className: 'row' }, button(words.plan, () => navigate(start), 'big slim plain'), button(words.look, () => openMap(), 'big slim plain')), small(), button(words.choose, welcome, 'big slim plain'))
    choosing()
  }
  /** The first thing you see: the game or the navigator. */
  function welcome() {
    guide = map.route = null
    arriveHome()
    const way = (sign, name, text, onclick) => page('button', { className: 'door', onclick }, page('i', { textContent: sign, ariaHidden: 'true' }), page('b', { textContent: name }), page('span', { textContent: text }))
    show(page('h1', { textContent: 'Les Sybelles' }), way('⛷️', words.game, words.gameText, start), way('🧭', words.navigator, words.navigatorText, () => navigate(welcome)))
  }
  /** Opens the route planner. `after` shows what was there before. */
  function navigate(after, goal) {
    closing = after
    plan.open(goal)
  }
  /** Puts the figure at the hotel. */
  function arriveHome() {
    dress()
    if (!door) {
      // The first free place between the hotel and the closest slope.
      const close = around(...hotel, 600).find(({ run }) => run !== undefined), there = net.ways[close.run].at(close.s), dx = (there.x - hotel[0]) / close.far, dz = (there.z - hotel[1]) / close.far
      let d = 76
      while (d < close.far - 20 && chalets.some(([x, z, a, b]) => Math.hypot(hotel[0] + dx * d - x, hotel[1] + dz * d - z) < Math.max(a, b) / 2 + 7)) d += 3
      door = { x: hotel[0] + dx * d, z: hotel[1] + dz * d, turn: Math.atan2(dx, dz) }
    }
    Object.assign(spot, door, { v: 0 })
    mountain.follow(spot.x, spot.z, true)
    mode = 'start'
    since = steer = wanted = 0
    at = -1
    back = null
    from.y = 1e9
    prints.length = 0
    chart.hidden = top.hidden = true
  }
  /** Where you can go from the hotel. */
  const firsts = () => { const close = around(...hotel, 750); return [...close.filter(({ run, s }) => run !== undefined && runs[run].name && net.ways[run].long - s > 120).slice(0, 2), ...close.filter(({ lift }) => lift !== undefined && lifts[lift].kind !== 'carpet').slice(0, 2)] }
  const gears = () => {
    const gear = [[false, '⛷️', words.skis], [true, '🏂', words.board]].map(([is, textContent, ariaLabel]) => page('button', { textContent, ariaLabel, ariaPressed: String(boarding === is), onclick: () => {
      boarding = is
      if (is) times[BOARD] = 1; else delete times[BOARD]
      tellApp('ski', JSON.stringify(times))
      gear.forEach((one, i) => { one.ariaPressed = String(!!i === is) })
      dress()
    } }))
    return gear
  }
  function choosing() {
    swiping = picker(choices, chosen, lang, (one, by) => { chosen = one; tellApp('who', one.id); dress(); drag = by * 2.4 })
    card.append(swiping.element)
    measure()
  }
  const slopes = page('select')
  slopes.onchange = () => pickSlope(+slopes.value)
  for (const color of ['green', 'blue', 'red', 'black']) slopes.append(page('optgroup', { label: words.colors[color] }, ...runs.map((run, i) => [run, i]).filter(([run]) => run.name && run.color === color).map(([, i]) => page('option', { textContent: keys[i], value: i }))))
  /** The map with all slopes. You can go back to where you were. */
  function openMap() {
    if (mode !== 'map') back = { mode: mode === 'paused' ? was : mode, card: mode === 'start' ? start : null }
    pickSlope(at >= 0 && runs[at].name ? at : runs.findIndex(({ name }) => name === 'Pierre Aiguë'), false)
    map.focus(spot.x, spot.z, 0.09)
  }
  function atlas() { mode = 'map'; top.hidden = true; ways.replaceChildren(); offered = ''; chart.hidden = false; map.here = spot; map.goal = null; map.route = guide?.lines ?? null }
  const again = () => { if (back?.card) back.card(); else { mode = back.mode; chart.hidden = card.hidden = true; top.hidden = false; steer = wanted = 0; text = '' } }
  function pickSlope(i, move = true) {
    atlas()
    slopes.value = i
    const { long } = net.ways[i], [high, low] = [0, long].map((s) => net.ways[i].at(s)).map(({ x, z }) => Math.round(height(x, z)))
    show(page('h1', {}, dot(runs[i].color), nameOf(i) + (done(i) ? ' ✓' : '')), page('p', { textContent: `${(long / 1000).toLocaleString(lang, { maximumFractionDigits: 1, minimumFractionDigits: 1 })} km · ${high} m → ${low} m` }), ...(runs[i].kind ? [page('p', { textContent: words.kinds[runs[i].kind] })] : []), page('label', {}, words.slope, slopes), page('div', { className: 'row' }, button(words.begin, () => begin(i, 4), 'big slim'), button(words.here2, () => navigate(() => pickSlope(i), plan.slope(i)), 'big slim plain')),
      page('div', { className: 'row' }, ...(back ? [button(words.back, again, 'big plain')] : []), ...(back?.card === start ? [] : [button(words.home, start, 'big plain')])), small())
    map.chosen = i
    if (move) map.show(i); else map.draw()
  }
  /** The end of a slope or the top of a lift: the map shows where you are, and the card where you can go. */
  function stop(heading, not = -1) {
    let list = around(spot.x, spot.z, 130, not)
    if (!list.length) list = around(spot.x, spot.z, 500, not).slice(0, 4)
    const home = Math.hypot(spot.x - hotel[0], spot.z - hotel[1])
    atlas()
    back = { mode: 'map', card: () => stop(heading, not) }
    show(page('h1', { textContent: heading }), page('p', { textContent: words.where(Math.round(height(spot.x, spot.z))) }), ...(list.length ? offers(list) : [page('p', { textContent: words.nowhere })]), page('div', { className: 'row' }, button(words.plan, () => navigate(() => stop(heading, not)), 'big slim plain'), button(home < 450 ? `${words.home} (${metres(home) || '50 m'})` : words.home, start, 'big slim plain')), page('p', { className: 'small', textContent: words.open }))
    map.chosen = -1
    map.focus(spot.x, spot.z, 0.16)
  }
  let was = 'ski'
  function pause() {
    if (mode !== 'ski' && mode !== 'lift') return
    was = mode
    mode = 'paused'
    show(page('h1', { textContent: words.paused }), page('div', { className: 'row' }, button(words.go, () => { mode = was; card.hidden = true; steer = wanted = 0 }), button(words.home, start, 'big plain')))
  }

  // ---- On the way ----
  function moving(next) {
    mode = next
    since = 0
    target = null
    back = null
    chart.hidden = card.hidden = true
    top.hidden = false
    news.className = ''
    ways.replaceChildren()
    offered = ''
    text = ''
  }
  /** Skis a route from the planner: every step goes on to the next by itself. */
  function follow({ steps, goal }) {
    guide = { steps, goal, i: 0, lines: plan.lines(steps) }
    onward()
  }
  function onward() {
    const one = guide.steps[guide.i]
    map.route = guide.lines
    if (!one) { const { name } = guide.goal; guide = map.route = null; return stop(words.arrived(name)) }
    if (one.kind === 'lift') return board(one.lift)
    const { x, z } = net.ways[one.run].at(one.from)
    if (mode === 'ski' && Math.hypot(x - ride.x, z - ride.z) < 25) turnTo(one.run, one.from); else begin(one.run, one.from)
  }
  /** After each choice: are we still on the route? If not, there's a new one from here. */
  function check() {
    sync()
    next()
  }
  function sync() {
    if (!guide) return
    const is = (one) => one && (at >= 0 ? one.run === at : lifts[one.lift] === rope.of)
    if (is(guide.steps[guide.i])) return
    if (is(guide.steps[guide.i + 1])) { guide.i++; return }
    another()
  }
  /** A new route from here to the same goal. */
  function another() {
    const next = plan.again(at >= 0 ? { run: at, s: ride.s } : { x: rope.top.at(-1)[0], z: rope.top.at(-1)[2], near: 130 }, guide.goal)
    if (next && at < 0) next.steps.unshift({ kind: 'lift', lift: lifts.indexOf(rope.of), time: 0 })
    // The rest of this slope can be too short to be a step.
    if (next && at >= 0 && next.steps[0]?.run !== at) next.steps.unshift({ kind: 'run', run: at, from: ride.s, to: ride.s, time: 0 })
    guide = next && { ...next, i: 0, lines: plan.lines(next.steps) }
    map.route = guide?.lines ?? null
    say(guide ? words.newWay : words.noWay, 3)
  }
  function begin(i, s = 4) {
    way = net.ways[i]
    at = i
    skied = 0
    ride = newRide(way, { s: Math.max(4, s) })
    const here = way.at(ride.s)
    if (Math.hypot(here.x - spot.x, here.z - spot.z) > 60 || from.y > 1e8) { from.y = 1e9; prints.length = 0; mountain.follow(here.x, here.z, true) }
    jumped = null
    steer = wanted = 0
    moving('ski')
    title.replaceChildren(dot(runs[i].color), nameOf(i))
    check()
    draw(0)
    if (!hinted && !keys.some((key) => times[key])) { hinted = true; say(words.how, 6) }
  }
  /** Goes on to another slope without stopping. */
  function turnTo(i, s) {
    way = net.ways[i]
    change(ride, way, s ?? way.project(ride.x, ride.z).s)
    at = i
    skied = 0
    target = null
    title.replaceChildren(dot(runs[i].color), nameOf(i))
    check()
  }
  function board(i) {
    rope = mountain.ropes[i]
    along = 0
    at = -1
    const foot = rope.top[0]
    if (Math.hypot(foot[0] - spot.x, foot[2] - spot.z) > 60) { from.y = 1e9; mountain.follow(foot[0], foot[2], true) }
    Object.assign(spot, { x: foot[0], z: foot[2], turn: rope.turn, v: 0 })
    mountain.live(0, spot.x, spot.z)
    // On a chair that's just leaving.
    if (GAPS[rope.kind]) along = mountain.gone % GAPS[rope.kind]
    rope.name = lifts[i].name
    rope.of = lifts[i]
    prints.length = 0
    moving('lift')
    title.replaceChildren(page('span', { className: 'dot lift', textContent: '↑' }), lifts[i].name)
    check()
    ways.replaceChildren(page('button', { className: 'chip', textContent: words.skip, onclick: arrive }))
    draw(0)
  }
  function arrive() {
    const [x, , z] = rope.top.at(-1)
    Object.assign(spot, { x, z, v: 0 })
    if (guide) { guide.i++; return onward() }
    stop(words.top(rope.name))
  }
  /** The end of a slope. Where the next one simply goes on, so do you. */
  function finish() {
    const end = way.at(way.long), list = around(end.x, end.z, 70, at), next = list.filter(({ run, far, s }) => run !== undefined && far < 30 && net.ways[run].long - s > 60 && Math.abs(angle(net.ways[run].at(s + 10).turn - end.turn)) < 1.7)
    mark()
    if (guide && guide.steps[guide.i].to < way.long - 40) another()
    if (guide) { Object.assign(spot, { x: end.x, z: end.z, v: 0 }); guide.i++; return onward() }
    if (next.length && !list.some(({ lift }) => lift !== undefined)) return turnTo(next.sort((a, b) => !runs[a.run].name - !runs[b.run].name || a.far - b.far)[0].run)
    stop(words.end(nameOf(at)), at)
  }
  /** A slope counts when you did more than half of it. */
  function mark() { if (runs[at].name && !done(at) && skied > way.long * 0.5) { times[keys[at]] = 1; tellApp('ski', JSON.stringify(times)) } }
  /** What comes soon: slopes that part from this one, lifts and the hotel. */
  function ahead() {
    const list = [...runs[at].to.map(([s, run, on]) => ({ s, run, on })), ...runs[at].lifts.map(([s, lift]) => ({ s, lift }))]
    const home = way.home ??= way.project(...hotel)
    if (home.far < 240 && home.s < way.long - 5) list.push({ s: home.s, home: home.far })
    // Where the route turns off is chosen already, unless you decide otherwise.
    const here = guide?.steps[guide.i], next = here?.run === at && here.to < way.long - 3 ? guide.steps[guide.i + 1] : null
    if (next) list.push({ s: here.to, run: next.run, lift: next.lift, on: next.from, route: true })
    const seen = new Set(), soon = list.filter(({ s }) => s > ride.s + 4 && s < ride.s + 190).sort((a, b) => !a.route - !b.route || a.s - b.s).filter((one) => { const id = one.home ? words.homeward : one.run !== undefined ? nameOf(one.run) : `↑${lifts[one.lift].name}`; one.id = id; return id !== nameOf(at) && !seen.has(id) && seen.add(id) })
    return [...soon.filter(({ run }) => run === undefined || runs[run].name), ...soon.filter(({ run }) => run !== undefined && !runs[run].name)].slice(0, 4).sort((a, b) => a.s - b.s)
  }
  /** What comes after this on the route, and how far it is. */
  function next() {
    const after = guide?.steps.slice(guide.i + 1).find((one) => one.lift !== undefined || nameOf(one.run) !== (at >= 0 ? nameOf(at) : ''))
    then.hidden = !guide
    if (!guide) return
    const label = after ? after.lift !== undefined ? lifts[after.lift].name : nameOf(after.run) : guide.goal.name
    if (then.textContent !== `${words.then}: ${label}`) then.replaceChildren(`${words.then}: `, ...(after?.run !== undefined ? [dot(runs[after.run].color)] : []), label)
  }
  function signs() {
    // Skied past where the route turned off.
    const now = guide?.steps[guide.i]
    if (now?.run === at && guide.steps[guide.i + 1] && now.to < way.long - 3 && ride.s > now.to + 15) another()
    const soon = ahead(), turn = soon.find(({ route }) => route)
    if (turn && guide.asked !== guide.i) { guide.asked = guide.i; target = turn }
    next()
    if (target && !soon.some(({ id }) => id === target.id) && target.s < ride.s) target = null
    const label = soon.length ? `${soon.map(({ id }) => id).join('|')}|${target?.id}` : ''
    if (label !== offered) {
      offered = label
      ways.replaceChildren(...(soon.length ? [page('small')] : []), ...soon.map((one) => {
        const press = () => { target = target?.id === one.id ? null : one; signs() }
        let sign
        if (one.home) sign = chip(page('span', { className: 'dot lift', textContent: '⌂' }), words.homeward, metres(one.home), press)
        else {
          sign = goal({ ...one, far: 0 }, press)
          if (one.run !== undefined) { const turn = angle(net.ways[one.run].at(one.on + 45).turn - way.at(one.s + 45).turn); sign.prepend(turn > 0.12 ? '↰' : turn < -0.12 ? '↱' : '↑') }
        }
        sign.ariaPressed = String(target?.id === one.id)
        if (one.route) sign.classList.add('route')
        return sign
      }))
    }
    if (soon.length) { const far = words.in(Math.max(10, Math.round((soon[0].s - ride.s) / 10) * 10)); if (ways.firstChild.textContent !== far) ways.firstChild.textContent = far }
  }

  // Hold a finger left or right. The further from the middle, the sharper the turn.
  const hold = (e) => { const x = (e.clientX - innerWidth / 2) / Math.min(170, innerWidth * 0.36); wanted = Math.max(-1, Math.min(1, Math.sign(x) * Math.max(0.35, Math.abs(x)))) }
  let first = 0
  canvas.addEventListener('pointerdown', (e) => { finger = e.pointerId; first = e.clientX; canvas.setPointerCapture(e.pointerId); if (mode === 'ski') hold(e) })
  canvas.addEventListener('pointermove', (e) => { if (e.pointerId !== finger) return; if (mode === 'ski') hold(e); else if (mode === 'start') drag = (e.clientX - first) / 80 })
  for (const name of ['pointerup', 'pointercancel']) canvas.addEventListener(name, (e) => { if (e.pointerId !== finger) return; if (mode === 'start' && Math.abs(e.clientX - first) > 40) swiping.turn(e.clientX < first ? 1 : -1); finger = null; wanted = 0 })
  const keysDown = { ArrowLeft: -1, ArrowRight: 1 }, pedalKeys = { ArrowDown: -1, ArrowUp: 1 }
  addEventListener('keydown', (e) => { if (keysDown[e.key] && mode === 'ski') { wanted = keysDown[e.key]; e.preventDefault() } if (pedalKeys[e.key] && mode === 'ski') { push = pedalKeys[e.key]; e.preventDefault() } })
  addEventListener('keyup', (e) => { if (keysDown[e.key] === wanted) wanted = 0; if (pedalKeys[e.key] === push) push = 0 })
  document.addEventListener('visibilitychange', () => { if (document.hidden) pause() })
  function fit() {
    renderer.setSize(innerWidth || 300, innerHeight || 300, false)
    camera.aspect = (innerWidth || 300) / (innerHeight || 300)
    lens = Math.max(55, Math.min(78, 2 * Math.atan(0.36 / camera.aspect) * 180 / Math.PI))
    camera.updateProjectionMatrix()
    measure()
    if (map && !chart.hidden) map.draw()
  }
  addEventListener('resize', fit)
  fit()


  /** The signs with the names, where the slopes begin. */
  function boards() {
    for (let i = 0; i < runs.length; i++) {
      const { name, line } = runs[i], close = name && Math.hypot(line[0] - spot.x, line[1] - spot.z) < 230
      if (close && !plates.has(i)) {
        const sign = plate(runs[i]), { x, z, turn } = net.ways[i].at(14, net.ways[i].half + 2.5)
        sign.position.set(x, mountain.ground(x, z, true), z)
        sign.rotation.y = turn + Math.PI
        scene.add(sign)
        plates.set(i, sign)
      } else if (!close && plates.has(i)) { const sign = plates.get(i); scene.remove(sign); sign.traverse((o) => { o.geometry?.dispose(); o.material?.map?.dispose(); o.material?.dispose() }); plates.delete(i) }
    }
  }

  function draw(time) {
    halt.hidden = mode !== 'ski' && mode !== 'lift'
    if (pedals.hidden === (mode === 'ski')) { pedals.hidden = mode !== 'ski'; push = 0 }
    if (mode === 'loading' || mode === 'map') return
    clocks += time
    since += time
    let roll = 0, speed = 4.5 * time
    if (mode === 'ski' && time && since > 0.7) {
      steer = near(steer, wanted, 9, time)
      const before = ride.s, bumps = net.bumps.get(at)
      ride.rough = bumps?.kind === 'moguls' && bumps.high(ride.s, 0) + bumps.high(ride.s + 3, 1) > 0.05 ? 1 : 0
      // In the air you can't turn, brake or push.
      step(ride, time, jumped ? steer * 0.15 : steer, jumped ? 0 : push)
      skied += Math.max(0, ride.s - before)
      if (skied > way.long * 0.5) mark()
      if (target && ride.s >= target.s) {
        const { run, lift, on, home } = target
        if (home) return start()
        if (lift !== undefined) return board(lift)
        turnTo(run, on)
      } else if (Math.abs(ride.side) > ride.room + 1 && ride.since > 1.5) {
        // Steered onto the slope next to this one.
        const { x, z } = ride, other = net.snow(x, z, net.around(Math.floor(x / 64), Math.floor(z / 64)))
        if (other.on >= 0 && other.on !== at && other.inside > 1.5 && net.ways[other.on].long - net.ways[other.on].project(x, z).s > 60) turnTo(other.on)
      }
      if (guide && guide.i === guide.steps.length - 1 && at === guide.steps[guide.i].run && ride.s >= guide.steps[guide.i].to) { guide.i++; Object.assign(spot, { x: ride.x, z: ride.z, v: 0 }); return onward() }
      if (ride.over) finish()
      if (mode !== 'ski') return
      signs()
    }
    if (mode === 'ski' || mode === 'paused' && at >= 0) Object.assign(spot, { x: ride.x, z: ride.z, turn: ride.go, v: ride.v })
    if (mode === 'lift') {
      // Much faster than the real lift, and gently at the start and the end.
      speed = Math.min(Math.max(12, rope.long / 13), 6 + since * 25, 6 + (rope.long - along) * 0.7) * time
      along += speed
      if (along >= rope.long - 2) return arrive()
    }
    const riding = mode === 'lift' || mode === 'paused' && at < 0, hanging = riding && (rope.kind === 'chair' || rope.kind === 'cabin'), seat = riding ? mountain.up(rope, along, rope.kind === 'carpet' ? 0 : -2.4) : null
    if (seat) Object.assign(spot, { x: seat.x, z: seat.z, turn: rope.turn })
    const x = spot.x, z = spot.z, go = spot.turn, bumps = mode === 'ski' ? net.bumps.get(at) : null, ground = mountain.ground(x, z) + (bumps?.deck(ride.s, ride.side) ?? 0)
    mountain.follow(x, z)
    mountain.live(speed, x, z)
    if (!plates.size || clocks - drawnAt > 0.12 || !time) {
      drawnAt = clocks
      boards()
      if (mode !== 'start') map.small(mini, x, z, go)
    }
    const label = `${riding ? '' : `${Math.round(spot.v * 3.6)} km/h · `}${Math.round(seat && hanging ? seat.y - 9 : ground)} m`
    if (label !== text) facts.textContent = text = label

    // The skier lies along the snow, and leans into the turn.
    const e = 0.9, fx = Math.sin(go), fz = Math.cos(go), front = mountain.ground(x + fx * e, z + fz * e), behind = mountain.ground(x - fx * e, z - fz * e), right = mountain.ground(x - fz * e, z + fx * e), left = mountain.ground(x + fz * e, z - fx * e)
    if (bumps && time) {
      // Over an edge you fly on until you land. The knees take the small bumps.
      const fly = high + rise * time
      if (bumps.kind !== 'moguls' && from.y < 1e8 && fly > ground + (jumped ? 0 : 0.05) && Math.abs(fly - ground) < 12) {
        jumped ??= { x, z, y: high }
        high = fly
        rise -= 9.81 * time
      } else {
        if (jumped) { const far = Math.hypot(x - jumped.x, z - jumped.z); if (far > 3.5 && high < jumped.y) say(words.jump(Math.round(far)), 1.6); soft = Math.min(1, Math.max(0, -rise - 1) * 0.12) }
        jumped = null
        rise = near(rise, Math.max(-14, Math.min(9, (ground - high) / time)), 30, time)
        high = ground
      }
    } else if (!bumps || !time && !jumped) { high = ground; rise = 0; jumped = null }
    bob = Math.abs(bob - ground) > 6 ? ground : near(bob, ground, 7, time)
    soft = near(soft, 0, 4, time)
    const pitch = jumped ? tipped : Math.atan2(behind - front, 2 * e), carving = mode === 'ski'
    roll = Math.atan2(left - right, 2 * e)
    if (!jumped) tipped = pitch
    tilt = near(tilt, pitch, 12, time)
    slant = near(slant, roll, 12, time)
    lean = near(lean, carving ? ride.lean : 0, 8, time)
    // Braking: fast with the skis across, slowly with the tips together. Going faster: crouched.
    if (lean) side = Math.sign(lean)
    stopping = near(stopping, carving && push < 0 && (boarding || ride.v > 6) ? 1 : 0, 9, time)
    plough = near(plough, carving && !boarding && push < 0 && ride.v <= 6 ? 1 : 0, 9, time)
    tuck = near(tuck, carving && push > 0 && ride.v > 7 ? 1 : 0, 5, time)
    if (finger === null || mode !== 'start') drag = near(drag, 0, 9, time)
    const carve = Math.abs(lean), still = mode === 'start', { figure, arm, armLeft, forearm, forearmLeft, hand, handLeft, leg, legLeft, head, eyes, skis: on } = parts
    // At the hotel you see the figure from the front, with the hotel behind it.
    const aside = still ? drag : 0
    player.position.set(x - Math.cos(go) * aside, hanging ? seat.y - 2.55 - FEET - leg.position.y * SCALE : still ? ground : bumps ? high : Math.max(ground, (front + behind) / 2) + (riding && rope.kind === 'carpet' ? 0.25 : 0), z + Math.sin(go) * aside)
    player.rotation.set(hanging || still ? 0 : tilt, go, hanging || still ? 0 : slant * 0.7)
    body.rotation.set(0, -side * stopping * 1.15, lean * 0.42 + side * stopping * 0.16)
    const crouch = still || riding ? 0.05 : Math.min(0.5, 0.18 + ride.v * 0.011) + stopping * 0.1 + soft * 0.8 + (bumps ? Math.max(-0.1, Math.min(0.6, (ground - bob) * 0.9)) : 0), sit = hanging ? 0.95 : 0, foot = (FEET + leg.position.y * SCALE)
    // The body leans to the front over the feet, which stay in the bindings. Crouching bends the knees: the legs get shorter and the hips go back.
    // On a snowboard you stand sideways, except in a lift. Then the board hangs across.
    stance = near(stance, boarding && !still && !hanging ? 1 : 0, time ? 12 : 1e9, time || 1)
    rider.rotation.y = -1.3 * stance
    on.rotation.y = boarding ? (1 - stance) * Math.PI / 2 : 0
    const bow = boarding ? crouch * 0.4 + tuck * 0.3 : crouch * 0.75 + tuck * 0.34, knees = 1 - (crouch - 0.05) * 0.35 - tuck * 0.22 - stopping * 0.1, back = sit ? 0 : -crouch * 0.35 - tuck * 0.35, hip = foot * knees
    figure.rotation.x = bow
    leg.rotation.x = legLeft.rotation.x = back - bow - sit
    leg.scale.y = legLeft.scale.y = sit ? 1 : knees
    if (sit) figure.position.set(0, FEET, 0)
    else figure.position.set(0, hip * Math.cos(back) - leg.position.y * SCALE * Math.cos(bow), hip * Math.sin(back) - leg.position.y * SCALE * Math.sin(bow))
    if (!boarding) for (const [one, at] of [[on.children[0], -1], [on.children[1], 1]]) { one.rotation.y = -at * plough * 0.3; one.position.x = at * plough * 0.42 * SCALE }
    for (const one of [leg, legLeft]) one.rotation.z = Math.sign(one.position.x) * (plough * 0.17 + (boarding ? 0.3 : 0))
    on.rotation.x = -sit * 0.35
    on.position.set(0, sit ? foot * (1 - Math.cos(sit)) + FEET * Math.cos(sit * 0.35) : FEET, sit ? foot * Math.sin(sit) - FEET * Math.sin(sit * 0.35) : 0)
    head.rotation.set(-bow * 0.72, lean * -0.3 + stance * 1.05, 0)
    pushing = near(pushing, carving && push >= 0 && ride.v < (push ? 8 : 4.6) ? 1 : 0, 6, time)
    const poling = pushing * Math.sin(clocks * 7) * 0.5, wave = still ? smooth(0.4, 0.8, clocks % 5) * smooth(2.4, 2, clocks % 5) : 0
    arm.rotation.set(-0.5 - crouch * 0.6 + poling - tuck * 0.5 - wave * 1.6, 0, -0.5 - carve * 0.3 - wave * 0.5); armLeft.rotation.set(-0.5 - crouch * 0.6 + poling - tuck * 0.5, 0, 0.5 + carve * 0.3)
    forearm.rotation.x = -0.85 - poling * 0.5 + wave * (0.5 + 0.3 * Math.sin(clocks * 11)); forearmLeft.rotation.x = -0.85 - poling * 0.5
    // Arms wide to keep your balance on a snowboard.
    if (boarding && !hanging && !still) { arm.rotation.set(-0.2 - tuck * 0.5 + poling * 0.8, 0, -1.05 + tuck * 0.5 - lean * 0.25); armLeft.rotation.set(-0.2 - tuck * 0.5 - poling * 0.8, 0, 1.05 - tuck * 0.5 - lean * 0.25); forearm.rotation.x = forearmLeft.rotation.x = -0.35 }
    // Crouched, the poles point back.
    for (const one of [hand, handLeft]) one.rotation.x = (one.userData.turn ??= one.rotation.x) + tuck * 1.05
    const blink = Math.max(0, 1 - Math.abs((clocks * 1000 % 3700) - 110) / 90)
    for (const eye of eyes) eye.scale.y = 1 - blink * 0.88
    player.visible = !(riding && rope.kind === 'cabin')
    below.visible = !hanging
    below.position.set(player.position.x, ground, player.position.z)
    below.rotation.set(still ? 0 : tilt, go, 0)
    if (carving && time) {
      const deep = Math.abs(ride.side) > ride.room
      if (ride.v > 5 && !jumped) spray(Math.random() < (deep || stopping > 0.4 ? 1 : carve * 1.8) ? (deep || stopping > 0.4 ? 4 : 2) : 0, x - fx * 0.5, ground, z - fz * 0.5, fx * ride.v * 0.45 + fz * lean * 5, fz * ride.v * 0.45 - fx * lean * 5, 2.2)
      const last = prints[0]
      if (!last || Math.hypot(last[0] - x, last[2] - z) > 0.55) print(x, ground, z, go, !!jumped)
    }
    const dots = cloud.geometry.attributes.position
    flakes.forEach((f, i) => { if (f.life > 0) { f.life -= time; f.go.y -= 7 * time; f.at.addScaledVector(f.go, time) } else f.at.y = -1e4; dots.setXYZ(i, f.at.x, f.at.y, f.at.z) })
    dots.needsUpdate = true

    let cx, cy, cz
    if (still) {
      const off = Math.max(5.2, 3.1 * innerHeight / free), turn = go + 0.35 + Math.sin(clocks * 0.25) * 0.12
      cx = x + Math.sin(turn) * off; cz = z + Math.cos(turn) * off; cy = Math.max(mountain.ground(cx, cz) + 0.9, ground + 0.2)
      to.set(x, ground + 1.3, z)
    } else {
      // The camera looks down the slope, turns gently, and always stays right behind the figure.
      const next = riding ? null : way.at(ride.s + 10 + ride.v * 0.5, ride.side * 0.6), line = riding ? go : Math.atan2(next.x - x, next.z - z), off = riding ? 9 : 7.4
      view = from.y > 1e8 ? line : view + angle(line + angle(go - line) * 0.35 - view) * (1 - Math.exp(-3.2 * time))
      const dx = Math.sin(view), dz = Math.cos(view)
      cx = x - dx * off; cz = z - dz * off
      const floor = mountain.ground(cx, cz), aim = riding ? player.position.y + 1.5 + (rope.top.at(-1)[1] - rope.top[0][1]) / rope.long * 22 : mountain.ground(x + dx * 13, z + dz * 13) + 0.6
      cy = Math.max(floor + 1.5, player.position.y + (riding ? 4.6 : 4.3 + (floor - ground) * 0.55))
      far = from.y > 1e8 ? aim : near(far, aim, 9, time)
      to.set(x + dx * (riding ? 30 : 13), far, z + dz * (riding ? 30 : 13))
    }
    if (from.y > 1e8) from.set(cx, cy, cz)
    if (still) from.set(near(from.x, cx, 9, time), near(from.y, cy, 9, time), near(from.z, cz, 9, time)); else from.set(cx, near(from.y, cy, 10, time), cz)
    camera.position.copy(from)
    camera.lookAt(to)
    // The faster, the wider you look.
    wide = near(wide, carving ? smooth(9, 28, ride.v) * 12 + tuck * 5 : 0, 2, time)
    camera.fov = lens + wide
    up2 = still ? (innerHeight - free) / 2 : near(up2, 0, 5, time)
    if (Math.abs(up2) > 0.5) camera.setViewOffset(innerWidth, innerHeight, 0, up2, innerWidth, innerHeight); else camera.clearViewOffset()
    if (told && (told -= time) <= 0) { told = 0; news.classList.remove('on') }
    renderer.render(scene, camera)
  }

  let before = performance.now()
  const frame = (now) => {
    const time = (now - before) / 1000
    before = now
    // A slow phone gets a less sharp picture, so the game stays smooth.
    if (mode === 'ski' && time < 0.25) slow = slow * 0.97 + time * 0.03
    if (slow > 0.021 && sharp > 0.75) { sharp = Math.max(0.75, sharp * 0.8); slow = 0.016; renderer.setPixelRatio(sharp); fit() }
    draw(Math.min(0.05, time))
  }
  load().then(() => {
    mountain = new Mountain(scene, night)
    net = mountain.net
    map = new SkiMap(chart, { onPick: pickSlope, done, bottom: () => card.offsetHeight + 12 })
    plan = planner({ link: words.link, short: words.short, page, button, dot, show, atlas, map, net, nameOf, runs, lifts, labels, hotel, height, spot, lang, times, colors: COLORS, play: follow, close: () => closing() })
    map.onPlace = plan.tap
    welcome()
    if (!window.still) renderer.setAnimationLoop(frame)
    else window.game = { draw, welcome, navigate, plan, follow, get guide() { return guide }, begin, board, start, openMap, pickSlope, stop, pause, map, runs, lifts, keys, steer: (v) => { wanted = v }, push: (v) => { push = v }, take: (id) => { [...ways.querySelectorAll('.chip')].find((one) => one.textContent.includes(id))?.click() }, get ride() { return ride }, get mode() { return mode }, get at() { return at }, get spot() { return spot }, get mountain() { return mountain }, renderer }
  })
  return true
}
