// Made-up students who stand talking on the spiral, or run along in the 24-hour run. They don't look like anyone in particular.
import * as THREE from 'three'
import { TEAMS } from './course.js'
import { buildFigure } from './figure.js'
import { drawn } from './shapes.js'

const short = { front: 0.6, side: 0, top: 0.18, sides: 0.05 }, long = { front: 0.42, side: 0.1, top: 0.12, sides: 0.1, part: 0.32, long: 1.6, overEars: true, back: -0.7 }
const LOOKS = [
  { top: '#c8553d', skin: '#8a5a3c', hair: '#17130f', smile: 0.9, tshirt: true, bag: '#2b4a7f', style: { ...short, top: 0.34, sides: 0.26, curls: 0.12, overEars: true } },
  { top: '#e3c14f', skin: '#f3c9ab', hair: '#c4622d', brow: '#9a5230', lashes: true, open: true, tshirt: true, style: { ...long, long: 1.2, curls: 0.13, wavy: 0.05 } },
  { top: '#3f7d6b', skin: '#dba47a', hair: '#17130f', hijab: '#7f97b8', lashes: true, smile: 0.8, bag: '#a14d5c', style: long },
  { top: '#7a5aa6', skin: '#f7d5bf', hair: '#3f6fb0', brow: '#3a2a20', lashes: true, glasses: { shape: 'round', color: '#c9a23a', thick: 0.016 }, tshirt: true, style: { ...long, long: 0.9, fringe: 0.3 } },
  { top: '#5d86b8', skin: '#5b3a28', hair: '#17130f', open: true, beard: 'stubble', tshirt: true, bag: '#38404d', style: { ...short, top: 0.07, sides: 0.04 } },
  { top: '#d9d5cb', skin: '#eab68f', hair: '#1a1512', smile: 0.7, cap: '#a62b38', tshirt: true, style: { ...short, top: 0.07, sides: 0.07 } },
]
export const COUNT = LOOKS.length

/** The next runners of Industria in the relay. Made up as well, and their names aren't those of anyone in the praesidium. */
export const TEAM = [
  { name: 'Noor', skin: '#f3c9ab', hair: '#d9b36a', brow: '#a5803f', lashes: true, open: true, style: { ...long, long: 1.3 } },
  { name: 'Amadou', skin: '#6f4630', hair: '#17130f', smile: 0.9, beard: 'stubble', style: { ...short, top: 0.12, sides: 0.05 } },
  { name: 'Yasmin', skin: '#dba47a', hair: '#2a1c14', lashes: true, smile: 0.8, glasses: { shape: 'round', color: '#23262f', thick: 0.02 }, style: { ...long, long: 1, fringe: 0.25 } },
  { name: 'Jef', skin: '#f7d5bf', hair: '#b5532a', brow: '#8a4526', open: true, style: { ...short, top: 0.28, sides: 0.16, curls: 0.1 } },
]

const solid = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.85, side: THREE.DoubleSide })

/**
 * Everything in `parts` as one light mesh around `middle`, so that a group of students stays quick to draw.
 * Points in the same small cube of `size` become one point, and triangles that are gone or double then are left out. The face and the eyes stay finer.
 */
function together(parts, middle, coarse, face = 0.045) {
  const at = [], colors = [], index = [], known = new Map(), seen = new Set(), p = new THREE.Vector3(), color = new THREE.Color(), jeans = new THREE.Color('#4a6796')
  let number = 0
  for (const part of parts) part.traverse((o) => {
    if (!o.isMesh || o.name === 'glass' || o.name === 'name') return
    number++
    const size = o.parent.name === 'eye' ? 0.035 : o.parent.name === 'head' && o === o.parent.children[0] ? face : coarse
    const place = o.geometry.attributes.position, own = o.material.vertexColors && o.geometry.attributes.color, base = o.material.map ? jeans : o.material.color
    const order = o.geometry.index, count = order ? order.count : place.count, points = new Int32Array(place.count)
    for (let i = 0; i < place.count; i++) {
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
      const [a, b, c] = [0, 1, 2].map((k) => points[order ? order.getX(i + k) : i + k])
      if (a === b || b === c || a === c) continue
      const triangle = [a, b, c].sort((x, y) => x - y).join()
      if (seen.has(triangle)) continue
      seen.add(triangle)
      index.push(a, b, c)
    }
  })
  const shape = new THREE.BufferGeometry()
  shape.setAttribute('position', new THREE.Float32BufferAttribute(at, 3))
  shape.setAttribute('color', new THREE.Float32BufferAttribute(colors, 3))
  shape.setIndex(index)
  shape.computeVertexNormals()
  const mesh = new THREE.Mesh(shape, solid)
  mesh.position.copy(middle)
  return mesh
}

/** Student number `i`, with a head and an arm that can move. */
export function student(i) {
  const look = LOOKS[i], figure = buildFigure(look, { rough: true }), part = (name) => figure.getObjectByName(name)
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
  made.add(together(body, new THREE.Vector3(), 0.09), together([head], new THREE.Vector3(0, -1.1, 0), 0.085), together([arm], shoulder, 0.07))
  return made
}

// All the other teams, by their number.
const RUNNING = [2, 4, 7, 1, 14, 9, 8, 5, 16, 12, 21, 17, 13, 10, 18, 3, 20, 15, 6]
export const RACERS = RUNNING.length
// Each made-up look comes back for a few teams, with another colour of hijab or cap, or of hair for those who don't have black hair.
const OTHER = [{}, { hair: '#5a3620', brow: '#40271a', hijab: '#8d3f52', cap: '#1f3f94' }, { hair: '#1f1713', brow: '#1f1713', hijab: '#e4ddd0', cap: '#23262f' }, { hair: '#d0a45c', brow: '#96733c' }]

/** Runner number `i` of another team: the body and the head, both arms, both legs, and the number on the shirt. */
export function racer(i) {
  const { top, bag, ...look } = LOOKS[(i * 5 + 1) % COUNT], other = Object.entries(OTHER[Math.floor(i / COUNT)]).filter(([name]) => look[name === 'hair' ? 'brow' : name]), number = RUNNING[i], [color, print] = TEAMS[number], figure = buildFigure({ ...look, ...Object.fromEntries(other), run: { color, print, number } }, { rough: true }), part = (name) => figure.getObjectByName(name)
  for (const name of ['forearm', 'forearmLeft']) part(name).rotation.x = -1.3
  figure.updateMatrixWorld(true)
  const moving = ['arm', 'armLeft', 'leg', 'legLeft'].map(part), names = figure.children.filter((o) => o.name === 'name')
  const made = new THREE.Group()
  made.add(together(figure.children.filter((o) => !moving.includes(o)), new THREE.Vector3(), 0.11, 0.1), ...moving.map((o) => together([o], o.getWorldPosition(new THREE.Vector3()), 0.09)), names[0])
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
