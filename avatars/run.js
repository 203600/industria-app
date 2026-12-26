// The rules of the running game, without anything that draws. game.js shows it, run.test.mjs plays it.

export const LANE = 1.3
/** What each thing in the way needs: another lane, a jump or a slide. */
export const NEEDS = { crates: 'dodge', bike: 'dodge', books: 'jump', gate: 'slide' }
const DEEP = { crates: 0.42, bike: 0.3, books: 0.4, gate: 0.12 }
const JUMP = 7, GRAVITY = 21, SLIDE = 0.75
/** Points for one jeton. A metre is one point. */
export const JETON = 5
/** This many jetons in one run give a keg to walk on. It takes one hit. */
export const KEG = 200

const speedAt = (z) => 7.5 + 8.5 * (1 - Math.exp(-z / 650))

export function newRun(random = Math.random) {
  return { random, z: 0, lane: 0, x: 0, y: 0, fall: 0, slide: 0, jetons: 0, keg: false, safe: 0, over: false, things: [], coins: [], planned: 16, open: 0 }
}

export const score = (run) => Math.floor(run.z) + run.jetons * JETON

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
    // One lane that can be passed, and mostly close to the last one.
    const open = pick([-1, 0, 1].filter((lane) => Math.abs(lane - run.open) <= 1 || random() < hard))
    const count = random() < 0.35 + 0.5 * hard ? 2 : 1, others = [-1, 0, 1].filter((lane) => lane !== open).sort(() => random() - 0.5).slice(0, count)
    const row = others.map((lane) => ({ lane, kind: random() < 0.6 ? pick(['crates', 'bike']) : pick(['books', 'gate']) }))
    // Later on, the open lane needs a jump or a slide too.
    const way = random() < 0.25 + 0.4 * hard ? pick(['books', 'gate']) : null
    if (way) row.push({ lane: open, kind: way })
    for (const thing of row) run.things.push({ ...thing, z })
    const gap = speedAt(z) * (1.5 - 0.45 * hard)
    if (random() < 0.75) {
      // Jetons lead to the open lane, and over the books.
      const apart = 1.25, first = z - 2 * apart
      for (let i = 0; i < 5; i++) {
        const off = i * apart - 2 * apart
        if (way !== 'gate') run.coins.push({ lane: open, z: first + i * apart, y: way === 'books' ? 0.75 + Math.max(0, 0.95 - off * off * 0.17) : 0.75 })
        else if (off < -1) run.coins.push({ lane: open, z: first + i * apart, y: 0.75 })
      }
    }
    run.open = open
    run.planned += gap
  }
}

/** Moves everything on by `time` seconds. Gives what happened: 'jeton', 'keg', 'lost' (the keg), 'hit' or 'land'. */
export function step(run, time) {
  if (run.over) return []
  const events = []
  plan(run, run.z + 75)
  // Small steps, so that nothing is skipped when the phone is slow.
  for (let left = time; left > 1e-6; left -= 1 / 120) {
    const t = Math.min(left, 1 / 120)
    run.z += speedAt(run.z) * t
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
      events.push('jeton')
      if (run.jetons % KEG === 0 && !run.keg) { run.keg = true; events.push('keg') }
    }
    run.safe = Math.max(0, run.safe - t)
    for (const thing of run.things) {
      if (run.safe) break
      if (Math.abs(thing.z - run.z) > DEEP[thing.kind] || Math.abs(thing.lane * LANE - run.x) > 0.72) continue
      const need = NEEDS[thing.kind]
      if (need === 'jump' ? run.y > 0.4 : need === 'slide' && run.slide > 0 && run.y < 0.2) continue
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
  run.things = run.things.filter((thing) => thing.z > run.z - 8)
  run.coins = run.coins.filter((coin) => coin.z > run.z - 8 && !coin.taken)
  return events
}
