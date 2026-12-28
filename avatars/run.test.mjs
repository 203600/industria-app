import test from 'node:test'
import assert from 'node:assert/strict'
import { KEG, LANE, NEEDS, SKY, ahead, dodge, jump, laps, move, newRun, score, slide, step } from './run.js'

function seeded(seed) {
  return () => { seed = (seed * 16807) % 2147483647; return seed / 2147483647 }
}

/** Someone who sees the next row and needs `late` seconds to react. */
function play(seed, metres, late, pace) {
  const run = newRun(seeded(seed), { pace, relay: pace ? { at: 40, every: 528 } : null })
  let since = 0, row = null
  while (!run.over && run.z < metres) {
    const ahead = run.things.filter((thing) => thing.z > run.z - 0.6)
    const first = Math.min(...ahead.map((thing) => thing.z)), here = ahead.filter((thing) => thing.z === first)
    if (row !== first) { row = first; since = 0 }
    since += 1 / 60
    if (here.length && since > late) {
      const kind = (lane) => here.find((thing) => thing.lane === lane)?.kind
      const lanes = [-1, 0, 1].filter((lane) => NEEDS[kind(lane)] !== 'dodge').sort((a, b) => Math.abs(a - run.lane) - Math.abs(b - run.lane))
      if (lanes[0] !== run.lane) move(run, Math.sign(lanes[0] - run.lane))
      const speed = 7.5 + 8.5 * (1 - Math.exp(-run.z / 650)), wait = (first - run.z) / speed, need = NEEDS[kind(lanes[0])]
      if (need === 'jump' && wait < 0.3 && wait > 0) jump(run)
      if (need === 'slide' && wait < 0.3 && wait > 0) slide(run)
    }
    step(run, 1 / 60)
  }
  return run
}

test('there is always a way through', () => {
  for (let seed = 1; seed <= 60; seed++) assert.equal(play(seed, 4000, 0.3).over, false, `street ${seed}`)
})

test('there is always a way past the other runners', () => {
  for (let seed = 1; seed <= 60; seed++) assert.equal(play(seed, 4000, 0.3, 0.45).over, false, `course ${seed}`)
})

test('other runners go on, and are met where they were planned', () => {
  const run = Object.assign(newRun(seeded(1), { pace: 0.5 }), { planned: 1e9, things: [{ lane: 0, kind: 'other', z: 20, pace: 0.5 }] })
  assert.equal(ahead(run, run.things[0]), 10)
  while (!run.over) step(run, 1 / 60)
  assert.ok(run.z > 19 && run.z < 20)
})

test('the road is free where the next runner takes over, and there are no jetons in a relay', () => {
  const run = newRun(seeded(5), { pace: 0.45, jetons: false, relay: { at: 40, every: 528 } }), rows = new Set()
  for (; run.z < 3000; run.over = false) { step(run, 1 / 60); for (const thing of run.things) rows.add(thing.z); assert.equal(run.coins.length, 0) }
  for (const z of rows) if (z > 300) assert.ok(Math.abs((z - 40 + 264) % 528 - 264) >= 16, `${z}`)
  assert.ok(rows.size > 100)
})

test('a fan gets a kiss instead of ending the game, and others still end it', () => {
  const meet = (thing) => {
    const run = Object.assign(newRun(seeded(1), { pace: 0.5 }), { planned: 1e9, things: [{ lane: 0, kind: 'other', z: 20, pace: 0.5, ...thing }] }), events = []
    for (let i = 0; i < 400 && !run.over; i++) events.push(...step(run, 1 / 60))
    return { run, events }
  }
  const fan = meet({ fan: true })
  assert.deepEqual(fan.events, ['kiss'])
  assert.equal(fan.run.things.length, 0)
  assert.deepEqual(meet({}).events, ['hit'])
})

test('a relay gets faster with every lap, and other runners stay rare', () => {
  const run = newRun(seeded(4), { pace: 0.45, jetons: false, relay: { at: 40, every: 528 } }), seen = new Set(), pace = {}
  while (run.z < 8000) {
    run.safe = 9
    const before = run.z
    step(run, 1 / 60)
    pace[Math.floor(laps(run) / 10)] ??= (run.z - before) * 60
    for (const thing of run.things) seen.add(thing)
  }
  for (const [lap, next] of [[4, 5], [5, 6], [6, 7]]) assert.ok(pace[next] > pace[lap] * 1.01)
  const others = [...seen].filter((thing) => thing.pace).length
  assert.ok(others > 200 && others < 320, `${others}`)
  assert.ok(seen.size - others > 2 * others)
})

test('laps count from where the next runner takes over', () => {
  const run = newRun(seeded(1), { relay: { at: 40, every: 500 } })
  assert.deepEqual([0, 39, 41, 91, 539, 541, 1291].map((z) => laps(Object.assign(run, { z }))), [0, 0, 0, 1, 9, 10, 25])
})

test('standing still ends the game', () => {
  const run = newRun(seeded(3))
  for (let i = 0; i < 6000 && !run.over; i++) step(run, 1 / 60)
  assert.equal(run.over, true)
  const before = score(run)
  assert.deepEqual(step(run, 1), [])
  assert.equal(score(run), before)
})

test('something low needs a jump, something high a slide, and the rest another lane', () => {
  const meet = (kind, act) => {
    const run = Object.assign(newRun(seeded(1)), { planned: 1e9, things: [{ lane: 0, kind, z: 3 }] })
    for (let i = 0; i < 60; i++) { if (i === 6) act?.(run); step(run, 1 / 60) }
    return !run.over
  }
  assert.deepEqual(['low', 'high', 'block', 'other'].map((kind) => [undefined, jump, slide, (run) => move(run, 1)].map((act) => meet(kind, act))), [
    [false, true, false, true], [false, false, true, true], [false, false, false, true], [false, false, false, true],
  ])
})

test('jetons count, and the lanes end at the sides', () => {
  const run = Object.assign(newRun(seeded(1)), { planned: 1e9, coins: [{ lane: 1, z: 6, y: 0.75 }, { lane: -1, z: 6, y: 0.75 }] })
  move(run, 1); move(run, 1); move(run, 1)
  for (let i = 0; i < 90; i++) step(run, 1 / 60)
  assert.equal(run.x, LANE)
  assert.equal(run.jetons, 1)
  assert.equal(score(run), Math.floor(run.z) + 5)
})

test('a keg comes with enough jetons and takes one hit', () => {
  const coins = Array.from({ length: 3 }, (_, i) => ({ lane: 0, z: 2 + i, y: 0.75 }))
  const run = Object.assign(newRun(seeded(1)), { planned: 1e9, jetons: KEG - 2, found: KEG - 2, coins, things: [{ lane: 0, kind: 'block', z: 9 }, { lane: 0, kind: 'block', z: 40 }] })
  const seen = []
  for (let i = 0; i < 600 && !run.over; i++) seen.push(...step(run, 1 / 60).filter((event) => event !== 'jeton'))
  assert.deepEqual(seen, ['keg', 'lost', 'hit'])
  // The keg is paid with the jetons, but their points stay.
  assert.equal(run.jetons, 1)
  assert.equal(score(run), Math.floor(run.z) + (KEG + 1) * 5)
})

test('Skye takes everything away for a while, and then you have to look out again', () => {
  const things = Array.from({ length: 40 }, (_, i) => ({ lane: i % 3 - 1, kind: ['block', 'low', 'high', 'other'][i % 4], z: 12 + i * 4 })).flatMap((thing) => [-1, 0, 1].map((lane) => ({ ...thing, lane })))
  const run = Object.assign(newRun(seeded(1)), { planned: 1e9, sky: { lane: 0, z: 5 }, things, coins: [{ lane: 0, z: 20, y: 0.75 }] }), seen = []
  let seconds = 0
  for (; seconds < 20 && !run.over; seconds += 1 / 60) seen.push(...step(run, 1 / 60))
  assert.deepEqual(seen, ['sky', 'jeton', 'hit'])
  assert.equal(run.sky, null)
  assert.ok(seconds > SKY + 1 && seconds < SKY + 3, `${seconds}`)
})

test('Skye comes back now and then, away from what is in the way, and never in a relay', () => {
  for (let seed = 1; seed <= 20; seed++) {
    const run = newRun(seeded(seed)), relay = newRun(seeded(seed), { jetons: false }), at = new Set()
    for (; run.z < 4000; run.over = false) {
      step(run, 1 / 60)
      if (run.sky) { at.add(run.sky.z); for (const thing of run.things) assert.ok(Math.abs(thing.z - run.sky.z) > 4, `${thing.z}`) }
    }
    for (; relay.z < 1500; relay.over = false) { step(relay, 1 / 60); assert.equal(relay.sky, null) }
    assert.ok(at.size >= 9 && at.size <= 16, `${at.size}`)
  }
})

test('who runs along goes around what is in the way, and never through each other', () => {
  const run = newRun(seeded(9), { pace: 0.45, jetons: false, relay: { at: 40, every: 528 } })
  let around = 0, over = 0
  while (run.z < 9000) {
    run.safe = 9
    step(run, 1 / 30)
    const moving = run.things.filter((thing) => thing.pace).map((thing) => ({ thing, way: dodge(run, thing) }))
    for (const { thing, way } of moving) {
      if (!way || ahead(run, thing) < 0) continue
      if (!way.side) { over++; continue }
      around++
      const lane = thing.lane + way.side
      assert.ok(Math.abs(lane) <= 1)
      assert.ok(!run.things.some((other) => !other.pace && other.z === way.still.z && other.lane === lane))
      for (const other of moving) if (other.thing !== thing && Math.abs(other.thing.z - thing.z) < 1) assert.notEqual(other.thing.lane + (other.way?.side ?? 0), lane)
      // Back in their own lane before the player gets there.
      assert.ok(ahead(run, thing) > 5)
    }
  }
  assert.ok(around > 100 && over > 100)
})
