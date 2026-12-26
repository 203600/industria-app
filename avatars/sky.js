// Sky, the dog on the spiral of Groep T. Made from two photos: black, with a white stripe on the head, a white collar and white front legs.
import * as THREE from 'three'
import { Shapes, drawn } from './shapes.js'

const BLACK = new THREE.Color('#1c1a1d'), WHITE = new THREE.Color('#f3efe8'), PINK = '#e8808c'
const smooth = (a, b, x) => { const t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t) }
const near = (value, to, speed, time) => value + (to - value) * (1 - Math.exp(-speed * time))

/** Round fur. `white` says how white it is at a place on the ball, from 0 to 1. */
function fur([rx, ry, rz], at, white, { shaggy = 0.03, turn = [0, 0, 0] } = {}) {
  const ball = new THREE.SphereGeometry(1, 36, 26), place = ball.attributes.position, colors = new Float32Array(place.count * 3), c = new THREE.Color()
  for (let i = 0; i < place.count; i++) {
    const x = place.getX(i), y = place.getY(i), z = place.getZ(i)
    // Locks of hair that point back and down.
    const lock = Math.sin(x * 13 + y * 5) * Math.sin(y * 11 - z * 9) * 0.6 + Math.sin(z * 17 + x * 7) * 0.4, r = 1 + shaggy * lock
    place.setXYZ(i, x * r, y * r, z * r)
    c.lerpColors(BLACK, WHITE, smooth(0.35, 0.65, white(x, y, z) + lock * 0.07)).multiplyScalar(0.96 + lock * 0.05)
    c.toArray(colors, i * 3)
  }
  ball.setAttribute('color', new THREE.BufferAttribute(colors, 3))
  ball.deleteAttribute('uv')
  ball.scale(rx, ry, rz).applyMatrix4(new THREE.Matrix4().makeRotationFromEuler(new THREE.Euler(...turn)).setPosition(...at))
  ball.computeVertexNormals()
  return ball
}
const black = () => 0, white = () => 1

export class Sky {
  constructor(name) {
    const hair = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.9 }), shiny = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.18 })
    const part = (at, ...furs) => { const g = new THREE.Group(); g.position.set(...at); for (const one of furs) g.add(new THREE.Mesh(one, hair)); return g }
    this.root = new THREE.Group()
    this.root.rotation.order = 'YXZ'
    this.body = part([0, 0.52, 0],
      fur([0.21, 0.215, 0.42], [0, 0, -0.1], (x, y, z) => smooth(0.1, -0.55, y) + smooth(0.55, 0.9, z)),
      // The long white hair on the chest.
      fur([0.215, 0.27, 0.2], [0, 0.08, 0.22], (x, y, z) => 1 - smooth(-0.1, -0.5, z) * smooth(0, 0.5, y), { shaggy: 0.06, turn: [-0.35, 0, 0] }),
      fur([0.17, 0.22, 0.13], [0, -0.03, 0.33], white, { shaggy: 0.08 }))
    this.head = part([0, 0.36, 0.33],
      // The white stripe gets wider towards the nose.
      fur([0.245, 0.225, 0.235], [0, 0.07, 0], (x, y, z) => z > -0.2 ? smooth(0.2, 0.06, Math.abs(x) - 0.1 * smooth(0.7, -0.1, y)) * smooth(-0.2, 0.3, z) : 0, { shaggy: 0.015 }),
      fur([0.12, 0.095, 0.17], [0, 0.012, 0.225], (x, y, z) => Math.max(smooth(0.1, 0.55, z), smooth(0.75, 0.4, Math.abs(x)) * smooth(-0.1, 0.3, y)), { shaggy: 0.01 }),
      fur([0.085, 0.035, 0.13], [0, -0.092, 0.2], (x, y, z) => smooth(-0.3, 0.3, z), { shaggy: 0.01, turn: [0.28, 0, 0] }),
      // Cheeks.
      ...[-1, 1].map((s) => fur([0.1, 0.13, 0.13], [s * 0.15, -0.04, 0.02], black, { shaggy: 0.06 })))
    const face = new Shapes(), ball = (r, [sx, sy, sz], color, at, turn) => face.add(new THREE.SphereGeometry(r, 18, 14).scale(sx, sy, sz), color, at, turn)
    ball(0.045, [1.15, 0.8, 0.8], '#17141a', [0, 0.05, 0.392])
    ball(0.045, [0.95, 0.28, 2.1], PINK, [0, -0.055, 0.29], [0.35, 0, 0])
    for (const s of [-1, 1]) {
      ball(0.05, [1, 1.08, 0.6], '#0f0c0d', [s * 0.108, 0.105, 0.203], [-0.1, s * 0.42, 0])
      ball(0.036, [1, 1.05, 0.5], '#6a3d1e', [s * 0.113, 0.105, 0.222], [-0.1, s * 0.42, 0])
      ball(0.021, [1, 1, 0.5], '#0a0809', [s * 0.116, 0.105, 0.236], [-0.1, s * 0.42, 0])
      ball(0.0115, [1, 1, 0.6], '#ffffff', [s * 0.116 + 0.013, 0.122, 0.243])
    }
    this.head.add(new THREE.Mesh(face.geometry(), shiny))
    // Soft ears that hang down, with long hair.
    this.ears = [-1, 1].map((s) => {
      const ear = part([s * 0.19, 0.2, -0.02], fur([0.075, 0.15, 0.1], [s * 0.05, -0.1, 0], black, { shaggy: 0.12, turn: [0, 0, s * 0.35] }), fur([0.05, 0.09, 0.07], [s * 0.095, -0.2, 0.01], black, { shaggy: 0.16, turn: [0, 0, s * 0.5] }))
      this.head.add(ear)
      return ear
    })
    this.tail = part([0, 0.1, -0.47], fur([0.065, 0.075, 0.17], [0, 0.07, -0.1], black, { shaggy: 0.1, turn: [0.6, 0, 0] }), fur([0.085, 0.1, 0.19], [0, 0.22, -0.23], (x, y, z) => smooth(0, -0.6, z), { shaggy: 0.12, turn: [0.95, 0, 0] }))
    this.legs = [[-0.115, 0.2, 1], [0.115, 0.2, 1], [-0.125, -0.36, 0], [0.125, -0.36, 0]].map(([x, z, front]) => {
      // The white legs have a few grey spots.
      const spots = (px, py, pz) => 1 - 0.5 * smooth(0.86, 0.98, Math.sin(px * 9 + py * 14) * Math.sin(pz * 8 - py * 11))
      const leg = part([x, -0.06, z],
        fur(front ? [0.075, 0.18, 0.085] : [0.095, 0.17, 0.13], [0, -0.1, 0], front ? (px, py, pz) => spots(px, py, pz) : (px, py) => smooth(-0.35, -0.8, py), { shaggy: 0.05 }),
        fur([0.055, 0.17, 0.058], [0, -0.28, front ? 0.01 : -0.02], front ? spots : white, { shaggy: 0.03 }),
        fur([0.066, 0.045, 0.09], [0, -0.418, 0.03], white, { shaggy: 0.02 }))
      leg.userData.front = front
      return leg
    })
    this.body.add(this.head, this.tail, ...this.legs)
    this.dog = new THREE.Group()
    this.dog.add(this.body)
    this.dog.scale.setScalar(1.12)
    // Above her head: who she is, and a clock, because she slows the time down.
    const sign = drawn(256, 96, (pen, w, h) => {
      pen.fillStyle = '#2f7fe0'
      pen.beginPath(); pen.roundRect(4, 4, w - 8, h - 8, 44); pen.fill()
      pen.strokeStyle = '#fff'; pen.lineWidth = 7; pen.lineCap = 'round'
      pen.beginPath(); pen.arc(52, 48, 25, 0, 7); pen.stroke()
      pen.beginPath(); pen.moveTo(52, 33); pen.lineTo(52, 48); pen.lineTo(63, 55); pen.stroke()
      pen.fillStyle = '#fff'; pen.font = '800 56px system-ui, sans-serif'; pen.textBaseline = 'middle'; pen.textAlign = 'center'
      pen.fillText(name, 158, 51)
    })
    this.sign = new THREE.Sprite(new THREE.SpriteMaterial({ map: sign, depthWrite: false }))
    this.sign.scale.set(1.25, 0.47, 1)
    this.root.add(this.dog, this.sign)
    this.root.visible = false
    this.along = 0; this.back = 0; this.turn = 0; this.high = 0; this.gone = null
  }

  /** `run` is how fast she runs from 0 to 1, `pace` where her legs are, and `high` how far off the ground. */
  pose(clock, run, pace, high = 0) {
    const wag = Math.sin(clock * (run ? 9 : 15)), bounce = Math.sin(pace * 2)
    this.body.position.y = 0.52 + high + run * 0.045 * bounce + (1 - run) * 0.008 * Math.sin(clock * 5)
    this.body.rotation.x = run * 0.07 * Math.cos(pace * 2) - Math.min(0.35, high * 0.35)
    this.legs.forEach((leg, i) => {
      const { front } = leg.userData, swing = high > 0.05 ? (front ? -1 : 1) : Math.sin(pace * 2 + (front ? 0 : 2.4) + (i % 2) * 0.55) * run
      leg.rotation.x = swing * 0.75
    })
    this.tail.rotation.set(run * 0.35, wag * (0.65 - run * 0.3), 0)
    this.head.rotation.set(run * -0.04 * bounce, 0, (1 - run) * 0.13 * Math.sin(clock * 1.7))
    this.ears.forEach((ear, i) => { ear.rotation.z = (i ? 1 : -1) * (0.08 + run * (0.35 + 0.3 * bounce) + high * 0.5) })
    this.sign.position.y = 1.68 + 0.05 * Math.sin(clock * 3)
  }

  /** Waits in her lane, or runs along while everything goes slower. Then she stays behind. `moved` is how many metres you ran since the last time. */
  live(run, route, { time, clock, x, stride, moved, busy }) {
    const at = (away, side, high, turned, fast, tag) => {
      const spot = route.at(away, side, 0)
      this.root.position.copy(spot)
      this.root.rotation.set(route.climb * Math.cos(turned), spot.turn + turned, 0)
      this.sign.visible = tag
      this.pose(clock, fast, stride, high)
      this.root.visible = away > -1.6
    }
    if (run.slow > 0 && busy) {
      if (this.gone !== 0) { this.gone = 0; this.side = run.lane > 0 ? -1 : 1; this.along = run.x; this.back = 0; this.turn = 0; this.high = 0 }
      // Next to you where there's room, and otherwise right behind you.
      const soon = (lane) => run.things.some((thing) => thing.lane === lane && thing.z > run.z - 1.4 && thing.z < run.z + 4.5), free = [this.side, -this.side].find((side) => Math.abs(run.lane + side) <= 1 && !soon(run.lane + side))
      if (free) this.side = free
      this.along = near(this.along, x + (free ? free * 0.85 : 0), 7, time)
      this.back = near(this.back, free ? 0.25 : -1.15, 7, time)
      this.turn = near(this.turn, Math.PI, 9, time)
      // Jumps over books together with you.
      const low = run.things.some((thing) => thing.kind === 'low' && Math.abs(thing.lane * 1.3 - this.along) < 0.8 && Math.abs(thing.z - run.z - this.back) < 1.1)
      this.high = near(this.high, low ? 0.75 : 0, low ? 14 : 8, time)
      return at(this.back, this.along, this.high, this.turn, 1, false)
    }
    if (this.gone !== null && busy) {
      this.gone += moved
      this.high = near(this.high, 0, 8, time)
      if (this.gone < 6) return at(this.back - this.gone, this.along, this.high, this.turn, 0, false)
      this.gone = null
    }
    if (run.sky && busy) return at(run.sky.z - run.z, run.sky.lane * 1.3, 0, 0, 0, true)
    if (!busy) this.gone = null
    this.root.visible = false
  }
}
