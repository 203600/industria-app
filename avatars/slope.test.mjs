import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import { HALF, newRide, step } from './slope.js'

const { runs, lifts, hotel } = JSON.parse(readFileSync(new URL('resort.json', import.meta.url)))
const ride = (more) => newRide({ long: 900, slope: () => 0.2, half: 12, ...more })
/** How many seconds it takes to get down. */
const ski = (one, steer = () => 0) => { let time = 0; for (; time < 900 && !one.over; time += 1 / 60) step(one, 1 / 60, steer(time)); return time }
const long = ({ line }) => { let sum = 0; for (let k = 2; k < line.length; k += 2) sum += Math.hypot(line[k] - line[k - 2], line[k + 1] - line[k - 1]); return sum }

test('a steeper slope is faster', () => assert.ok(ski(ride({ slope: () => 0.45 })) < ski(ride({ slope: () => 0.1 })) * 0.75))
test('you always get there, also where it is flat or goes up a little', () => { for (const slope of [0, -0.05, -0.2]) assert.ok(ski(ride({ slope: () => slope })) < 400) })
test('turning is slower than going straight', () => assert.ok(ski(ride(), (time) => Math.sin(time * 1.5)) > ski(ride()) * 1.03))
test('speeds are like in real life', () => {
  const top = (slope, push) => { const one = ride({ long: 1e6, slope: () => slope }); for (let i = 0; i < 60 * 60; i++) step(one, 1 / 60, 0, push); return one.v * 3.6 }
  const [green, blue, red, black] = [0.12, 0.2, 0.33, 0.5].map((slope) => top(slope, 0))
  assert.ok(green > 25 && green < 50 && blue > green && blue < 70 && red > blue && red < 90 && black > red && black < 110, `${[green, blue, red, black]}`)
  assert.ok(top(0.2, 1) > blue * 1.25, `${top(0.2, 1)}`)
})
test('braking stops you, also on the steepest slope, and you can go on', () => {
  for (const slope of [0, 0.2, 0.6]) {
    const one = ride({ long: 1e6, slope: () => slope, v: 20 })
    let time = 0
    for (; time < 30 && one.v; time += 1 / 60) step(one, 1 / 60, 0, -1)
    assert.ok(time < 16, `${slope} ${time}`)
    for (let i = 0; i < 120; i++) step(one, 1 / 60, 0)
    assert.ok(one.v > 1.5, `${one.v}`)
  }
})
test('at speed you turn less sharply', () => {
  const after = (v) => { const one = { ...ride(), v }; for (let i = 0; i < 20; i++) step(one, 1 / 60, 1); return one.turn }
  assert.ok(after(6) > after(25) * 1.3)
})
test('the deep snow is slow and has an end', () => { const one = ride(); assert.ok(ski(one, () => 0.6) > 90 && one.x < 19.5, `${one.x}`) })
test('every way to go exists and still has something to ski', () => {
  for (const run of runs) {
    assert.ok(HALF[run.color], run.color)
    for (const [s, to, at] of run.to) assert.ok(s <= long(run) + 1 && runs[to] !== run && at < long(runs[to]) - 40, `${run.name} ${s} ${to} ${at}`)
    for (const [s, lift] of run.lifts) assert.ok(s <= long(run) + 1 && lifts[lift])
  }
})
test('from the hotel you can get to nearly every slope and lift', () => {
  /** Where slopes and lifts are close to a place: [slope or null, lift or null, metres down]. */
  const around = (x, z, far) => [...runs.flatMap(({ line }, i) => {
    let best = far, at = 0, sum = 0
    for (let k = 2; k < line.length; k += 2) {
      const [ax, az, bx, bz] = line.slice(k - 2, k + 2), n = Math.hypot(bx - ax, bz - az) || 1, t = Math.max(0, Math.min(1, ((x - ax) * (bx - ax) + (z - az) * (bz - az)) / n / n)), d = Math.hypot(ax + (bx - ax) * t - x, az + (bz - az) * t - z)
      if (d < best) { best = d; at = sum + t * n }
      sum += n
    }
    return best < far && sum - at > 45 ? [[i, null, at]] : []
  }), ...lifts.flatMap(({ line }, i) => Math.hypot(line[0] - x, line[1] - z) < far + 40 ? [[null, i, 0]] : [])]
  const slopes = new Map(), up = new Set(), todo = around(...hotel, 700)
  while (todo.length) {
    const [i, lift, s] = todo.pop()
    if (lift !== null) { if (!up.has(lift)) { up.add(lift); todo.push(...around(...lifts[lift].line.slice(2), 120)) } continue }
    if (slopes.get(i) <= s) continue
    slopes.set(i, s)
    for (const [t, to, at] of runs[i].to) if (t >= s) todo.push([to, null, at])
    for (const [t, to] of runs[i].lifts) if (t >= s) todo.push([null, to, 0])
    todo.push(...around(...runs[i].line.slice(-2), 120).filter(([j]) => j !== i))
  }
  assert.ok(slopes.size > runs.length * 0.9 && up.size > lifts.length * 0.9, `${slopes.size} of ${runs.length}, ${up.size} of ${lifts.length}`)
})
