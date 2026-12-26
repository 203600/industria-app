import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import { Bumps, WIDE } from './park.js'
import { Way } from './slope.js'

const { runs } = JSON.parse(readFileSync(new URL('resort.json', import.meta.url))), of = (kind) => runs.filter((run) => run.kind === kind)
const make = ({ line, kind }) => { const way = new Way(Array.from({ length: line.length / 2 }, (_, i) => [line[i * 2], line[i * 2 + 1]]), WIDE[kind], (x, z) => 2000); way.slope = () => 0.35; return new Bumps(way, kind) }

test('the resort has a snowpark, two boardercross courses and a slope with moguls', () => assert.deepEqual(['park', 'cross', 'moguls'].map((kind) => of(kind).length), [1, 2, 1]))
test('the snowpark has the jumps and boxes that the resort tells about', () => {
  const { jumps, boxes, way } = make(of('park')[0]), count = (list, side) => list.filter((one) => one.side === side).length
  assert.deepEqual([16, 5.5, -5.5, -16].map((side) => [count(jumps, side), count(boxes, side)]), [[6, 4], [3, 4], [4, 1], [4, 4]])
  for (const one of [...jumps, ...boxes]) assert.ok(Math.abs(one.side) + one.half < way.half && one.s - one.up > 0 && one.s + (one.long ?? one.flat + one.down) < way.long)
  // Nothing stands on top of something else.
  const all = [...jumps.map((one) => [one.side, one.s - one.up, one.s + one.flat + one.down]), ...boxes.map((one) => [one.side, one.s - one.up, one.s + one.long])].sort((a, b) => a[0] - b[0] || a[1] - b[1])
  for (let i = 1; i < all.length; i++) assert.ok(all[i][0] !== all[i - 1][0] || all[i][1] >= all[i - 1][2] - 1, JSON.stringify(all.slice(i - 1, i + 1)))
})
test('a jump goes up slowly, and drops after its edge', () => {
  const park = make(of('park')[0]), one = park.jumps.find(({ high }) => high > 1.2)
  assert.ok(Math.abs(park.high(one.s, one.side) - one.high) < 0.05 && park.high(one.s - one.up / 2, one.side) < one.high * 0.5 && park.high(one.s + 1.2, one.side) < one.high * 0.75)
})
test('the snow is flat outside, and at both ends', () => {
  for (const run of runs) if (run.kind) {
    const bumps = make(run), { long, half } = bumps.way
    for (let s = 0; s <= long; s += 7) for (const side of [-half - 6, half + 6]) assert.equal(bumps.high(s, side), 0, `${run.name} ${s}`)
    for (let side = -half; side <= half; side++) { assert.ok(bumps.high(0, side) < 0.01 && bumps.high(long, side) < 0.01); for (let s = 0; s < long; s += 1.3) { const y = bumps.high(s, side); assert.ok(y >= 0 && y < 2.6, `${run.name} ${s} ${y}`) } }
  }
})
test('the turns of a boardercross have a wall on the outside', () => {
  for (const run of of('cross')) { const bumps = make(run), { way, lean } = bumps, k = lean.reduce((best, v, i) => i > 8 && i < way.count - 8 && Math.abs(v) > Math.abs(lean[best]) ? i : best, 9), side = Math.sign(lean[k]) * way.half * 0.95; assert.ok(bumps.high(k * 4, side) > 0.5 && bumps.high(k * 4, -side) < 0.5, run.name) }
})
