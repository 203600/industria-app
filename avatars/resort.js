// Les Sybelles: the real heights, forests, slopes, lifts and chalets, and the snow around the player. The data comes from resort.py.
import * as THREE from 'three'
import picture from './heights.png'
import data from './resort.json'
import { EDGE, HALF, dice } from './slope.js'
import { Shapes, drawn } from './shapes.js'

export const { runs, lifts, chalets, labels, step: STEP } = data
export const COLORS = { green: '#12954a', blue: '#2563c9', red: '#d8232f', black: '#15171c' }
export const smooth = (a, b, x) => { const t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t) }
export const pairs = (line) => Array.from({ length: line.length / 2 }, (_, i) => [line[i * 2], line[i * 2 + 1]])

/** Heights in metres and where the forests are, one for every STEP metres. */
export let wide = 0, high = 0, heights, woods
export const load = () => heights ? Promise.resolve() : new Promise((done, failed) => {
  const image = new Image()
  image.onload = () => {
    wide = image.width; high = image.height
    const canvas = Object.assign(document.createElement('canvas'), { width: wide, height: high }), pen = canvas.getContext('2d', { willReadFrequently: true })
    pen.drawImage(image, 0, 0)
    const { data: d } = pen.getImageData(0, 0, wide, high)
    woods = new Uint8Array(wide * high)
    heights = new Float32Array(wide * high)
    for (let i = 0; i < heights.length; i++) { heights[i] = (d[i * 4] * 256 + d[i * 4 + 1]) / 2; woods[i] = d[i * 4 + 2] > 127 ? 1 : 0 }
    done()
  }
  image.onerror = failed
  image.src = picture
})

const spot = (v, n) => Math.max(1, Math.min(n - 3, v / STEP - 0.5))
const curve = (a, b, c, d, t) => b + 0.5 * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)))
/** How high the mountain is, in metres. */
export function height(x, z) {
  const u = spot(x, wide), v = spot(z, high), i = Math.floor(u), j = Math.floor(v), rows = []
  for (let k = -1; k < 3; k++) { const o = (j + k) * wide + i; rows.push(curve(heights[o - 1], heights[o], heights[o + 1], heights[o + 2], u - i)) }
  return curve(...rows, v - j)
}
const forest = (x, z) => woods[Math.round(spot(z, high)) * wide + Math.round(spot(x, wide))]

/** The way down: a point every GAP metres with its height, direction and bend. */
const GAP = 4
export class Way {
  constructor(run) {
    const points = pairs(run.line), at = []
    let rest = 0
    for (let i = 1; i < points.length; i++) {
      const [ax, az] = points[i - 1], [bx, bz] = points[i], long = Math.hypot(bx - ax, bz - az)
      for (; rest < long; rest += GAP) at.push([ax + (bx - ax) * rest / long, az + (bz - az) * rest / long])
      rest -= long
    }
    const soft = (values, wide) => values.map((_, i) => { let sum = 0, all = 0; for (let k = -wide * 2; k <= wide * 2; k++) { const w = Math.exp(-((k / wide) ** 2)), j = Math.max(0, Math.min(values.length - 1, i + k)); sum += values[j] * w; all += w } return sum / all })
    this.half = HALF[run.color]
    this.x = soft(at.map(([x]) => x), 4)
    this.z = soft(at.map(([, z]) => z), 4)
    // It never goes up: small bumps on the way are cut off.
    let low = Infinity
    this.y = soft(this.x.map((x, i) => low = Math.min(low - GAP * 0.015, height(x, this.z[i]))), 4)
    this.count = at.length
    this.long = (this.count - 1) * GAP
    this.turn = this.x.map((_, i) => { const a = Math.max(0, i - 1), b = Math.min(this.count - 1, i + 1); return Math.atan2(this.x[b] - this.x[a], this.z[b] - this.z[a]) })
    this.cells = new Map()
    this.x.forEach((x, i) => { const key = this.cell(x, this.z[i]); this.cells.has(key) ? this.cells.get(key).push(i) : this.cells.set(key, [i]) })
  }

  cell(x, z) { return Math.floor(x / 64) * 4096 + Math.floor(z / 64) }
  slope(s) { const i = Math.max(1, Math.min(this.count - 2, Math.round(s / GAP))); return (this.y[i - 1] - this.y[i + 1]) / (2 * GAP) }
  bend(s) { const i = Math.max(1, Math.min(this.count - 2, Math.round(s / GAP))), d = this.turn[i + 1] - this.turn[i - 1]; return Math.atan2(Math.sin(d), Math.cos(d)) / (2 * GAP) }

  /** The place `s` metres down and `side` metres to the right of the middle, seen by the skier. */
  at(s, side = 0) {
    const u = Math.max(0, Math.min(this.count - 1.001, s / GAP)), i = Math.floor(u), t = u - i, d = this.turn[i + 1] - this.turn[i], turn = this.turn[i] + Math.atan2(Math.sin(d), Math.cos(d)) * t
    const over = s - Math.max(0, Math.min(this.long, s)), mix = (list) => list[i] + (list[i + 1] - list[i]) * t
    return { x: mix(this.x) - Math.cos(turn) * side + Math.sin(turn) * over, z: mix(this.z) + Math.sin(turn) * side + Math.cos(turn) * over, y: mix(this.y), turn }
  }

  /** What's close to the square of 64 metres at i, j. */
  around(i, j) { const all = []; for (let a = -1; a < 2; a++) for (let b = -1; b < 2; b++) all.push(...this.cells.get((i + a) * 4096 + j + b) ?? []); return all }

  /** The height of the snow, how far from the middle of the slope, and how far down. */
  snow(x, z, near) {
    let best = 1e9, side = 99, along = 0, sum = 0, all = 0
    for (const i of near) {
      const dx = x - this.x[i], dz = z - this.z[i], d = dx * dx + dz * dz
      if (d > 3600) continue
      const s = Math.sin(this.turn[i]), c = Math.cos(this.turn[i]), on = dx * s + dz * c, w = 1 / (d + 9) ** 2
      sum += w * (this.y[i] - this.slope(i * GAP) * Math.max(-8, Math.min(8, on))); all += w
      if (d < best) { best = d; side = dz * s - dx * c; along = i * GAP + on }
    }
    const off = Math.min(Math.sqrt(best), Math.abs(side) + (best > 64 ? 1 : 0)), rough = smooth(this.half, this.half + 9, off)
    const y = height(x, z) + rough * 0.55 * (Math.sin(x * 0.31) * Math.cos(z * 0.27) + Math.sin(x * 0.13 + z * 0.17))
    return { y: all ? y + (sum / all - y) * (1 - smooth(this.half + 1, this.half + 24, Math.sqrt(best))) : y, side: best > 900 ? Math.sign(side) * 99 : side, along }
  }
}

const TILE = 64, CELLS = 16, SIZE = TILE / CELLS, N = CELLS + 1, FAR = 4

/** Snow with small shadows, so you can see how fast you go. */
const powder = () => {
  const map = drawn(256, 256, (pen, w, h) => {
    const random = dice(4)
    pen.fillStyle = '#fff'; pen.fillRect(0, 0, w, h)
    for (let i = 0; i < 420; i++) {
      const x = random() * w, y = random() * h, r = 1.5 + random() * 7
      pen.fillStyle = `rgba(96,130,196,${0.07 + random() * 0.15})`
      for (const dx of [-w, 0, w]) for (const dy of [-h, 0, h]) { pen.beginPath(); pen.ellipse(x + dx, y + dy, r, r * 0.45, random() * 3, 0, 7); pen.fill() }
    }
  })
  map.wrapS = map.wrapT = THREE.RepeatWrapping
  return map
}

function tree() {
  const one = new Shapes()
  one.rod(0.16, 1.4, '#5b4632', [0, 0.6, 0], [0, 0, 0], 5)
  for (const [y, r, h] of [[1.9, 1.5, 2.6], [3.3, 1.15, 2.3], [4.6, 0.75, 2]]) {
    one.add(new THREE.ConeGeometry(r, h, 7), '#2d5140', [0, y, 0])
    one.add(new THREE.ConeGeometry(r * 0.72, h * 0.62, 7), '#f4f8ff', [0, y + h * 0.22, 0], [0, 0.4, 0])
  }
  return one.geometry()
}

/** Everything on the mountain for one slope. */
export class Mountain {
  constructor(scene, night) {
    this.scene = scene
    this.night = night
    this.tiles = new Map()
    this.solid = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.85 })
    this.tree = tree()
    this.half = { value: 12 }
    this.hole = { value: new THREE.Vector4() }
    this.snowy = new THREE.MeshStandardMaterial({ map: powder(), roughness: 0.92, color: night ? '#dfe8ff' : '#ffffff' })
    this.snowy.onBeforeCompile = (shader) => {
      shader.uniforms.half0 = this.half
      shader.vertexShader = shader.vertexShader.replace('#include <common>', '#include <common>\nattribute vec2 lane; varying vec2 vLane;').replace('#include <begin_vertex>', '#include <begin_vertex>\nvLane = lane;')
      // The groomed slope: smooth, with the ridges and the lanes of the snow groomer.
      shader.fragmentShader = shader.fragmentShader.replace('#include <common>', '#include <common>\nuniform float half0; varying vec2 vLane;').replace('#include <map_fragment>', `
        vec3 soft = texture2D(map, vMapUv).rgb;
        float on = 1.0 - smoothstep(half0 - 0.5, half0 + 0.5, abs(vLane.x)), fine = 1.0 - smoothstep(0.15, 0.9, fwidth(vLane.x) * 11.0);
        float ridge = (0.5 + 0.5 * sin(vLane.x * 11.0)) * 0.13 * fine + 0.09 * smoothstep(0.93, 1.0, abs(fract(vLane.x / 4.4) * 2.0 - 1.0));
        diffuseColor.rgb *= mix(soft * vec3(0.95, 0.965, 1.0), mix(vec3(1.0), soft, 0.4) - ridge * vec3(1.0, 0.8, 0.45), on);`)
    }
    this.far()
    this.village()
    this.cables()
  }

  /** The whole ski area around the player, with a hole where the finer snow is. */
  far() {
    const every = 3, w = Math.floor((wide - 1) / every), h = Math.floor((high - 1) / every), ground = new THREE.PlaneGeometry(1, 1, w, h), at = ground.attributes.position, uv = ground.attributes.uv
    for (let j = 0; j <= h; j++) for (let i = 0; i <= w; i++) {
      const k = j * (w + 1) + i, x = (i * every + 0.5) * STEP, z = (j * every + 0.5) * STEP
      at.setXYZ(k, x, heights[j * every * wide + i * every] - 2, z)
      uv.setXY(k, (i * every + 0.5) / wide, 1 - (j * every + 0.5) / high)
    }
    ground.computeVertexNormals()
    const canvas = Object.assign(document.createElement('canvas'), { width: wide, height: high }), pen = canvas.getContext('2d'), image = pen.createImageData(wide, high)
    for (let k = 0; k < heights.length; k++) {
      const i = k % wide, steep = i && i < wide - 1 && k >= wide && k < heights.length - wide ? Math.hypot(heights[k + 1] - heights[k - 1], heights[k + wide] - heights[k - wide]) / (2 * STEP) : 0
      // Dark forests, and rocks where it's too steep for snow.
      const rock = smooth(0.85, 1.25, steep), c = woods[k] ? [122, 146, 150] : [252 - rock * 120, 253 - rock * 116, 255 - rock * 104]
      image.data.set([...c, 255], k * 4)
    }
    pen.putImageData(image, 0, 0)
    const map = new THREE.CanvasTexture(canvas), material = new THREE.MeshStandardMaterial({ map, roughness: 1 })
    map.colorSpace = THREE.SRGBColorSpace
    material.onBeforeCompile = (shader) => {
      shader.uniforms.hole = this.hole
      shader.vertexShader = shader.vertexShader.replace('#include <common>', '#include <common>\nvarying vec2 vPlace;').replace('#include <begin_vertex>', '#include <begin_vertex>\nvPlace = position.xz;')
      shader.fragmentShader = shader.fragmentShader.replace('#include <common>', '#include <common>\nvarying vec2 vPlace; uniform vec4 hole;').replace('#include <map_fragment>', 'if (vPlace.x > hole.x && vPlace.x < hole.z && vPlace.y > hole.y && vPlace.y < hole.w) discard;\n#include <map_fragment>')
    }
    const mesh = new THREE.Mesh(ground, material)
    mesh.frustumCulled = false
    this.scene.add(mesh)
  }

  /** The real chalets: walls in wood and stone, with snow on the roofs. */
  village() {
    const walls = new THREE.InstancedMesh(new THREE.BoxGeometry(1, 1, 1).translate(0, 0.5, 0), new THREE.MeshStandardMaterial({ roughness: 0.9 }), chalets.length)
    const shape = new THREE.Shape([[-0.6, 0], [0.6, 0], [0, 0.5]].map((p) => new THREE.Vector2(...p))), roof = new THREE.InstancedMesh(new THREE.ExtrudeGeometry(shape, { depth: 1.16, bevelEnabled: false }).translate(0, 0, -0.58), new THREE.MeshStandardMaterial({ color: '#f5f8ff', roughness: 0.9 }), chalets.length)
    const m = new THREE.Matrix4(), q = new THREE.Quaternion(), up = new THREE.Vector3(0, 1, 0), woodsy = ['#8a5a3a', '#9c6b45', '#77492f', '#b98d62', '#a39a8c']
    chalets.forEach(([x, z, a, b, turn], i) => {
      // The roof runs along the long side.
      const long = Math.max(a, b), short = Math.min(a, b), tall = Math.min(14, 5 + short * 0.35), y = height(x, z)
      q.setFromAxisAngle(up, -turn + (a > b ? Math.PI / 2 : 0))
      walls.setMatrixAt(i, m.compose(new THREE.Vector3(x, y - 3, z), q, new THREE.Vector3(short, tall + 3, long)))
      walls.setColorAt(i, new THREE.Color(woodsy[i % 5]))
      roof.setMatrixAt(i, m.compose(new THREE.Vector3(x, y + tall, z), q, new THREE.Vector3(short, Math.min(short, 12) * 0.75, long)))
    })
    for (const mesh of [walls, roof]) { mesh.frustumCulled = false; this.scene.add(mesh) }
  }

  /** All the lifts: pylons and cables. The chairs move on the lifts near the slope. */
  cables() {
    const pylon = new Shapes().rod(0.28, 11, '#8d95a3', [0, 4.5, 0], [0, 0, 0], 8).box(5, 0.25, 0.35, '#8d95a3', [0, 9.8, 0])
    const chair = new Shapes().rod(0.035, 2.6, '#5b6270', [0, -1.3, 0], [0, 0, 0], 5).box(1.9, 0.09, 0.5, '#23262f', [0, -2.6, 0]).box(1.9, 0.6, 0.07, '#23262f', [0, -2.3, -0.25])
    const drag = new Shapes().rod(0.03, 4.2, '#5b6270', [0, -2.1, 0], [0.35, 0, 0], 5).rod(0.2, 0.05, '#c62a3f', [0, -4.1, 0.72], [0, 0, 0], 10)
    this.riders = { chair: chair.geometry(), drag: drag.geometry() }
    const places = [], lines = []
    this.ropes = lifts.map(({ line: [ax, az, bx, bz], kind }) => {
      const long = Math.hypot(bx - ax, bz - az), n = Math.max(2, Math.round(long / 85)), turn = Math.atan2(bx - ax, bz - az), top = []
      for (let i = 0; i <= n; i++) {
        const x = ax + (bx - ax) * i / n, z = az + (bz - az) * i / n, y = height(x, z)
        top.push([x, y + (kind === 'chair' ? 9.8 : 6), z])
        places.push([x, y - (kind === 'chair' ? 0 : 3.8), z, turn])
      }
      for (let i = 0; i < n; i++) for (const s of [-1, 1]) for (const [x, y, z] of [top[i], top[i + 1]]) lines.push(x - Math.cos(turn) * s * 2.4, y, z + Math.sin(turn) * s * 2.4)
      return { kind, top, long, turn, n }
    })
    const poles = new THREE.InstancedMesh(pylon.geometry(), this.solid, places.length), m = new THREE.Matrix4(), q = new THREE.Quaternion()
    places.forEach(([x, y, z, turn], i) => poles.setMatrixAt(i, m.compose(new THREE.Vector3(x, y, z), q.setFromAxisAngle(new THREE.Vector3(0, 1, 0), turn), new THREE.Vector3(1, 1, 1))))
    poles.frustumCulled = false
    const cable = new THREE.LineSegments(new THREE.BufferGeometry().setAttribute('position', new THREE.Float32BufferAttribute(lines, 3)), new THREE.LineBasicMaterial({ color: '#3f4654' }))
    cable.frustumCulled = false
    this.scene.add(poles, cable)
  }

  /** Gets the mountain ready for a way down. */
  open(way, color) {
    for (const key of [...this.tiles.keys()]) this.drop(key)
    if (this.own) { this.scene.remove(this.own); this.own.traverse((o) => { o.geometry?.dispose(); if (o.isInstancedMesh) o.dispose() }) }
    this.way = way
    this.half.value = way.half
    this.own = new THREE.Group()
    this.scene.add(this.own)
    // Poles in the colour of the slope along both sides. The ones on the right have an orange top.
    const pole = new THREE.CylinderGeometry(0.07, 0.07, 2.2, 6).translate(0, 1.1, 0), cap = new THREE.CylinderGeometry(0.085, 0.085, 0.5, 6).translate(0, 2, 0), n = Math.floor(way.long / 22)
    const poles = new THREE.InstancedMesh(pole, new THREE.MeshStandardMaterial({ color: COLORS[color] }), n * 2), caps = new THREE.InstancedMesh(cap, new THREE.MeshStandardMaterial({ color: '#f28a1c' }), n), m = new THREE.Matrix4()
    for (let i = 0; i < n; i++) for (const s of [-1, 1]) {
      const at = way.at(i * 22 + 8, s * (way.half + 0.4))
      m.makeTranslation(at.x, this.ground(at.x, at.z, true), at.z)
      poles.setMatrixAt(i * 2 + (s > 0 ? 1 : 0), m)
      if (s > 0) caps.setMatrixAt(i, m)
    }
    // The other lifts are too far away to see the chairs.
    const close = this.ropes.filter(({ top }) => top.some(([x, , z]) => way.x.some((wx, i) => i % 12 === 0 && Math.hypot(wx - x, way.z[i] - z) < 260)))
    this.moving = close.map((rope) => {
      const gap = rope.kind === 'chair' ? 24 : 16, count = Math.floor(rope.long / gap) * 2, mesh = new THREE.InstancedMesh(this.riders[rope.kind].clone(), this.solid, count)
      mesh.frustumCulled = false
      this.own.add(mesh)
      return { ...rope, gap, count, mesh }
    })
    for (const mesh of [poles, caps]) mesh.frustumCulled = false
    this.own.add(poles, caps)
  }

  /** The chairs go up on the right and come down on the left. */
  live(clock, x, z) {
    const m = new THREE.Matrix4(), q = new THREE.Quaternion(), up = new THREE.Vector3(0, 1, 0), one = new THREE.Vector3(1, 1, 1)
    for (const { mesh, count, gap, long, turn, top, n } of this.moving) {
      const half = count / 2
      for (let i = 0; i < count; i++) {
        const back = i >= half, d = ((i % half) * gap + clock * 4) % long, u = (back ? long - d : d) / long * n, k = Math.min(n - 1, Math.floor(u)), t = u - k, [ax, ay, az] = top[k], [bx, by, bz] = top[k + 1], s = back ? 2.4 : -2.4
        mesh.setMatrixAt(i, m.compose(new THREE.Vector3(ax + (bx - ax) * t + Math.cos(turn) * s, ay + (by - ay) * t, az + (bz - az) * t - Math.sin(turn) * s), q.setFromAxisAngle(up, back ? turn + Math.PI : turn), one))
      }
      mesh.instanceMatrix.needsUpdate = true
    }
  }

  drop(key) {
    const tile = this.tiles.get(key)
    this.tiles.delete(key)
    if (!tile.mesh) return
    this.scene.remove(tile.mesh)
    tile.mesh.geometry.dispose()
    tile.trees?.dispose()
  }

  /** The heights of one square, one step wider than the square for the light at the edges. */
  tile(i, j) {
    const key = i * 4096 + j
    let tile = this.tiles.get(key)
    if (!tile) {
      const near = this.way.around(i, j), W = N + 2, y = new Float32Array(W * W), lane = new Float32Array(N * N * 2)
      for (let b = 0; b < W; b++) for (let a = 0; a < W; a++) {
        const snow = this.way.snow(i * TILE + (a - 1) * SIZE, j * TILE + (b - 1) * SIZE, near)
        y[b * W + a] = snow.y
        if (a && b && a <= N && b <= N) { const k = (b - 1) * N + a - 1; lane[k * 2] = snow.side; lane[k * 2 + 1] = snow.along }
      }
      this.tiles.set(key, tile = { i, j, y, lane, W })
    }
    return tile
  }

  /** The height of the snow as it's drawn, so that nothing sinks into it. */
  ground(x, z, once = false) {
    const i = Math.floor(x / TILE), j = Math.floor(z / TILE)
    if (once && !this.tiles.has(i * 4096 + j)) return this.way.snow(x, z, this.way.around(i, j)).y
    const { y, W } = this.tile(i, j), u = (x - i * TILE) / SIZE, v = (z - j * TILE) / SIZE, a = Math.min(CELLS - 1, Math.floor(u)), b = Math.min(CELLS - 1, Math.floor(v)), s = u - a, t = v - b, k = (b + 1) * W + a + 1
    const [p, q, r, o] = [y[k], y[k + 1], y[k + W], y[k + W + 1]]
    return s + t < 1 ? p + (q - p) * s + (r - p) * t : o + (r - o) * (1 - s) + (q - o) * (1 - t)
  }

  build(tile) {
    const { i, j, y, lane, W } = tile, at = new Float32Array(N * N * 3), normal = new Float32Array(N * N * 3), uv = new Float32Array(N * N * 2), index = []
    for (let b = 0; b < N; b++) for (let a = 0; a < N; a++) {
      const k = b * N + a, o = (b + 1) * W + a + 1, nx = y[o - 1] - y[o + 1], nz = y[o - W] - y[o + W], long = Math.hypot(nx, 2 * SIZE, nz)
      at.set([a * SIZE, y[o], b * SIZE], k * 3)
      normal.set([nx / long, 2 * SIZE / long, nz / long], k * 3)
      uv.set([a / 4, b / 4], k * 2)
      if (a < CELLS && b < CELLS) index.push(k, k + N, k + 1, k + 1, k + N, k + N + 1)
    }
    const shape = new THREE.BufferGeometry()
    for (const [name, list, n] of [['position', at, 3], ['normal', normal, 3], ['uv', uv, 2], ['lane', lane, 2]]) shape.setAttribute(name, new THREE.BufferAttribute(list, n))
    shape.setIndex(index)
    tile.mesh = new THREE.Mesh(shape, this.snowy)
    tile.mesh.position.set(i * TILE, 0, j * TILE)
    // Trees, but never on the slope or where someone can ski.
    const random = dice(i * 7919 + j), found = []
    for (let k = 0; k < 26; k++) {
      const x = random() * TILE, z = random() * TILE, size = 0.8 + random() * 0.9, wx = i * TILE + x, wz = j * TILE + z, ground = this.ground(wx, wz)
      const a = Math.round(x / SIZE), b = Math.round(z / SIZE)
      if (Math.abs(lane[(b * N + a) * 2]) < this.way.half + EDGE + 3.5) continue
      if (forest(wx, wz) || (ground < 1950 && random() < 0.11)) found.push([x, ground, z, size, random() * 6])
    }
    if (found.length) {
      tile.trees = new THREE.InstancedMesh(this.tree, this.solid, found.length)
      const m = new THREE.Matrix4(), q = new THREE.Quaternion(), up = new THREE.Vector3(0, 1, 0)
      found.forEach(([x, h, z, size, turn], k) => tile.trees.setMatrixAt(k, m.compose(new THREE.Vector3(x, h - 0.2, z), q.setFromAxisAngle(up, turn), new THREE.Vector3(size, size * 1.15, size))))
      tile.mesh.add(tile.trees)
    }
    this.scene.add(tile.mesh)
  }

  /** Makes the snow around a place. Mostly one square at a time, so the game stays smooth. */
  follow(x, z, all = false) {
    const ci = Math.floor(x / TILE), cj = Math.floor(z / TILE), todo = []
    for (let i = ci - FAR; i <= ci + FAR; i++) for (let j = cj - FAR; j <= cj + FAR; j++) { const tile = this.tiles.get(i * 4096 + j); if (!tile?.mesh) todo.push([Math.max(Math.abs(i - ci), Math.abs(j - cj)), i, j]) }
    todo.sort((a, b) => a[0] - b[0])
    for (const [, i, j] of all ? todo : todo.slice(0, 2)) this.build(this.tile(i, j))
    for (const [key, { i, j }] of this.tiles) if (Math.max(Math.abs(i - ci), Math.abs(j - cj)) > FAR + 1) this.drop(key)
    // The far mountain starts where the last full ring of squares ends.
    const ring = (todo.length > 2 && !all ? todo[2][0] : FAR + 1) - 1
    this.hole.value.set((ci - ring) * TILE + 5, (cj - ring) * TILE + 5, (ci + ring + 1) * TILE - 5, (cj + ring + 1) * TILE - 5)
  }
}
