// The rules of skiing down, without anything that draws. ski.js shows it, slope.test.mjs tries it.

/** Half of how wide each colour of slope is, in metres. A link is a short way between slopes and lifts. */
export const HALF = { green: 14, blue: 13, red: 11.5, black: 10, link: 7 }
/** So far you can go into the deep snow next to it. */
export const EDGE = 7
/** How hard the edges of the skis can hold, in metres per second squared. */
const GRIP = 17

/** The same numbers every time for the same place. */
export function dice(seed) {
  let a = seed + 0x6d2b79f5
  return () => { a = (a + 0x6d2b79f5) | 0; let t = Math.imul(a ^ (a >>> 15), 1 | a); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296 }
}

/** The way down: a point every GAP metres with its height, direction and bend. */
export const GAP = 4
export class Way {
  constructor(points, half, height) {
    const at = []
    let rest = 0
    for (let i = 1; i < points.length; i++) {
      const [ax, az] = points[i - 1], [bx, bz] = points[i], long = Math.hypot(bx - ax, bz - az)
      for (; rest < long; rest += GAP) at.push([ax + (bx - ax) * rest / long, az + (bz - az) * rest / long])
      rest -= long
    }
    const soft = (values, wide) => values.map((_, i) => { let sum = 0, all = 0; for (let k = -wide * 2; k <= wide * 2; k++) { const w = Math.exp(-((k / wide) ** 2)), j = Math.max(0, Math.min(values.length - 1, i + k)); sum += values[j] * w; all += w } return sum / all })
    this.half = half
    this.x = soft(at.map(([x]) => x), 4)
    this.z = soft(at.map(([, z]) => z), 4)
    this.y = soft(this.x.map((x, i) => height(x, this.z[i])), 4)
    this.count = at.length
    this.long = (this.count - 1) * GAP
    this.turn = this.x.map((_, i) => { const a = Math.max(0, i - 1), b = Math.min(this.count - 1, i + 1); return Math.atan2(this.x[b] - this.x[a], this.z[b] - this.z[a]) })
  }

  slope(s) { const i = Math.max(1, Math.min(this.count - 2, Math.round(s / GAP))); return (this.y[i - 1] - this.y[i + 1]) / (2 * GAP) }

  /** The place `s` metres down and `side` metres to the right of the middle, seen by the skier. */
  at(s, side = 0) {
    const u = Math.max(0, Math.min(this.count - 1.001, s / GAP)), i = Math.floor(u), t = u - i, d = this.turn[i + 1] - this.turn[i], turn = this.turn[i] + Math.atan2(Math.sin(d), Math.cos(d)) * t
    const over = s - Math.max(0, Math.min(this.long, s)), mix = (list) => list[i] + (list[i + 1] - list[i]) * t
    return { x: mix(this.x) - Math.cos(turn) * side + Math.sin(turn) * over, z: mix(this.z) + Math.sin(turn) * side + Math.cos(turn) * over, y: mix(this.y), turn }
  }

  /** How far down and how far to the right of the middle a place is. With `s`, it only looks `wide` metres around there. */
  project(x, z, s, wide = 14) {
    const from = s === undefined ? 0 : Math.max(0, Math.floor((s - wide) / GAP)), end = s === undefined ? this.count : Math.min(this.count, Math.ceil((s + wide) / GAP) + 1)
    let best = 1e12, k = 0
    for (let i = from; i < end; i++) { const d = (x - this.x[i]) ** 2 + (z - this.z[i]) ** 2; if (d < best) { best = d; k = i } }
    const dx = x - this.x[k], dz = z - this.z[k], sin = Math.sin(this.turn[k]), cos = Math.cos(this.turn[k])
    return { s: Math.max(0, Math.min(this.long, k * GAP + dx * sin + dz * cos)), side: dz * sin - dx * cos, far: Math.sqrt(best) }
  }
}

const angle = (a) => Math.atan2(Math.sin(a), Math.cos(a)), within = (v, most) => Math.max(-most, Math.min(most, v))

/** Someone who skis down a way. `x`, `z` is the place on the mountain, `go` the direction and `v` the speed; `s` is how far down the way that is, and `side` how far to the right of its middle. */
export function newRide(way, { s = 4, side = 0, v = 3 } = {}) {
  const { x, z, turn } = way.at(s, side)
  return { way, x, z, go: turn, v, s, side, rate: 0, lean: 0, room: way.half, since: 0, over: false }
}

/** Goes on along another way, around `s` metres down, without a change in place, direction or speed. */
export function change(ride, way, s) {
  const { s: at, side } = way.project(ride.x, ride.z, s, 70)
  Object.assign(ride, { way, s: at, side, room: Math.max(way.half, Math.abs(side) + 1), since: 0, over: false })
}

/** One moment further. `steer` goes from -1 to 1. `push` is 1 to go faster, crouched or skating, and -1 to brake. Metres and seconds. */
export function step(ride, time, steer, push = 0) {
  const { way } = ride, out = Math.max(0, Math.abs(ride.side) - ride.room), here = way.at(ride.s)
  // Without steering you follow the slope. Steering goes away from that, but not far into the deep snow.
  const ahead = way.at(ride.s + 8 + ride.v * 0.65, within(ride.side, way.half * 0.6)), away = steer * ride.side > 0 ? 1 - 1.2 * Math.min(1, out / EDGE) : 1
  const back = Math.atan2(ahead.x - ride.x, ahead.z - ride.z), aim = angle(ahead.turn + angle(back - ahead.turn) * (1 - Math.min(1, Math.abs(steer) * 2)) - steer * away * 0.95 - ride.go), quick = Math.min(2.6, GRIP / Math.max(3, ride.v))
  ride.rate += (within(aim * 4.5, quick) - ride.rate) * (1 - Math.exp(-14 * time))
  ride.go += ride.rate * time
  ride.lean = -ride.rate * ride.v / GRIP
  // Gravity pulls along the slope, a bit kinder in turns than in real life. The snow, the wind and a little bit every turn slow down.
  const slope = way.slope(ride.s) * Math.sqrt(Math.max(0, Math.cos(ride.go - here.turn)))
  let pull = 9.81 * slope / Math.hypot(1, slope) - 0.45 - (push > 0 ? 0.0026 : 0.005) * ride.v * ride.v - 0.015 * Math.abs(ride.rate) * ride.v
  // Moguls slow you down: `rough` is 1 there.
  pull -= (ride.rough ?? 0) * 0.02 * ride.v * ride.v
  if (out) pull -= Math.max(0, ride.v - 5) * Math.min(1.2, out * 0.4)
  if (push < 0) pull -= 6.5
  else {
    if (push > 0) pull += 3.6 * Math.max(0, 1 - ride.v / 36)
    // Where it's flat, the poles help.
    if (ride.v < (push ? 8 : 4.5)) pull = Math.max(pull + 1.4, ride.v < 3 ? 2.5 : -9)
  }
  ride.v = Math.max(0, ride.v + pull * time)
  ride.x += Math.sin(ride.go) * ride.v * time
  ride.z += Math.cos(ride.go) * ride.v * time
  const { s, side } = way.project(ride.x, ride.z, ride.s), wall = Math.abs(side) - ride.room - EDGE
  if (wall > 0) { const slide = Math.sign(side) * wall * (1 - Math.exp(-2.5 * time)); ride.x += Math.cos(here.turn) * slide; ride.z -= Math.sin(here.turn) * slide }
  Object.assign(ride, { s, side, room: Math.max(way.half, ride.room - 3 * time), since: ride.since + time })
  if (ride.s >= way.long - 0.5) ride.over = true
}
