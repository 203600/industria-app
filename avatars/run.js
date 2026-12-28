// The rules of the running game, without anything that draws. game.js shows it, run.test.mjs plays it.

export const LANE = 1.3
/** What each thing in the way needs: another lane, a jump or a slide. */
export const NEEDS = { block: 'dodge', other: 'dodge', low: 'jump', high: 'slide' }
const DEEP = { block: 0.42, other: 0.3, low: 0.4, high: 0.12 }
const JUMP = 7, GRAVITY = 21, SLIDE = 0.75
/** Points for one jeton. A metre is one point. */
export const JETON = 5
/** A keg to walk on costs this many jetons. It takes one hit. The points of the jetons stay. */
export const KEG = 200

/** Skye the dog clears the way for this many seconds, this many metres ahead. */
export const SKY = 6
const REACH = 6.5
/** So many of the people who would run along are left out, so that they don't get in the way all the time, and so many of those make room for something to jump over or slide under. */
const ABSENT = 0.5, INSTEAD = 0.7
/** A relay is this much faster than the spiral, and gets a bit faster with every lap. */
const FASTER = 1.06, LAP = 0.025
/** So many metres before and after the place where the next runner takes over are free. */
const CLEAR = 16

const speedAt = (run, z = run.z) => (7.5 + 8.5 * (1 - Math.exp(-z / 650))) * (run.relay ? Math.min(1.25, FASTER + LAP * Math.max(0, z - run.relay.at) / run.relay.every) : 1)

/**
 * With `pace`, whoever is in the way runs along, at that part of the speed of the player. Without `jetons` there are none, and so no kegs and no Skye.
 * With `relay` { at, every } nothing is in the way around those places, where the next runner takes over.
 */
export function newRun(random = Math.random, { pace = 0, jetons = true, relay = null } = {}) {
  return { random, pace, coined: jetons, relay, z: 0, lane: 0, x: 0, y: 0, fall: 0, slide: 0, jetons: 0, found: 0, keg: false, sky: null, nextSky: 110, help: 0, safe: 0, over: false, things: [], coins: [], planned: 16, open: 0 }
}

export const score = (run) => Math.floor(run.z) + run.found * JETON

/** The laps of a relay so far, in tenths. They count from where the next runner takes over. */
export const laps = (run) => Math.max(0, Math.floor((run.z - run.relay.at) / run.relay.every * 10))

/** How far away something is. Someone who runs along is closer than where the player will meet them. */
export const ahead = (run, thing) => (thing.z - run.z) * (1 - (thing.pace ?? 0))

/** Someone who runs along goes to the lane next to theirs for what's in the way, this many metres before and after it. */
const ASIDE = 5.5

/**
 * What someone who runs along does now about what's in the way: `far` metres to go, and the `side` with room to go around it.
 * That's 0 if they have to jump or slide, because something or someone else is there. Null if nothing is near.
 */
export function dodge(run, thing) {
  const still = run.things.find((other) => !other.pace && other.lane === thing.lane && Math.abs(ahead(run, other) - ahead(run, thing)) < ASIDE)
  if (!still) return null
  const blocked = (lane) => run.things.some((other) => !other.pace && other.z === still.z && other.lane === lane)
  // Of two who run side by side and want the same lane, the first one gets it.
  const beside = run.things.filter((other) => other.pace && other !== thing && other.z === thing.z)
  const free = (lane) => Math.abs(lane) <= 1 && !blocked(lane) && !beside.some((other) => other.lane === lane || (other.lane < thing.lane && Math.abs(other.lane - lane) === 1 && blocked(other.lane)))
  return { still, far: ahead(run, still) - ahead(run, thing), side: [-1, 1].find((side) => free(thing.lane + side)) ?? 0 }
}

export function move(run, side) {
  run.lane = Math.max(-1, Math.min(1, run.lane + side))
}

export function jump(run) {
  if (run.y > 0) return
  run.fall = JUMP
  run.y = 0.001
  run.slide = 0
}

export function slide(run) {
  if (run.y > 0) run.fall = -13
  run.slide = SLIDE
}

/** Adds what comes next on the street, up to `until`. There's always a way through. */
function plan(run, until) {
  const { random } = run, pick = (list) => list[Math.floor(random() * list.length)]
  while (run.planned < until) {
    const z = run.planned, hard = Math.min(1, z / 900)
    if (run.relay && z > run.relay.at + run.relay.every / 2) {
      const { at, every } = run.relay, past = (z - at + CLEAR) % every
      if (past < 2 * CLEAR) { run.planned = z + 2 * CLEAR - past; continue }
    }
    // One lane that can be passed, and mostly close to the last one.
    const open = pick([-1, 0, 1].filter((lane) => Math.abs(lane - run.open) <= 1 || random() < hard))
    const count = random() < 0.35 + 0.5 * hard ? 2 : 1, others = [-1, 0, 1].filter((lane) => lane !== open).sort(() => random() - 0.5).slice(0, count)
    const row = others.map((lane) => ({ lane, kind: random() < 0.6 ? pick(['block', 'other']) : pick(['low', 'high']) }))
    // Later on, the open lane needs a jump or a slide too.
    const way = random() < 0.25 + 0.4 * hard ? pick(['low', 'high']) : null
    if (way) row.push({ lane: open, kind: way })
    for (const thing of row) {
      const pace = NEEDS[thing.kind] === 'dodge' ? run.pace : 0
      if (!pace || random() > ABSENT) run.things.push({ ...thing, z, pace })
      else if (random() < INSTEAD) run.things.push({ ...thing, z, pace: 0, kind: pick(['low', 'high']) })
    }
    const gap = speedAt(run, z) * (1.5 - 0.45 * hard) * (run.relay ? 0.92 : 1)
    if (run.coined && random() < 0.75) {
      // Jetons lead to the open lane, and over the books.
      const apart = 1.25, first = z - 2 * apart
      for (let i = 0; i < 5; i++) {
        const off = i * apart - 2 * apart
        if (way !== 'high') run.coins.push({ lane: open, z: first + i * apart, y: way === 'low' ? 0.75 + Math.max(0, 0.95 - off * off * 0.17) : 0.75 })
        else if (off < -1) run.coins.push({ lane: open, z: first + i * apart, y: 0.75 })
      }
    }
    if (run.coined && z > run.nextSky) {
      // Skye waits between two rows, in the lane that was open.
      run.sky = { lane: open, z: z + gap / 2 }
      run.nextSky = z + 260 + random() * 160
    }
    run.open = open
    run.planned += gap
  }
}

/** Moves everything on by `time` seconds. Gives what happened: 'jeton', 'keg', 'sky', 'lost' (the keg), 'kiss', 'hit' or 'land'. */
export function step(run, time) {
  if (run.over) return []
  const events = []
  plan(run, run.z + 75)
  // Small steps, so that nothing is skipped when the phone is slow.
  for (let left = time; left > 1e-6; left -= 1 / 120) {
    const t = Math.min(left, 1 / 120)
    run.z += speedAt(run) * t
    const to = run.lane * LANE, far = 8.5 * t
    run.x += Math.max(-far, Math.min(far, to - run.x))
    if (run.y > 0) {
      run.fall -= GRAVITY * t
      run.y += run.fall * t
      if (run.y <= 0) { run.y = 0; run.fall = 0; events.push('land') }
    }
    if (run.y === 0) run.slide = Math.max(0, run.slide - t)
    for (const coin of run.coins) {
      if (coin.taken || Math.abs(coin.z - run.z) > 0.45 || Math.abs(coin.lane * LANE - run.x) > 0.6 || Math.abs(run.y + 0.8 - coin.y) > 0.8) continue
      coin.taken = true
      run.jetons++
      run.found++
      events.push('jeton')
      if (run.jetons >= KEG && !run.keg) { run.jetons -= KEG; run.keg = true; events.push('keg') }
    }
    if (run.sky && Math.abs(run.sky.z - run.z) < 0.7 && Math.abs(run.sky.lane * LANE - run.x) < 0.7 && run.y < 1.1) {
      run.sky = null
      run.help = SKY
      events.push('sky')
    }
    run.help = Math.max(0, run.help - t)
    // `gone` is how many seconds ago Skye took something away.
    // At the end the way is free a bit further, so there's time to look out again.
    const reach = run.help < 0.1 ? Math.max(REACH, speedAt(run) * 1.2) : REACH
    for (const thing of run.things) {
      if (thing.kissed !== undefined) thing.kissed += t
      if (thing.gone !== undefined) thing.gone += t
      else if (run.help && ahead(run, thing) < reach) thing.gone = 0
    }
    run.safe = Math.max(0, run.safe - t)
    for (const thing of run.things) {
      if (run.safe) break
      if (thing.gone !== undefined || thing.kissed !== undefined) continue
      if (Math.abs(ahead(run, thing)) > DEEP[thing.kind] || Math.abs(thing.lane * LANE - run.x) > 0.72) continue
      const need = NEEDS[thing.kind]
      if (need === 'jump' ? run.y > 0.4 : need === 'slide' && run.slide > 0 && run.y < 0.2) continue
      // An easter egg: a `fan` of whoever runs isn't in the way. `kissed` is how many seconds ago that was.
      if (thing.fan) {
        thing.kissed = 0
        run.safe = 1.2
        events.push('kiss')
        break
      }
      if (run.keg) {
        // Time to get out of the way.
        run.keg = false
        run.safe = 1.6
        events.push('lost')
        break
      }
      run.over = true
      run.hit = thing
      events.push('hit')
      return events
    }
  }
  run.things = run.things.filter((thing) => thing.z > run.z - 8 || thing.kissed < 1.5)
  if (run.sky?.z < run.z - 8) run.sky = null
  run.coins = run.coins.filter((coin) => coin.z > run.z - 8 && !coin.taken)
  return events
}
