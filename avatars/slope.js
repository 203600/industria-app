// The rules of skiing down, without anything that draws. ski.js shows it, slope.test.mjs tries it.

/** Half of how wide each colour of slope is, in metres. A link is a short way between slopes and lifts. */
export const HALF = { green: 14, blue: 13, red: 11.5, black: 10, link: 7 }
/** So far you can go into the deep snow next to it. */
export const EDGE = 7
const PULL = 14.2

/** The same numbers every time for the same place. */
export function dice(seed) {
  let a = seed + 0x6d2b79f5
  return () => { a = (a + 0x6d2b79f5) | 0; let t = Math.imul(a ^ (a >>> 15), 1 | a); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296 }
}

/** Someone who skis down a way of `long` metres. `slope(s)` is how steep it is there, and `bend(s)` how much it turns per metre. */
export const newRide = ({ long, slope, bend = () => 0, half = 12 }, { s = 4, x = 0, turn = 0, v = 3 } = {}) => ({ long, slope, bend, half, s, x, turn, v, over: false })

/** One moment further. `steer` goes from -1 to 1. */
export function step(ride, time, steer) {
  ride.turn += (steer * 0.95 - ride.turn) * (1 - Math.exp(-4.5 * time))
  const deep = Math.max(0, Math.abs(ride.x) - ride.half), slope = ride.slope(ride.s)
  let pull = PULL * (slope > 0 ? Math.max(0.02, slope) : slope) * Math.cos(ride.turn) - 0.0088 * ride.v * ride.v - ride.v * 0.13 * Math.abs(ride.turn) ** 1.5
  if (deep) pull -= Math.max(0, ride.v - 5) * Math.min(1.6, deep)
  // Pushes with the poles where it's flat.
  if (ride.v < 7) pull += 3.2
  ride.v = Math.max(2.5, ride.v + pull * time)
  ride.s += ride.v * Math.cos(ride.turn) * time
  ride.x += (ride.v * Math.sin(ride.turn) - ride.bend(ride.s) * ride.v * ride.v * 0.3) * time
  // Coming from another slope you can be further to the side, and slide in.
  const wall = ride.half + EDGE, out = Math.abs(ride.x) - wall
  if (out > 0) { ride.x -= Math.sign(ride.x) * out * (1 - Math.exp(-3 * time)); if (ride.turn * ride.x > 0) ride.turn *= 0.5 }
  if (ride.s >= ride.long) ride.over = true
}
