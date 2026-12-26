// Finds a way over the slopes and lifts of Les Sybelles. No drawing in here, so it can be tested on its own.
export const LEVELS = ['green', 'blue', 'red', 'black']
const SKIING = 4.5, WALKING = 1, CLIMB = 9, WAIT = 180, PACE = { chair: 2.3, drag: 3, cabin: 5, carpet: 0.7 }
const NEAR = 130
// A way with fewer turns is worth a little more time: it's easier to follow. In seconds.
const TURN = 45, FOOT = 1.5

/** How long a lift takes, in seconds, without the queue. */
export const riding = ({ line, minutes, kind }) => minutes ? minutes * 60 : Math.hypot(line[2] - line[0], line[3] - line[1]) / PACE[kind]

/** Where a place on the earth is on the map of resort.py: metres to the east and the south. */
export function place(lat, lon) {
  const all = 2 ** 13 * 256, metres = 13.459118249005403, x = (lon + 180) / 360 * all, y = (1 - Math.asinh(Math.tan(lat * Math.PI / 180)) / Math.PI) / 2 * all
  return { x: (x - 4235 * 256 - 220) * metres, z: (y - 2937 * 256 - 40) * metres }
}

export class Routes {
  constructor({ runs, lifts }, ways, height) {
    Object.assign(this, { runs, lifts, ways, height })
    const feet = lifts.map(({ line: [x, z] }) => [x, z]), tops = lifts.map(({ line: [, , x, z] }) => [x, z])
    this.feet = feet
    this.tops = tops
    // From the top of a lift and from the end of a slope you can slide or walk a little to what's close.
    this.offTop = tops.map(([x, z], i) => this.close(x, z, NEAR, { lift: i }))
    this.offEnd = ways.map((way, i) => { const { x, z } = way.at(way.long); return this.close(x, z, NEAR, { run: i }) })
  }

  /** Walking takes long, and uphill even longer. */
  walk(x, z, tx, tz) { return Math.hypot(tx - x, tz - z) / WALKING + Math.max(0, this.height(tx, tz) - this.height(x, z)) * CLIMB }

  close(x, z, far, not = {}) {
    const list = []
    this.ways.forEach((way, run) => {
      if (run === not.run) return
      const { s, far: d } = way.project(x, z)
      if (d > far || way.long - s < 25) return
      const spot = way.at(s)
      list.push({ run, s, far: d, time: this.walk(x, z, spot.x, spot.z) })
    })
    this.feet.forEach(([fx, fz], lift) => { const d = Math.hypot(fx - x, fz - z); if (lift !== not.lift && d < far) list.push({ lift, far: d, time: this.walk(x, z, fx, fz) }) })
    return list
  }

  /**
   * The quickest way. `from` is {x, z}; `goal` is {run} for the top of a slope or {x, z, near} for a place.
   * When you're already on a slope, `from` is {run, s}.
   * `hardest` is a colour and `closed` a set with 'run 3' or 'lift 4'. Gives null when there's no way.
   */
  find(from, goal, { hardest = 'black', closed = new Set() } = {}) {
    const top = LEVELS.indexOf(hardest)
    // Nobody has to go through a snowpark or a boardercross to get somewhere.
    const mayRun = (i) => (i === goal.run || !this.runs[i].kind?.match(/park|cross/)) && !closed.has(`run ${i}`) && LEVELS.indexOf(this.runs[i].color) <= top, mayLift = (i) => !closed.has(`lift ${i}`)
    const near = goal.near ?? 60
    // Where the place is along each slope.
    const beside = goal.run === undefined ? this.ways.map((way) => { const p = way.project(goal.x, goal.z); return p.far <= near ? p : null }) : []
    const nodes = new Map(), queue = []
    const push = (id, time, before, step, node) => {
      const old = nodes.get(id)
      if (old && old.time <= time) return
      nodes.set(id, { ...node, id, time, before, step, done: false })
      queue.push([time, id])
    }
    const enter = (list, time, before, how = [], turning = '') => {
      for (const one of list) {
        if (one.run !== undefined ? !mayRun(one.run) : !mayLift(one.lift)) continue
        const steps = one.far > 25 ? [...how, { kind: 'walk', metres: one.far, time: one.time }] : how
        if (one.run !== undefined) push(`run ${one.run} ${Math.round(one.s)}`, time + one.time * (one.far > 25 ? FOOT : 1) + (turning && this.runs[one.run].name !== turning ? TURN : 0), before, steps, { run: one.run, s: one.s })
        else push(`lift ${one.lift}`, time + one.time * (one.far > 25 ? FOOT : 1), before, steps, { lift: one.lift })
      }
    }
    if (goal.run === undefined && Math.hypot(from.x - goal.x, from.z - goal.z) <= near) return { steps: [], time: 0 }
    // Whoever is on a slope can always ski on, also when it's closed or too hard.
    if (from.run !== undefined) push(`run ${from.run} ${Math.round(from.s)}`, 0, null, [], { run: from.run, s: from.s })
    let begin = []
    if (from.run === undefined) for (const far of [from.near ?? 250, 750, 1500]) {
      begin = this.close(from.x, from.z, far).filter((one) => one.run !== undefined ? mayRun(one.run) : mayLift(one.lift))
      if (begin.length) break
    }
    enter(begin, 0, null)
    while (queue.length) {
      let best = 0
      for (let i = 1; i < queue.length; i++) if (queue[i][0] < queue[best][0]) best = i
      const [time, id] = queue[best]
      queue[best] = queue.at(-1)
      queue.pop()
      const node = nodes.get(id)
      if (node.done || node.time < time) continue
      node.done = true
      if (id === 'goal') return this.tell(nodes)
      if (node.lift !== undefined) {
        const i = node.lift, took = riding(this.lifts[i]) + (this.lifts[i].kind === 'carpet' ? 30 : WAIT), step = { kind: 'lift', lift: i, time: took }
        if (goal.lift === i) { push('goal', time, id, [], {}); continue }
        if (goal.run === undefined) { const far = Math.hypot(this.tops[i][0] - goal.x, this.tops[i][1] - goal.z); if (far <= near) push('goal', time + took + far, id, far > 25 ? [step, { kind: 'walk', metres: far, time: far / WALKING }] : [step], {}) }
        enter(this.offTop[i], time + took, id, [step])
        continue
      }
      const { run: i, s } = node, way = this.ways[i]
      if (goal.run === i && s < Math.max(60, way.long * 0.3)) { push('goal', time, id, [], {}); continue }
      const skied = (to) => ({ kind: 'run', run: i, from: s, to, time: (to - s) / SKIING })
      const place = beside[i]
      if (place && place.s >= s - 15) push('goal', time + Math.max(0, place.s - s) / SKIING + place.far / WALKING, id, [...(place.s > s ? [skied(place.s)] : []), ...(place.far > 25 ? [{ kind: 'walk', metres: place.far, time: place.far / WALKING }] : [])], {})
      for (const [at, run, on] of this.runs[i].to) if (at >= s && mayRun(run)) enter([{ run, s: on, far: 0, time: 0 }], time + (at - s) / SKIING, id, [skied(at)], this.runs[i].name || '-')
      for (const [at, lift] of this.runs[i].lifts) if (at >= s) enter([{ lift, far: 0, time: 0 }], time + (at - s) / SKIING, id, [skied(at)])
      enter(this.offEnd[i], time + (way.long - s) / SKIING, id, [skied(way.long)])
    }
    return null
  }

  /** The steps from the start to the goal, with pieces of the same slope joined. */
  tell(nodes) {
    const steps = []
    for (let node = nodes.get('goal'); node; node = nodes.get(node.before)) steps.unshift(...node.step)
    const joined = []
    for (const step of steps) {
      const last = joined.at(-1)
      if (step.kind === 'run' && step.to - step.from < 3) continue
      if (last?.kind === 'run' && step.kind === 'run' && last.run === step.run && Math.abs(last.to - step.from) < 30) { last.to = step.to; last.time += step.time } else joined.push({ ...step })
    }
    return { steps: joined, time: joined.reduce((sum, { time }) => sum + time, 0) }
  }

  /** The line on the map for a step: a list of [x, z]. */
  line({ run, lift, from, to }) {
    if (lift !== undefined) return [this.feet[lift], this.tops[lift]]
    const list = [], way = this.ways[run]
    for (let s = from; s < to; s += 12) { const { x, z } = way.at(s); list.push([x, z]) }
    const { x, z } = way.at(to)
    return [...list, [x, z]]
  }

  /**
   * Where someone is on a route: which step, how many metres are left of it, and how far away from the route they are.
   * `i` is the step they were at. Only that one and the next few count, because a route can pass the same place twice.
   */
  along(steps, x, z, i = 0) {
    let best = { i, left: 0, far: 1e9 }, least = 1e9
    for (let k = i; k < Math.min(steps.length, i + 4); k++) {
      const step = steps[k]
      if (step.kind === 'walk') continue
      const line = this.line(step)
      let far = 1e9, left = 0, after = 0
      for (let j = line.length - 1; j > 0; j--) {
        const [ax, az] = line[j - 1], [bx, bz] = line[j], long = Math.hypot(bx - ax, bz - az) || 1, t = Math.max(0, Math.min(1, ((x - ax) * (bx - ax) + (z - az) * (bz - az)) / long ** 2)), d = Math.hypot(ax + (bx - ax) * t - x, az + (bz - az) * t - z)
        if (d < far) { far = d; left = after + long * (1 - t) }
        after += long
      }
      // A later step has to be clearly closer, unless this one is as good as done.
      const cost = far + (k > i ? 20 : 0) - (k === i + 1 && best.i === i && best.left < 25 ? 30 : 0)
      if (cost < least) { least = cost; best = { i: k, left, far } }
    }
    return best
  }

  /** The easiest colour with which there is a way, or null. */
  easiest(from, goal, closed) { return LEVELS.find((hardest) => this.find(from, goal, { hardest, closed })) ?? null }
}
