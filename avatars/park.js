// The snowpark, the boardercross courses and the moguls. Where they are is real: see `kind` in resort.json. The snowpark has the four lines
// that the resort describes, with as many jumps and boxes, but where each one stands is made up. No drawing in here, so it can be tested on its own.
import { GAP } from './slope.js'

const clamp = (v, a, b) => Math.max(a, Math.min(b, v)), smooth = (a, b, x) => { const t = clamp((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t) }
/** How wide it is on each side of the middle. */
export const WIDE = { park: 22, cross: 7.5, moguls: 12 }

/** A jump: up to a sharp edge, over a flat top, and down again where you land. */
const jump = (s, side, high, color) => ({ s, side, high, color, up: 3 + high * 4.5, flat: high * 4.5, down: 4 + high * 6, half: 3.6 })
/** A box to slide over, with a little snow to get onto it. */
const box = (s, side, long, color, half = 0.55) => ({ s, side, long, color, half, high: 0.45, up: 3 })
const LINES = [
  // Green: 6 jumps, 4 boxes and 2 bumps. Blue: 3 jumps and 4 boxes. Red: 4 jumps and a box. Black: 4 jumps and 4 rails.
  { side: 16, color: '#12954a', jumps: [40, 95, 150, 205, 260, 315].map((s) => [s, 0.55]), boxes: [68, 123, 178, 233].map((s) => [s, 6]) },
  { side: 5.5, color: '#2563c9', jumps: [55, 165, 275].map((s) => [s, 0.95]), boxes: [100, 130, 215, 325].map((s) => [s, 7]) },
  { side: -5.5, color: '#d8232f', jumps: [50, 135, 220, 305].map((s) => [s, 1.4]), boxes: [[180, 8]] },
  { side: -16, color: '#15171c', jumps: [60, 150, 240, 330].map((s) => [s, 1.8]), boxes: [105, 195, 285, 372].map((s) => [s, 8, 0.2]) },
]

export class Bumps {
  constructor(way, kind) {
    Object.assign(this, { way, kind, jumps: [], boxes: [], whoops: [] })
    if (kind === 'park') for (const { side, color, jumps, boxes } of LINES) {
      this.jumps.push(...jumps.map(([s, high]) => jump(s, side, high, color)).filter((one) => one.s + one.flat + one.down < way.long - 15))
      this.boxes.push(...boxes.map(([s, long, half]) => box(s, side, long, color, half)).filter((one) => one.s + one.long < way.long - 10))
      if (side === 16) this.whoops.push({ s: 352, side, long: 18, half: 3.6, high: 0.45 })
    }
    // The boardercross of the resort has bumps between its turns. On the straight pieces there's room for them.
    if (kind === 'cross') {
      this.lean = way.turn.map((_, i) => { const at = (k) => way.turn[clamp(k, 0, way.count - 1)], d = at(i + 3) - at(i - 3); return Math.atan2(Math.sin(d), Math.cos(d)) / (6 * GAP) })
      for (let s = 30; s < way.long - 45; s += 9) if (this.lean.slice(Math.floor(s / GAP), Math.ceil((s + 27) / GAP) + 1).every((v) => Math.abs(v) < 0.022)) { this.whoops.push({ s, side: 0, long: 27, half: 6, high: 0.45 }); s += 40 }
    }
  }

  /** How many metres the snow is higher than without the jumps and bumps. */
  high(s, side) {
    const { way, kind } = this
    if (s < 0 || s > way.long) return 0
    const edge = smooth(way.half + 1.5, way.half - 1.5, Math.abs(side)), ends = smooth(0, 14, s) * smooth(way.long, way.long - 14, s)
    let y = 0
    if (kind === 'moguls') {
      // Skiers make them where it's steep, each one between two others of the row above.
      const u = s / 6.4, v = side / 4.6
      return edge * ends * smooth(0.12, 0.3, way.slope(s)) * 0.95 * (0.5 + 0.5 * Math.cos(Math.PI * (u + v)) * Math.cos(Math.PI * (u - v))) ** 1.3
    }
    if (kind === 'cross') {
      // A wall of snow on the outside of every turn.
      const k = clamp(s / GAP, 0, way.count - 1.001), i = Math.floor(k), lean = this.lean[i] + (this.lean[i + 1] - this.lean[i]) * (k - i), out = clamp(side * lean * 40 / way.half, 0, 1)
      y = 2 * out * out * smooth(way.half + 5, way.half, Math.abs(side)) * ends
    }
    for (const { s: at, side: mid, long, half, high } of this.whoops) if (s > at && s < at + long) y += high * (0.5 - 0.5 * Math.cos((s - at) / 9 * 2 * Math.PI)) * smooth(half + 0.8, half - 0.8, Math.abs(side - mid))
    for (const one of this.jumps) {
      const d = s - one.s, across = smooth(one.half + 0.9, one.half - 0.6, Math.abs(side - one.side))
      if (!across || d < -one.up || d > one.flat + one.down) continue
      y = Math.max(y, across * one.high * (d <= 0 ? ((d + one.up) / one.up) ** 1.7 : d < one.flat ? 1 - 0.3 * smooth(0, 1, d) : 0.7 * (1 - smooth(one.flat, one.flat + one.down, d))))
    }
    for (const { s: at, side: mid, up, high } of this.boxes) if (s > at - up && s <= at) y = Math.max(y, high * (s - at + up) / up * smooth(1.8, 0.8, Math.abs(side - mid)))
    return y
  }

  /** How high the box or rail is that someone slides on. */
  deck(s, side) { const one = this.boxes.find((b) => s > b.s && s < b.s + b.long && Math.abs(side - b.side) < Math.max(0.5, b.half)); return one ? one.high : 0 }
}
