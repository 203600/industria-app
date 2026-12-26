// The course of the 24-hour run in Leuven, after the ground plan, the drawings of the stands and a photo: a road around the athletics track, run anticlockwise,
// with the stands of the teams on the outside.
import * as THREE from 'three'
import mark from '../app/src/main/res/drawable-nodpi/industria_mark.png'
import { LANE } from './run.js'
import { Shapes, drawn } from './shapes.js'
import { TREES } from './trees.js'

const FAR = 70, ROAD = LANE * 3 + 0.5, PIECE = 12
// Two straights and two half circles, all as long.
const LONG = 11 * PIECE, LAP = 4 * LONG, ROUND = LONG / Math.PI
// The run starts just before the bridge next to the stand of Industria. The finish is between the stands of Industria and Ekonomika.
const START = 4.7 * PIECE, BRIDGE = 6.6 * PIECE, FINISH = 8 * PIECE

const UP = new THREE.Vector3(0, 1, 0), placed = new THREE.Matrix4(), where = new THREE.Vector3(), turned = new THREE.Quaternion(), large = new THREE.Vector3()
const RED = '#c62a3f', BLUE = '#2348b5'

/** Colour and print of the shirt of each team, by its number. */
export const TEAMS = {
  1: ['#10127e', '#f5d92e'], 2: ['#2f43f0', '#ffffff'], 3: ['#4a4a4a', '#ee7a22'], 4: ['#dcf50a', '#14161d'], 5: ['#a5e4f7', '#e8c81e'], 6: ['#1b1c21', '#ffffff'], 7: ['#e5161d', '#ffffff'], 8: ['#0fb0a6', '#14161d'], 9: ['#8f13c6', '#f5e02e'], 10: ['#f5770f', '#14161d'], 11: ['#646b6f', '#ffffff'],
  12: ['#f7f7f5', '#1f8a2c'], 13: ['#cf1016', '#14161d'], 14: ['#0d7d1c', '#ffffff'], 15: ['#850d12', '#ffffff'], 16: ['#12c51d', '#ffffff'], 17: ['#c0ac9a', '#1f3f94'], 18: ['#f7e414', '#ee5a22'], 20: ['#cdeec0', '#1f3f94'], 21: ['#0b3320', '#ecf02e'],
}
/** The stripes on the cheeks of the runners, in the colours of the ribbon of their kring. A team without a ribbon has the colours of its shirt. */
export const RIBBONS = {
  1: ['#2348b5', '#c9ced6'], 2: ['#2f5fd0', '#f6f6f2'], 3: ['#23863c', '#f5d13a'], 4: ['#2348b5', '#f6f6f2'], 5: ['#2348b5', '#f5d13a'], 7: ['#f6f6f2', '#d8222f'], 11: ['#2348b5', '#d8222f'], 12: ['#23863c', '#f6f6f2'], 13: ['#d8222f', '#f6f6f2'],
  14: ['#23863c', '#f6f6f2'], 16: ['#2348b5', '#23863c'],
}
// How wide and deep the stand of a team is, and how high in front and at the back. Teams without one have a party tent.
const SIZES = {
  1: [5.2, 5.2, 5.8, 5.2],  2: [6.2, 5.2, 6.1, 5.4], 3: [5.2, 5.2, 6.3, 5.2], 4: [5.2, 8.3, 6.6, 5.6], 5: [6.2, 4.1, 5.8, 4.9], 7: [5.2, 5.2, 5.8, 5.4], 11: [5.2, 7.25, 6.05, 5.3], 12: [5.2, 5.2, 5.75, 5.2], 13: [5.2, 5.2, 6.3, 5.2], 14: [5.2, 5.2, 5.2, 4.7], 16: [6.2, 4.1, 5.8, 4.9],
}, TENT = [5, 3.6, 2.35, 3.7]
// What's on the outside, in the order of the ground plan. On the inside are the athletics track, and a long tribune across from Industria.
const OUTSIDE = [5, 13, 14, 8, 12, 17, 'park', 11, 2, 4, 'park', 1, 9, 6, 'wood', 'park', 'wood', 'park', 3, 10, 7, 18, 16, 21, 'park', 'wood', 15, 'park', 'wood', 'park', 'wood', 'park', 'wood', 'park', 'wood', 'park', 20, 'park', 'wood', 'park', 'wood', 'park', 'wood', 'park']
const INSIDE = OUTSIDE.map((_, i) => i >= 7 && i <= 9 ? 'tribune' : 'track')

/** The banner of Industria: from blue to red, with the logo in white. The logo comes as soon as it's loaded. */
function banner() {
  const logo = new Image()
  const map = drawn(1536, 200, (pen, w, h) => {
    const paint = () => {
      const fade = pen.createLinearGradient(0, 0, w, 0)
      for (const [at, color] of [[0, '#1b2f9c'], [0.3, '#3a35a8'], [0.65, '#8a2f86'], [1, '#d5354a']]) fade.addColorStop(at, color)
      pen.fillStyle = fade; pen.fillRect(0, 0, w, h)
      pen.fillStyle = '#ffffff'; pen.font = '600 118px system-ui, sans-serif'; pen.textBaseline = 'middle'; pen.textAlign = 'left'
      pen.fillText('Industria', 560, h / 2 + 4)
      if (!logo.naturalWidth) return
      const white = document.createElement('canvas'), one = white.getContext('2d')
      white.width = white.height = 160
      one.drawImage(logo, 0, 0, 160, 160)
      one.globalCompositeOperation = 'source-in'
      one.fillStyle = '#ffffff'; one.fillRect(0, 0, 160, 160)
      pen.drawImage(white, 370, h / 2 - 80)
    }
    paint()
    logo.onload = () => { paint(); map.needsUpdate = true }
  })
  logo.src = mark
  return map
}

const board = (text, back, front) => drawn(1024, 160, (pen, w, h) => {
  pen.fillStyle = back; pen.fillRect(0, 0, w, h)
  pen.fillStyle = front; pen.font = '900 112px system-ui, sans-serif'; pen.textAlign = 'center'; pen.textBaseline = 'middle'
  pen.fillText(text, w / 2, h / 2 + 5, w - 60)
})

/** A crowd barrier along z, with its feet. */
export function barrier(shapes, long, x = 0, z = 0) {
  const steel = '#b9bfc9'
  for (const y of [0.22, 1.05]) shapes.rod(0.022, long, steel, [x, y, z], [Math.PI / 2, 0, 0], 6)
  const bars = Math.round(long / 0.2)
  for (let i = 0; i <= bars; i++) shapes.rod(i % bars ? 0.01 : 0.022, 0.83, steel, [x, 0.635, z + (i / bars - 0.5) * long], [0, 0, 0], 3)
  for (const s of [-1, 1]) shapes.box(0.55, 0.03, 0.05, steel, [x, 0.03, z + s * long * 0.4]).rod(0.016, 0.22, steel, [x, 0.12, z + s * long * 0.4], [0, 0, 0], 5)
}

/** Someone who cheers, in very simple shapes. Faces +x. */
function supporter(shapes, random, [x, y, z], legs, team) {
  const pick = (list) => list[Math.floor(random() * list.length)], tall = 0.92 + random() * 0.18
  const shirt = team && random() < 0.6 ? team[0] : pick([BLUE, BLUE, '#2f6fc4', '#1f3f94', RED, '#e9ebf0', '#23262f', '#2f8f9d', '#5d6a78']), skin = pick(['#f3c9ab', '#eab68f', '#f7d5bf', '#c98f63', '#8a5a3c']), hair = pick(['#2a1c14', '#17130f', '#6b4a2f', '#c99a5b', '#4a3222'])
  const up = (h) => y + h * tall
  if (legs) shapes.rod(0.14, 0.72, '#2c3350', [x, y + 0.36, z], [0, 0, 0], 6)
  shapes.add(new THREE.CylinderGeometry(0.17, 0.2, 0.62, 7, 1, true), shirt, [x, up(1), z])
  shapes.add(new THREE.SphereGeometry(0.19, 7, 5), skin, [x, up(1.5), z]).add(new THREE.SphereGeometry(0.2, 7, 5), hair, [x - 0.045, up(1.56), z])
  const cheering = random()
  for (const s of [-1, 1]) {
    const shoulder = [x, up(1.24), z + s * 0.19], high = cheering < 0.5 || (cheering < 0.75 && s > 0)
    const hand = high ? [x + 0.12, up(1.85), z + s * (0.3 + random() * 0.12)] : [x + 0.34, up(1.12), z + s * 0.08]
    shapes.link(shoulder, hand, 0.05, shirt, 4).add(new THREE.IcosahedronGeometry(0.068, 0), skin, hand)
  }
}

/** A tree of 1 metre high, with light leaves: each tree gives them its own colour. */
function tree() {
  const shapes = new Shapes()
  shapes.rod(0.022, 0.5, '#8a7560', [0, 0.25, 0], [0, 0, 0], 6)
  for (const [x, y, z, r] of [[0, 0.52, 0, 0.21], [0.12, 0.64, 0.09, 0.17], [-0.12, 0.62, -0.07, 0.18], [0.03, 0.5, -0.15, 0.15], [0.02, 0.8, 0, 0.17]]) {
    shapes.add(new THREE.IcosahedronGeometry(r, 1), new THREE.Color('#ffffff').multiplyScalar(0.5 + y * 0.6), [x, y, z])
  }
  return shapes.geometry()
}

/** The course. Like the spiral, it says where something on the way is, and moves along with the runner. */
export class Course {
  constructor(night) {
    const scene = this.root = new THREE.Group()
    this.sky = night ? '#10162c' : '#b9c6d6'
    this.above = night ? '#060914' : '#7f9dc2'
    this.fog = [28, FAR]
    this.climb = 0
    this.bounce = night ? '#2b2f45' : '#8d8a88'
    this.turnIn = 1
    this.follow = 0.62
    this.stand = { x: null, side: 0, eye: 1.5 }
    // What's in the way here. The runners go on at this part of the speed of the player.
    this.looks = { block: 'racer', other: 'racer', low: 'barrier', high: 'finish' }
    this.pace = 0.45
    this.kit = true
    this.pieces = []
    this.way = START
    this.lap = LAP
    // The next runner takes over at the finish.
    this.line = FINISH - START
    let seed = 23
    const random = () => { seed = (seed * 16807) % 2147483647; return seed / 2147483647 }
    const solid = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.88, side: THREE.DoubleSide })
    const glow = new THREE.MeshBasicMaterial({ color: night ? '#a9ccff' : '#dfeaff' })

    // Tarmac that is wet from the rain, with little bits of paper on it.
    this.tarmac = drawn(512, 512, (pen, w) => {
      pen.fillStyle = '#5b5653'; pen.fillRect(0, 0, w, w)
      for (let i = 0; i < 9000; i++) {
        const tone = 58 + random() * 78
        pen.fillStyle = `rgba(${tone + 5}, ${tone}, ${tone - 3}, .55)`
        pen.fillRect(random() * w, random() * w, 1 + random() * 2, 1 + random() * 2)
      }
      for (let i = 0; i < 26; i++) {
        pen.save(); pen.translate(20 + random() * (w - 40), 20 + random() * (w - 40)); pen.rotate(random() * 6)
        pen.fillStyle = ['#e9ebf0', '#e9ebf0', '#d23850', '#4d79d8'][i % 4]; pen.fillRect(0, 0, 3 + random() * 6, 3); pen.restore()
      }
      pen.fillStyle = '#c9c5bf'
      for (const s of [-1, 1]) pen.fillRect(w / 2 + s * LANE / 2 / ROAD * w - 2, 0, 5, w)
    })
    this.tarmac.wrapS = this.tarmac.wrapT = THREE.RepeatWrapping
    // The road is bent along the course while running.
    this.road = new THREE.PlaneGeometry(ROAD, 1, 1, 50)
    const uv = this.road.attributes.uv
    for (let i = 0; i < uv.count; i++) uv.setY(i, Math.floor(i / 2) * 2 / ROAD)
    const road = new THREE.Mesh(this.road, new THREE.MeshStandardMaterial({ map: this.tarmac, roughness: 0.5, side: THREE.DoubleSide })), grass = new THREE.Mesh(new THREE.PlaneGeometry(240, 240).rotateX(-Math.PI / 2), new THREE.MeshStandardMaterial({ color: night ? '#2c3a2c' : '#5b6d44', roughness: 1 }))
    this.road.attributes.normal.array.forEach((_, i, all) => { all[i] = i % 3 === 1 ? 1 : 0 })
    road.frustumCulled = false
    grass.position.y = -0.03
    scene.add(road, grass)

    const cloth = (map) => new THREE.MeshStandardMaterial({ map, roughness: 0.75, side: THREE.DoubleSide, emissive: '#ffffff', emissiveMap: map, emissiveIntensity: night ? 0.4 : 0.12 })
    const ours = cloth(banner()), name24 = cloth(board('24 URENLOOP', '#1f3f94', '#ffffff')), name = cloth(board('INDUSTRIA', '#f4f5f8', '#1f3f94'))
    const kinds = { park: this.park(random, solid), wood: this.park(random, solid, true), track: this.track(random, solid), tribune: this.tribune(random, solid, glow, [ours, ours]) }
    for (const [s, row] of [[-1, INSIDE], [1, OUTSIDE]]) row.forEach((what, i) => {
      const team = TEAMS[what], size = SIZES[what], piece = new THREE.Group(), cheer = () => cloth(board(i % 2 ? 'HUP HUP HUP!' : 'GO GO GO!', ...team))
      piece.add(...(!team ? kinds[what].map((mesh) => mesh.clone()) : size ? this.booth(random, solid, glow, size, team, what === 11 ? [name, ours] : [cheer()]) : this.tent(random, solid, glow, team, cheer())))
      if (team) {
        // The number of the team in its colours, on the roof.
        const [wide, , high] = size ?? [TENT[0], 0, TENT[2] + 0.75], sign = new THREE.Mesh(new THREE.PlaneGeometry(1.5, 1.1), cloth(drawn(192, 140, (pen, w, h) => {
          pen.fillStyle = team[0]; pen.fillRect(0, 0, w, h)
          pen.fillStyle = team[1]; pen.font = 'bold 118px Arial, sans-serif'; pen.textAlign = 'center'; pen.textBaseline = 'middle'; pen.fillText(what, w / 2, h / 2 + 6)
        })))
        // Turned to those who come along.
        sign.position.set(0.1, high + 0.6, -wide / 2 + 0.6)
        sign.rotation.y = Math.PI - 0.5
        piece.add(sign)
      }
      this.pieces.push({ piece, side: s, way: (i + 0.5) * PIECE })
    })

    // The bridge for the public over the road, with stairs down on the outside.
    const over = new Shapes(), half = ROAD / 2 + 0.45, walkers = [new Shapes(), new Shapes()], pipe = '#959ca8', teal = '#1f8f86', bars = '#333845'
    over.box(half * 2 + 2, 0.22, 4.1, '#5c4a3e', [0, 4.38, 0])
    for (const s of [-1, 1]) {
      for (const z of [-2, 0, 2]) for (const x of [half, half + 2]) over.rod(0.05, 5.6, pipe, [s * x, 2.8, z], [0, 0, 0], 6)
      for (const y of [0.4, 2.2, 3.9]) { for (const x of [half, half + 2]) over.rod(0.035, 4.1, pipe, [s * x, y, 0], [Math.PI / 2, 0, 0], 6); for (const z of [-2, 2]) over.rod(0.035, 2, pipe, [s * (half + 1), y, z], [0, 0, Math.PI / 2], 6) }
      over.link([s * half, 0.4, 2], [s * (half + 2), 3.9, 2], 0.028, pipe).link([s * half, 0.4, -2], [s * half, 3.9, 2], 0.028, pipe)
      for (const y of [4.6, 5.55]) over.box(half * 2 + 2, 0.06, 0.05, bars, [0, y, s * 2])
      for (let i = 0; i <= 44; i++) over.box(0.025, 0.95, 0.025, bars, [(i / 44 - 0.5) * (half * 2 + 2), 5.07, s * 2])
    }
    for (let i = 0; i < 18; i++) over.box(0.5, 0.05, 4, teal, [half + 2.3 + i * 0.5, 4.3 - i * 0.24, 0])
    for (const z of [-2, 2]) over.link([half + 2, 5.5, z], [half + 11, 1.2, z], 0.04, bars, 6).link([half + 2, 4.3, z], [half + 11, 0, z], 0.07, teal, 6)
    for (let i = 0; i < 9; i++) supporter(walkers[i % 2], random, [1.5 - (i % 3) * 0.9 + random() * 0.3, 4.5, (i - 4) * 0.65 + (random() - 0.5) * 0.4], true)
    const bridge = new THREE.Group(), people = new THREE.Group(), front = new THREE.Mesh(new THREE.PlaneGeometry(4.4, 0.75), name24)
    // They look at those who come along.
    people.add(...this.crowd(walkers.map((shapes) => ({ geometry: () => shapes.geometry().rotateY(-Math.PI / 2) })), solid))
    front.position.set(0, 5.05, 2.06)
    bridge.add(new THREE.Mesh(over.geometry(), solid), ...people.children, front)
    this.pieces.push({ piece: bridge, side: 0, way: BRIDGE })

    // The arch with lights over the finish, and the line under it.
    const arch = new Shapes(), lights = new Shapes(), wide = ROAD / 2 + 0.2, steel = '#aeb5c0', high = 5.5
    for (const s of [-1, 1]) for (const [a, b] of [[0, -0.16], [0, 0.16]]) arch.rod(0.035, high, steel, [s * wide + a, high / 2, b], [0, 0, 0], 6)
    for (const y of [high - 0.35, high]) for (const z of [-0.16, 0.16]) arch.rod(0.03, wide * 2, steel, [0, y, z], [0, 0, Math.PI / 2], 6)
    for (let i = 0; i < 12; i++) arch.link([-wide + i * wide / 6, high - (i % 2 ? 0 : 0.35), 0.16], [-wide + (i + 1) * wide / 6, high - (i % 2 ? 0.35 : 0), 0.16], 0.016, steel)
    for (let i = 0; i < 6; i++) { const x = (i - 2.5) * wide / 3.2; arch.rod(0.11, 0.26, '#1b1f2a', [x, high - 0.52, 0.12], [0.5, 0, 0], 10); lights.rod(0.09, 0.02, '#ffffff', [x, high - 0.645, 0.19], [0.5, 0, 0], 10) }
    for (let i = 0; i < 16; i++) for (const k of [0, 1]) arch.box(ROAD / 16, 0.008, 0.3, (i + k) % 2 ? '#f4f5f8' : '#1b1d24', [(i - 7.5) * ROAD / 16, 0.004, k * 0.3])
    const truss = arch.geometry(), lit = lights.geometry(), sign = new THREE.PlaneGeometry(wide * 1.5, wide * 0.24)
    const thing = new THREE.Group(), title = new THREE.Mesh(sign, cloth(board('FINISH', '#c62a3f', '#ffffff')))
    title.position.set(0, high + 0.32, 0.2)
    thing.add(new THREE.Mesh(truss, solid), new THREE.Mesh(lit, glow), title)
    this.pieces.push({ piece: thing, side: 0, way: FINISH })
    scene.add(...this.pieces.map(({ piece }) => piece))

    // The trees, drawn in one go. Behind a stand or a tent they stay clear of it.
    const greens = ['#6f9148', '#d9a03c', '#5a8449', '#c9823a', '#8f9c46']
    this.trees = TREES.map(([way, across, high]) => {
      const team = OUTSIDE[Math.floor(way / PIECE)], room = ROAD / 2 + (across < 0 ? 2.2 : SIZES[team] ? SIZES[team][1] + 2 : TEAMS[team] ? TENT[1] + 2.2 : 3)
      return { way, across: Math.sign(across) * Math.max(room, Math.abs(across)), high, turn: random() * 6.28, color: new THREE.Color(greens[Math.floor(random() * greens.length)]).multiplyScalar(0.85 + random() * 0.25) }
    })
    this.leaves = new THREE.InstancedMesh(tree(), solid, this.trees.length)
    this.leaves.frustumCulled = false
    scene.add(this.leaves)

    // A dark wood far away, all around. It turns along the bends.
    const wood = new Shapes()
    for (let i = 0; i < 64; i++) { const a = i / 64 * 2 * Math.PI, r = FAR + 18 + random() * 6; wood.add(new THREE.IcosahedronGeometry(6 + random() * 3.5, 1), new THREE.Color(night ? '#141c2c' : '#8c9a98').multiplyScalar(0.92 + random() * 0.12), [r * Math.sin(a), 1 + random() * 5, r * Math.cos(a)]) }
    this.wood = new THREE.Mesh(wood.geometry(), new THREE.MeshBasicMaterial({ vertexColors: true, fog: false }))
    scene.add(this.wood)
    this.go(0, 0)
  }

  /** The stand of a team, after the drawings: two floors, two rows of benches in front, shelves and stairs at the back, and a roof that slopes down. Next to it is the place where runners take over. */
  booth(random, solid, glow, [wide, deep, front, back], team, banners) {
    const frame = new Shapes(), lights = new Shapes(), crowds = [new Shapes(), new Shapes()], steel = '#959ca8', wood = '#6b3a2a', floors = [0.3, 2.85]
    const roof = (x) => front + (back - front) * x / deep, across = [-wide / 2, 0, wide / 2]
    for (const z of across) for (const x of [0, Math.min(2.1, deep / 2), deep]) frame.rod(0.045, roof(x), steel, [-x, roof(x) / 2, z], [0, 0, 0], 6)
    for (const y of [1.3, 3.35, 3.85, front - 0.1]) frame.rod(0.032, wide, steel, [0, y, 0], [Math.PI / 2, 0, 0], 6)
    for (const s of [-1, 1]) for (const y of [0.8, 1.3, 3.35, 3.85, back - 0.1]) frame.rod(0.032, deep, steel, [-deep / 2, y, s * wide / 2], [0, 0, Math.PI / 2], 6)
    for (const s of [-1, 1]) frame.link([-0.1, 0.4, s * wide / 2], [-deep, 2.7, s * wide / 2], 0.028, steel).link([-0.1, 3, s * wide / 2], [-deep, 5, s * wide / 2], 0.028, steel)
    for (const [k, y] of floors.entries()) {
      frame.box(deep, 0.14, wide, wood, [-deep / 2, y - 0.07, 0])
      for (const [x, up] of [[0.75, 0.42], [1.4, 0.85]]) frame.box(0.42, 0.06, wide * 0.8, '#a3302a', [-x, y + up, wide * 0.08])
      for (const z of [-wide * 0.33, wide * 0.1]) for (let i = 1; i < 5; i++) frame.box(0.9, 0.05, 1.1, wood, [-deep + 0.5, y + i * 0.45, z])
      // Some lean on the rail, others stand on the benches.
      for (const [x, up, count] of [[0.28, 0, 6], [0.8, 0.45, 5], [1.45, 0.88, k ? 4 : 0]]) for (let i = 0; i < count; i++) {
        supporter(crowds[i % 2], random, [-x, y + up, (i - (count - 1) / 2) * wide * 0.92 / count + (random() - 0.5) * 0.3], false, team)
      }
    }
    for (let i = 0; i < 8; i++) frame.box(0.3, 0.04, 0.9, '#1f8f86', [-deep + 0.4 + i * 0.28, 0.6 + i * 0.29, wide / 2 - 0.55])
    // A tarpaulin on the roof and black cloth at the back.
    const slope = Math.atan2(front - back, deep)
    frame.box(Math.hypot(deep, front - back) + 0.5, 0.05, wide + 0.3, '#c3c9d1', [-deep / 2 + 0.15, (front + back) / 2 + 0.08, 0], [0, 0, slope]).box(0.04, back - 0.4, wide, '#20242e', [-deep - 0.05, back / 2 + 0.1, 0])
    for (const z of [-wide / 3, wide / 3]) { frame.rod(0.12, 0.28, '#1b1f2a', [0.1, front - 0.25, z], [0, 0, 0.7], 10); lights.rod(0.095, 0.02, '#ffffff', [0.195, front - 0.36, z], [0, 0, 0.7], 10) }
    for (const s of [-1, 1]) for (let k = 0; k < 3; k++) frame.add(new THREE.SphereGeometry(0.17, 10, 8), k % 2 ? team[0] : k ? RED : '#2f62d0', [0.14, 3.95 + (k % 2) * 0.27, s * wide * 0.46 + (k - 1) * 0.24])
    this.beside(random, frame, crowds, wide, team)
    const meshes = [new THREE.Mesh(frame.geometry(), solid), new THREE.Mesh(lights.geometry(), glow)]
    for (const [i, map] of banners.entries()) {
      const cloth = new THREE.Mesh(new THREE.PlaneGeometry(wide - 0.3, 0.85).rotateY(Math.PI / 2), map)
      cloth.position.set(0.07, i ? 0.85 : 3.35, 0)
      meshes.push(cloth)
    }
    return [...meshes, ...this.crowd(crowds, solid)]
  }

  /** A party tent: a white roof with a point, an edge in the colours of the team, a table, and supporters behind a barrier. */
  tent(random, solid, glow, team, banner) {
    const frame = new Shapes(), lights = new Shapes(), crowds = [new Shapes(), new Shapes()], [wide, deep, edge, top] = TENT, white = '#eef0f3', back = -deep - 0.5, middle = (back - 0.5) / 2
    for (const s of [-1, 1]) for (const x of [-0.5, back]) frame.rod(0.04, edge, '#c3c8d0', [x, edge / 2, s * wide / 2], [0, 0, 0], 6)
    // Four flat sides that go up to the point, and a little flag on it.
    const roof = new THREE.ConeGeometry(Math.SQRT1_2, 1, 4, 1, true).rotateY(Math.PI / 4).toNonIndexed()
    roof.scale(deep + 0.3, top - edge, wide + 0.3).computeVertexNormals()
    frame.add(roof, white, [middle, (top + edge) / 2, 0])
    frame.rod(0.02, 0.7, '#c3c8d0', [middle, top + 0.3, 0], [0, 0, 0], 5).box(0.02, 0.26, 0.42, team[0], [middle, top + 0.5, 0.22])
    // Cloth at the back and the sides.
    frame.box(0.03, edge - 0.1, wide, '#dfe3e9', [back, edge / 2, 0])
    for (const s of [-1, 1]) frame.box(deep * 0.6, edge - 0.1, 0.03, '#dfe3e9', [back + deep * 0.3, edge / 2, s * wide / 2])
    // The round flaps along the edge.
    const flaps = (count, size, place, turn) => { for (let i = 0; i < count; i++) {
      const color = i % 2 ? white : team[0], [x, z] = place((i + 0.5) / count - 0.5)
      frame.box(size, 0.2, 0.03, color, [x, edge - 0.08, z], [0, turn, 0]).add(new THREE.CylinderGeometry(size / 2, size / 2, 0.03, 12).rotateX(Math.PI / 2), color, [x, edge - 0.18, z], [0, turn, 0])
    } }
    flaps(11, (wide + 0.3) / 11, (part) => [-0.35, part * (wide + 0.3)], Math.PI / 2)
    for (const s of [-1, 1]) flaps(8, (deep + 0.3) / 8, (part) => [middle + part * (deep + 0.3), s * (wide / 2 + 0.15)], 0)
    for (let i = 0; i < 9; i++) lights.add(new THREE.SphereGeometry(0.05, 8, 6), '#ffffff', [-0.45, edge - 0.32 - Math.abs(Math.sin(i / 8 * Math.PI * 2)) * 0.14, (i / 8 - 0.5) * (wide - 0.4)])
    // A table with bottles of water and bananas for the runners.
    frame.box(0.7, 0.05, 2.2, '#b98a5e', [-2.3, 0.78, 0.9])
    for (const z of [0, 1.8]) frame.box(0.6, 0.76, 0.05, '#8b919c', [-2.3, 0.38, z])
    for (let i = 0; i < 6; i++) frame.rod(0.045, 0.24, '#9fd0ee', [-2.2 + (i % 2) * 0.15, 0.92, 0.1 + i * 0.16], [0, 0, 0], 8)
    for (let i = 0; i < 4; i++) frame.box(0.07, 0.05, 0.24, '#f2cf3a', [-2.35 + i * 0.08, 0.83, 1.5], [0, 0.4, 0])
    barrier(frame, 2.4, 0, -1.25)
    barrier(frame, 2.4, 0, 1.25)
    for (let i = 0; i < 12; i++) supporter(crowds[i % 2], random, [i < 7 ? -0.42 - random() * 0.3 : -1.25 - random() * 0.4, 0, i < 7 ? (i - 3) * 0.72 : (i - 9) * 0.95 + random() * 0.2], true, team)
    this.beside(random, frame, crowds, wide, team)
    banner = new THREE.Mesh(new THREE.PlaneGeometry(wide - 0.6, 0.72).rotateY(Math.PI / 2), banner)
    banner.position.set(0.07, 0.64, 0)
    return [new THREE.Mesh(frame.geometry(), solid), new THREE.Mesh(lights.geometry(), glow), banner, ...this.crowd(crowds, solid)]
  }

  /** The barriers next to a stand, with the next runners and their friends, and a hedge. */
  beside(random, frame, crowds, wide, team) {
    const open = (PIECE - wide) / 2
    for (const s of [-1, 1]) {
      const z = s * (wide / 2 + open / 2)
      barrier(frame, open - 0.15, 0, z)
      for (let i = 0; i < 3; i++) { supporter(crowds[i % 2], random, [-0.45 - random() * 0.5, 0, z + (i - 1) * 0.9 + random() * 0.3], true, team); frame.add(new THREE.IcosahedronGeometry(0.62, 1), i % 2 ? '#3d5c2f' : '#476a35', [-2, 0.35, z + (i - 1)]) }
    }
  }

  /** A part of the long tribune: three steps full of supporters, with more of them on the ground, and banners at the rail. */
  tribune(random, solid, glow, banners) {
    const frame = new Shapes(), lights = new Shapes(), crowds = [new Shapes(), new Shapes()], steel = '#959ca8', deep = 3.1, top = 5.6
    for (let z = -6; z < 6; z += 2) for (const x of [0, -deep]) frame.rod(0.045, top, steel, [x, top / 2, z], [0, 0, 0], 6)
    for (const y of [0.95, 3, 3.5, top]) for (const x of [0, -deep]) frame.rod(0.032, PIECE, steel, [x, y, 0], [Math.PI / 2, 0, 0], 6)
    for (const z of [-6, 0]) frame.link([0, 0.1, z], [0, 2.4, z + 4], 0.028, steel)
    for (const [x, y] of [[0.52, 2.5], [1.55, 3], [2.58, 3.5]]) {
      frame.box(1.03, 0.12, PIECE, '#7a5138', [-x, y - 0.06, 0])
      for (let i = 0; i < 10; i++) supporter(crowds[i % 2], random, [-x + 0.15, y, (i - 4.5) * 1.17 + (random() - 0.5) * 0.4])
    }
    for (let i = 0; i < 9; i++) supporter(crowds[i % 2], random, [-0.5 - random() * 0.4, 0, (i - 4) * 1.3 + (random() - 0.5) * 0.4], true)
    frame.box(deep + 0.9, 0.05, PIECE, '#d5d3d6', [-deep / 2 + 0.2, top + 0.14, 0], [0, 0, 0.09])
    for (const z of [-4, 0, 4]) { frame.rod(0.12, 0.28, '#1b1f2a', [0.1, top - 0.2, z], [0, 0, 0.7], 10); lights.rod(0.095, 0.02, '#ffffff', [0.195, top - 0.31, z], [0, 0, 0.7], 10) }
    for (const z of [-4.8, 0.6, 5]) for (let k = 0; k < 3; k++) frame.add(new THREE.SphereGeometry(0.17, 10, 8), k % 2 ? RED : '#2f62d0', [0.14, 3.7 + (k % 2) * 0.27, z + (k - 1) * 0.24])
    const meshes = [new THREE.Mesh(frame.geometry(), solid), new THREE.Mesh(lights.geometry(), glow)]
    for (const [i, y] of [2.95, 0.62].entries()) {
      const cloth = new THREE.Mesh(new THREE.PlaneGeometry(8.4, 1.05).rotateY(Math.PI / 2), banners[i])
      cloth.position.set(0.07, y, i ? 1.4 : -1.2)
      meshes.push(cloth)
    }
    return [...meshes, ...this.crowd(crowds, solid)]
  }

  /** A barrier with supporters behind it, and a hedge. `wild` has fewer people. */
  park(random, solid, wild) {
    const ground = new Shapes(), crowds = [new Shapes(), new Shapes()], count = wild ? 4 : 11
    for (let i = 0; i < 4; i++) barrier(ground, 2.8, 0, (i - 1.5) * 3)
    for (let i = 0; i < count; i++) supporter(crowds[i % 2], random, [-0.5 - random() * 0.5, 0, (i - (count - 1) / 2) * (11 / count) + random() * 0.4], true)
    for (let i = 0; i < 12; i++) ground.add(new THREE.IcosahedronGeometry(0.62, 1), i % 2 ? '#3d5c2f' : '#476a35', [-2, 0.35, i - 5.5])
    // A lamp post.
    ground.rod(0.06, 6, '#8b919c', [-1.3, 3, 4.5], [0, 0, 0], 8).box(0.7, 0.1, 0.24, '#5b616d', [-1, 6, 4.5])
    return [new THREE.Mesh(ground.geometry(), solid), ...this.crowd(crowds, solid)]
  }

  /** The inside of the course: a barrier with a few people, the red track and the field. */
  track(random, solid) {
    const ground = new Shapes(), crowds = [new Shapes(), new Shapes()], count = 6
    for (let i = 0; i < 4; i++) barrier(ground, 2.8, 0, (i - 1.5) * 3)
    for (let i = 0; i < count; i++) supporter(crowds[i % 2], random, [-0.5 - random() * 0.6, 0, (i - (count - 1) / 2) * 1.9 + random() * 0.8], true)
    ground.box(8, 0.03, PIECE + 0.1, '#a8504a', [-9, -0.012, 0])
    for (let i = 0; i < 7; i++) ground.box(0.06, 0.03, PIECE + 0.1, '#e9d9d4', [-5.6 - i * 1.14, -0.006, 0])
    // A floodlight.
    ground.rod(0.09, 9, '#aeb5c0', [-3.4, 4.5, 0], [0, 0, 0], 8).box(0.2, 0.7, 1.5, '#dfe6f2', [-3.3, 9, 0], [0, 0, -0.4])
    return [new THREE.Mesh(ground.geometry(), solid), ...this.crowd(crowds, solid)]
  }

  crowd(halves, solid) {
    return halves.map((shapes) => Object.assign(new THREE.Mesh(shapes.geometry(), solid), { name: 'crowd' }))
  }

  /** Where the middle of the road is after `way` metres, seen from above, and where it goes. */
  pose(way) {
    const s = ((way % LAP) + LAP) % LAP, part = Math.floor(s / LONG), on = s - part * LONG, a = on / ROUND
    if (part === 0) return [0, -on, 0]
    if (part === 1) return [-ROUND + ROUND * Math.cos(a), -LONG - ROUND * Math.sin(a), a]
    if (part === 2) return [-2 * ROUND, -LONG + on, Math.PI]
    return [-ROUND - ROUND * Math.cos(a), ROUND * Math.sin(a), Math.PI + a]
  }

  at(ahead, across, up) {
    const [x0, z0, h0] = this.here ?? this.pose(this.way), [x, z, h] = this.pose(this.way + ahead), dx = x + across * Math.cos(h) - x0, dz = z - across * Math.sin(h) - z0
    return { x: dx * Math.cos(h0) - dz * Math.sin(h0), y: up, z: dx * Math.sin(h0) + dz * Math.cos(h0), turn: h - h0 }
  }

  /** The runner is `z` metres on. */
  go(metres, z) {
    this.way = START + z
    this.here = this.pose(this.way)
    this.tarmac.offset.y = (this.way % (ROAD * 1000)) / ROAD
    const place = this.road.attributes.position
    for (let i = 0; i < place.count; i++) { const spot = this.at(Math.floor(i / 2) * 2 - 14, (i % 2 - 0.5) * ROAD, 0); place.setXYZ(i, spot.x, 0, spot.z) }
    place.needsUpdate = true
    for (const { piece, side, way } of this.pieces) {
      const ahead = (((way - this.way + 20) % LAP) + LAP) % LAP - 20, spot = this.at(ahead, side * (ROAD / 2 + 0.35), 0)
      piece.visible = ahead < FAR + 8
      piece.position.set(spot.x, 0, spot.z)
      piece.rotation.y = spot.turn + (side > 0 ? Math.PI : 0)
    }
    // Only the trees that are close enough to see.
    let count = 0
    for (const { way, across, high, turn, color } of this.trees) {
      const ahead = (((way - this.way + 20) % LAP) + LAP) % LAP - 20
      if (ahead > FAR + 8) continue
      const spot = this.at(ahead, across, 0), wide = high * 0.35 + 2.5
      this.leaves.setMatrixAt(count, placed.compose(where.set(spot.x, 0, spot.z), turned.setFromAxisAngle(UP, turn + spot.turn), large.set(wide, high, wide)))
      this.leaves.setColorAt(count++, color)
    }
    this.leaves.count = count
    this.leaves.instanceMatrix.needsUpdate = this.leaves.instanceColor.needsUpdate = true
    this.wood.rotation.y = -this.here[2]
  }

  /** The supporters jump up and down. */
  live(clock) {
    this.pieces.forEach(({ piece }, i) => { if (piece.visible) for (const mesh of piece.children) if (mesh.name === 'crowd') mesh.position.y = Math.abs(Math.sin(clock * 4.6 + i * 1.7 + piece.children.indexOf(mesh))) * 0.13 })
  }
}
