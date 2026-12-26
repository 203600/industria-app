// The rules of skiing down a slope, without anything that draws. ski.js shows it, slope.test.mjs plays it.

/** Half of how wide each colour of slope is, in metres. */
export const HALF = { green: 14, blue: 13, red: 11.5, black: 10 }
/** So far you can go into the deep snow next to it. */
export const EDGE = 7
export const GATE = 2.3
const GRAVITY = 14, DOWN = 1.45

/** The same numbers every time for the same slope, so that times can be compared. */
export function dice(seed) {
  let a = seed + 0x6d2b79f5
  return () => { a = (a + 0x6d2b79f5) | 0; let t = Math.imul(a ^ (a >>> 15), 1 | a); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296 }
}

/** What's on a slope that is `long` metres: other skiers, snowmen, jumps and gates. */
export function plan(long, half, seed) {
  const random = dice(seed), between = (a, b) => a + (b - a) * random(), things = []
  let s = 55, last = ''
  while (s < long - 70) {
    const kind = ['gates', 'skier', 'skier', 'jump', 'snowman'].filter((one) => one !== last)[Math.floor(random() * (last ? 3.99 : 4.99))] ?? 'skier'
    last = kind
    if (kind === 'gates') {
      let side = random() < 0.5 ? -1 : 1
      for (let i = 0; i < 5 && s < long - 60; i++, s += between(25, 31), side = -side) things.push({ kind: 'gate', s, x: side * between(0.18, 0.42) * half, color: i % 2 ? 'blue' : 'red' })
    } else if (kind === 'jump') things.push({ kind, s, x: between(-0.5, 0.5) * half })
    else if (kind === 'snowman') things.push({ kind, s, x: between(-0.75, 0.75) * half })
    else for (let i = random() < 0.4 ? 2 : 1; i > 0; i--) things.push({ kind: 'skier', s: s + i * 9, x: 0, middle: between(-0.45, 0.45) * half, wide: between(1, 0.4 * half), pace: between(6, 9.5), phase: between(0, 6.3), who: Math.floor(random() * 1000) })
    s += between(30, 58)
  }
  return things
}

/** `slope(s)` is how steep it is there, and `bend(s)` how much it turns per metre. */
export function newRide({ long, slope, bend = () => 0, half = 12, seed = 1 }) {
  const things = plan(long, half, seed)
  return { long, slope, bend, half, things, s: 4, x: 0, turn: 0, v: 3, up: 0, rise: 0, time: 0, top: 0, down: 0, safe: 0, gates: 0, all: things.filter(({ kind }) => kind === 'gate').length, over: false }
}

/** One moment further. `steer` goes from -1 to 1. Gives what happened. */
export function step(ride, time, steer) {
  const events = [], air = ride.up > 0, before = ride.s
  ride.time += time
  ride.safe = Math.max(0, ride.safe - time)
  if (ride.down > 0) {
    // Fell. Slides on a little, and then stands up.
    ride.v *= Math.exp(-4 * time)
    ride.turn *= Math.exp(-5 * time)
    ride.down -= time
    if (ride.down <= 0) { ride.down = 0; ride.safe = 1.6; ride.v = 4; events.push('up') }
  } else {
    if (!air) {
      ride.turn += (steer * 0.95 - ride.turn) * (1 - Math.exp(-4.5 * time))
      const deep = Math.max(0, Math.abs(ride.x) - ride.half)
      let pull = 9.8 * DOWN * Math.max(0.02, ride.slope(ride.s)) * Math.cos(ride.turn) - 0.0088 * ride.v * ride.v - ride.v * 0.13 * Math.abs(ride.turn) ** 1.5
      if (deep) pull -= Math.max(0, ride.v - 5) * Math.min(1.6, deep)
      // Pushes with the poles where it's flat.
      if (ride.v < 7) pull += 3.2
      ride.v = Math.max(2, ride.v + pull * time)
    }
  }
  ride.s += ride.v * Math.cos(ride.turn) * time
  ride.x += (ride.v * Math.sin(ride.turn) - (air ? 0 : ride.bend(ride.s) * ride.v * ride.v * 0.3)) * time
  const wall = ride.half + EDGE
  if (Math.abs(ride.x) > wall) { ride.x = Math.sign(ride.x) * wall; if (ride.turn * ride.x > 0) ride.turn *= 0.5 }
  if (air) {
    ride.rise -= GRAVITY * time
    ride.up += ride.rise * time
    if (ride.up <= 0) { ride.up = 0; ride.rise = 0; events.push('land') }
  }
  ride.top = Math.max(ride.top, ride.v)

  for (const thing of ride.things) {
    if (thing.s < before - 12 || thing.s > ride.s + 130) continue
    if (thing.kind === 'skier') {
      // The others leave when you come close.
      thing.s += thing.pace * time
      thing.phase += time * 1.1
      thing.x = thing.middle + Math.sin(thing.phase) * thing.wide
    }
    if (thing.done || thing.s > ride.s + 1.2 || ride.down) continue
    const off = Math.abs(ride.x - thing.x)
    if (thing.kind === 'gate') {
      if (ride.s < thing.s) continue
      thing.done = true
      if (off < GATE) { thing.passed = true; ride.gates++; ride.v += 2; events.push('gate') }
    } else if (thing.kind === 'jump') {
      if (ride.s < thing.s) continue
      thing.done = true
      if (off < 2.3 && !ride.up) { ride.up = 0.9; ride.rise = 3.6 + ride.v * 0.13; events.push('jump') }
    } else if (thing.s < ride.s - 1.2) { if (thing.s < ride.s - 3) thing.done = thing.kind !== 'skier' }
    else if (off < (thing.kind === 'skier' ? 1 : 1.15) && ride.up < 1.5 && !ride.safe) {
      thing.done = true
      ride.down = 1.5
      ride.up = ride.rise = 0
      events.push('fall')
    }
  }
  if (ride.s >= ride.long) { ride.over = true; events.push('finish') }
  return events
}
