// Made-up students who stand talking on the spiral, or run along in the 24-hour run. They don't look like anyone in particular,
// except the runners of Farmaceutica, Psychologische Kring and Run for Specials, who agreed to it.
import * as THREE from 'three'
import { RIBBONS, TEAMS } from './course.js'
import { building } from './figure.js'
import { drawn, finished } from './shapes.js'

const short = { front: 0.6, side: 0, top: 0.18, sides: 0.05 }, long = { front: 0.42, side: 0.1, top: 0.12, sides: 0.1, part: 0.32, long: 1.6, overEars: true, back: -0.7 }
const LOOKS = [
  { top: '#c8553d', skin: '#f3c9ab', hair: '#5d4029', smile: 0.9, tshirt: true, bag: '#2b4a7f', style: { ...short, quiff: 0.12, messy: 0.7 } },
  { top: '#e3c14f', skin: '#f3c9ab', hair: '#c4622d', brow: '#9a5230', lashes: true, open: true, tshirt: true, style: { ...long, long: 1.2, curls: 0.13, wavy: 0.05 } },
  { top: '#7a5aa6', skin: '#f7d5bf', hair: '#d9b36a', brow: '#a5803f', eyes: '#5b87ad', lashes: true, tshirt: true, style: { ...long, long: 1.5 } },
  { top: '#5d86b8', skin: '#8a5a3c', hair: '#17130f', open: true, tshirt: true, bag: '#38404d', style: { ...short, top: 0.34, sides: 0.26, curls: 0.12, overEars: true } },
  { top: '#4d7a4a', skin: '#f7d5bf', hair: '#a9803f', brow: '#8a6530', eyes: '#5b87ad', beard: 'stubble', smile: 0.7, tshirt: true, style: { ...short, sweep: 0.9, top: 0.2, sides: 0.09 } },
  { top: '#d9d5cb', skin: '#eab68f', hair: '#3a281c', smile: 0.7, cap: '#a62b38', tshirt: true, style: { ...short, top: 0.07, sides: 0.07 } },
  { top: '#3f7d6b', skin: '#dba47a', hair: '#17130f', hijab: '#7f97b8', lashes: true, smile: 0.8, bag: '#a14d5c', style: long },
  { top: '#b8697d', skin: '#f7d5bf', hair: '#4a3222', lashes: true, glasses: { shape: 'round', color: '#c9a23a', thick: 0.016 }, tshirt: true, style: { ...long, long: 0.9, fringe: 0.3 } },
  { top: '#e8e4da', skin: '#eab68f', hair: '#33231a', lashes: true, open: true, tshirt: true, bag: '#7b6148', style: { ...long, long: 1.4, wavy: 0.05 } },
  { top: '#33476b', skin: '#f3c9ab', hair: '#c79a55', brow: '#94703a', eyes: '#6d8558', glasses: { shape: 'square', color: '#23262f', thick: 0.02 }, tshirt: true, style: { ...short, top: 0.27, sides: 0.15, curls: 0.12 } },
]
export const COUNT = LOOKS.length
// Three runners with their own look, and who they turn their head for: an easter egg.
const FARMA = { skin: '#f3c9ab', hair: '#3b2a22', brow: '#33241c', brows: 0.036, eyes: '#5a3a22', lashes: true, open: true, lips: '#b8545a', earrings: '#c9ced6', scarf: ['#17893a', '#f4f4f0'], likes: 'Lukas', style: { ...long, long: 1.12, part: 0.12, fringe: 0, wavy: 0.03, sides: 0.13 } }
const PSYCHO = { skin: '#f5cdb0', hair: '#7d5c40', brow: '#5a4130', brows: 0.034, eyes: '#75734a', lashes: true, smile: 0.7, lips: '#c4606a', blush: 0.2, earrings: '#d6a93c', likes: 'Seppe', style: { ...long, long: 1.4, part: 0.05, fringe: 0, wavy: 0.025, ends: '#b98d5e' } }
const SPECIALS = { skin: '#efc3a2', hair: '#59412f', brow: '#33251c', brows: 0.042, eyes: '#6f6640', lashes: true, smile: 0.85, lips: '#c95f68', likes: 'Witse', style: { ...long, long: 1.45, part: 0.06, fringe: 0, wavy: 0.008, ends: '#80634a' } }

const solid = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.85, side: THREE.DoubleSide })

/**
 * Makes everything in `parts` bit by bit into one light mesh around `middle`, so that a group of students stays quick to draw.
 * Points in the same small cube of `size` become one point, and triangles that are gone or double then are left out. The face and the eyes stay finer.
 */
function* together(parts, middle, coarse, face = 0.045) {
  const at = [], colors = [], index = [], known = new Map(), seen = new Set(), p = new THREE.Vector3(), color = new THREE.Color(), jeans = new THREE.Color('#4a6796')
  let number = 0, done = 0
  const meshes = []
  for (const part of parts) part.traverse((o) => { if (o.isMesh && o.name !== 'glass' && o.name !== 'name') meshes.push(o) })
  for (const o of meshes) {
    number++
    const size = o.parent.name === 'eye' ? 0.035 : o.name === 'thin' ? 0.04 : o.name === 'fine' ? 0.018 : o.parent.name === 'head' && o === o.parent.children[0] ? face : coarse
    const place = o.geometry.attributes.position, own = o.material.vertexColors && o.geometry.attributes.color, base = o.material.map ? jeans : o.material.color
    const order = o.geometry.index, count = order ? order.count : place.count, points = new Int32Array(place.count)
    for (let i = 0; i < place.count; i++) {
      if (++done % 1500 === 0) yield
      p.fromBufferAttribute(place, i).applyMatrix4(o.matrixWorld)
      // Its own number for each part, so that the colours of an eye and a face don't mix.
      const key = `${number},${Math.round(p.x / size)},${Math.round(p.y / size)},${Math.round(p.z / size)}`
      let point = known.get(key)
      if (point === undefined) {
        known.set(key, point = at.length / 3)
        at.push(p.x - middle.x, p.y - middle.y, p.z - middle.z)
        color.copy(base)
        if (own) { color.r *= own.getX(i); color.g *= own.getY(i); color.b *= own.getZ(i) }
        colors.push(color.r, color.g, color.b)
      }
      points[i] = point
    }
    for (let i = 0; i < count; i += 3) {
      if (++done % 1500 === 0) yield
      const [a, b, c] = [0, 1, 2].map((k) => points[order ? order.getX(i + k) : i + k])
      if (a === b || b === c || a === c) continue
      const triangle = [a, b, c].sort((x, y) => x - y).join()
      if (seen.has(triangle)) continue
      seen.add(triangle)
      index.push(a, b, c)
    }
  }
  const shape = new THREE.BufferGeometry()
  shape.setAttribute('position', new THREE.Float32BufferAttribute(at, 3))
  shape.setAttribute('color', new THREE.Float32BufferAttribute(colors, 3))
  shape.setIndex(index)
  shape.computeVertexNormals()
  const mesh = new THREE.Mesh(shape, solid)
  mesh.position.copy(middle)
  return mesh
}

/** Student number `i`, with a head and an arm that can move, made bit by bit. */
export function* student(i) {
  const look = LOOKS[i], figure = yield* building(look, { rough: true }), part = (name) => figure.getObjectByName(name)
  part('forearm').rotation.x = -1.7
  part('forearm').rotation.z = 0.5
  part('arm').rotation.x = -0.35
  if (look.bag) {
    const bag = new THREE.Mesh(new THREE.CapsuleGeometry(0.42, 0.5, 4, 12), new THREE.MeshStandardMaterial({ color: look.bag }))
    bag.scale.set(1, 1, 0.55)
    bag.position.set(0, -1.95, -0.6)
    figure.add(bag)
  }
  figure.updateMatrixWorld(true)
  const head = part('head'), arm = part('arm'), shoulder = arm.getWorldPosition(new THREE.Vector3()), body = figure.children.filter((o) => o !== head && o !== arm)
  const made = new THREE.Group()
  for (const [parts, middle, size] of [[body, new THREE.Vector3(), 0.09], [[head], new THREE.Vector3(0, -1.1, 0), 0.085], [[arm], shoulder, 0.07]]) {
    yield
    made.add(yield* together(parts, middle, size))
  }
  return made
}

// All the other teams: their number, one of the looks or their own, and what's different when that look comes back.
const RUNNING = [
  [2, 0], [12, FARMA], [4, 1], [7, PSYCHO], [15, SPECIALS], [1, 2], [14, 5], [9, 7], [8, 3], [5, 8], [16, 9], [21, 2, { hair: '#5a3a26', brow: '#40291b', eyes: '#6d8558' }],
  [17, 4, { hair: '#4a3222', brow: '#33231a', beard: undefined }], [13, 6], [10, 1, { hair: '#54382a', brow: '#3d291f' }], [18, 5, { hair: '#a9803f', cap: '#1f3f94', skin: '#f3c9ab' }], [3, 7, { hair: '#d0a45c', brow: '#96733c' }],
  [20, 8, { hair: '#a5532c', brow: '#80431f', skin: '#f7d5bf' }], [6, 0, { hair: '#2b1d15', beard: 'stubble', skin: '#eab68f' }],
]
export const RACERS = RUNNING.length

/** Runner number `i` of another team, made bit by bit: the body and the head, both arms, both legs, and the number on the shirt. */
export function* racer(i) {
  const [number, like, other] = RUNNING[i], { top, bag, likes, ...look } = LOOKS[like] ?? like, [color, print] = TEAMS[number], figure = yield* building({ ...look, ...other, run: { color, print, number, paint: RIBBONS[number] ?? [color, print] } }, { rough: true }), part = (name) => figure.getObjectByName(name)
  for (const name of ['forearm', 'forearmLeft']) part(name).rotation.x = -1.3
  figure.updateMatrixWorld(true)
  const moving = ['arm', 'armLeft', 'leg', 'legLeft', ...(likes ? ['head'] : [])].map(part), names = figure.children.filter((o) => o.name === 'name')
  const made = new THREE.Group()
  yield
  made.add(yield* together(figure.children.filter((o) => !moving.includes(o)), new THREE.Vector3(), 0.11, 0.1))
  for (const o of moving) {
    yield
    made.add(yield* together([o], o.getWorldPosition(new THREE.Vector3()), o.name === 'head' ? 0.07 : 0.09))
  }
  made.add(names[0])
  if (likes) Object.assign(made.userData, { likes, head: made.children[5] })
  return made
}

const SAID = {
  en: ['Blah blah blah', 'Recup tonight?', 'Did you study yet?', 'When is the deadline?', 'Haha!', 'Lunch at Alma?'],
  nl: ['Bla bla bla', 'Straks Recup?', 'Al gestudeerd?', 'Wanneer is de deadline?', 'Haha!', 'Mee naar Alma?'],
  fr: ['Bla bla bla', 'Au Recup ce soir ?', 'Tu as étudié ?', 'C’est quand la deadline ?', 'Haha !', 'On va à l’Alma ?'],
}

/** The speech bubbles. */
export const bubbles = (lang) => (SAID[lang] ?? SAID.en).map((text) => new THREE.SpriteMaterial({ map: drawn(512, 160, (pen, w) => {
  pen.fillStyle = '#ffffff'
  pen.beginPath(); pen.roundRect(4, 4, w - 8, 116, 50); pen.fill()
  pen.beginPath(); pen.moveTo(w / 2 - 26, 112); pen.lineTo(w / 2 + 26, 112); pen.lineTo(w / 2 - 8, 156); pen.fill()
  pen.fillStyle = '#14161d'; pen.font = '700 54px system-ui, sans-serif'; pen.textAlign = 'center'; pen.textBaseline = 'middle'
  pen.fillText(text, w / 2, 65, w - 60)
}) }))

// Ski suits: the jacket, the trousers and the helmet.
const SUITS = [['#c62a3f', '#1f2430', '#f1f2f4'], ['#2348b5', '#23262f', '#c62a3f'], ['#15803d', '#2b2f3a', '#1f2430'], ['#7a4bb0', '#e6e8ee', '#f1f2f4'], ['#e3c14f', '#2f3f63', '#2348b5'], ['#1fa3b0', '#23262f', '#e8e4da'], ['#e0637f', '#2f3340', '#23262f'], ['#33476b', '#7b6148', '#e3c14f']]

// ---- Who you can play with ----

const SWIPE = { en: { you: 'you', last: 'Previous player', next: 'Next player' }, nl: { you: 'jij', last: 'Vorige speler', next: 'Volgende speler' }, fr: { you: 'toi', last: 'Joueur précédent', next: 'Joueur suivant' } }

/** The praesidium, to choose from. Someone's own figure comes first. */
export function characters(look, team) {
  const all = [...(look ? [look] : []), ...team.filter(({ id }) => id !== look?.id)].map((one) => {
    // The first lines on the shirt are the first name and the function.
    const [name, does = ''] = one.shirt.split('\n').map((line) => line === line.toUpperCase() ? line[0] + line.slice(1).toLowerCase() : line)
    return { id: one.id, own: one === look, name, does, look: one }
  })
  return all.sort((a, b) => b.own - a.own || a.name.localeCompare(b.name) || a.does.localeCompare(b.does))
}

/** Who to start with: the last one that was chosen, your own figure, or anyone. */
export const firstOf = (all, last) => all.find(({ id }) => id === last) ?? all.find(({ own }) => own) ?? all[Math.floor(Math.random() * all.length)]

/** The name with an arrow on each side, above the card. A game puts the figure behind it, and calls `turn` when someone swipes. */
export function picker(all, chosen, lang, onChange) {
  const make = (tag, inside, ...children) => { const e = Object.assign(document.createElement(tag), inside); e.append(...children); return e }
  const name = make('b'), does = make('small'), words = SWIPE[lang] ?? SWIPE.en
  let at = all.indexOf(chosen)
  const write = () => { const { own, name: called, does: job } = all[at]; name.textContent = own ? `${called} (${words.you})` : called; does.textContent = job }
  const turn = (by) => { at = (at + by + all.length) % all.length; write(); onChange(all[at], by) }
  write()
  const arrow = (textContent, ariaLabel, by) => make('button', { textContent, ariaLabel, onclick: () => turn(by) })
  return { element: make('div', { id: 'pick' }, arrow('‹', words.last, -1), make('span', { role: 'status' }, name, does), arrow('›', words.next, 1)), turn }
}
export const PICKER = `
#pick { position: absolute; left: 0; right: 0; bottom: 100%; display: flex; align-items: center; justify-content: space-between; gap: 8px; padding-bottom: 10px }
#pick span { min-width: 0; padding: 6px 20px; border-radius: 24px; background: #0b1020cc; text-align: center } #pick b { display: block; font-size: 21px; line-height: 1.2 } #pick small { display: block; font-size: 13px; color: #d5dbea }
#card #pick button { flex: none; width: 54px; min-height: 54px; padding: 0 0 5px; border-radius: 50%; background: #0b1020cc; color: #fff; font-size: 34px; font-weight: 600; line-height: 1 }`

/** Tells the app something to remember. */
export const tellApp = (event, value) => { if (window.app) window.app[event](value); else window.webkit?.messageHandlers?.[event]?.postMessage(value) }

/** A look in ski clothes. The hair lies flat under the helmet. */
export function inSuit({ cap, bag, run, hijab, shades, ...look }, i = 1) {
  const [jacket, pants, helmet] = SUITS[i % SUITS.length]
  return { ...look, hair: hijab ?? look.hair, style: { ...look.style, top: 0.07, sides: 0.07, quiff: 0, curls: undefined, wavy: 0, messy: 0, tucked: true }, ski: { jacket, pants, helmet } }
}
