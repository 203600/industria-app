// The spiral inside Campus Groep T: a white ramp that winds up around an open hall, under a glass dome.
import * as THREE from 'three'
import { LANE } from './run.js'
import { Shapes, drawn } from './shapes.js'

/** How far the middle of the ramp is from the middle of the hall, how much one turn climbs, and how many equal pieces it has. */
const ROUND = 19, RISE = 8.4, PIECES = 12
const ANGLE = 2 * Math.PI / PIECES, LONG = ANGLE * ROUND, CLIMB = RISE / (2 * Math.PI * ROUND)
const HALF = LANE * 1.5 + 0.55, INSIDE = ROUND - HALF, OUTSIDE = ROUND + HALF
const TOP = RISE + 2.6, BOTTOM = -RISE - 2

/** A point on the ramp, seen from the middle of the hall. The ramp turns to the left while it climbs. */
const point = (along, r, y) => [r * Math.cos(along / ROUND), y + along * CLIMB, -r * Math.sin(along / ROUND)]

/** A beam that bends with the ramp, between two distances from the middle and two heights. */
function beam(from, to, r0, r1, y0, y1, steps = 8) {
  const at = [], corners = [[r0, y0], [r1, y0], [r1, y1], [r0, y1]]
  for (let i = 0; i < steps; i++) {
    const a = from + (to - from) * i / steps, b = from + (to - from) * (i + 1) / steps
    corners.forEach(([r, y], k) => {
      const [r2, y2] = corners[(k + 1) % 4], p = point(a, r, y), q = point(a, r2, y2), s = point(b, r2, y2), t = point(b, r, y)
      at.push(...p, ...s, ...q, ...p, ...t, ...s)
    })
  }
  for (const [end, turn] of [[from, 1], [to, -1]]) {
    const [p, q, s, t] = corners.map(([r, y]) => point(end, r, y))
    at.push(...(turn > 0 ? [...p, ...q, ...s, ...p, ...s, ...t] : [...p, ...s, ...q, ...p, ...t, ...s]))
  }
  const shape = new THREE.BufferGeometry()
  shape.setAttribute('position', new THREE.Float32BufferAttribute(at, 3))
  shape.computeVertexNormals()
  return shape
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
    this.stand = { x: -1.45, side: 1.02, eye: 1.05, look: 0.72 }
    // Nobody parks a bike in here.
    this.looks = { bike: 'table' }
    const white = '#f1f2f0', solid = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.85 }), lit = new THREE.MeshBasicMaterial({ vertexColors: true })
    const glass = night ? lit : new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.25 })

    // One piece of the ramp, with the rail on the side of the hall and the windows of the rooms on the other side.
    const piece = new Shapes(), panes = new Shapes(), lights = new Shapes()
    piece.add(beam(0, LONG, INSIDE, OUTSIDE, -0.62, -0.02), white)
    const tiles = 6
    for (let i = 0; i < tiles; i++) piece.add(beam(LONG * i / tiles, LONG * (i + 1) / tiles - 0.05, INSIDE + 0.1, OUTSIDE, -0.02, 0, 1), i % 2 ? '#8d949e' : '#868d98')
    for (const s of [-1, 1]) piece.add(beam(0, LONG, ROUND + s * LANE / 2 - 0.02, ROUND + s * LANE / 2 + 0.02, 0, 0.008), '#dfe3e8')
    piece.add(beam(0, LONG, INSIDE - 0.08, INSIDE + 0.1, -0.75, 0.82), white).add(beam(0, LONG, INSIDE - 0.03, INSIDE + 0.05, 1.05, 1.13), '#ffffff')
    for (let i = 0; i < 6; i++) { const [x, y, z] = point(LONG * (i + 0.5) / 6, INSIDE + 0.01, 0.93); piece.rod(0.035, 0.3, '#ffffff', [x, y, z], undefined, 8) }
    // The wall: white below and above, and three rows of windows in white frames.
    piece.add(beam(0, LONG, OUTSIDE - 0.02, OUTSIDE + 0.25, -0.62, 0.55), white).add(beam(0, LONG, OUTSIDE - 0.02, OUTSIDE + 0.25, 4.95, RISE - 0.6), white)
    const colors = night ? ['#e0b26c', '#d6a55c', '#e7c48a', '#2f3a5c', '#dcae68', '#cf9b52', '#e3b876'] : ['#5f7078', '#73888d', '#55646c', '#839a96', '#66777f', '#b59163', '#5a6a72']
    const across = 6, rows = 4
    for (let i = 0; i < across; i++) {
      const a = LONG * i / across, b = LONG * (i + 1) / across
      for (let k = 0; k < rows; k++) panes.add(beam(a, b, OUTSIDE + 0.08, OUTSIDE + 0.12, 0.55 + k * 1.1, 1.65 + k * 1.1, 1), colors[(i * 3 + k * 5 + (i * k) % 3) % colors.length])
      piece.add(beam(a - 0.035, a + 0.035, OUTSIDE, OUTSIDE + 0.1, 0.55, 4.95, 1), '#ffffff')
    }
    for (let k = 1; k < rows; k++) piece.add(beam(0, LONG, OUTSIDE, OUTSIDE + 0.1, 0.55 + k * 1.1 - 0.035, 0.55 + k * 1.1 + 0.035), '#ffffff')
    // Small round lamps under the ramp above.
    for (let i = 0; i < 4; i++) for (const r of [ROUND - 1.4, ROUND + 1.4]) { const [x, y, z] = point(LONG * (i + 0.5) / 4, r, RISE - 0.64); lights.rod(0.11, 0.02, '#fff1cf', [x, y, z], undefined, 12) }

    // All pieces are the same, so the ramp only has to turn one piece on, and then starts again.
    this.ramp = new THREE.Group()
    const below = -PIECES * 1.5, count = PIECES * 3.25
    for (const [shapes, material] of [[piece, solid], [panes, glass], [lights, lit]]) {
      const all = new THREE.InstancedMesh(shapes.geometry(), material, count), one = new THREE.Matrix4()
      for (let i = 0; i < count; i++) all.setMatrixAt(i, one.makeRotationY((below + i) * ANGLE).setPosition(0, (below + i) * RISE / PIECES, 0))
      all.frustumCulled = false
      this.ramp.add(all)
    }

    // The round opening at the top with the dome, and the floor of the hall. These stay as high as they are.
    this.hall = new THREE.Group()
    const hall = new Shapes(), edge = INSIDE - 1.5, high = 9, ribs = PIECES * 2
    hall.add(new THREE.RingGeometry(edge, OUTSIDE + 1, 72).rotateX(Math.PI / 2), white, [0, TOP, 0])
    hall.add(new THREE.CylinderGeometry(edge, edge, 1.6, 72, 1, true).scale(-1, 1, 1), white, [0, TOP + 0.8, 0])
    hall.add(new THREE.CircleGeometry(OUTSIDE, 48).rotateX(-Math.PI / 2), '#a7adb6', [0, BOTTOM, 0])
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
    for (const thing of this.root.children) thing.position.x = -ROUND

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
    const [x, y, z] = point(ahead, ROUND + across, up)
    return { x: x - ROUND, y, z, turn: ahead / ROUND }
  }

  go(_, z) {
    const part = z % LONG
    this.ramp.rotation.y = -part / ROUND
    this.ramp.position.y = -part * CLIMB
    this.hall.rotation.y = this.flags.rotation.y = -z / ROUND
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
