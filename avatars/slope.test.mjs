import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import { HALF, newRide, plan, step } from './slope.js'

const resort = JSON.parse(readFileSync(new URL('resort.json', import.meta.url)))
const ski = (ride, steer = () => 0) => { const seen = []; for (let i = 0; i < 60 * 900 && !ride.over; i++) seen.push(...step(ride, 1 / 60, steer(ride))); return seen }
const ride = (more) => newRide({ long: 900, slope: () => 0.2, half: 12, seed: 3, ...more })

test('a steeper slope is faster', () => {
  const [easy, steep] = [0.1, 0.45].map((slope) => { const one = ride({ slope: () => slope }); one.things = []; ski(one); return one })
  assert.ok(steep.time < easy.time * 0.75 && steep.top > easy.top + 6, `${steep.time} ${easy.time}`)
})
test('you always get down, also where it is flat', () => {
  const one = ride({ slope: () => -0.05 })
  ski(one)
  assert.ok(one.over)
})
test('turning is slower than going straight', () => {
  const [straight, turning] = [() => 0, (r) => Math.sin(r.time * 1.5)].map((steer) => { const one = ride(); one.things = []; ski(one, steer); return one.time })
  assert.ok(turning > straight * 1.03)
})
test('the deep snow is slow and has an end', () => {
  const one = ride()
  one.things = []
  ski(one, () => 0.6)
  assert.ok(one.x <= 19 && one.time > 90, `${one.x} ${one.time}`)
})
test('a snowman makes you fall once, and then you go on', () => {
  const one = ride()
  one.things = [{ kind: 'snowman', s: 100, x: 0.3 }]
  assert.deepEqual(ski(one), ['fall', 'up', 'finish'])
})
test('a gate counts when you go through it', () => {
  const one = ride()
  one.things = [{ kind: 'gate', s: 100, x: 1 }, { kind: 'gate', s: 130, x: 6 }]
  assert.deepEqual(ski(one), ['gate', 'finish'])
  assert.equal(one.gates, 1)
})
test('a jump takes you over a snowman', () => {
  const one = ride()
  one.things = [{ kind: 'jump', s: 200, x: 0 }, { kind: 'snowman', s: 208, x: 0 }]
  assert.deepEqual(ski(one), ['jump', 'land', 'finish'])
})
test('a slope is the same every time', () => assert.deepEqual(plan(2000, 12, 5), plan(2000, 12, 5)))
test('every real slope has room for its things', () => {
  for (const [i, { line, color }] of resort.runs.entries()) {
    let long = 0
    for (let k = 2; k < line.length; k += 2) long += Math.hypot(line[k] - line[k - 2], line[k + 1] - line[k - 1])
    for (const thing of plan(long, HALF[color], i)) assert.ok(thing.s > 50 && thing.s < long - 20 && Math.abs(thing.x) < HALF[color], `${i} ${thing.kind} ${thing.s} ${long}`)
  }
})
