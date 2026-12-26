import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import { inflateSync } from 'node:zlib'
import { LEVELS, Routes, place } from './route.js'
import { HALF, Way } from './slope.js'

const resort = JSON.parse(readFileSync(new URL('resort.json', import.meta.url))), { runs, lifts, labels, hotel, step: STEP } = resort

/** The heights in heights.png: 8 bits of red, green and blue. */
function mountain() {
  const file = readFileSync(new URL('heights.png', import.meta.url)), wide = file.readUInt32BE(16), high = file.readUInt32BE(20), parts = []
  for (let at = 8; at < file.length; at += file.readUInt32BE(at) + 12) if (file.toString('latin1', at + 4, at + 8) === 'IDAT') parts.push(file.subarray(at + 8, at + 8 + file.readUInt32BE(at)))
  const raw = inflateSync(Buffer.concat(parts)), row = wide * 3, d = new Uint8Array(row * high)
  for (let j = 0; j < high; j++) for (let i = 0; i < row; i++) {
    const kind = raw[j * (row + 1)], left = i > 2 ? d[j * row + i - 3] : 0, up = j ? d[(j - 1) * row + i] : 0, both = i > 2 && j ? d[(j - 1) * row + i - 3] : 0, p = left + up - both
    const best = [left, up, both].sort((a, b) => Math.abs(p - a) - Math.abs(p - b))[0]
    d[j * row + i] = raw[j * (row + 1) + 1 + i] + [0, left, up, (left + up) >> 1, best][kind]
  }
  return (x, z) => { const i = Math.round(Math.max(0, Math.min(wide - 1, x / STEP - 0.5))), j = Math.round(Math.max(0, Math.min(high - 1, z / STEP - 0.5))), o = j * row + i * 3; return (d[o] * 256 + d[o + 1]) / 2 }
}
const height = mountain(), ways = runs.map(({ line }) => new Way(Array.from({ length: line.length / 2 }, (_, i) => [line[i * 2], line[i * 2 + 1]]), HALF, height)), routes = new Routes(resort, ways, height)
const start = { x: hotel[0], z: hotel[1] }, village = (name) => { const { at: [x, z] } = labels.find((one) => one.name === name); return { x, z, near: 500 } }
const tell = ({ steps, time }) => `${Math.round(time / 60)} min: ${steps.map((one) => one.kind === 'run' ? `${runs[one.run].name || 'link'} (${runs[one.run].color})` : one.kind === 'lift' ? `^${lifts[one.lift].name}` : `walk ${Math.round(one.metres)} m`).join(', ')}`

/** Every step begins where the one before ended. */
function whole(from, route) {
  let at = [from.x, from.z], far = 0
  for (const one of route.steps) {
    if (one.kind === 'walk') { far += one.metres; continue }
    const [begin, end] = one.kind === 'lift' ? [lifts[one.lift].line.slice(0, 2), lifts[one.lift].line.slice(2)] : [one.from, one.to].map((s) => { const { x, z } = ways[one.run].at(s); return [x, z] })
    const gap = Math.hypot(begin[0] - at[0], begin[1] - at[1])
    assert.ok(gap < far + 75, `${Math.round(gap)} m before ${JSON.stringify(one)}`)
    if (one.kind === 'run') assert.ok(one.to > one.from)
    at = end
    far = 0
  }
  return at
}

test('from the hotel you get to every village and back', () => {
  for (const { name, kind } of labels) {
    if (kind !== 'village') continue
    const goal = village(name), route = routes.find(start, goal)
    assert.ok(route, name)
    const [x, z] = whole(start, route), back = routes.find({ x, z }, { ...start, near: 600 })
    if (process.env.SHOW) console.log(`${name}\n  ${tell(route)}\n  back ${back && tell(back)}`)
    assert.ok(back, `back from ${name}`)
    whole({ x, z }, back)
  }
})
test('nearly every slope can be reached, and the route ends at its top', () => {
  const missed = []
  runs.forEach(({ name }, run) => {
    if (!name) return
    const route = routes.find(start, { run })
    if (!route) return missed.push(name)
    const [x, z] = whole(start, route), top = ways[run].at(0)
    assert.ok(Math.hypot(top.x - x, top.z - z) < Math.max(60, ways[run].long * 0.3) + NEAR + 40, `${name} ${Math.round(Math.hypot(top.x - x, top.z - z))}`)
  })
  if (process.env.SHOW) console.log('missed', missed)
  assert.ok(missed.length < 10, missed.join())
})
const NEAR = 130
test('a route never has a slope that is too hard', () => {
  for (const hardest of LEVELS) for (const { name, kind } of labels) if (kind === 'village') {
    const route = routes.find(start, village(name), { hardest })
    if (process.env.SHOW) console.log(hardest, name, route ? tell(route) : null)
    for (const one of route?.steps ?? []) if (one.kind === 'run') assert.ok(LEVELS.indexOf(runs[one.run].color) <= LEVELS.indexOf(hardest))
  }
})
test('a closed lift or slope is avoided', () => {
  const goal = village('Le Corbier'), closed = new Set()
  for (let i = 0; i < 6; i++) {
    const route = routes.find(start, goal, { closed })
    if (!route) return
    for (const one of route.steps) assert.ok(!closed.has(`${one.kind} ${one[one.kind]}`))
    const last = route.steps.findLast(({ kind }) => kind === 'lift')
    if (last) closed.add(`lift ${last.lift}`)
  }
})
test('no way is told as null, and being there already takes no time', () => {
  assert.equal(routes.find(start, village('Le Corbier'), { closed: new Set(lifts.map((_, i) => `lift ${i}`)) }), null)
  assert.equal(routes.find(start, { ...start, near: 60 }).time, 0)
})
test('the hotel is where the map has it', () => { const { x, z } = place(45.2208, 6.21825); assert.ok(Math.hypot(x - hotel[0], z - hotel[1]) < 2) })
test('someone who skis a route goes through all its steps', () => {
  const { steps } = routes.find(start, village('Le Corbier'), { hardest: 'blue' })
  let i = 0
  const seen = new Set()
  steps.forEach((step, k) => {
    if (step.kind === 'walk') return
    for (const [x, z] of routes.line(step)) {
      const where = routes.along(steps, x + 8, z - 8, i)
      assert.ok(where.i >= i && where.i <= k + 2 && where.far < 40, `${k} ${JSON.stringify(where)}`)
      i = where.i
      seen.add(i)
    }
  })
  assert.ok(i >= steps.findLastIndex(({ kind }) => kind !== 'walk') && seen.size >= steps.filter(({ kind }) => kind !== 'walk').length - 2, `${[...seen]}`)
})
test('halfway down a slope you can always ski on', () => {
  const run = runs.findIndex(({ name }) => name === 'Vallons'), route = routes.find({ run, s: 100 }, { ...start, near: 600 })
  assert.ok(route.steps[0].run === run && route.steps[0].from === 100)
})
