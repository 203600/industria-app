// The rules of skiing down, without anything that draws. ski.js shows it, slope.test.mjs tries it.

/** Half of how wide each colour of slope is, in metres. A link is a short way between slopes and lifts. */
export const HALF = { green: 14, blue: 13, red: 11.5, black: 10, link: 7 }
/** So far you can go into the deep snow next to it. */
export const EDGE = 7
/** How hard the edges of the skis can hold, in metres per second squared. */
const GRIP = 16

/** The same numbers every time for the same place. */
export function dice(seed) {
  let a = seed + 0x6d2b79f5
  return () => { a = (a + 0x6d2b79f5) | 0; let t = Math.imul(a ^ (a >>> 15), 1 | a); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296 }
}

/** Someone who skis down a way of `long` metres. `slope(s)` is how steep it is there, and `bend(s)` how much it turns per metre. */
export const newRide = ({ long, slope, bend = () => 0, half = 12 }, { s = 4, x = 0, turn = 0, v = 3 } = {}) => ({ long, slope, bend, half, s, x, turn, v, lean: 0, over: false })

/** One moment further. `steer` goes from -1 to 1. `push` is 1 to go faster, crouched or with the poles, and -1 to brake. Real numbers, in metres and seconds. */
export function step(ride, time, steer, push = 0) {
  // At speed the skis can't turn as sharply. Without steering they slowly go back down the slope.
  const aim = steer * 1.3 - ride.turn, quick = Math.min(steer ? 2.8 : 1.5, GRIP / Math.max(3, ride.v)), turned = Math.max(-quick, Math.min(quick, aim * 5)) * time
  ride.turn += turned
  ride.lean = turned / time * ride.v / GRIP
  const deep = Math.max(0, Math.abs(ride.x) - ride.half), slope = ride.slope(ride.s) * Math.cos(ride.turn), side = Math.abs(turned / time) * ride.v
  // Gravity pulls along the slope. The snow, the wind and every turn slow down.
  let pull = 9.81 * slope / Math.hypot(1, slope) - 0.45 - (push > 0 ? 0.0026 : 0.0055) * ride.v * ride.v - 0.22 * side
  if (deep) pull -= Math.max(0, ride.v - 4) * Math.min(1.6, deep)
  if (push < 0) pull -= 6.5
  // Where it's flat, the poles help. Going faster there is skating.
  else if (ride.v < (push ? 8 : 4.5)) pull = Math.max(pull + (push ? 2.6 : 1.4), ride.v < 3 ? 2.5 : -9)
  ride.v = Math.max(0, ride.v + pull * time)
  ride.s += ride.v * Math.cos(ride.turn) * time
  // In a bend you slide to the outside, more so when you're fast.
  ride.x += (ride.v * Math.sin(ride.turn) - ride.bend(ride.s) * ride.v * ride.v * 0.2) * time
  // Coming from another slope you can be further to the side, and slide in.
  const wall = ride.half + EDGE, out = Math.abs(ride.x) - wall
  if (out > 0) { ride.x -= Math.sign(ride.x) * out * (1 - Math.exp(-3 * time)); if (ride.turn * ride.x > 0) ride.turn *= 0.5 }
  if (ride.s >= ride.long) ride.over = true
}
