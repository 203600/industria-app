// Les Sybelles: the real heights, forests, slopes, lifts and chalets, and the snow around the player. The data comes from resort.py.
import * as THREE from 'three'
import picture from './heights.png'
import data from './resort.json'
import { Bumps, WIDE } from './park.js'
import { EDGE, GAP, HALF, Way, dice } from './slope.js'
import { Shapes, drawn } from './shapes.js'

export const { runs, lifts, chalets, labels, hotel, step: STEP } = data
export const COLORS = { green: '#12954a', blue: '#2563c9', red: '#d8232f', black: '#15171c', link: '#6b7487' }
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

/** All the ways together. */
class Net {
  constructor() {
    this.ways = runs.map((run) => new Way(pairs(run.line), WIDE[run.kind] ?? HALF[run.color], height))
    // The snowpark, the boardercross and the moguls have their own shapes in the snow.
    this.bumps = new Map(runs.flatMap(({ kind }, i) => kind ? [[i, new Bumps(this.ways[i], kind)]] : []))
    this.cells = new Map()
    this.ways.forEach((way, w) => way.x.forEach((x, i) => { const key = Math.floor(x / 64) * 4096 + Math.floor(way.z[i] / 64); this.cells.has(key) ? this.cells.get(key).push([w, i]) : this.cells.set(key, [[w, i]]) }))
  }

  /** What's close to the square of 64 metres at i, j. */
  around(i, j) { const all = []; for (let a = -1; a < 2; a++) for (let b = -1; b < 2; b++) all.push(...this.cells.get((i + a) * 4096 + j + b) ?? []); return all }

  /** How much higher the snow is on a jump or a bump. `near` only has the ways with those. */
  bump(x, z, near) {
    let least = 1e9, on = null, at = 0
    for (const [w, i] of near) { const way = this.ways[w], d = (x - way.x[i]) ** 2 + (z - way.z[i]) ** 2; if (d < least) { least = d; on = w; at = i } }
    if (least > 900) return 0
    const way = this.ways[on], s = Math.sin(way.turn[at]), c = Math.cos(way.turn[at]), dx = x - way.x[at], dz = z - way.z[at]
    return this.bumps.get(on).high(at * GAP + dx * s + dz * c, dz * s - dx * c)
  }

  /** The height of the snow, on which way it is, how far from the middle of it, and how many metres inside its edge. */
  snow(x, z, near) {
    let inside = -1e3, side = 99, on = -1, sum = 0, all = 0
    for (const [w, i] of near) {
      const way = this.ways[w], dx = x - way.x[i], dz = z - way.z[i], d = dx * dx + dz * dz
      if (d > 3600) continue
      const s = Math.sin(way.turn[i]), c = Math.cos(way.turn[i]), along = dx * s + dz * c, across = dz * s - dx * c, weight = 1 / (d + 9) ** 2
      sum += weight * (way.y[i] - way.slope(i * GAP) * Math.max(-8, Math.min(8, along))); all += weight
      const room = way.half - (Math.abs(along) <= GAP ? Math.abs(across) : Math.sqrt(d))
      if (room > inside) { inside = room; side = across; on = w }
    }
    const out = Math.max(0, -inside), rough = smooth(0, 9, out)
    const y = height(x, z) + rough * 0.55 * (Math.sin(x * 0.31) * Math.cos(z * 0.27) + Math.sin(x * 0.13 + z * 0.17))
    return { y: all ? y + (sum / all - y) * (1 - smooth(1, 24, out)) : y, inside, side, on }
  }
}

/** Metres between two chairs. */
export const GAPS = { chair: 24, drag: 16, cabin: 60 }
// Where there are jumps and bumps, every cell of the snow is divided into FINE by FINE smaller ones.
const TILE = 64, CELLS = 16, SIZE = TILE / CELLS, N = CELLS + 1, FAR = 4, FINE = 5, SEEN = 2.4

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

/** The whole mountain. The snow, trees and poles are only made around the player. */
export class Mountain {
  constructor(scene, night) {
    this.scene = scene
    this.night = night
    this.tiles = new Map()
    this.solid = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.85 })
    this.tree = tree()
    this.pole = new THREE.CylinderGeometry(0.07, 0.07, 1, 6).translate(0, 0.5, 0)
    this.paint = new THREE.MeshStandardMaterial({ roughness: 0.7 })
    this.net = new Net()
    this.hole = { value: new THREE.Vector4() }
    this.snowy = new THREE.MeshStandardMaterial({ map: powder(), roughness: 0.92, color: night ? '#dfe8ff' : '#ffffff' })
    this.snowy.onBeforeCompile = (shader) => {
      shader.vertexShader = shader.vertexShader.replace('#include <common>', '#include <common>\nattribute vec2 lane; varying vec2 vLane;').replace('#include <begin_vertex>', '#include <begin_vertex>\nvLane = lane;')
      // The groomed slope: smooth, with the ridges and the lanes of the snow groomer.
      shader.fragmentShader = shader.fragmentShader.replace('#include <common>', '#include <common>\nvarying vec2 vLane;').replace('#include <map_fragment>', `
        vec3 soft = texture2D(map, vMapUv).rgb;
        float on = smoothstep(-0.5, 0.5, vLane.y), fine = 1.0 - smoothstep(0.15, 0.9, fwidth(vLane.x) * 11.0);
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
    // From far away you see the slopes as white lanes through the forest.
    pen.strokeStyle = '#fcfdff'; pen.lineWidth = 1.3; pen.lineJoin = 'round'
    for (const { line } of runs) { pen.beginPath(); for (const [x, z] of pairs(line)) pen.lineTo(x / STEP, z / STEP); pen.stroke() }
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

  /** Walls with a row of windows on every floor. */
  facade() {
    const material = new THREE.MeshStandardMaterial({ roughness: 0.9 }), glass = this.night ? 'vec3(1.0, 0.72, 0.32)' : 'vec3(0.13, 0.2, 0.32)'
    material.onBeforeCompile = (shader) => {
      shader.vertexShader = shader.vertexShader.replace('#include <common>', '#include <common>\nvarying vec3 vWall;').replace('#include <begin_vertex>', `#include <begin_vertex>
        vec3 size = vec3(length(instanceMatrix[0].xyz), length(instanceMatrix[1].xyz), length(instanceMatrix[2].xyz));
        vWall = vec3(abs(normal.x) > 0.5 ? position.z * size.z : position.x * size.x, position.y * size.y - 3.0, size.y - 3.0);`)
      shader.fragmentShader = shader.fragmentShader.replace('#include <common>', '#include <common>\nvarying vec3 vWall;').replace('#include <color_fragment>', `#include <color_fragment>
        vec2 pane = abs(vec2(fract(vWall.x / 3.4) - 0.5, fract(vWall.y / 2.9) - 0.52)) * vec2(3.4, 2.9);
        bool there = vWall.y > 0.0 && vWall.y < vWall.z;
        if (there && pane.x < 0.85 && pane.y < 0.75) diffuseColor.rgb = pane.x < 0.7 && pane.y < 0.6 && pane.x > 0.05 ? ${glass} : vec3(0.93);`).replace('#include <emissivemap_fragment>', `#include <emissivemap_fragment>
        ${this.night ? 'if (there && pane.x < 0.7 && pane.y < 0.6 && pane.x > 0.05) totalEmissiveRadiance += vec3(0.8, 0.5, 0.18);' : ''}`)
    }
    return material
  }

  /** The real buildings, as big and in the direction as on the map. How they look is made up: walls in wood and stone, and snow on the roofs. */
  village() {
    const walls = new THREE.InstancedMesh(new THREE.BoxGeometry(1, 1, 1).translate(0, 0.5, 0), this.facade(), chalets.length)
    const shape = new THREE.Shape([[-0.6, 0], [0.6, 0], [0, 0.5]].map((p) => new THREE.Vector2(...p))), roof = new THREE.InstancedMesh(new THREE.ExtrudeGeometry(shape, { depth: 1.16, bevelEnabled: false }).translate(0, 0, -0.58), new THREE.MeshStandardMaterial({ color: '#f5f8ff', roughness: 0.9 }), chalets.length)
    const m = new THREE.Matrix4(), q = new THREE.Quaternion(), up = new THREE.Vector3(0, 1, 0), woodsy = ['#8a5a3a', '#9c6b45', '#77492f', '#b98d62', '#a39a8c']
    chalets.forEach(([x, z, a, b, turn], i) => {
      // The roof runs along the long side.
      const long = Math.max(a, b), short = Math.min(a, b), tall = Math.min(14, 5 + short * 0.35), y = height(x, z)
      q.setFromAxisAngle(up, -turn + (a > b ? Math.PI / 2 : 0))
      walls.setMatrixAt(i, m.compose(new THREE.Vector3(x, y - 3, z), q, new THREE.Vector3(short, tall + 3, long)))
      walls.setColorAt(i, new THREE.Color(woodsy[Math.hypot(x - hotel[0], z - hotel[1]) < 40 ? i % 2 : i % 5]))
      roof.setMatrixAt(i, m.compose(new THREE.Vector3(x, y + tall, z), q, new THREE.Vector3(short, Math.min(short, 12) * 0.75, long)))
    })
    for (const mesh of [walls, roof]) { mesh.frustumCulled = false; this.scene.add(mesh) }
  }

  /** All the lifts, with the pylons where they really are. The chairs only move on the lifts close by. */
  cables() {
    const pylon = new Shapes().rod(0.28, 11, '#8d95a3', [0, 4.5, 0], [0, 0, 0], 8).box(5, 0.25, 0.35, '#8d95a3', [0, 9.8, 0])
    const chair = new Shapes().rod(0.035, 2.6, '#5b6270', [0, -1.3, 0], [0, 0, 0], 5).box(1.9, 0.09, 0.5, '#23262f', [0, -2.6, 0]).box(1.9, 0.6, 0.07, '#23262f', [0, -2.3, -0.25])
    const drag = new Shapes().rod(0.03, 4.2, '#5b6270', [0, -2.1, 0], [0.35, 0, 0], 5).rod(0.2, 0.05, '#23262f', [0, -4.1, 0.72], [0, 0, 0], 10)
    const cabin = new Shapes().rod(0.05, 1, '#5b6270', [0, -0.5, 0], [0, 0, 0], 5).box(1.9, 2, 1.9, '#c9ced8', [0, -2, 0]).box(1.94, 0.9, 1.94, '#33405c', [0, -1.75, 0])
    this.riders = { chair: chair.geometry(), drag: drag.geometry(), cabin: cabin.geometry() }
    const places = [], lines = [], belts = []
    this.ropes = lifts.map(({ line: [ax, az, bx, bz], kind, pylons }) => {
      const long = Math.hypot(bx - ax, bz - az), turn = Math.atan2(bx - ax, bz - az), at = (d) => [ax + (bx - ax) * d / long, az + (bz - az) * d / long]
      if (kind === 'carpet') {
        for (let d = 2; d < long; d += 4) { const [x, z] = at(d), y = height(x, z), [ux, uz] = at(d + 2); belts.push([x, y, z, turn, Math.atan2(height(ux, uz) - y, 2)]) }
        return { kind, long, turn, top: [[ax, height(ax, az), az, 0], [bx, height(bx, bz), bz, long]] }
      }
      const up = kind === 'drag' ? 6 : 9.8, posts = [0, ...pylons.filter((d) => d > 12 && d < long - 12), long], top = []
      for (const d of posts) {
        const [x, z] = at(d), y = height(x, z)
        top.push([x, y + up, z, d])
        places.push([x, y - (9.8 - up), z, turn])
      }
      for (let i = 1; i < top.length; i++) for (const s of [-1, 1]) for (const [x, y, z] of [top[i - 1], top[i]]) lines.push(x - Math.cos(turn) * s * 2.4, y, z + Math.sin(turn) * s * 2.4)
      return { kind, top, long, turn }
    })
    const m = new THREE.Matrix4(), q = new THREE.Quaternion(), one = new THREE.Vector3(1, 1, 1)
    const poles = new THREE.InstancedMesh(pylon.geometry(), this.solid, places.length), carpets = new THREE.InstancedMesh(new THREE.BoxGeometry(1.1, 0.3, 4.2), new THREE.MeshStandardMaterial({ color: '#2c313c', roughness: 0.9 }), belts.length)
    places.forEach(([x, y, z, turn], i) => poles.setMatrixAt(i, m.compose(new THREE.Vector3(x, y, z), q.setFromAxisAngle(new THREE.Vector3(0, 1, 0), turn), one)))
    belts.forEach(([x, y, z, turn, tilt], i) => carpets.setMatrixAt(i, m.compose(new THREE.Vector3(x, y + 0.1, z), q.setFromEuler(new THREE.Euler(-tilt, turn, 0, 'YXZ')), one)))
    const cable = new THREE.LineSegments(new THREE.BufferGeometry().setAttribute('position', new THREE.Float32BufferAttribute(lines, 3)), new THREE.LineBasicMaterial({ color: '#3f4654' }))
    for (const mesh of [poles, carpets, cable]) { mesh.frustumCulled = false; this.scene.add(mesh) }
    this.gone = 0
  }

  /** The place `d` metres up a lift. */
  up({ top, turn }, d, side = -2.4) {
    let k = 1
    while (k < top.length - 1 && top[k][3] < d) k++
    const [ax, ay, az, a] = top[k - 1], [bx, by, bz, b] = top[k], t = (d - a) / (b - a)
    // The cable hangs a little between two pylons.
    return new THREE.Vector3(ax + (bx - ax) * t + Math.cos(turn) * side, ay + (by - ay) * t - Math.min(3, (b - a) * 0.015) * 4 * t * (1 - t), az + (bz - az) * t - Math.sin(turn) * side)
  }

  /** The chairs go up on the right and come down on the left. `gone` is how many metres the lifts moved. */
  live(gone, x, z) {
    this.gone += gone
    if (!this.seenAt || Math.hypot(this.seenAt[0] - x, this.seenAt[1] - z) > 90) {
      this.seenAt = [x, z]
      for (const rope of this.ropes) {
        if (rope.kind === 'carpet') continue
        const [ax, , az] = rope.top[0], [bx, , bz] = rope.top.at(-1), t = Math.max(0, Math.min(1, ((x - ax) * (bx - ax) + (z - az) * (bz - az)) / rope.long ** 2)), close = Math.hypot(ax + (bx - ax) * t - x, az + (bz - az) * t - z) < 420
        if (close && !rope.mesh) {
          rope.count = Math.max(2, Math.floor(rope.long / GAPS[rope.kind]) * 2)
          rope.mesh = new THREE.InstancedMesh(this.riders[rope.kind], this.solid, rope.count)
          rope.mesh.frustumCulled = false
          this.scene.add(rope.mesh)
        } else if (!close && rope.mesh) { this.scene.remove(rope.mesh); rope.mesh.dispose(); rope.mesh = null }
      }
    }
    const m = new THREE.Matrix4(), q = new THREE.Quaternion(), up = new THREE.Vector3(0, 1, 0), one = new THREE.Vector3(1, 1, 1)
    for (const rope of this.ropes) {
      if (!rope.mesh) continue
      const { mesh, count, kind, long, turn } = rope, half = count / 2
      for (let i = 0; i < count; i++) {
        const back = i >= half, d = ((i % half) * GAPS[kind] + this.gone) % (half * GAPS[kind])
        mesh.setMatrixAt(i, m.compose(this.up(rope, back ? long - d : d, back ? 2.4 : -2.4), q.setFromAxisAngle(up, back ? turn + Math.PI : turn), one))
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
    tile.toys?.geometry.dispose()
    tile.poles?.dispose()
  }

  /** The heights of one square, one step wider than the square for the light at the edges. */
  tile(i, j) {
    const key = i * 4096 + j
    let tile = this.tiles.get(key)
    if (!tile) {
      const near = this.net.around(i, j), W = N + 2, y = new Float32Array(W * W), lane = new Float32Array(N * N * 2)
      for (let b = 0; b < W; b++) for (let a = 0; a < W; a++) {
        const snow = this.net.snow(i * TILE + (a - 1) * SIZE, j * TILE + (b - 1) * SIZE, near)
        y[b * W + a] = snow.y
        if (a && b && a <= N && b <= N) { const k = (b - 1) * N + a - 1; lane[k * 2] = snow.side; lane[k * 2 + 1] = Math.max(-40, snow.inside) }
      }
      this.tiles.set(key, tile = { i, j, y, lane, W })
      const rough = near.filter(([w, k]) => { const way = this.net.ways[w], far = 34; return this.net.bumps.has(w) && way.x[k] > i * TILE - far && way.x[k] < (i + 1) * TILE + far && way.z[k] > j * TILE - far && way.z[k] < (j + 1) * TILE + far })
      if (rough.length) this.finer(tile, rough)
    }
    return tile
  }

  /** A finer square with the jumps and bumps. Under them the snow is the same as in the other squares, so the edges fit. */
  finer(tile, near) {
    const { i, j, y, lane, W } = tile, n = CELLS * FINE + 1, step = SIZE / FINE, w = n + 2, extra = new Float32Array(w * w), at = new Float32Array(n * n * 3), normal = new Float32Array(n * n * 3), uv = new Float32Array(n * n * 2), lanes = new Float32Array(n * n * 2)
    for (let b = 0; b < w; b++) for (let a = 0; a < w; a++) extra[b * w + a] = this.net.bump(i * TILE + (a - 1) * step, j * TILE + (b - 1) * step, near)
    for (let b = 0; b < n; b++) for (let a = 0; a < n; a++) {
      const k = b * n + a, o = (b + 1) * w + a + 1, u = Math.min(CELLS - 1, Math.floor(a / FINE)), v = Math.min(CELLS - 1, Math.floor(b / FINE)), s = a / FINE - u, t = b / FINE - v
      // The slope of the snow, from the corners of the coarse square, and that of the bumps on top.
      const lean = (d) => { const at = (p, q) => { const c = (v + q + 1) * W + u + p + 1; return (y[c + d] - y[c - d]) / (2 * SIZE) }; return (at(0, 0) * (1 - s) + at(1, 0) * s) * (1 - t) + (at(0, 1) * (1 - s) + at(1, 1) * s) * t }
      // White on white is hard to see, so the light on the bumps is stronger than in real life.
      const nx = -lean(1) - SEEN * (extra[o + 1] - extra[o - 1]) / (2 * step), nz = -lean(W) - SEEN * (extra[o + w] - extra[o - w]) / (2 * step), long = Math.hypot(nx, 1, nz)
      at.set([a * step, this.flat(tile, a * step, b * step) + extra[o], b * step], k * 3)
      normal.set([nx / long, 1 / long, nz / long], k * 3)
      uv.set([a * step / SIZE / 4, b * step / SIZE / 4], k * 2)
      for (const c of [0, 1]) { const get = (p, q) => lane[((v + q) * N + u + p) * 2 + c]; lanes[k * 2 + c] = (get(0, 0) * (1 - s) + get(1, 0) * s) * (1 - t) + (get(0, 1) * (1 - s) + get(1, 1) * s) * t }
      // No tracks of the snow groomer on moguls.
      if (extra[o] > 0.02 && this.net.bumps.get(near[0][0]).kind === 'moguls') lanes[k * 2 + 1] = Math.min(-0.6, lanes[k * 2 + 1])
    }
    tile.fine = { n, step, w, extra, lists: [['position', at, 3], ['normal', normal, 3], ['uv', uv, 2], ['lane', lanes, 2]] }
  }

  /** The height in a square without the jumps, `x` and `z` metres from its corner. */
  flat({ y, W }, x, z) {
    const u = x / SIZE, v = z / SIZE, a = Math.min(CELLS - 1, Math.floor(u)), b = Math.min(CELLS - 1, Math.floor(v)), s = u - a, t = v - b, k = (b + 1) * W + a + 1
    const [p, q, r, o] = [y[k], y[k + 1], y[k + W], y[k + W + 1]]
    return s + t < 1 ? p + (q - p) * s + (r - p) * t : o + (r - o) * (1 - s) + (q - o) * (1 - t)
  }

  /** The height of the snow as it's drawn, so that nothing sinks into it. */
  ground(x, z, once = false) {
    const i = Math.floor(x / TILE), j = Math.floor(z / TILE)
    if (once && !this.tiles.has(i * 4096 + j)) return this.net.snow(x, z, this.net.around(i, j)).y
    const tile = this.tile(i, j), y = this.flat(tile, x - i * TILE, z - j * TILE)
    if (!tile.fine) return y
    const { step, n, w, extra } = tile.fine, u = (x - i * TILE) / step, v = (z - j * TILE) / step, a = Math.min(n - 2, Math.floor(u)), b = Math.min(n - 2, Math.floor(v)), s = u - a, t = v - b, k = (b + 1) * w + a + 1
    return y + (extra[k] * (1 - s) + extra[k + 1] * s) * (1 - t) + (extra[k + w] * (1 - s) + extra[k + w + 1] * s) * t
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
    const shape = new THREE.BufferGeometry(), { fine } = tile
    if (fine) {
      index.length = 0
      for (let b = 0; b < fine.n - 1; b++) for (let a = 0; a < fine.n - 1; a++) { const k = b * fine.n + a; index.push(k, k + fine.n, k + 1, k + 1, k + fine.n, k + fine.n + 1) }
    }
    for (const [name, list, n] of fine?.lists ?? [['position', at, 3], ['normal', normal, 3], ['uv', uv, 2], ['lane', lane, 2]]) shape.setAttribute(name, new THREE.BufferAttribute(list, n))
    shape.setIndex(index)
    tile.mesh = new THREE.Mesh(shape, this.snowy)
    tile.mesh.position.set(i * TILE, 0, j * TILE)
    // Trees where there's a forest on the map, but never on a slope or where someone can ski.
    const random = dice(i * 7919 + j), found = []
    for (let k = 0; k < 34; k++) {
      const x = random() * TILE, z = random() * TILE, size = 0.8 + random() * 0.9, wx = i * TILE + x, wz = j * TILE + z
      const a = Math.round(x / SIZE), b = Math.round(z / SIZE)
      if (forest(wx, wz) && lane[(b * N + a) * 2 + 1] < -EDGE - 3.5) found.push([x, this.ground(wx, wz), z, size, random() * 6])
    }
    if (found.length) {
      tile.trees = new THREE.InstancedMesh(this.tree, this.solid, found.length)
      const m = new THREE.Matrix4(), q = new THREE.Quaternion(), up = new THREE.Vector3(0, 1, 0)
      found.forEach(([x, h, z, size, turn], k) => tile.trees.setMatrixAt(k, m.compose(new THREE.Vector3(x, h - 0.2, z), q.setFromAxisAngle(up, turn), new THREE.Vector3(size, size * 1.15, size))))
      tile.mesh.add(tile.trees)
    }
    this.toys(tile)
    // Poles in the colour of the slope along both sides. The ones on the right have an orange top.
    const near = this.net.around(i, j), posts = []
    for (const [w, k] of near) {
      const way = this.net.ways[w], { color } = runs[w]
      if (k % 6 !== 2 || color === 'link') continue
      for (const s of [-1, 1]) {
        const { x, z } = way.at(k * GAP, s * (way.half + 0.4))
        // Not in the middle of another slope.
        if (Math.floor(x / TILE) === i && Math.floor(z / TILE) === j && this.net.snow(x, z, near).inside < 0.1) posts.push([x - i * TILE, this.ground(x, z), z - j * TILE, COLORS[color], s])
      }
    }
    if (posts.length) {
      tile.poles = new THREE.InstancedMesh(this.pole, this.paint, posts.length * 2)
      const m = new THREE.Matrix4(), q = new THREE.Quaternion(), tint = new THREE.Color()
      posts.forEach(([x, y, z, color, s], k) => {
        tile.poles.setMatrixAt(k * 2, m.compose(new THREE.Vector3(x, y, z), q, new THREE.Vector3(1, 2.2, 1))); tile.poles.setColorAt(k * 2, tint.set(color))
        tile.poles.setMatrixAt(k * 2 + 1, m.compose(new THREE.Vector3(x, y + 1.75, z), q, new THREE.Vector3(1.25, s > 0 ? 0.5 : 0.01, 1.25))); tile.poles.setColorAt(k * 2 + 1, tint.set('#f28a1c'))
      })
      tile.mesh.add(tile.poles)
    }
    this.scene.add(tile.mesh)
  }

  /** The boxes and rails in this square, and the colour of the line on the edge of each jump. */
  toys(tile) {
    const { i, j } = tile, all = new Shapes(), here = (way, one, s) => { const { x, z, turn } = way.at(s, one.side); return Math.floor(x / TILE) === i && Math.floor(z / TILE) === j ? { x, z, turn } : null }
    let some = false
    const put = (way, one, s, size, color, up) => {
      const at = here(way, one, s)
      if (!at) return
      const dx = Math.sin(at.turn), dz = Math.cos(at.turn), l = size[2] / 2, [front, behind] = [1, -1].map((e) => this.ground(at.x + dx * l * e, at.z + dz * l * e, true))
      some = true
      all.box(...size, color, [at.x - i * TILE, (front + behind) / 2 + up, at.z - j * TILE], [Math.atan2(behind - front, size[2]), at.turn, 0, 'YXZ'])
    }
    for (const [w, { jumps, boxes }] of this.net.bumps) {
      const way = this.net.ways[w]
      if (Math.hypot(way.x[0] - i * TILE, way.z[0] - j * TILE) > way.long + 200) continue
      for (const one of jumps) put(way, one, one.s - 0.45, [one.half * 2 - 0.6, 0.05, 0.3], one.color, 0.03)
      for (const one of boxes) {
        const mid = one.s + one.long / 2
        put(way, one, mid, [one.half * 2, one.half < 0.4 ? 0.12 : 0.3, one.long], one.color, one.high - (one.half < 0.4 ? 0.06 : 0.15))
        if (one.half < 0.4) for (const e of [-0.35, 0.35]) put(way, one, mid + one.long * e, [0.1, one.high, 0.1], '#8d95a3', one.high / 2 - 0.05)
      }
    }
    if (some) { tile.toys = new THREE.Mesh(all.geometry(), this.solid); tile.mesh.add(tile.toys) }
  }

  /** Makes the snow around a place. Mostly one square at a time, so the game stays smooth. */
  follow(x, z, all = false) {
    const ci = Math.floor(x / TILE), cj = Math.floor(z / TILE), todo = []
    for (let i = ci - FAR; i <= ci + FAR; i++) for (let j = cj - FAR; j <= cj + FAR; j++) { const tile = this.tiles.get(i * 4096 + j); if (!tile?.mesh) todo.push([Math.max(Math.abs(i - ci), Math.abs(j - cj)), i, j]) }
    todo.sort((a, b) => a[0] - b[0])
    for (const [, i, j] of all ? todo : todo.slice(0, 2)) { const tile = this.tile(i, j); this.build(tile); if (tile.fine && !all) break }
    for (const [key, { i, j }] of this.tiles) if (Math.max(Math.abs(i - ci), Math.abs(j - cj)) > FAR + 1) this.drop(key)
    // The far mountain starts where the last full ring of squares ends.
    const ring = (todo.length > 2 && !all ? todo[2][0] : FAR + 1) - 1
    this.hole.value.set((ci - ring) * TILE + 5, (cj - ring) * TILE + 5, (ci + ring + 1) * TILE - 5, (cj + ring + 1) * TILE - 5)
  }
}
