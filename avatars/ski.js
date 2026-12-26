// The ski game on the real slopes of Les Sybelles: first the map, then down the slope that was chosen. The rules are in slope.js, the mountain in resort.js.
import * as THREE from 'three'
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js'
import { buildFigure } from './figure.js'
import { COLORS, Mountain, Way, height, lifts, load, pairs, runs, smooth } from './resort.js'
import { Shapes, drawn } from './shapes.js'
import { SkiMap } from './skimap.js'
import { newRide, step } from './slope.js'
import { characters, chooser, firstOf, inSuit, skier, tellApp } from './students.js'

const WORDS = {
  en: {
    ski: 'Ski', slope: 'Slope', colors: { green: 'Green slopes', blue: 'Blue slopes', red: 'Red slopes', black: 'Black slopes' },
    record: 'Record', done: (n, all) => `${n} of ${all} slopes skied`, how: 'Hold left or right to turn. Straight down is the fastest.', gates: 'gates', top: 'top speed', best: 'New record!', finish: 'You made it!', on: 'Ski on from here', lift: 'Take the lift', again: 'Again', map: 'Ski map', paused: 'Paused', go: 'Go on', fall: 'Ouch!', loading: 'The snow is falling…',
    credit: 'Slopes and lifts: © OpenStreetMap contributors. Heights: Copernicus EU-DEM.', open: 'This map doesn’t show which slopes are open.',
  },
  nl: {
    ski: 'Skiën', slope: 'Piste', colors: { green: 'Groene pistes', blue: 'Blauwe pistes', red: 'Rode pistes', black: 'Zwarte pistes' },
    record: 'Record', done: (n, all) => `${n} van ${all} pistes geskied`, how: 'Houd links of rechts vast om te draaien. Rechtdoor gaat het snelst.', gates: 'poortjes', top: 'topsnelheid', best: 'Nieuw record!', finish: 'Je bent beneden!', on: 'Ski verder vanaf hier', lift: 'Neem de lift', again: 'Opnieuw', map: 'Pistekaart', paused: 'Gepauzeerd', go: 'Verder', fall: 'Au!', loading: 'De sneeuw valt…',
    credit: 'Pistes en liften: © OpenStreetMap-bijdragers. Hoogtes: Copernicus EU-DEM.', open: 'Deze kaart toont niet welke pistes open zijn.',
  },
  fr: {
    ski: 'Skier', slope: 'Piste', colors: { green: 'Pistes vertes', blue: 'Pistes bleues', red: 'Pistes rouges', black: 'Pistes noires' },
    record: 'Record', done: (n, all) => `${n} pistes skiées sur ${all}`, how: 'Appuie à gauche ou à droite pour tourner. Tout droit, c’est le plus rapide.', gates: 'portes', top: 'vitesse max', best: 'Nouveau record !', finish: 'Arrivée !', on: 'Continuer d’ici', lift: 'Prendre la remontée', again: 'Encore', map: 'Plan des pistes', paused: 'En pause', go: 'Continuer', fall: 'Aïe !', loading: 'La neige tombe…',
    credit: 'Pistes et remontées : © contributeurs OpenStreetMap. Altitudes : Copernicus EU-DEM.', open: 'Ce plan ne montre pas quelles pistes sont ouvertes.',
  },
}

const STYLE = `
body { background: #dfe8f6; font: 16px system-ui, -apple-system, Roboto, sans-serif; color: #fff; -webkit-user-select: none; user-select: none; -webkit-tap-highlight-color: transparent }
canvas { position: fixed; inset: 0; width: 100%; height: 100%; touch-action: none }
#top { position: fixed; top: 14px; left: 14px; right: 14px; display: flex; justify-content: space-between; align-items: start; pointer-events: none; font-variant-numeric: tabular-nums }
#top > div { padding: 8px 16px; border-radius: 18px; background: #0b1020cc }
#time { font-size: 30px; font-weight: 800; line-height: 1.1 }
#name { display: flex; align-items: center; gap: 8px; font-weight: 700; font-size: 15px }
.dot { flex: none; width: 13px; height: 13px; border-radius: 50%; border: 2px solid #fff; box-sizing: border-box }
#speed { text-align: right; font-size: 30px; font-weight: 800; line-height: 1.1 } #speed small { font-size: 14px } #left { font-size: 15px; font-weight: 700 }
#news { position: fixed; top: 120px; left: 0; right: 0; margin: 0 auto; width: fit-content; max-width: 74%; box-sizing: border-box; padding: 10px 22px; border-radius: 24px; background: #c62a3f; font-weight: 800; font-size: 20px; line-height: 1.3; text-align: center; pointer-events: none; opacity: 0; transition: opacity .2s }
#news.on { opacity: 1 } #news.low { top: auto; bottom: 34px; font-size: 17px }
#card { position: fixed; left: 12px; right: 12px; bottom: 12px; max-width: 440px; max-height: 66%; overflow-y: auto; margin: 0 auto; box-sizing: border-box; padding: 14px 16px 16px; border-radius: 20px; background: #0b1020f0 }
#card h1 { display: flex; align-items: center; gap: 9px; margin: 0 0 4px; font-size: 23px } #card h2 { margin: 14px 0 8px; font-size: 15px }
#card p { margin: 0 0 10px; line-height: 1.45; font-size: 15px } #card p.small { margin: 10px 0 0; font-size: 12px; color: #c3cadb }
#card strong { display: block; font-size: 42px; line-height: 1.15; font-variant-numeric: tabular-nums }
#card label { display: grid; grid-template-columns: 62px 1fr; align-items: center; gap: 8px; margin: 0 0 8px; font-size: 15px }
#card select { font: inherit; min-height: 46px; width: 100%; border-radius: 14px; border: 0; padding: 0 12px; background: #fff; color: #14161d }
#card button { font: inherit; font-weight: 700; font-size: 18px; width: 100%; min-height: 52px; border: 0; border-radius: 26px; background: #d23850; color: #fff }
#card .row { display: flex; gap: 8px } #card .row button, #card .list button { font-size: 16px; min-height: 48px } #card .plain, #card .list button { background: #ffffff26 }
#card .list { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 12px } #card .list button { display: flex; align-items: center; gap: 8px; width: auto; padding: 0 16px; border-radius: 24px; text-align: left }
[hidden] { display: none !important }`

const SCALE = 0.46, FEET = 3.6 * SCALE
const near = (value, to, speed, time) => value + (to - value) * (1 - Math.exp(-speed * time))
const clockText = (ms, lang) => `${Math.floor(ms / 60000)}:${((ms % 60000) / 1000).toLocaleString(lang, { minimumIntegerDigits: 2, minimumFractionDigits: 1, maximumFractionDigits: 1 })}`

// Slopes with the same name get a number, so each has its own record.
const seen = {}, keys = runs.map(({ name }) => { seen[name] = (seen[name] ?? 0) + 1; return seen[name] > 1 ? `${name} ${seen[name]}` : name })
const longOf = ({ line }) => { const p = pairs(line); let sum = 0; for (let i = 1; i < p.length; i++) sum += Math.hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]); return sum }

/** Skis, in the size of the figure. */
function skis(color) {
  const one = new Shapes()
  for (const side of [-1, 1]) {
    const x = side * 0.3
    one.box(0.25, 0.05, 3.3, color, [x, -3.57, 0.25]).box(0.25, 0.05, 0.5, color, [x, -3.48, 2.12], [-0.42, 0, 0]).box(0.06, 0.055, 2.6, '#f4f5f8', [x, -3.565, 0.25]).box(0.27, 0.12, 0.75, '#23262f', [x, -3.52, 0.1])
  }
  return one.geometry()
}

function models() {
  const snowman = new Shapes()
  for (const [y, r] of [[0.5, 0.62], [1.32, 0.44], [1.95, 0.3]]) snowman.add(new THREE.SphereGeometry(r, 18, 12), '#fbfdff', [0, y, 0])
  snowman.add(new THREE.ConeGeometry(0.06, 0.34, 8), '#e8762e', [0, 1.95, 0.42], [Math.PI / 2, 0, 0]).rod(0.3, 0.05, '#1c1f27', [0, 2.2, 0], [0, 0, 0], 16).rod(0.2, 0.34, '#1c1f27', [0, 2.38, 0], [0, 0, 0], 16).add(new THREE.TorusGeometry(0.33, 0.075, 8, 20), '#c62a3f', [0, 1.68, 0], [Math.PI / 2, 0, 0])
  for (const s of [-1, 1]) snowman.add(new THREE.SphereGeometry(0.045, 8, 6), '#14161d', [s * 0.11, 2.03, 0.27]).link([s * 0.4, 1.4, 0], [s * 0.95, 1.75, 0.1], 0.03, '#5b4632', 5)
  for (const y of [1.2, 1.42]) snowman.add(new THREE.SphereGeometry(0.04, 8, 6), '#14161d', [0, y, 0.43])

  // A ramp of snow with blue lines, which goes up in the direction of the slope.
  const ramp = new Shapes(), side = new THREE.Shape([[-3.4, -0.6], [0, -0.6], [0, 1.05], [-0.9, 0.66], [-1.9, 0.27], [-2.8, 0.05], [-3.4, 0]].map((p) => new THREE.Vector2(...p)))
  ramp.add(new THREE.ExtrudeGeometry(side, { depth: 4.4, bevelEnabled: false }).translate(0, 0, -2.2), '#eaf1ff', [0, 0, 0], [0, -Math.PI / 2, 0])
  for (const x of [-1.9, 1.9]) ramp.link([x, 1.07, -0.02], [x, 0.69, -0.9], 0.05, '#2563c9', 5).link([x, 0.69, -0.9], [x, 0.09, -2.7], 0.05, '#2563c9', 5)
  ramp.box(4.4, 0.1, 0.06, '#c62a3f', [0, 1.02, 0.02])

  const gate = (color) => {
    const one = new Shapes()
    for (const x of [-2.4, 2.4]) one.rod(0.045, 2.1, color, [x, 1.05, 0], [0, 0, 0], 8)
    for (const x of [-2.4, 2.4]) one.box(0.75, 0.55, 0.02, color, [x + Math.sign(x) * 0.38, 1.45, 0])
    return one.geometry()
  }
  return { snowman: snowman.geometry(), jump: ramp.geometry(), red: gate('#d8232f'), blue: gate('#2563c9') }
}

/** The arch at the end. */
function arch() {
  const group = new THREE.Group(), frame = new Shapes()
  for (const x of [-7, 7]) frame.rod(0.35, 5.4, '#c62a3f', [x, 2.4, 0], [0, 0, 0], 14)
  const sign = drawn(1024, 160, (pen, w, h) => {
    pen.fillStyle = '#c62a3f'; pen.fillRect(0, 0, w, h)
    for (const x of [0, w - 140]) for (let i = 0; i < 7; i++) for (let j = 0; j < 8; j++) { pen.fillStyle = (i + j) % 2 ? '#14161d' : '#fff'; pen.fillRect(x + i * 20, j * 20, 20, 20) }
    pen.fillStyle = '#fff'; pen.font = '900 118px system-ui, sans-serif'; pen.textAlign = 'center'; pen.textBaseline = 'middle'; pen.fillText('INDUSTRIA', w / 2, h / 2 + 6, w - 330)
  })
  const board = new THREE.Mesh(new THREE.BoxGeometry(14.4, 2.1, 0.3), new THREE.MeshStandardMaterial({ map: sign, roughness: 0.7 }))
  board.position.y = 5.2
  group.add(new THREE.Mesh(frame.geometry(), new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.6 })), board)
  return group
}

/** The round sign with the name of the slope. */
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

/** Shows the game. `look` is the own figure of a praesidium member, and `team` are the figures of everyone else. `times` are the records in milliseconds for each slope; the app hears about a new one. False when this phone can't show 3D. */
window.ski = ({ look = null, team = [], times = {}, who = -1, lang = 'en', night = false }) => {
  const words = WORDS[lang] ?? WORDS.en
  let renderer
  try { renderer = new THREE.WebGLRenderer({ antialias: true, powerPreference: 'high-performance' }) } catch { return false }
  let sharp = Math.min(window.devicePixelRatio, 2)
  renderer.setPixelRatio(sharp)
  renderer.toneMapping = THREE.NeutralToneMapping
  document.documentElement.lang = lang
  const page = (name, inside = {}, ...children) => { const e = Object.assign(document.createElement(name), inside); e.append(...children); return e }
  const canvas = renderer.domElement, chart = page('canvas'), clock = page('div', { id: 'time' }), title = page('div', { id: 'name' }), speed = page('div', { id: 'speed' }), rest = page('div', { id: 'left' }), news = page('div', { id: 'news', role: 'status' }), card = page('div', { id: 'card' }, page('p', { textContent: words.loading }))
  const top = page('div', { id: 'top', hidden: true }, page('div', {}, clock, title), page('div', {}, speed, rest))
  document.head.append(page('style', { textContent: STYLE }))
  document.body.append(canvas, chart, top, news, card)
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
  let chosen = firstOf(choices, who), dressed = null, parts

  const player = new THREE.Group(), body = new THREE.Group(), solid = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.6 })
  player.rotation.order = 'YXZ'
  player.add(body)
  scene.add(player)
  const dress = () => {
    if (dressed === chosen.id) return
    dressed = chosen.id
    body.clear()
    const figure = buildFigure(chosen.look, { simple: true }), eyes = []
    figure.traverse((o) => { o.castShadow = o.receiveShadow = false; if (o.name === 'eye') eyes.push(o) })
    figure.scale.setScalar(SCALE)
    parts = { figure, eyes, ...Object.fromEntries(['arm', 'armLeft', 'forearm', 'forearmLeft', 'hand', 'handLeft', 'leg', 'legLeft', 'head'].map((name) => [name, figure.getObjectByName(name)])) }
    // Skis on the feet, and poles in the hands.
    const on = new THREE.Mesh(skis(chosen.look.ski.jacket), solid)
    on.scale.setScalar(SCALE)
    parts.skis = on
    for (const hand of [parts.hand, parts.handLeft]) hand.add(new THREE.Mesh(new Shapes().rod(0.03, 2.5, '#c9ced8', [0, -0.15, -1], [Math.PI / 2, 0, 0], 6).rod(0.05, 0.3, '#1c1f27', [0, -0.15, 0.2], [Math.PI / 2, 0, 0], 8).rod(0.13, 0.03, '#1c1f27', [0, -0.15, -2.1], [Math.PI / 2, 0, 0], 12).geometry(), solid))
    body.add(figure, on)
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
    prints.forEach(([px, py, pz, pt, air], i) => [-0.2, -0.08, 0.08, 0.2].forEach((side, k) => at.setXYZ(i * 4 + k, px - Math.cos(pt) * side, air ? py - 60 : py + 0.04, pz + Math.sin(pt) * side)))
    at.needsUpdate = true
    track.geometry.setDrawRange(0, Math.max(0, prints.length - 1) * 12)
  }

  const made = models(), finishing = arch(), others = []
  scene.add(finishing)
  let mountain, map, way, ride, mode = 'loading', pick = 0, objects = new Map(), board, clocks = 0, since = 0, steer = 0, wanted = 0, slow = 0, told = 0, lie = 0, lean = 0, dip = 0, text = ''
  const from = new THREE.Vector3(), to = new THREE.Vector3()

  // ---- The cards ----
  const say = (message) => { news.textContent = message; news.className = 'on'; told = 1.4 }
  const done = (i) => times[keys[i]] !== undefined
  const facts = (i) => { const p = pairs(runs[i].line), long = longOf(runs[i]), [a, b] = [p[0], p.at(-1)].map(([x, z]) => Math.round(height(x, z))); return `${(long / 1000).toLocaleString(lang, { maximumFractionDigits: 1, minimumFractionDigits: 1 })} km · ${a} m → ${b} m${done(i) ? ` · ${words.record} ${clockText(times[keys[i]], lang)}` : ''}` }
  const heading = (i) => page('h1', {}, dot(runs[i].color), runs[i].name)
  const button = (textContent, onclick, className = '') => page('button', { textContent, onclick, className })
  const slopes = page('select')
  for (const color of ['green', 'blue', 'red', 'black']) slopes.append(page('optgroup', { label: words.colors[color] }, ...runs.map((run, i) => [run, i]).filter(([run]) => run.color === color).map(([, i]) => page('option', { textContent: keys[i], value: i }))))
  slopes.onchange = () => choose(+slopes.value)
  function choose(i) { pick = i; look2map(); map.show(i) }
  function look2map() {
    mode = 'map'
    top.hidden = true
    chart.hidden = false
    slopes.value = pick
    card.replaceChildren(heading(pick), page('p', { textContent: facts(pick) }), page('label', {}, words.slope, slopes), chooser(choices, chosen, lang, (one) => { chosen = one; tellApp('who', one.id) }), button(words.ski, () => begin(pick)), page('p', { className: 'small', textContent: `${words.done(runs.filter((_, k) => done(k)).length, runs.length)}. ${words.open} ${words.credit}` }))
    card.hidden = false
  }
  /** Where you can go from a place: slopes that start there, not higher than you are. */
  const starts = (x, z, far) => runs.map((run, i) => [i, Math.hypot(run.line[0] - x, run.line[1] - z), height(run.line[0], run.line[1])]).filter(([, d, y]) => d < far && y < height(x, z) + 14).sort((a, b) => a[1] - b[1]).map(([i]) => i)
  const chips = (list) => page('div', { className: 'list' }, ...list.map((i) => { const b = page('button', { onclick: () => begin(i) }, dot(runs[i].color), runs[i].name); return b }))
  function finish() {
    const ms = Math.round(ride.time * 1000), key = keys[pick], better = !done(pick) || ms < times[key], first = !done(pick)
    if (better) { times[key] = ms; tellApp('ski', JSON.stringify(times)) }
    mode = 'over'
    since = 0
    top.hidden = true
    const [x, z] = pairs(runs[pick].line).at(-1), next = starts(x, z, 160).filter((i) => i !== pick).slice(0, 4), up = lifts.map((lift) => ({ ...lift, off: Math.hypot(lift.line[0] - x, lift.line[1] - z) })).filter(({ off }) => off < 260).sort((a, b) => a.off - b.off)
    const rides = []
    for (const lift of up) { const from = starts(lift.line[2], lift.line[3], 160).slice(0, 4); if (from.length && rides.length < 3 && !rides.some(([name]) => name === lift.name)) rides.push([lift.name, from]) }
    card.replaceChildren(page('h1', { textContent: better && !first ? words.best : words.finish }), page('strong', { textContent: clockText(ms, lang) }),
      page('p', { textContent: [`${words.top} ${Math.round(ride.top * 3.6)} km/h`, ...(ride.all ? [`${ride.gates}/${ride.all} ${words.gates}`] : []), ...(better ? [] : [`${words.record.toLowerCase()} ${clockText(times[key], lang)}`])].join(' · ') }),
      ...(next.length ? [page('h2', { textContent: words.on }), chips(next)] : []), ...rides.flatMap(([name, from]) => [page('h2', { textContent: `${words.lift} ${name}` }), chips(from)]),
      page('div', { className: 'row' }, button(words.again, () => begin(pick)), button(words.map, () => choose(pick), 'plain')))
    card.hidden = false
    card.scrollTop = 0
  }
  function pause() {
    if (mode !== 'ski') return
    mode = 'paused'
    card.replaceChildren(page('h1', { textContent: words.paused }), page('div', { className: 'row' }, button(words.go, () => { mode = 'ski'; card.hidden = true; steer = wanted = 0 }), button(words.map, () => choose(pick), 'plain')))
    card.hidden = false
  }

  // ---- On the slope ----
  function begin(i) {
    pick = i
    const run = runs[i]
    dress()
    mountain ??= new Mountain(scene, night)
    for (const object of objects.values()) scene.remove(object)
    objects = new Map()
    way = new Way(run)
    mountain.open(way, run.color)
    ride = newRide({ long: way.long, slope: (s) => way.slope(s), bend: (s) => way.bend(s), half: way.half, seed: i })
    const start = way.at(ride.s)
    mountain.follow(start.x, start.z, true)
    if (board) scene.remove(board)
    board = plate(run)
    stand(board, 26, way.half + 3, Math.PI)
    scene.add(board)
    stand(finishing, way.long - 1, 0, Math.PI)
    prints.length = 0
    mode = 'ski'
    since = steer = wanted = lie = lean = dip = 0
    chart.hidden = card.hidden = true
    top.hidden = false
    title.replaceChildren(dot(run.color), run.name)
    text = ''
    from.y = 1e9
    draw(0)
    if (!Object.keys(times).length) { say(words.how); told = 5; news.className = 'on low' } else news.className = ''
  }
  /** Puts something on the snow. */
  function stand(object, s, side, turn = 0) {
    const at = way.at(s, side)
    object.position.set(at.x, mountain.ground(at.x, at.z, true), at.z)
    object.rotation.set(0, at.turn + turn, 0)
    return at
  }

  // Hold a finger left or right. The further from the middle, the sharper the turn.
  const hold = (e) => { const x = (e.clientX - innerWidth / 2) / Math.min(170, innerWidth * 0.36); wanted = Math.max(-1, Math.min(1, Math.sign(x) * Math.max(0.35, Math.abs(x)))) }
  let finger = null
  canvas.addEventListener('pointerdown', (e) => { finger = e.pointerId; canvas.setPointerCapture(e.pointerId); hold(e) })
  canvas.addEventListener('pointermove', (e) => { if (e.pointerId === finger) hold(e) })
  for (const name of ['pointerup', 'pointercancel']) canvas.addEventListener(name, (e) => { if (e.pointerId === finger) { finger = null; wanted = 0 } })
  const keysDown = { ArrowLeft: -1, ArrowRight: 1 }
  addEventListener('keydown', (e) => { if (keysDown[e.key] && mode === 'ski') { wanted = keysDown[e.key]; e.preventDefault() } })
  addEventListener('keyup', (e) => { if (keysDown[e.key] === wanted) wanted = 0 })
  document.addEventListener('visibilitychange', () => { if (document.hidden) pause() })
  function fit() {
    renderer.setSize(innerWidth || 300, innerHeight || 300, false)
    camera.aspect = (innerWidth || 300) / (innerHeight || 300)
    camera.fov = Math.max(55, Math.min(78, 2 * Math.atan(0.36 / camera.aspect) * 180 / Math.PI))
    camera.updateProjectionMatrix()
    if (map && !chart.hidden) map.draw()
  }
  addEventListener('resize', fit)
  fit()

  const thingMesh = (thing) => {
    const group = new THREE.Group()
    group.rotation.order = 'YXZ'
    if (thing.kind === 'skier') {
      const k = thing.who % 6
      others[k] ??= skier(k)
      const one = others[k].clone(), on = new THREE.Mesh(skis('#4b5365'), solid)
      one.scale.setScalar(SCALE); on.scale.setScalar(SCALE)
      one.position.y = on.position.y = FEET
      one.rotation.x = 0.22
      group.add(one, on, shadow(1.4, 2.4))
    } else {
      group.add(new THREE.Mesh(made[thing.kind === 'gate' ? thing.color : thing.kind], solid))
      if (thing.kind === 'snowman') group.add(shadow(2.2, 2.2))
    }
    scene.add(group)
    return group
  }

  function draw(time) {
    if (mode !== 'ski' && mode !== 'paused' && mode !== 'over') return
    clocks += time
    since += time
    if (mode === 'ski' && time) {
      // Three seconds to look around would be too long; a short look at the skier is enough.
      if (since > 1.3) {
        steer = near(steer, wanted, 9, time)
        for (const event of step(ride, time, steer)) {
          if (event === 'fall') say(words.fall)
          if (event === 'gate') say(`${ride.gates}/${ride.all}`), told = 0.7
          if (event === 'land') dip = 1
          if (event === 'finish') { finish(); break }
        }
      }
    } else if (mode === 'over') { ride.v = near(ride.v, 0, 0.9, time); ride.turn = near(ride.turn, 0, 2, time); ride.s = Math.min(ride.long + 24, ride.s + ride.v * Math.cos(ride.turn) * time) }
    const at = way.at(ride.s, ride.x), ground = mountain.ground(at.x, at.z), go = at.turn - ride.turn
    mountain.follow(at.x, at.z)
    mountain.live(clocks, at.x, at.z)
    const label = `${clockText(ride.time * 1000, lang)}|${Math.round((mode === 'over' ? 0 : ride.v) * 3.6)}|${Math.max(0, Math.round((ride.long - ride.s) / 10) * 10)}`
    if (label !== text) { text = label; const [a, b, c] = label.split('|'); clock.textContent = a; speed.replaceChildren(b, page('small', { textContent: ' km/h' })); rest.textContent = `${c} m` }

    // The skier lies along the snow, and leans into the turn.
    const e = 0.9, fx = Math.sin(go), fz = Math.cos(go), front = mountain.ground(at.x + fx * e, at.z + fz * e), back = mountain.ground(at.x - fx * e, at.z - fz * e), right = mountain.ground(at.x - fz * e, at.z + fx * e), left = mountain.ground(at.x + fz * e, at.z - fx * e)
    const pitch = Math.atan2(back - front, 2 * e), roll = Math.atan2(left - right, 2 * e), fallen = ride.down > 0 && mode === 'ski'
    lie = near(lie, fallen ? Math.min(1, ride.down * 2) : 0, 10, time)
    lean = near(lean, mode === 'ski' ? ride.turn : 0, 8, time)
    dip = near(dip, 0, 5, time)
    const carve = Math.abs(lean), air = ride.up > 0
    player.position.set(at.x, Math.max(ground, (front + back) / 2) + ride.up, at.z)
    player.rotation.set(air ? pitch * 0.6 : pitch, go, air ? 0 : roll * 0.7)
    body.rotation.z = lean * 0.42 + lie * 1.35
    body.position.y = lie * 0.35
    const crouch = mode === 'over' ? 0.05 : Math.min(0.5, 0.18 + ride.v * 0.011) + dip * 0.25, { figure, arm, armLeft, forearm, forearmLeft, leg, legLeft, head, eyes, skis: on } = parts
    // The body leans to the front over the feet, which stay flat on the skis.
    figure.rotation.x = crouch * 0.75
    figure.position.set(0, FEET * Math.cos(crouch * 0.75) - dip * 0.1, -FEET * Math.sin(crouch * 0.75) * 0.55)
    leg.rotation.x = legLeft.rotation.x = -crouch * 0.75
    on.position.y = FEET
    head.rotation.set(-crouch * 0.55, lean * -0.3, 0)
    const push = mode === 'ski' && ride.v < 7 && !fallen && since > 1.3 ? Math.sin(clocks * 7) * 0.5 : 0, joy = mode === 'over' && since > 0.5 ? 1 : 0, up = air ? 0.9 : 0
    arm.rotation.set(-0.5 - crouch * 0.6 + push - joy * 1.9, 0, -0.5 - carve * 0.3 - up - lie); armLeft.rotation.set(-0.5 - crouch * 0.6 + push - joy * 1.9, 0, 0.5 + carve * 0.3 + up + lie)
    forearm.rotation.x = forearmLeft.rotation.x = -0.85 - push * 0.5 + joy * 0.6
    const blink = Math.max(0, 1 - Math.abs((clocks * 1000 % 3700) - 110) / 90)
    for (const eye of eyes) eye.scale.y = fallen ? 0.12 : 1 - blink * 0.88
    player.visible = !ride.safe || mode !== 'ski' || Math.sin(clocks * 36) > -0.4
    below.position.set(at.x, ground, at.z)
    below.rotation.set(pitch, go, 0)
    below.scale.setScalar(Math.max(0.4, 1 - ride.up * 0.2))
    if (mode === 'ski' && time) {
      const deep = Math.abs(ride.x) > ride.half
      if (!air && ride.v > 5) spray(Math.random() < (deep ? 1 : carve * 1.8) ? (deep ? 4 : 2) : 0, at.x - fx * 0.5, ground, at.z - fz * 0.5, fx * ride.v * 0.45 + fz * lean * 5, fz * ride.v * 0.45 - fx * lean * 5, 2.2)
      if (fallen && ride.down > 1.1) spray(5, at.x, ground, at.z, fx * 4, fz * 4, 5)
      const last = prints[0]
      if (!last || Math.hypot(last[0] - at.x, last[2] - at.z) > 0.55) print(at.x, ground, at.z, go, air)
    }
    const dots = cloud.geometry.attributes.position
    flakes.forEach((f, i) => { if (f.life > 0) { f.life -= time; f.go.y -= 7 * time; f.at.addScaledVector(f.go, time) } else f.at.y = -1e4; dots.setXYZ(i, f.at.x, f.at.y, f.at.z) })
    dots.needsUpdate = true

    // What's on the slope in front of the skier.
    for (const thing of ride.things) {
      const seen = thing.s > ride.s - 14 && thing.s < Math.min(ride.long - 3, ride.s + 190)
      let object = objects.get(thing)
      if (!seen) { if (object) { scene.remove(object); objects.delete(thing) } continue }
      if (!object) { objects.set(thing, object = thingMesh(thing)); stand(object, thing.s, thing.x); object.rotation.x = Math.atan(way.slope(thing.s)) }
      if (thing.kind === 'skier') {
        const swing = Math.cos(thing.phase) * thing.wide * 1.1 / thing.pace
        stand(object, thing.s, thing.x, -swing)
        object.rotation.x = Math.atan(way.slope(thing.s))
        object.children[0].rotation.z = swing * 0.8
        object.visible = thing.s > ride.s - 2.5
      } else if (thing.kind === 'gate' && thing.passed) object.children[0].scale.y = near(object.children[0].scale.y, 0.55, 9, time)
    }

    // The camera follows from above, and swings around the skier at the start and the end.
    const show = mode === 'over' ? smooth(0.6, 2.4, since) : 1 - smooth(0.5, 1.7, since), ahead = way.at(Math.min(ride.long + 25, ride.s + 13), ride.x * 0.55), line = Math.atan2(ahead.x - at.x, ahead.z - at.z), turn = line + show * 2.7, off = 7.4 - show * (mode === 'over' ? 1.6 : 2.8)
    const cx = at.x - Math.sin(turn) * off, cz = at.z - Math.cos(turn) * off, floor = mountain.ground(cx, cz), cy = Math.max(floor + 1.5, player.position.y + 4.3 - show * 2.8 + (floor - ground) * 0.55)
    if (from.y > 1e8) from.set(cx, cy, cz)
    const quick = show > 0 && show < 1 ? 14 : 9
    from.set(near(from.x, cx, quick, time), near(from.y, cy, quick, time), near(from.z, cz, quick, time))
    const aim = mountain.ground(ahead.x, ahead.z)
    to.set(at.x + (ahead.x - at.x) * (1 - show), (player.position.y + (mode === 'over' ? -0.75 : 0.75)) * show + (aim + 0.6) * (1 - show), at.z + (ahead.z - at.z) * (1 - show))
    camera.position.copy(from)
    camera.lookAt(to)
    if (told && (told -= time) <= 0) { told = 0; news.classList.remove('on') }
    renderer.render(scene, camera)
  }

  let before = performance.now()
  const frame = (now) => {
    const time = (now - before) / 1000
    before = now
    // A slow phone gets a less sharp picture, so the game stays smooth.
    if (mode === 'ski' && time < 0.25) slow = slow * 0.97 + time * 0.03
    if (slow > 0.026 && sharp > 1) { sharp = Math.max(1, sharp * 0.75); slow = 0.016; renderer.setPixelRatio(sharp); fit() }
    draw(Math.min(0.05, time))
  }
  load().then(() => {
    map = new SkiMap(chart, { onPick: choose, done, bottom: () => card.offsetHeight + 12 })
    pick = Math.max(0, runs.findIndex(({ name }) => name === 'Vallons'))
    look2map()
    map.chosen = pick
    map.whole()
    // The other skiers are made one by one while the map is open, so the slope stays smooth.
    const making = setInterval(() => { const k = others.length; if (k < 6 && mode !== 'ski') others.push(skier(k)); if (k >= 5) clearInterval(making) }, 350)
    if (!window.still) renderer.setAnimationLoop(frame)
    else window.game = { draw, begin, choose, finish, pause, map, runs, keys, steer: (v) => { wanted = v }, get ride() { return ride }, get mode() { return mode }, get mountain() { return mountain }, get way() { return way }, renderer }
  })
  return true
}
