// The spiral inside Campus Groep T: a ramp with a pebble floor and white railings that winds
// up around an open hall, under a glass dome.
import * as THREE from 'three'
import { LANE } from './run.js'
import { Shapes, drawn } from './shapes.js'

/** How far the middle of the ramp is from the middle of the hall, how much one turn climbs, and how many equal pieces it has. */
const ROUND = 19, RISE = 8.4, PIECES = 12
const ANGLE = 2 * Math.PI / PIECES, LONG = ANGLE * ROUND, CLIMB = RISE / (2 * Math.PI * ROUND)
const HALF = LANE * 1.5 + 0.55, INSIDE = ROUND - HALF, OUTSIDE = ROUND + HALF
const TOP = RISE + 2.6, BOTTOM = -RISE - 2

/** A point on the ramp, seen from the middle of the hall. The ramp turns to the right while it climbs. */
const point = (along, r, y) => [-r * Math.cos(along / ROUND), y + along * CLIMB, -r * Math.sin(along / ROUND)]

/** A beam that bends with the ramp, between two distances from the middle and two heights. */
function beam(from, to, r0, r1, y0, y1, steps = 8) {
  const at = [], corners = [[r0, y0], [r1, y0], [r1, y1], [r0, y1]]
  for (let i = 0; i < steps; i++) {
    const a = from + (to - from) * i / steps, b = from + (to - from) * (i + 1) / steps
    corners.forEach(([r, y], k) => {
      const [r2, y2] = corners[(k + 1) % 4], p = point(a, r, y), q = point(a, r2, y2), s = point(b, r2, y2), t = point(b, r, y)
      at.push(...p, ...q, ...s, ...p, ...s, ...t)
    })
  }
  for (const [end, turn] of [[from, -1], [to, 1]]) {
    const [p, q, s, t] = corners.map(([r, y]) => point(end, r, y))
    at.push(...(turn > 0 ? [...p, ...q, ...s, ...p, ...s, ...t] : [...p, ...s, ...q, ...p, ...t, ...s]))
  }
  const shape = new THREE.BufferGeometry()
  shape.setAttribute('position', new THREE.Float32BufferAttribute(at, 3))
  shape.computeVertexNormals()
  return shape
}

/** The floor of one piece, with a picture on it twice. */
function floor(steps = 10) {
  const at = [], uv = [], index = []
  for (let i = 0; i <= steps; i++) for (const [u, r] of [[0, OUTSIDE], [1, INSIDE]]) { at.push(...point(LONG * i / steps, r, 0)); uv.push(u, 2 * i / steps) }
  for (let i = 0; i < steps; i++) index.push(2 * i, 2 * i + 1, 2 * i + 3, 2 * i, 2 * i + 3, 2 * i + 2)
  const shape = new THREE.BufferGeometry()
  shape.setAttribute('position', new THREE.Float32BufferAttribute(at, 3))
  shape.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2))
  shape.setIndex(index)
  shape.computeVertexNormals()
  return shape
}

/** Small brown and grey pebbles, a bit worn and darker along the sides. */
function pebbles() {
  let seed = 7
  const random = () => { seed = (seed * 16807) % 2147483647; return seed / 2147483647 }
  const some = drawn(512, 512, (pen, w) => {
    pen.fillStyle = '#62564b'; pen.fillRect(0, 0, w, w)
    const tones = ['#83766a', '#776a5e', '#8d8175', '#6e6256', '#867b70', '#978c81', '#736860']
    for (let i = 0; i < 15000; i++) {
      pen.fillStyle = tones[Math.floor(random() * tones.length)]
      const x = random() * w, y = random() * w, r = 1.3 + random() * 1.3
      pen.beginPath(); pen.ellipse(x, y, r * 1.35, r, random() * 3, 0, 7); pen.fill()
    }
  }).image
  const map = drawn(1024, 1024, (pen, w) => {
    for (const x of [0, w / 2]) for (const y of [0, w / 2]) pen.drawImage(some, x, y)
    // Worn spots. They stay clear of the ends, where the picture starts again.
    for (let i = 0; i < 26; i++) {
      const r = 50 + random() * 110, x = random() * w, y = r + random() * (w - 2 * r), spot = pen.createRadialGradient(x, y, 0, x, y, r), tone = i % 2 ? '190,175,158' : '52,42,34'
      spot.addColorStop(0, `rgba(${tone},.16)`); spot.addColorStop(1, `rgba(${tone},0)`)
      pen.fillStyle = spot; pen.fillRect(x - r, y - r, 2 * r, 2 * r)
    }
    const sides = pen.createLinearGradient(0, 0, w, 0)
    for (const [at, dark] of [[0, 0.55], [0.09, 0], [0.91, 0], [1, 0.55]]) sides.addColorStop(at, `rgba(30,23,18,${dark})`)
    pen.fillStyle = sides; pen.fillRect(0, 0, w, w)
  })
  map.wrapT = THREE.RepeatWrapping
  return map
}

export class Spiral {
  constructor(night, floorName) {
    this.root = new THREE.Group()
    this.sky = night ? '#1d2338' : '#e4ebf3'
    this.above = night ? '#0a0e1f' : '#a9cdf0'
    this.fog = [34, night ? 105 : 130]
    this.climb = Math.atan(CLIMB)
    // Light that comes back from the white walls.
    this.bounce = night ? '#4a5170' : '#eceae4'
    this.turnIn = 1.8
    this.follow = 0.8
    // Before the start the figure stands at the rail, with the hall and the dome behind it.
    this.stand = { x: 1.45, side: -1.02, eye: 1.05, look: 0.72 }
    // What's in the way here.
    this.looks = { block: 'plant', other: 'talk', low: 'books', high: 'whiteboard' }
    const white = '#f1f0ec', solid = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.85 }), lit = new THREE.MeshBasicMaterial({ vertexColors: true })
    const glass = night ? lit : new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.12, metalness: 0.2 })

    // One piece of the ramp, between two low walls with a rail.
    const piece = new Shapes(), panes = new Shapes(), lights = new Shapes(), wall = OUTSIDE + 1.3
    piece.add(beam(0, LONG, INSIDE, wall, -0.62, -0.02), '#cfcdc9')
    for (const [side, out] of [[INSIDE, -1], [OUTSIDE, 1]]) {
      const from = (a, b) => out > 0 ? [side + a, side + b] : [side - b, side - a]
      piece.add(beam(0, LONG, ...from(0, 0.2), out > 0 ? -0.1 : -0.75, 0.82), white).add(beam(0, LONG, ...from(-0.05, 0), 0, 0.15), '#4b4038')
      piece.add(beam(0, LONG, ...from(0.06, 0.14), 1.07, 1.15), '#ffffff')
      for (let i = 0; i < 5; i++) { const [x, y, z] = point(LONG * (i + 0.5) / 5, side + out * 0.1, 0.94); piece.rod(0.035, 0.28, '#ffffff', [x, y, z], undefined, 8) }
    }
    // The rooms behind it: a high window of four by three panes, and then a part of the wall.
    piece.add(beam(0, LONG, wall, wall + 0.25, 4.7, RISE - 0.6), white).add(beam(0, LONG, wall, wall + 0.25, -0.1, 0.2), white)
    const colors = night ? ['#e0b26c', '#d6a55c', '#e7c48a', '#dcae68', '#2f3a5c', '#cf9b52', '#e3b876'] : ['#45524f', '#55635f', '#3b4745', '#5f706b', '#4c5a59', '#6b7c76', '#414d4c']
    const across = 4, rows = 3, glazed = LONG * 0.68, pane = 1.5
    piece.add(beam(glazed, LONG, wall - 0.04, wall + 0.25, 0.2, 4.7), '#ebe6de')
    for (let i = 0; i < across; i++) {
      const a = glazed * i / across, b = glazed * (i + 1) / across
      for (let k = 0; k < rows; k++) panes.add(beam(a, b, wall + 0.08, wall + 0.12, 0.2 + k * pane, 0.2 + (k + 1) * pane, 2), colors[(i * 3 + k * 5) % colors.length])
      piece.add(beam(a, a + 0.09, wall - 0.03, wall + 0.1, 0.2, 4.7, 1), '#ffffff')
    }
    for (let k = 1; k < rows; k++) piece.add(beam(0, glazed, wall - 0.03, wall + 0.1, 0.2 + k * pane - 0.045, 0.2 + k * pane + 0.045), '#ffffff')
    // Small round lamps under the ramp above.
    for (let i = 0; i < 4; i++) for (const r of [ROUND - 1.4, ROUND + 1.4]) { const [x, y, z] = point(LONG * (i + 0.5) / 4, r, RISE - 0.64); lights.rod(0.11, 0.02, '#fff1cf', [x, y, z], undefined, 12) }

    // All pieces are the same, so the ramp only has to turn one piece on, and then starts again.
    this.ramp = new THREE.Group()
    const below = -PIECES * 1.5, count = PIECES * 3.25
    for (const [shape, material] of [[piece.geometry(), solid], [panes.geometry(), glass], [lights.geometry(), lit], [floor(), new THREE.MeshStandardMaterial({ map: pebbles(), roughness: 0.9 })]]) {
      const all = new THREE.InstancedMesh(shape, material, count), one = new THREE.Matrix4()
      for (let i = 0; i < count; i++) all.setMatrixAt(i, one.makeRotationY(-(below + i) * ANGLE).setPosition(0, (below + i) * RISE / PIECES, 0))
      all.frustumCulled = false
      this.ramp.add(all)
    }

    // The round opening at the top with the dome, and the floor of the hall. These stay as high as they are.
    this.hall = new THREE.Group()
    const hall = new Shapes(), edge = INSIDE - 1.5, high = 9, ribs = PIECES * 2
    hall.add(new THREE.RingGeometry(edge, OUTSIDE + 2, 72).rotateX(Math.PI / 2), white, [0, TOP, 0])
    hall.add(new THREE.CylinderGeometry(edge, edge, 1.6, 72, 1, true).scale(-1, 1, 1), white, [0, TOP + 0.8, 0])
    hall.add(new THREE.CircleGeometry(OUTSIDE + 1.3, 48).rotateX(-Math.PI / 2), '#7d7064', [0, BOTTOM, 0])
    const on = (k, up) => { const a = k * 2 * Math.PI / ribs, u = up * Math.PI / 2; return [edge * Math.cos(u) * Math.cos(a), TOP + 1.6 + high * Math.sin(u), edge * Math.cos(u) * Math.sin(a)] }
    for (let k = 0; k < ribs; k++) for (let i = 0; i < 5; i++) {
      hall.link(on(k, i / 6), on(k, (i + 1) / 6), 0.09, '#ffffff').link(on(k, (i + 1) / 6), on(k + 1, (i + 1) / 6), 0.07, '#ffffff')
    }
    this.hall.add(new THREE.Mesh(hall.geometry(), solid))
    // Flags in the colours of Industria hang in the hall.
    const flags = new Shapes()
    for (let k = 0; k < 6; k++) {
      const a = (k + 0.25) * Math.PI / 3, r = INSIDE - 6, tall = k % 2 ? 4.6 : 3.6
      flags.box(1.2, tall, 0.04, ['#c62a3f', '#f4f5f8', '#2348b5'][k % 3], [r * Math.cos(a), TOP - 0.4 - tall / 2, r * Math.sin(a)], [0, Math.PI / 2 - a, 0])
      flags.link([r * Math.cos(a), TOP - 0.4, r * Math.sin(a)], [r * Math.cos(a), TOP + 4, r * Math.sin(a)], 0.02, '#ffffff')
    }
    this.flags = new THREE.Mesh(flags.geometry(), solid)
    this.root.add(this.ramp, this.hall, this.flags)
    for (const thing of this.root.children) thing.position.x = ROUND

    // A sign above the ramp for each floor. Each half turn is a floor.
    this.floorName = floorName
    this.signs = [0, 1].map(() => {
      const sign = new THREE.Group(), rods = new Shapes(), board = new THREE.Mesh(new THREE.PlaneGeometry(3.2, 0.8), new THREE.MeshBasicMaterial())
      for (const x of [-1.3, 1.3]) rods.rod(0.025, RISE - 5, '#ffffff', [x, (RISE - 5) / 2 + 0.4, 0])
      rods.box(3.28, 0.88, 0.04, '#ffffff', [0, 0, -0.03])
      sign.add(board, new THREE.Mesh(rods.geometry(), solid))
      sign.board = board
      this.root.add(sign)
      return sign
    })
    this.go(0, 0)
  }

  at(ahead, across, up) {
    const [x, y, z] = point(ahead, ROUND - across, up)
    return { x: x + ROUND, y, z, turn: -ahead / ROUND }
  }

  go(_, z) {
    const part = z % LONG
    this.ramp.rotation.y = part / ROUND
    this.ramp.position.y = -part * CLIMB
    this.hall.rotation.y = this.flags.rotation.y = z / ROUND
    const half = Math.PI * ROUND, passed = Math.max(0, Math.floor((z - 2) / half + 0.4))
    this.signs.forEach((sign, i) => {
      const floor = passed + i + 1, spot = this.at((floor - 0.4) * half - z, 0, 4.5)
      sign.position.copy(spot)
      sign.rotation.y = spot.turn
      if (sign.floor === floor) return
      sign.floor = floor
      sign.board.material.map?.dispose()
      sign.board.material.map = drawn(512, 128, (pen, w, h) => {
        pen.fillStyle = '#c62a3f'; pen.fillRect(0, 0, w, h)
        pen.fillStyle = '#fff'; pen.font = '700 74px system-ui, sans-serif'; pen.textAlign = 'center'; pen.textBaseline = 'middle'; pen.fillText(`${this.floorName} ${floor}`, w / 2, h / 2 + 5, w - 40)
      })
    })
  }
}
