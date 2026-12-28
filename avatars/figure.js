// Builds a cartoon figure. people.js says how each person looks.
import * as THREE from 'three'
import mark from '../app/src/main/res/drawable-nodpi/industria_mark.png'
import shield from './shield.png'
import { finished } from './shapes.js'

const HEAD = new THREE.Vector3(0.9, 1.02, 0.9)
const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v))
const smooth = (a, b, v) => { const t = clamp((v - a) / (b - a)); return t * t * (3 - 2 * t) }
const mix = (a, b, t) => a + (b - a) * t
const bump = (x, y, wide, high) => Math.exp(-((x / wide) ** 2) - ((y / high) ** 2))
const vec = (x, y, z) => new THREE.Vector3(x, y, z)
const tint = (color, other, amount) => new THREE.Color(color).lerp(new THREE.Color(other), amount)

/** The same numbers for everyone, so that a figure always looks the same. */
let seed = 1
const random = (a = 0, b = 1) => { seed = (seed * 16807) % 2147483647; return mix(a, b, seed / 2147483647) }

const cloth = (color, map) => new THREE.MeshPhysicalMaterial({ color, map, roughness: 0.92, sheen: 0.35, sheenRoughness: 0.6, sheenColor: tint(color, '#ffffff', 0.35) })
const matte = (color, roughness = 0.75) => new THREE.MeshStandardMaterial({ color, roughness })
const skinned = (options) => new THREE.MeshPhysicalMaterial({ roughness: 0.62, sheen: 0.35, sheenRoughness: 0.5, sheenColor: new THREE.Color('#ff9d7a'), ...options })
const hairy = () => new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.5, side: THREE.DoubleSide })

// ---- Shapes ----

// Directions on the head: `az` is 0 in front and goes to ±π at the back, `el` is the height in radians.
const direction = (az, el) => vec(Math.sin(az) * Math.cos(el), Math.sin(el), Math.cos(az) * Math.cos(el))

/** A point on a smooth head, `out` in front of the skin. The chin is narrower than a ball. */
function onHead(az, el, out = 0) {
  const d = direction(az, el)
  const jaw = 1 - 0.1 * smooth(-0.15, -1.15, el)
  return vec(d.x * (HEAD.x * jaw + out), d.y * (HEAD.y + out), d.z * (HEAD.z * mix(1, jaw, 0.6) + out))
}

/** How far the nose, cheeks, lips and chin stand out from a smooth head. */
function relief(az, el) {
  const a = Math.abs(az)
  if (a > 1.6) return 0
  const nose = 0.022 * bump(az, el - 0.02, 0.09, 0.17) + 0.14 * bump(az, el + 0.16, 0.088, 0.078)
  const eyes = -0.02 * bump(a - 0.355, el - 0.04, 0.22, 0.2)
  const cheeks = 0.045 * bump(a - 0.6, el + 0.32, 0.28, 0.2)
  const chin = 0.025 * bump(az, el + 0.84, 0.26, 0.18)
  return nose + eyes + cheeks + chin
}
const onFace = (az, el, out = 0) => onHead(az, el, relief(az, el) + out)

// With 2, a figure has a quarter of the triangles. For the game, where it's small and has to move smoothly.
let coarse = 1

/** Collects triangles with colours into one mesh. */
class Pile {
  constructor() { this.points = []; this.colors = []; this.places = []; this.index = [] }

  /** A grid of `rows` × `columns` squares. `place(u, v)` gives a point, `color(u, v)` its colour. Gives the size it became. */
  grid(...all) { return finished(this.gridding(...all)) }

  /** The same bit by bit. */
  * gridding(columns, rows, place, color, flip = false) {
    const first = this.points.length / 3, across = columns % coarse ? 1 : coarse, along = rows % coarse ? 1 : coarse
    for (let r = 0; r <= rows; r += along) for (let c = 0; c <= columns; c += across) {
      const p = place(c / columns, r / rows), k = color(c / columns, r / rows)
      this.points.push(p.x, p.y, p.z)
      this.colors.push(k.r, k.g, k.b)
      this.places.push(c / columns, 1 - r / rows)
      if (c === columns && r % 16 === 0) yield
    }
    const wide = columns / across, high = rows / along
    for (let r = 0; r < high; r++) for (let c = 0; c < wide; c++) {
      const a = first + r * (wide + 1) + c, b = a + wide + 1
      if (flip) this.index.push(a, a + 1, b, a + 1, b + 1, b); else this.index.push(a, b, a + 1, a + 1, b, b + 1)
    }
    return [wide, high]
  }

  /** A lock of hair along `path`: flat on the head, pointed at the end. */
  lock(path, wide, thick, color, { root = 0.5, steps = 12, sides = 6, tipColor, blunt = 3.2 } = {}) {
    const curve = new THREE.CatmullRomCurve3(path), end = new THREE.Color(tipColor ?? color)
    const frames = []
    for (let i = 0; i <= steps; i++) {
      const t = i / steps, at = curve.getPoint(t), along = curve.getTangent(t)
      const up = vec(at.x, at.y * 0.8, at.z).normalize()
      const side = along.clone().cross(up).normalize()
      frames.push([at, side, side.clone().cross(along).normalize()])
    }
    const size = (t) => mix(root, 1, smooth(0, 0.3, t)) * Math.sqrt(Math.max(0, 1 - t ** blunt))
    this.grid(sides, steps, (u, t) => {
      const [at, side, up] = frames[Math.round(t * steps)], a = u * 2 * Math.PI, s = size(t)
      return at.clone().addScaledVector(side, Math.cos(a) * wide * s).addScaledVector(up, Math.sin(a) * thick * s)
    }, (u, t) => {
      // Darker at the root and in the grooves between two locks.
      const light = mix(0.8, 1.06, smooth(0, 0.6, t)) * mix(0.82, 1.04, Math.max(0, Math.sin(u * 2 * Math.PI)))
      return color.clone().lerp(end, smooth(0.35, 0.9, t)).multiplyScalar(light)
    })
  }

  mesh(material) {
    const geometry = new THREE.BufferGeometry()
    geometry.setAttribute('position', new THREE.Float32BufferAttribute(this.points, 3))
    geometry.setAttribute('color', new THREE.Float32BufferAttribute(this.colors, 3))
    geometry.setAttribute('uv', new THREE.Float32BufferAttribute(this.places, 2))
    geometry.setIndex(this.index)
    geometry.computeVertexNormals()
    return new THREE.Mesh(geometry, material)
  }
}

/** A closed surface around the head, with more detail in the face. `place` gives the point for each direction. */
function* shell(place, color, material, detail = 200) {
  const pile = new Pile(), rows = Math.round(detail * 0.7)
  const az = (u) => { const s = u * 2 - 1; return Math.PI * (0.45 * s + 0.55 * s ** 3) }
  const el = (v) => { const s = v * 2 - 1; return -Math.PI / 2 * (0.55 * s + 0.45 * s ** 3) }
  yield* pile.gridding(detail, rows, (u, v) => place(az(u), el(v)), (u, v) => color(az(u), el(v)))
  const mesh = pile.mesh(material), normal = mesh.geometry.attributes.normal
  // Both edges of the surface meet at the back, where a seam would show.
  for (let r = 0; r <= rows; r++) {
    const a = r * (detail + 1), b = a + detail
    const n = vec(normal.getX(a) + normal.getX(b), normal.getY(a) + normal.getY(b), normal.getZ(a) + normal.getZ(b)).normalize()
    normal.setXYZ(a, n.x, n.y, n.z)
    normal.setXYZ(b, n.x, n.y, n.z)
  }
  return mesh
}

function mesh(geometry, material, position, scale) {
  const m = new THREE.Mesh(geometry, material)
  if (position) m.position.copy(position)
  if (scale) m.scale.set(...scale)
  return m
}

const ball = new THREE.SphereGeometry(1, 32, 24)

/** A tube through points. */
const tube = (points, radius, material, closed = false, steps = 40) =>
  new THREE.Mesh(new THREE.TubeGeometry(new THREE.CatmullRomCurve3(points, closed), steps, radius, 10, closed), material)

/** A round shape through rings of [x, y, z, half width, half depth], such as a sleeve. `fold` moves the surface a little. */
function loft(rings, material, { fold = () => 0, square = 2, around = 48, steps = 48 } = {}) {
  const curves = [0, 1, 2, 3, 4].map((k) => new THREE.CatmullRomCurve3(rings.map((r, i) => vec(r[k], i / (rings.length - 1), 0)), false, 'catmullrom', 0.5))
  const at = (v) => curves.map((c) => c.getPoint(v).x)
  const pile = new Pile(), white = new THREE.Color('#fff'), levels = Array.from({ length: steps + 1 }, (_, i) => at(i / steps))
  const [wide, high] = pile.grid(around, steps, (u, v) => {
    const [x, y, z, w, d] = levels[Math.round(v * steps)], a = u * 2 * Math.PI
    const c = Math.cos(a), s = Math.sin(a), out = 1 + fold(a, y)
    return vec(x + Math.sign(s) * Math.abs(s) ** (2 / square) * w * out, y, z + Math.sign(c) * Math.abs(c) ** (2 / square) * d * out)
  }, () => white, rings[0][1] < rings.at(-1)[1])
  const m = pile.mesh(material), normal = m.geometry.attributes.normal
  for (let r = 0; r <= high; r++) {
    const a = r * (wide + 1), b = a + wide
    const n = vec(normal.getX(a) + normal.getX(b), normal.getY(a) + normal.getY(b), normal.getZ(a) + normal.getZ(b)).normalize()
    normal.setXYZ(a, n.x, n.y, n.z)
    normal.setXYZ(b, n.x, n.y, n.z)
  }
  return m
}

/** A picture drawn with `paint`, to put on a shape. */
function picture(width, height, paint) {
  const canvas = document.createElement('canvas')
  canvas.width = width; canvas.height = height
  paint(canvas.getContext('2d'), width, height)
  const texture = new THREE.CanvasTexture(canvas)
  texture.colorSpace = THREE.SRGBColorSpace
  texture.anisotropy = 8
  return texture
}

// ---- Hair ----

/** The height above which there is hair. */
function hairline(hair, az) {
  const a = Math.abs(az)
  const { front = 0.62, side = 0.02, back = -0.75, part = 0, sweep = 0 } = hair
  let line = mix(front, side, smooth(0.62, 1.12, a))
  // Free around the ears.
  line += 0.28 * Math.exp(-(((a - 1.62) / 0.2) ** 2)) * (hair.long || hair.overEars ? 0 : 1)
  line = mix(line, back, smooth(1.75, 2.2, a))
  // Hair that is parted shows more of the forehead there.
  line += part * Math.exp(-(((az - sweep * 0.45) / 0.3) ** 2)) * (a < 1 ? 1 : 0)
  return line + sweep * az * 0.12 * (a < 1 ? 1 : 0)
}

function* addHair(group, hair, color, covered) {
  const { top = 0.2, sides = 0.09, quiff = 0, messy = 0.35 } = hair
  const base = new THREE.Color(color).offsetHSL(0, -0.07, 0).multiplyScalar(0.84), dark = base.clone().multiplyScalar(0.72)
  const short = top < 0.1, curly = !!hair.curls
  const thickness = (az, el) => {
    const a = Math.abs(az)
    let t = mix(sides, top, smooth(0.35, 1.05, el))
    t += quiff * smooth(1.3, 0.2, a) * Math.exp(-(((el - 0.95) / 0.32) ** 2))
    return t
  }
  // The locks lie on a smooth layer that is a little thinner.
  const under = short ? 1 : 0.72
  // Hair that is combed up starts flat on the forehead.
  const slope = (az) => short ? 0.09 : mix(0.14, 0.5, smooth(0.06, 0.1, quiff) * smooth(1.15, 0.7, Math.abs(az)))
  const cover = (az, el) => smooth(0, slope(az), el - hairline(hair, az) - (short ? 0 : 0.02))
  const material = hairy()
  group.add(yield* shell((az, el) => onHead(az, el, mix(-0.12, thickness(az, el) * under, cover(az, el))), (az, el) => {
    if (!short) return dark
    // Very short hair: fine dots, and lighter where it fades into the skin.
    return base.clone().multiplyScalar(0.86 + 0.22 * Math.abs(Math.sin(az * 91 + Math.sin(el * 63) * 3) * Math.sin(el * 87)))
  }, material, 220))
  yield

  const pile = new Pile()
  if (curly) yield* addCurls(pile, hair, base, (az, el) => thickness(az, el))
  else if (!short) yield* addLocks(pile, hair, base, thickness, covered)
  yield
  if (hair.long) yield* addLongHair(group, pile, hair, base)
  yield
  if (pile.index.length) group.add(pile.mesh(material))
}

/** Locks from the crown to the hairline, in layers like roof tiles. */
function* addLocks(pile, hair, base, thickness, covered) {
  const { quiff = 0, sweep = 0, messy = 0.35, part = 0, fringe = 0, long } = hair
  const shade = () => base.clone().multiplyScalar(random(0.86, 1.14))
  const crown = direction(Math.PI - sweep * 0.5, 1.12)
  const middle = sweep * 0.45
  const layers = covered ? [[0.45, 1, 90]] : [[0.4, 1.02, 92], [0.22, 0.8, 78], [0.0, 0.58, 60]]
  for (const [from, to, count] of layers) for (let i = 0; i < count; i++) {
    if (i % 30 === 29) yield
    const az = -Math.PI + (2 * Math.PI * (i + random(0.1, 0.9))) / count, a = Math.abs(az)
    // In front, hair with a quiff goes up and back, see below.
    if (quiff > 0.08 && a < 0.8 && to >= 1) continue
    // Parted hair falls to both sides of the parting.
    const parted = part ? smooth(1.3, 0.5, a) : 0
    const behind = long ? smooth(1.3, 1.8, a) : 0
    const line = hairline(hair, az) - (a < 1 ? fringe * random(0, 0.5) + 0.03 : 0.02) - random(0, 0.05) * (1 + messy) + behind * random(-0.1, 0.55)
    // Long hair goes to the side instead of over the forehead.
    const end = long && a < 1.1 ? direction(az + Math.sign(az) * 0.4 * (1.1 - a), line + 0.1) : direction(az, line)
    const start = parted ? crown.clone().lerp(direction(middle, 1.25), parted).normalize() : crown
    const swirl = random(-0.12, 0.12) * messy + (a < 1.2 ? -sweep * 0.3 : 0), last = to >= 1 ? random(0.94, 1.03) : random(to - 0.08, to + 0.08)
    const path = [0, 0.25, 0.5, 0.75, 1].map((s) => {
      const t = mix(from, last, s)
      const d = start.clone().lerp(end, t).normalize()
      const el = Math.asin(clamp(d.y, -1, 1)), turn = Math.atan2(d.x, d.z) + swirl * Math.sin(Math.PI * t)
      const lift = 0.012 + 0.035 * messy * s * s * random(0.2, 1) - (to >= 1 && s === 1 ? 0.035 * (1 - messy * 0.6) : 0)
      // Behind, the ends disappear into the long hair.
      return onHead(turn, el, Math.max(0.02, thickness(turn, el) * mix(0.95, to >= 1 ? 0.8 : 1, s)) + lift - behind * 0.2 * s ** 3)
    })
    pile.lock(path, random(0.085, 0.125) * (from ? 1 : 0.85), random(0.035, 0.05), shade(), { tipColor: undefined })
  }
  // The front, combed up from the forehead and to the back.
  if (quiff > 0.08 && !covered) for (let row = 0; row < 4; row++) for (let i = 0; i < 26; i++) {
    const az = mix(-0.95, 0.95, (i + random(0.1, 0.9)) / 26), line = hairline(hair, az) + row * 0.17 + random(-0.045, 0.02)
    const lean = sweep * 0.45 + random(-0.22, 0.22) * (0.4 + messy), up = quiff * smooth(1.25, 0.1, Math.abs(az)) * random(0.6, 1.5)
    const path = [0, 0.3, 0.6, 1].map((s) => {
      const el = Math.min(1.45, line + s * (0.62 + quiff)), turn = az + lean * s
      return onHead(turn, el, mix(0.02, thickness(turn, el), smooth(-0.1, 0.55, s + row * 0.2)) + up * Math.sin(Math.PI * Math.min(1, s * 1.1)) * 0.7 + 0.03 * messy * s)
    })
    pile.lock(path, random(0.07, 0.105), random(0.035, 0.05), shade(), { root: 0.4 })
  }
}

/** One curl: a small spiral that lies on the hair. */
function curl(pile, at, size, color) {
  const out = at.clone().normalize(), side = out.clone().cross(vec(0.3, 1, 0.2)).normalize(), up = side.clone().cross(out)
  const start = random(0, 2 * Math.PI), way = random() < 0.5 ? -1 : 1
  const path = Array.from({ length: 9 }, (_, i) => {
    const t = i / 8, a = start + way * t * 2 * Math.PI * 1.35, r = size * mix(0.95, 0.35, t)
    return at.clone().addScaledVector(side, Math.cos(a) * r).addScaledVector(up, Math.sin(a) * r).addScaledVector(out, size * mix(-0.5, 0.75, t))
  })
  pile.lock(path, size * 0.52, size * 0.46, color, { steps: 15, root: 0.8 })
}

function* addCurls(pile, hair, base, thickness) {
  const size = hair.curls * 0.86, count = Math.round(8.5 / (size * size))
  for (let i = 0; i < count; i++) {
    if (i % 30 === 29) yield
    const y = 1 - (2 * (i + 0.5)) / count, turn = i * 2.39996, r = Math.sqrt(1 - y * y)
    const az = Math.atan2(Math.sin(turn) * r, Math.cos(turn) * r), el = Math.asin(y)
    if (el - hairline(hair, az) < 0.03 || (hair.curlsOnTop && el < 0.42)) continue
    curl(pile, onHead(az, el, thickness(az, el) * 0.9 + random(-0.2, 0.3) * size), size * random(0.8, 1.15), base.clone().multiplyScalar(random(0.84, 1.16)))
  }
  if (!hair.curlsOnTop) return
  // Straight and short at the sides.
  for (let i = 0; i < 110; i++) {
    if (i % 30 === 29) yield
    const az = random(-Math.PI, Math.PI), line = hairline(hair, az), el = random(line + 0.05, 0.6)
    if (el < line + 0.05) continue
    pile.lock([0, 0.5, 1].map((s) => onHead(az, el - s * 0.2, thickness(az, el) * 0.8 + 0.01 - 0.01 * s)), 0.05, 0.02, base.clone().multiplyScalar(random(0.85, 1.1)), { steps: 5 })
  }
}

/** Hair that hangs behind the face, down to `long` below the middle of the head. */
function* addLongHair(group, pile, hair, base) {
  const open = hair.open ?? 0.95, ends = new THREE.Color(hair.ends ?? base), wavy = hair.wavy ?? 0.012
  const point = (u, v, out = 0) => {
    // u runs around the head from one side of the face to the other, v from the crown to the ends.
    const az = mix(open + 0.12 * Math.sin(v * 3), 2 * Math.PI - open - 0.12 * Math.sin(v * 3), u)
    const fall = smooth(0, 0.45, v)
    const w = mix(0.86, 1.04, fall) - 0.12 * smooth(0.6, 1, v) + out, depth = mix(0.82, 0.86, fall) + out
    // Under a helmet it starts lower.
    return vec(Math.sin(az) * w, mix(hair.tucked ? -0.12 : 0.55, -Math.max(hair.long, hair.tucked ? 0.9 : 0), v), Math.cos(az) * (Math.cos(az) > 0 ? depth * 0.8 : depth))
  }
  // A closed layer behind the locks.
  const sheet = new Pile(), dark = base.clone().multiplyScalar(0.62), darkEnds = ends.clone().multiplyScalar(0.62)
  sheet.grid(60, 24, (u, v) => point(mix(0.02, 0.98, u), v * 0.94, -0.07), (u, v) => dark.clone().lerp(darkEnds, smooth(0.45, 0.9, v)))
  group.add(sheet.mesh(hairy()))

  yield

  const count = hair.curls ? 64 : 84
  for (let layer = 0; layer < 2; layer++) for (let i = 0; i < count; i++) {
    if (i % 20 === 19) yield
    const u = clamp((i + random(0.15, 0.85)) / count, 0.004, 0.996), last = random(0.9, 1.05) - layer * random(0.05, 0.3), first = layer * random(0, 0.12)
    const phase = random(0, 6), out = layer * 0.035 - 0.02, steps = 26
    const path = Array.from({ length: hair.curls ? 27 : 13 }, (_, k, n = hair.curls ? 26 : 12) => {
      const v = mix(first, last, k / n), wave = wavy * 1.4 * Math.sin(v * 13 + Math.floor(i / 5) * 1.3) * smooth(0.1, 0.4, v)
      const p = point(clamp(u + wave * 0.25, 0, 1), v, out + wave)
      if (!hair.curls) return p.add(vec(random(-0.012, 0.012), 0, random(-0.012, 0.012)))
      // Ringlets.
      const a = phase + v * 24, r = hair.curls * 0.55 * smooth(0, 0.15, v), away = vec(p.x, 0, p.z).normalize()
      return p.addScaledVector(away, Math.cos(a) * r + 0.03).addScaledVector(vec(-away.z, 0, away.x), Math.sin(a) * r)
    })
    const tone = random(0.86, 1.14)
    pile.lock(path, hair.curls ? hair.curls * 0.6 : random(0.065, 0.1), hair.curls ? hair.curls * 0.5 : random(0.03, 0.045), base.clone().multiplyScalar(tone),
      { steps: hair.curls ? 60 : steps, tipColor: ends.clone().multiplyScalar(tone), root: 0.7, blunt: 9 })
  }
  yield
  if (hair.curls) return
  // From the parting over the temples and down, beside the face.
  const middle = (hair.sweep ?? 0) * 0.45
  for (const side of [-1, 1]) for (let i = 0; i < 22; i++) {
    const s = i / 21, az = mix(0.98, 1.75, s) + random(-0.03, 0.03), out = mix(0.05, 0.12, random()), end = -hair.long * random(0.9, 1.04), tone = random(0.86, 1.14)
    const hang = (y, w) => { const wave = wavy * 1.4 * Math.sin(y * 9 + Math.floor(i / 5)); return vec(side * (Math.sin(az) * w + wave), y, Math.cos(az) * 0.8 + 0.12 * (1 - s) + wave) }
    const path = hair.tucked ? [onHead(side * az, 0, 0.06), onHead(side * az, -0.14, 0.08)] : [onHead(middle + side * 0.04, 1.42 - s * 0.5, 0.14), onHead(middle + side * mix(0.45, 0.9, s), 0.98 - s * 0.1, 0.15 + out * 0.4), onHead(side * mix(0.86, 1.5, s), 0.5, 0.11 + out * 0.6), onHead(side * az, 0.08, 0.1 + out * 0.6)]
    for (let k = 1; k <= 6; k++) { const y = mix(-0.1, end, k / 6); path.push(hang(y, mix(1.06, 0.92, k / 6) + out * 0.5)) }
    pile.lock(path, random(0.075, 0.105), random(0.035, 0.05), base.clone().multiplyScalar(tone), { steps: 34, tipColor: ends.clone().multiplyScalar(tone), root: 0.6, blunt: 9 })
  }
}

/** A ponytail from the back of the head, forward over the shoulder on `tail.side`. */
function addPonytail(group, hair, color) {
  const { side = 1, ends = color, long = 1.75 } = hair.tail, pile = new Pile(), base = new THREE.Color(color).multiplyScalar(0.84)
  const middle = new THREE.CatmullRomCurve3([[0.12, 0.3, -0.98], [0.5, 0.2, -1.22], [0.92, -0.35, -0.86], [1.0, -0.85, -0.2], [0.86, -1.2, 0.28], [0.7, -long, 0.5]].map(([x, y, z]) => vec(side * x, y, z)))
  for (let i = 0; i < 46; i++) {
    const a = random(0, 6.28), far = Math.sqrt(random()) * 0.2, phase = random(0, 6), last = random(0.8, 1), tone = random(0.84, 1.16)
    pile.lock(Array.from({ length: 22 }, (_, k) => {
      const v = k / 21 * last, r = far * smooth(0, 0.2, v) * (1.1 - 0.5 * smooth(0.7, 1, v)), turn = phase + v * 26, curl = 0.05 * smooth(0.1, 0.35, v)
      return middle.getPoint(v).add(vec(Math.cos(a) * r + Math.cos(turn) * curl, Math.sin(turn) * curl * 0.4, Math.sin(a) * r + Math.sin(turn) * curl))
    }), 0.075, 0.05, base.clone().multiplyScalar(tone), { steps: 44, tipColor: new THREE.Color(ends).multiplyScalar(tone), root: 0.6, blunt: 7 })
  }
  group.add(pile.mesh(hairy()), mesh(new THREE.TorusGeometry(0.12, 0.04, 10, 28), matte('#1d1a1c'), vec(side * 0.2, 0.29, -1.04)).rotateY(side * 0.5))
}

// ---- Beard ----

/** The top of a beard, from the ears past the cheeks to under the lips. */
const beardLine = (a) => mix(-0.62, 0.02, smooth(0.3, 1.35, a))

/** From 0 to 1: how much beard there is. */
function beardAt(beard, az, el) {
  const a = Math.abs(az)
  if (beard === 'goatee') return smooth(1.1, 0.8, Math.hypot(az / 0.25, (el + 0.86) / 0.24))
  const wide = beard === 'chin' ? 0.62 : 1.45
  return smooth(0, 0.06, beardLine(a) - el) * smooth(wide + 0.1, wide, a) * smooth(-1.35, -1.15, el)
}

function* addBeard(group, person) {
  const { beard, hair } = person
  if (!beard || beard === 'stubble') return
  const color = new THREE.Color(person.beardColor ?? hair), dark = color.clone().multiplyScalar(0.72), material = hairy(), pile = new Pile()
  const out = beard === 'full' ? 0.055 : 0.035
  if (beard !== 'moustache') {
    group.add(yield* shell((az, el) => onHead(az, el, mix(-0.1, relief(az, el) + out, beardAt(beard, az, el))), () => dark, material, 220))
    const count = beard === 'full' ? 420 : 190
    for (let i = 0; i < count; i++) {
      const az = random(-1.45, 1.45) * (beard === 'goatee' ? 0.18 : beard === 'chin' ? 0.45 : 1), el = random(-1.2, 0.05)
      if (beardAt(beard, az, el) < 0.55) continue
      const drift = az * 0.05 + random(-0.05, 0.05)
      pile.lock([0, 0.5, 1].map((s) => onFace(az + drift * s, el - 0.13 * s, out + 0.012 + 0.018 * s)), random(0.028, 0.04), 0.018, color.clone().multiplyScalar(random(0.85, 1.2)), { steps: 5, sides: 5 })
    }
  }
  if (beard !== 'chin') for (const side of [-1, 1]) for (let i = 0; i < 26; i++) {
    // The moustache, from the middle to past the corners of the mouth.
    const s = i / 25, az = side * mix(0.015, 0.27, s), el = -0.315 - 0.05 * s * s + random(-0.018, 0.018)
    pile.lock([0, 0.5, 1].map((t) => onFace(az + side * 0.07 * t, el - (0.055 + 0.05 * s) * t, 0.022 + 0.014 * Math.sin(Math.PI * t))), random(0.022, 0.032), 0.018, color.clone().multiplyScalar(random(0.85, 1.2)), { steps: 6, sides: 5 })
  }
  group.add(pile.mesh(material))
}

// ---- Face ----

function* addFace(group, person) {
  const tone = new THREE.Color(person.skin), red = tint(person.skin, '#d9503f', 0.5), blush = (person.blush ?? 0.13) * 2.9
  const beard = person.beardColor ?? person.hair, stubble = tint(person.skin, beard, 0.5)
  group.add(yield* shell((az, el) => onFace(az, el), (az, el) => {
    const a = Math.abs(az)
    const c = tone.clone().lerp(red, clamp(blush * bump(a - 0.62, el + 0.27, 0.24, 0.17) + 0.2 * bump(az, el + 0.16, 0.1, 0.09)))
    if (person.beard === 'stubble') {
      const lip = 0.7 * smooth(1.4, 0.5, Math.hypot(az / 0.34, (el + 0.35) / 0.08)), jaw = smooth(-0.04, 0.16, beardLine(a) - el) * smooth(1.6, 1.35, a)
      const dots = 0.72 + 0.28 * Math.sin(az * 173 + Math.sin(el * 131) * 4) * Math.sin(el * 157)
      c.lerp(stubble, 0.6 * Math.max(lip, jaw) * dots)
    }
    // Two stripes of paint on each cheek, for the supporters.
    person.run?.paint?.forEach((color, i) => {
      const along = a - 0.68, across = el + 0.17 + i * 0.135 - along * 0.28
      c.lerp(new THREE.Color(color), 0.92 * smooth(0.21, 0.17, Math.abs(along)) * smooth(0.055, 0.035, Math.abs(across)))
    })
    return c
  }, skinned({ vertexColors: true }), 260))
  yield

  for (const side of [-1, 1]) {
    if (!person.hijab && !person.style.long) addEar(group, person, side)
    addEye(group, person, side)
    yield
  }
  addMouth(group, person)
}

function addEar(group, person, side) {
  const ear = new THREE.Group(), skin = skinned({ color: tint(person.skin, '#d9503f', 0.08) }), shade = skinned({ color: tint(person.skin, '#8c3427', 0.28) })
  ear.add(mesh(ball, skin, null, [0.06, 0.2, 0.135]), mesh(ball, shade, vec(side * 0.035, 0.02, 0.012), [0.035, 0.13, 0.08]))
  // The curled edge, and the small bump in front of the ear canal.
  ear.add(tube([[-0.02, -0.07], [0.09, 0.03], [0.12, 0.13], [0.05, 0.2], [-0.06, 0.19], [-0.12, 0.08], [-0.1, -0.07], [-0.03, -0.17], [0.04, -0.19]].map(([z, y]) => vec(side * 0.045, y, z)), 0.03, skin))
  ear.add(mesh(ball, skin, vec(side * 0.03, -0.01, 0.1), [0.03, 0.045, 0.03]), mesh(ball, skin, vec(side * 0.03, -0.17, 0.03), [0.045, 0.055, 0.05]))
  ear.position.set(side * 0.925, -0.03, -0.02)
  ear.rotation.set(-0.12, side * -0.35, side * -0.1)
  group.add(ear)
}

/** Soft oval eyes, like in a cartoon: the colour of the eye, a pupil and two lights. */
function addEye(group, person, side) {
  const eye = new THREE.Group(), own = new THREE.Color(person.eyes ?? '#6b4228'), dark = new THREE.Color('#1d1412')
  const wide = 0.128, high = 0.185, at = (a, size, out) => onFace(side * 0.36 + Math.sin(a) * wide * size, Math.cos(a) * high * size, out)
  const middle = at(0, 0, 0), oval = new Pile()
  oval.grid(48, 24, (u, v) => at(u * 2 * Math.PI, v, 0.03 * Math.sqrt(1 - v * v * 0.98)).sub(middle), (u, v) => {
    const y = Math.cos(u * 2 * Math.PI) * v
    // Darker at the top and at the edge, so that it looks soft.
    const c = own.clone().multiplyScalar(1.15).lerp(dark, 0.75 * smooth(-0.55, 0.75, y))
    return c.lerp(dark, Math.max(smooth(0.8, 0.95, v), smooth(0.56, 0.44, v)))
  })
  eye.add(oval.mesh(new THREE.MeshPhysicalMaterial({ vertexColors: true, roughness: 0.75, side: THREE.DoubleSide })))
  const light = new THREE.MeshBasicMaterial({ color: '#ffffff' }), spot = (x, y, size) => {
    const m = mesh(ball, light, onFace(side * 0.36 + x, y, 0.03).sub(middle), [size, size * 1.15, size * 0.3])
    m.rotation.y = side * 0.36
    eye.add(m)
  }
  spot(0.038, 0.075, 0.037)
  spot(-0.04, -0.075, 0.017)
  // The upper edge, with lashes at the outside.
  const lash = matte('#1d1411', 0.6), thick = person.lashes ? 0.02 : 0.013
  eye.add(tube(Array.from({ length: 13 }, (_, i) => at(side * mix(-1.05, 1.35, i / 12), 1.02, 0.012).sub(middle)), thick, lash))
  if (person.lashes) {
    const pile = new Pile()
    for (const [a, long] of [[0.75, 0.05], [1.08, 0.065], [1.4, 0.07]]) pile.lock([at(side * a, 1, 0.014), at(side * a, 1 + long * 4, 0.03).add(vec(0, long * 0.25, 0)), at(side * (a - 0.06), 1 + long * 7, 0.045).add(vec(0, long * 0.7, 0))].map((p) => p.sub(middle)), 0.017, 0.014, dark, { steps: 6, sides: 6, root: 1 })
    eye.add(pile.mesh(hairy()))
  }
  eye.position.copy(middle)
  // The viewer makes it flat when the figure blinks.
  eye.name = 'eye'
  group.add(eye)

  // One soft shape for the brow.
  const color = new THREE.Color(person.brow ?? person.hair), size = (person.brows ?? 0.03) * 1.25, lift = person.browLift ?? 0, brow = new Pile()
  brow.lock([0, 0.25, 0.5, 0.75, 1].map((s) => onFace(side * mix(0.17, 0.57, s), 0.335 + lift * Math.sin(Math.PI * s) + 0.06 * Math.sin(Math.PI * mix(0.12, 0.88, s)), 0.012)), size, 0.02, color.multiplyScalar(0.95), { root: 0.12, steps: 24, sides: 10, blunt: 5 })
  group.add(brow.mesh(hairy()))
}

/** A knitted scarf with broad stripes: once around the neck, and both ends in front. */
function addScarf(figure, [color, stripe]) {
  const base = new THREE.Color(color), light = new THREE.Color(stripe), material = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.95, side: THREE.DoubleSide }), pile = new Pile()
  const knit = (at) => (at % 1 < 0.3 ? light : base).clone()
  pile.grid(72, 12, (u, v) => {
    const a = u * 2 * Math.PI, b = v * 2 * Math.PI, r = 0.115 + 0.012 * Math.sin(a * 5 + b)
    return vec(Math.sin(a) * (0.37 + r * Math.cos(b)), -1.13 - 0.07 * Math.cos(a) + r * 1.15 * Math.sin(b), Math.cos(a) * (0.34 + r * Math.cos(b)) + 0.01)
  }, (u) => knit(u * 6 + 0.35))
  for (const side of [-1, 1]) for (const back of [0, 1]) pile.grid(8, 40, (u, v) => {
    const x = side * 0.2 + (u - 0.5) * 0.24 + side * 0.05 * v, y = -1.2 - v * (side < 0 ? 0.92 : 0.78)
    return vec(x, y, 0.36 + 0.16 * smooth(0, 0.45, v) - (x * x) * 0.25 + 0.012 * Math.sin(u * 9 + v * 5) - back * 0.045)
  }, (u, v) => knit(v * 4 + 0.6))
  // 'thin' keeps the stripes sharp on the runners of the other teams.
  const scarf = pile.mesh(material)
  scarf.name = 'thin'
  figure.add(scarf)
}
function addMouth(group, person) {
  const smile = Math.max(0.5, person.smile ?? 0.6), wide = person.open ? 0.24 : 0.2
  const color = new THREE.Color(person.lips ?? tint(person.skin, '#8f2f33', 0.6))
  const middle = (u) => -0.475 + (u * u - 0.35) * (person.open ? 0.075 : 0.145 * smile)
  const line = (at, thick) => {
    const points = [-1, -0.75, -0.5, -0.25, 0, 0.25, 0.5, 0.75, 1].map((u) => onFace(u * wide, at(u), 0.006)), material = matte(color, 0.55)
    // 'fine' keeps the lips whole on the runners of the other teams.
    group.add(Object.assign(tube(points, thick, material, false, 40), { name: 'fine' }), ...[points[0], points.at(-1)].map((p) => mesh(ball, material, p, [thick, thick, thick])))
  }
  if (person.open) {
    // A wide laugh, with teeth and a tongue.
    const inside = (from, to, out, color) => {
      const pile = new Pile(), material = matte(color, 0.5)
      material.side = THREE.DoubleSide
      pile.grid(36, 10, (x, y) => { const u = x * 2 - 1, full = Math.sqrt(Math.max(0, 1 - Math.abs(u) ** 2.6)); return onFace(u * wide, middle(u) + mix(from, to, y) * full, out) }, () => new THREE.Color('#fff'))
      group.add(pile.mesh(material))
    }
    inside(0, -0.17, 0.004, '#6b1f2a')
    inside(-0.115, -0.165, 0.007, '#e0727a')
    inside(0, -0.06, 0.01, '#ffffff')
  }
  line(middle, person.lips ? 0.026 : 0.015)
}

function addGlasses(group, glasses) {
  const { shape = 'round', color = '#1b1b1d', thick = 0.02, top, dark } = glasses
  const material = new THREE.MeshPhysicalMaterial({ color, roughness: 0.3, metalness: thick < 0.018 ? 0.6 : 0, clearcoat: 0.8 })
  const glass = new THREE.MeshPhysicalMaterial({ color: dark ?? '#ffffff', transparent: true, opacity: dark ? 0.8 : 0.1, roughness: 0.03, side: THREE.DoubleSide, depthWrite: false })
  const [w, h, power] = shape === 'round' ? [0.25, 0.24, 2] : [0.275, 0.21, 3.6]
  for (const side of [-1, 1]) {
    const rim = (a, size = 1) => {
      const c = Math.cos(a), s = Math.sin(a)
      const x = side * 0.325 + Math.sign(c) * Math.abs(c) ** (2 / power) * w * size, y = Math.sign(s) * Math.abs(s) ** (2 / power) * h * size
      return vec(x, 0.03 + y, 1.045 - 0.16 * x * x)
    }
    group.add(tube(Array.from({ length: 28 }, (_, i) => rim((i / 28) * Math.PI * 2)), thick, material, true, 90))
    const lens = new Pile()
    lens.grid(40, 6, (u, v) => rim(u * 2 * Math.PI, v), () => new THREE.Color('#fff'))
    const pane = lens.mesh(glass)
    pane.castShadow = false
    pane.name = 'glass'
    group.add(pane)
    if (top) group.add(tube(Array.from({ length: 12 }, (_, i) => rim(Math.PI * (0.03 + (0.94 * i) / 11))), thick * 2, matte(top, 0.35)))
    group.add(tube([rim(side > 0 ? 0.3 : Math.PI - 0.3), vec(side * 0.78, 0.11, 0.74), vec(side * 0.95, 0.09, 0.3), vec(side * 0.99, 0.08, -0.02)], thick * 0.95, material))
  }
  group.add(tube([vec(-0.095, 0.06, 1.035), vec(0, 0.1, 1.06), vec(0.095, 0.06, 1.035)], thick * 0.9, material))
}

// ---- What someone wears ----

function* addHijab(group, color) {
  const material = new THREE.MeshPhysicalMaterial({ color, roughness: 0.85, side: THREE.DoubleSide, sheen: 0.5, sheenRoughness: 0.5, sheenColor: tint(color, '#ffffff', 0.4) })
  const white = new THREE.Color('#fff')
  group.add(yield* shell((az, el) => {
    // Open around the face.
    const face = Math.hypot(az / 0.86, (el + 0.02) / (el > 0 ? 0.62 : 0.98)), a = Math.abs(az)
    const on = smooth(0.96, 1.06, face)
    // Folds that run along the opening, and down at the back.
    const fold = 0.016 * Math.sin(face * 26 + Math.sin(az * 3) * 2) * smooth(1.05, 1.3, face) * smooth(2.4, 1.3, a) + 0.012 * Math.sin(az * 9 + el * 4) * smooth(1.6, 2.4, a)
    return onHead(az, el, mix(-0.14, 0.12 + fold, on))
  }, () => white, material, 240))
  // The part around the neck and over the shoulders.
  const folds = (a, y) => 0.035 * Math.sin(a * 6 + y * 9) + 0.02 * Math.sin(a * 11 - y * 5)
  group.add(loft([[0, -0.72, 0, 0.56, 0.46], [0, -0.95, 0.02, 0.62, 0.52], [0, -1.2, 0.02, 0.78, 0.62], [0, -1.44, 0.02, 0.98, 0.76]], material, { fold: folds, around: 90 }))
  for (const [y, r] of [[0, 0.12], [-0.16, 0.1]]) {
    group.add(tube([vec(-0.66, -0.78 + y, 0.3), vec(-0.15, -1.04 + y, 0.68), vec(0.45, -1.02 + y, 0.56), vec(0.82, -1.14 + y, 0.05)], r, material))
  }
}

function* addCap(group, color) {
  const material = cloth(color), white = new THREE.Color('#fff'), seam = cloth(tint(color, '#ffffff', 0.16))
  // Worn backwards, so the opening is in front and the peak at the back.
  const cap = yield* shell((az, el) => {
    const on = smooth(0, 0.05, el - mix(0.5, 0.18, smooth(0.5, 2.2, Math.abs(az)))) * (1 - smooth(1, 0.9, Math.hypot(az / 0.42, (el - 0.5) / 0.3)))
    return onHead(az, el, mix(-0.1, 0.13, on))
  }, () => white, material, 240)
  // The seams between the six parts.
  for (const az of [0.52, 1.57, 2.62, -0.52, -1.57, -2.62]) group.add(tube([0.62, 0.85, 1.1, 1.35, 1.55].map((el) => onHead(az, el, 0.132)), 0.009, seam))
  const peak = mesh(ball, material, vec(0, 0.1, -1.18), [0.62, 0.06, 0.5])
  peak.rotation.x = -0.3
  const band = tube([-0.42, -0.2, 0, 0.2, 0.42].map((az) => onHead(az, 0.5, 0.13)), 0.045, material)
  // Thin parts, which stay finer in the light meshes of students.js.
  cap.name = peak.name = band.name = 'thin'
  group.add(cap, peak, band, mesh(ball, material, vec(0, 1.16, 0), [0.07, 0.04, 0.07]))
}

/** A ski helmet with the goggles pushed up. */
function* addHelmet(group, color) {
  const material = new THREE.MeshPhysicalMaterial({ color, roughness: 0.35, clearcoat: 0.5 }), dark = matte('#1c1f27', 0.6)
  const edge = (az) => mix(0.5, -0.32, smooth(0.55, 1.5, Math.abs(az)))
  const helmet = yield* shell((az, el) => onHead(az, el, mix(-0.12, 0.17, smooth(0, 0.09, el - edge(az)))), () => new THREE.Color('#fff'), material, 160)
  helmet.name = 'thin'
  const around = (el, off, from = -Math.PI, to = Math.PI, n = 26) => Array.from({ length: n }, (_, i) => onHead(mix(from, to, i / (n - 1)), el, off))
  group.add(helmet, tube(around(0.8, 0.175), 0.05, dark, false, 80))
  group.add(tube(around(0.8, 0.17, -0.62, 0.62, 12), 0.15, dark), tube(around(0.8, 0.215, -0.56, 0.56, 12), 0.125, new THREE.MeshPhysicalMaterial({ color: '#e8862e', roughness: 0.12, metalness: 0.4, clearcoat: 1 })))
}

/** The name on the shirt, with smaller lines under it, such as a function. */
const label = (text) => picture(512, 320, (pen) => {
  pen.fillStyle = '#fff'; pen.textAlign = 'center'; pen.textBaseline = 'middle'
  const lines = text.split('\n'), gap = 78
  lines.forEach((line, i) => {
    let size = i || lines.length === 1 ? 70 : 96
    if (lines.length === 1) size = 124
    do pen.font = `800 ${size--}px sans-serif`; while (pen.measureText(line).width > 500)
    pen.fillText(line, 256, 160 + (i - (lines.length - 1) / 2) * gap)
  })
})

/** Denim: fine threads, a little lighter in the middle of the leg. */
const denim = () => picture(256, 256, (pen, w, h) => {
  pen.fillStyle = '#3b5683'; pen.fillRect(0, 0, w, h)
  for (const x of [0, 0.5, 1]) {
    const worn = pen.createLinearGradient((x - 0.17) * w, 0, (x + 0.17) * w, 0)
    worn.addColorStop(0, '#6f8fbd00'); worn.addColorStop(0.5, '#6f8fbd77'); worn.addColorStop(1, '#6f8fbd00')
    if (x !== 0.5) { pen.fillStyle = worn; pen.fillRect(0, 0, w, h) }
  }
  pen.lineWidth = 1
  for (let i = -h; i < w; i += 3) { pen.strokeStyle = i % 2 ? '#ffffff16' : '#0b1a3a26'; pen.beginPath(); pen.moveTo(i, 0); pen.lineTo(i + h, h); pen.stroke() }
})

// The shape of the shirt, from the hem to the neck.
const SHIRT = [[0, -2.66, 0, 0.53, 0.41], [0, -2.63, 0, 0.59, 0.45], [0, -2.4, 0, 0.575, 0.44], [0, -2.05, 0, 0.565, 0.435], [0, -1.72, 0, 0.615, 0.465], [0, -1.48, 0, 0.62, 0.43], [0, -1.33, 0, 0.5, 0.36], [0, -1.24, 0, 0.36, 0.29], [0, -1.2, 0, 0.28, 0.24]]

/** Puts a picture on the shirt, on the back or in front. */
function onShirt(figure, folds, material, { wide, high, top, middle = 0, front = false }) {
  const curve = new THREE.CatmullRomCurve3(SHIRT.map(([, y, , w, d]) => vec(w, y, d)), false, 'catmullrom', 0.5)
  const rings = curve.getPoints(400), at = (y) => rings.reduce((a, b) => Math.abs(b.y - y) < Math.abs(a.y - y) ? b : a), way = front ? 1 : -1
  const pile = new Pile()
  pile.grid(24, 40, (u, v) => {
    const x = (u - 0.5) * wide * way + middle, y = top - v * high, ring = at(y), a = Math.asin((Math.abs(x) / ring.x) ** 1.125)
    const depth = Math.cos(a) ** (2 / 2.25) * ring.z * (1 + folds(front ? Math.sign(x) * a : Math.PI - Math.sign(x) * a, y))
    return vec(x, y, way * (depth + 0.014))
  }, () => new THREE.Color('#fff'))
  const m = pile.mesh(Object.assign(material, { transparent: true, depthWrite: false, side: THREE.DoubleSide }))
  m.name = 'name'
  figure.add(m)
}

// ---- The shirt of Fakbar Recup ----
// After the photos on fakbarrecup.be. The patches have the colours of the real ones, without the names of the brands.

const printed = (map) => new THREE.MeshStandardMaterial({ map, roughness: 0.7 })
const lines = (pen, width, color) => Object.assign(pen, { lineWidth: width, strokeStyle: color, lineCap: 'round', lineJoin: 'round' })

/** Recup's logo: thin white lines, a big R and a cup for the u. */
const recup = () => picture(1024, 440, (pen) => {
  lines(pen, 17, '#ffffff')
  pen.stroke(new Path2D('M86 100 H40 V330 H86 M290 100 H960 V330 H330 M100 396 V34 H190 C330 34 330 240 190 240 H158 L390 396'))
  pen.stroke(new Path2D('M322 220 H452 A66 66 0 1 0 436 262 M612 172 A66 66 0 1 0 612 262 M822 288 V152 H862 C930 152 930 232 862 232 H822'))
  pen.stroke(new Path2D('M672 160 L694 282 Q718 294 742 282 L764 160 M678 200 Q718 212 758 200'))
  pen.beginPath(); pen.ellipse(718, 158, 46, 11, 0, 0, 7); pen.stroke()
})

/** The patch on the chest: three circles above a frame. */
const chestPatch = () => picture(256, 176, (pen) => {
  pen.fillStyle = '#eef0f2'
  for (const [x, y, size] of [[80, 48, 32], [128, 38, 38], [176, 48, 32]]) { pen.beginPath(); pen.arc(x, y, size, 0, 7); pen.fill() }
  pen.beginPath(); pen.roundRect(6, 62, 244, 108, 10); pen.fill()
  pen.fillStyle = '#1b1c21'
  for (const [x, y, size] of [[80, 48, 23], [128, 38, 28], [176, 48, 23]]) { pen.beginPath(); pen.arc(x, y, size, 0, 7); pen.fill() }
  pen.beginPath(); pen.roundRect(18, 74, 220, 82, 5); pen.fill()
  lines(pen, 5, '#eef0f2')
  for (let x = 36; x < 232; x += 23) pen.strokeRect(x, 88, 10, 54)
})

/** The patches on the sleeves: a blue banner under a moon, and a red label with a golden edge. */
const sleevePatch = (side) => picture(192, 192, (pen) => {
  if (side < 0) {
    lines(pen, 9, '#eef0f2'); pen.beginPath(); pen.arc(100, 60, 44, -2.2, 1.2); pen.stroke()
    pen.fillStyle = '#eef0f2'; pen.fill(new Path2D('M66 112 L92 52 L108 60 L104 112 Z'))
    pen.fillStyle = '#2058b8'; pen.fill(new Path2D('M8 122 L184 104 V154 L8 172 Z'))
    lines(pen, 7, '#eef0f2'); pen.stroke(new Path2D('M34 145 L158 132'))
    return
  }
  const shape = new Path2D('M96 14 C120 44 180 30 178 74 C192 120 160 128 140 160 Q96 188 52 160 C32 128 0 120 14 74 C12 30 72 44 96 14 Z')
  pen.fillStyle = '#c42a34'; pen.fill(shape)
  lines(pen, 15, '#e2bf55'); pen.stroke(shape)
  lines(pen, 9, '#f6f3ea'); pen.stroke(new Path2D('M52 88 H140 M60 118 H132'))
})

function addSleevePatch(upper, side) {
  const pile = new Pile()
  pile.grid(12, 12, (u, v) => { const a = side * 0.95 + (u - 0.5) * 1.25; return vec(Math.sin(a) * 0.211, -0.1 - v * 0.24, Math.cos(a) * 0.219) }, () => new THREE.Color('#fff'))
  const patch = pile.mesh(Object.assign(printed(sleevePatch(side)), { transparent: true, depthWrite: false, side: THREE.DoubleSide }))
  patch.name = 'name'
  upper.add(patch)
}

/** Buttons all the way down, or worn open over another top: a colour or leopard spots. */
function addFront(figure, folds, under) {
  const map = under ? picture(192, 768, (pen, w, h) => {
    pen.fillStyle = under === 'leopard' ? '#b98650' : under; pen.fillRect(0, 0, w, h)
    if (under === 'leopard') for (let y = 0; y < h; y += 44) for (let x = 0; x < w + 40; x += 46) {
      const at = [x + (y / 44 % 2) * 23 + random(-7, 7), y + random(-7, 7)], turn = random(0, 6)
      pen.fillStyle = '#8f5c30'; pen.beginPath(); pen.ellipse(...at, 13, 10, turn, 0, 7); pen.fill()
      lines(pen, 8, '#20140e')
      for (const from of [0, 2.3, 4.4]) { pen.beginPath(); pen.ellipse(...at, 15, 12, turn, from, from + 1.4); pen.stroke() }
    }
    // The edges of the open shirt.
    lines(pen, 14, '#3a3d47'); pen.strokeRect(0, -20, w, h + 40)
  }) : picture(64, 768, (pen, w, h) => {
    pen.fillStyle = '#24262d'; pen.fillRect(6, 0, w - 12, h)
    lines(pen, 3, '#454955'); pen.stroke(new Path2D(`M8 0 V${h} M56 0 V${h}`))
    for (let y = 70; y < h; y += 134) {
      pen.fillStyle = '#7f8896'; pen.beginPath(); pen.arc(w / 2, y, 14, 0, 7); pen.fill()
      pen.fillStyle = '#2b2e36'; for (const [x, z] of [[-4, -4], [4, -4], [-4, 4], [4, 4]]) { pen.beginPath(); pen.arc(w / 2 + x, y + z, 2.2, 0, 7); pen.fill() }
    }
  })
  onShirt(figure, folds, printed(map), { wide: under ? 0.27 : 0.11, high: 1.28, top: -1.28, front: true })
}

/** Everything on the shirt of the Recup team. */
function addBar(figure, folds, person) {
  onShirt(figure, folds, printed(recup()), { wide: 0.88, high: 0.88 * 0.43, top: -1.5 })
  addFront(figure, folds, person.under)
  onShirt(figure, folds, printed(chestPatch()), { wide: 0.27, high: 0.186, top: -1.6, middle: -0.3, front: true })
}

/** The shield of Industria, which is on the back of the praesidium's shirts. */
function addShield(figure, folds) {
  const map = new THREE.TextureLoader().load(shield)
  map.colorSpace = THREE.SRGBColorSpace
  map.anisotropy = 8
  onShirt(figure, folds, new THREE.MeshStandardMaterial({ map, color: '#f6f6f4', roughness: 0.7 }), { wide: 0.66, high: 0.66 * 1.393, top: -1.47 })
}

/** The number of a running shirt, in the letters with feet of the 24-hour run. Industria's shirt has the logo under it. */
function addNumber(figure, folds, { number, print = '#f3f4f4', logo }) {
  const map = picture(384, 512, (pen, w) => {
    pen.fillStyle = print; pen.textAlign = 'center'; pen.textBaseline = 'middle'
    pen.font = 'bold 330px Georgia, "Noto Serif", "Times New Roman", serif'
    pen.fillText(number, w / 2, 170, w - 30)
  })
  if (logo) {
    const image = new Image()
    image.onload = () => {
      const pen = map.image.getContext('2d'), white = document.createElement('canvas'), one = white.getContext('2d')
      white.width = white.height = 104
      one.drawImage(image, 0, 0, 104, 104)
      one.globalCompositeOperation = 'source-in'
      one.fillStyle = '#f3f4f4'; one.fillRect(0, 0, 104, 104)
      pen.drawImage(white, 140, 336)
      pen.font = '700 44px sans-serif'
      pen.fillText('Industria', 192, 468)
      map.needsUpdate = true
    }
    image.src = mark
  }
  for (const front of [false, true]) onShirt(figure, folds, new THREE.MeshStandardMaterial({ map, roughness: 0.7 }), { wide: 0.72, high: 0.96, top: -1.46, front })
}

/** The name and the function on the front. */
function addName(figure, text, bar) {
  // Recup's shirt has only the first name.
  if (bar) text = text[0] + text.split('\n')[0].slice(1).toLowerCase()
  const name = new THREE.Mesh(new THREE.PlaneGeometry(0.4, 0.25, 12, 1), new THREE.MeshBasicMaterial({ map: label(text), transparent: true, depthWrite: false, color: '#e9ebf0' }))
  // Bent around the chest.
  const at = name.geometry.attributes.position
  for (let i = 0; i < at.count; i++) { const x = at.getX(i) * (bar ? 0.95 : 1) + (bar ? 0.32 : 0.3), k = Math.abs(x) / 0.632; at.setXYZ(i, x, at.getY(i) * (bar ? 0.95 : 1), 0.468 * Math.max(0, 1 - k ** 2.25) ** (1 / 2.25) + 0.012) }
  name.position.y = -1.68
  name.name = 'name'
  figure.add(name)
}

function* addBody(figure, person) {
  // The praesidium's own shirt, a shirt in another colour, or a running shirt with a number that can get darker towards the hem.
  const kit = person.run, suit = person.ski, plain = suit?.jacket ?? kit?.color ?? person.top, own = !plain, tshirt = (person.tshirt && !person.bar) || kit || suit
  const shirt = cloth(plain ?? '#1b1c21'), trim = cloth(person.bar && own ? '#25272e' : own ? '#2f323b' : new THREE.Color(plain).multiplyScalar(0.72)), skin = skinned({ color: person.skin })
  const fading = kit?.low ? cloth('#ffffff', picture(8, 256, (pen, w, h) => {
    const fade = pen.createLinearGradient(0, 0, 0, h)
    for (const [at, color] of [[0, kit.color], [0.35, kit.color], [0.85, kit.low]]) fade.addColorStop(at, color)
    pen.fillStyle = fade; pen.fillRect(0, 0, w, h)
  })) : shirt
  figure.add(loft([[0, -0.82, -0.02, 0.27, 0.27], [0, -1.05, -0.01, 0.255, 0.25], [0, -1.24, 0, 0.36, 0.3]], skin))
  // The shirt, with folds at the waist and under the arms.
  const folds = (a, y) => {
    const low = smooth(-1.9, -2.5, y), side = Math.abs(Math.sin(a))
    return 0.02 * low * Math.sin(a * 7 + y * 6) + 0.014 * side * Math.sin(y * 17 + Math.cos(a) * 3) * smooth(-1.5, -1.8, y)
  }
  yield
  figure.add(loft(SHIRT, fading, { fold: folds, square: 2.25, around: 80, steps: 80 }))
  yield
  if (own) (person.bar ? addBar : addShield)(figure, folds, person)
  if (kit) addNumber(figure, folds, kit)
  yield
  const hem = (y, out) => Array.from({ length: 60 }, (_, i) => { const a = i / 60 * 2 * Math.PI, c = Math.cos(a), s = Math.sin(a), k = 1 + folds(a, y); return vec(Math.sign(s) * Math.abs(s) ** 0.889 * (0.583 + out) * k, y, Math.sign(c) * Math.abs(c) ** 0.889 * (0.446 + out) * k) })
  figure.add(tube(hem(-2.55, 0.001), 0.007, kit?.low ? cloth(kit.low) : trim, true, 120))

  if (!tshirt && !person.hijab) {
    // The strip with buttons, and the collar.
    const strip = new Pile(), chest = (x, y) => vec(x, y, 0.29 + 0.18 * smooth(-1.18, -1.62, y) + 0.012 - x * x * 0.5)
    strip.grid(8, 20, (u, v) => { const p = chest(mix(-0.055, 0.055, u), mix(-1.2, -1.78, v)); p.z += 0.012 * Math.min(1, 6 * Math.min(u, 1 - u)); return p }, () => new THREE.Color('#fff'))
    if (!person.bar) figure.add(strip.mesh(trim))
    if (!person.bar) for (const y of [-1.42, -1.56, -1.7]) figure.add(mesh(ball, matte('#8b8f99', 0.35), chest(0, y).add(vec(0, 0, 0.014)), [0.02, 0.02, 0.01]))
    const collar = new Pile(), sheet = cloth(person.bar && own ? '#25272e' : own ? '#2f323b' : new THREE.Color(plain).multiplyScalar(0.72))
    sheet.side = THREE.DoubleSide
    for (const side of [-1, 1]) for (const under of [0, 1]) collar.grid(30, 10, (u, v) => {
      // From the opening in front, around the neck, to the back.
      const a = mix(0.1, Math.PI, u), tip = smooth(0.32, 0, u), bend = Math.sin(v * Math.PI * 0.62)
      const behind = smooth(0.35, 0.8, u)
      const r = mix(0.285 - 0.04 * behind, 0.405, v) + 0.035 * bend - under * 0.018, y = -1.1 - 0.07 * Math.cos(a) * 0.9 + 0.045 * bend - v * (0.13 + 0.15 * tip + 0.11 * behind) - under * 0.012
      return vec(side * Math.sin(a + tip * v * 0.32) * r * 1.03, y, Math.cos(a + tip * v * 0.32) * (r * 0.93 + tip * v * 0.075) + 0.01)
    }, () => new THREE.Color('#fff'), side > 0)
    figure.add(collar.mesh(sheet))
  } else if (tshirt && !(kit && person.hijab)) {
    figure.add(tube(Array.from({ length: 24 }, (_, i) => vec(Math.sin(i / 24 * 2 * Math.PI) * 0.325, -1.19 - 0.05 * Math.cos(i / 24 * 2 * Math.PI), Math.cos(i / 24 * 2 * Math.PI) * 0.29)), 0.035, trim, true, 60))
  }
  if (suit) {
    // The high collar and the zip of a ski jacket, and a light band around it.
    figure.add(tube(Array.from({ length: 24 }, (_, i) => vec(Math.sin(i / 24 * 2 * Math.PI) * 0.33, -1.16, Math.cos(i / 24 * 2 * Math.PI) * 0.31)), 0.1, shirt, true, 60))
    figure.add(tube([-1.2, -1.4, -1.6, -1.8, -2.1, -2.5].map((y) => vec(0, y, SHIRT.reduce((a, b) => Math.abs(b[1] - y) < Math.abs(a[1] - y) ? b : a)[4] + 0.02)), 0.014, matte('#e9ebf0', 0.5)))
    figure.add(tube(hem(-1.86, 0.03), 0.045, matte('#eef0f4', 0.7), true, 120))
  }
  if (person.scarf) addScarf(figure, person.scarf)
  if (own && !person.hijab) addName(figure, person.shirt, person.bar)
  if (person.necklace) {
    const gold = new THREE.MeshStandardMaterial({ color: person.necklace, roughness: 0.25, metalness: 0.7 })
    figure.add(tube([[-0.27, -1.12, 0.2], [-0.17, -1.24, 0.34], [0, -1.33, 0.4], [0.17, -1.24, 0.34], [0.27, -1.12, 0.2]].map((p) => vec(...p)), 0.011, gold), mesh(ball, gold, vec(0, -1.365, 0.425), [0.032, 0.04, 0.018]))
  }
  if (person.beads && !suit) for (let i = -8; i <= 8; i++) {
    const a = i * 0.13
    figure.add(mesh(ball, matte(i % 2 ? '#1c1a1b' : '#ece7dc', 0.4), vec(Math.sin(a) * 0.34, -1.2 - 0.1 * Math.cos(a), Math.cos(a) * 0.4 - 0.01), [0.025, 0.025, 0.025]))
  }
  yield
  for (const side of [-1, 1]) {
    figure.add(arm(person, side, suit ? cloth('#1c1f27') : skin, shirt, trim))
    yield
  }
  yield* addLegs(figure, person)
}

/** An arm that bends at the elbow, with a hand. */
function arm(person, side, skin, shirt, trim) {
  const upper = new THREE.Group(), lower = new THREE.Group(), hand = new THREE.Group()
  upper.position.set(side * 0.545, -1.42, 0)
  upper.rotation.z = side * 0.24
  // Long black sleeves under a running shirt.
  const covered = person.ski ? shirt : !person.hijab ? skin : person.run ? cloth('#1b1c21') : shirt
  const crease = (a, y) => 0.03 * Math.sin(y * 26 + Math.cos(a) * 2) * smooth(-0.1, -0.25, y)
  const rolled = person.bar && !person.ski && !person.run
  upper.add(loft([[-side * 0.1, 0.13, 0, 0.03, 0.05], [-side * 0.05, 0.085, 0, 0.12, 0.15], [-side * 0.01, -0.02, 0, 0.17, 0.19], [0, -0.2, 0, 0.19, 0.2], ...(rolled ? [[0, -0.4, 0, 0.2, 0.205], [0, -0.52, 0, 0.175, 0.18]] : [[0, -0.37, 0, 0.203, 0.205], [0, -0.385, 0, 0.17, 0.17]])], shirt, { fold: crease }))
  if (rolled) {
    // The sleeves are rolled up to the elbow.
    upper.add(loft([[0, -0.4, 0, 0.19, 0.195], [0, -0.41, 0, 0.222, 0.226], [0, -0.47, 0, 0.228, 0.232], [0, -0.53, 0, 0.222, 0.226], [0, -0.545, 0, 0.17, 0.17]], trim, { fold: (a, y) => 0.02 * Math.sin(a * 3 + y * 40) }))
    addSleevePatch(upper, side)
  } else if (!person.ski) upper.add(mesh(new THREE.TorusGeometry(0.197, 0.014, 10, 48).rotateX(Math.PI / 2), trim, vec(0, -0.355, 0)))
  // The baton of the relay.
  if (person.run && side === -1) hand.add(Object.assign(mesh(new THREE.CylinderGeometry(0.036, 0.036, 0.52, 12), matte('#f1f2f4', 0.5), vec(0, -0.2, 0.09)).rotateX(Math.PI / 2), { name: 'baton' }))
  if (person.run?.logo) {
    // The round white badge on the sleeve.
    const badge = mesh(new THREE.CylinderGeometry(0.075, 0.075, 0.012, 24).rotateZ(Math.PI / 2), matte('#eef0f0'), vec(side * 0.198, -0.17, 0))
    upper.add(badge)
  }
  upper.add(loft([[0, -0.3, 0, 0.135, 0.14], [0, -0.45, 0, 0.13, 0.135], [0, -0.56, 0, 0.122, 0.126]], covered), mesh(ball, covered, vec(0, -0.55, 0), [0.123, 0.123, 0.127]))
  lower.position.y = -0.55
  lower.rotation.z = -side * 0.12
  if (person.ski) {
    // The sleeve of a thick jacket, down to the glove.
    upper.add(loft([[0, -0.36, 0, 0.18, 0.18], [0, -0.42, 0, 0.19, 0.19], [0, -0.55, 0, 0.17, 0.175], [0, -0.64, 0, 0.12, 0.12]], covered))
    lower.add(loft([[0, 0.06, 0, 0.12, 0.12], [0, -0.02, 0, 0.17, 0.175], [0, -0.16, 0, 0.18, 0.185], [0, -0.3, 0, 0.15, 0.15], [0, -0.37, 0, 0.12, 0.12]], covered))
  } else lower.add(loft([[0, 0.02, 0, 0.122, 0.126], [0, -0.12, 0, 0.125, 0.128], [0, -0.28, 0, 0.1, 0.1], [0, -0.38, 0, 0.082, 0.078]], covered))
  hand.position.y = -0.4
  hand.add(loft([[0, 0.04, 0, 0.078, 0.07], [0, -0.03, 0, 0.1, 0.072], [0, -0.11, 0, 0.122, 0.07], [0, -0.17, 0, 0.115, 0.06], [0, -0.195, 0, 0.07, 0.03]], skin, { square: 2.4 }))
  // Four fingers and a thumb, a little bent.
  const finger = (x, y, long, thick, lean, bend) => {
    const f = new THREE.Group(), tip = new THREE.Group()
    f.position.set(x, y, 0)
    f.rotation.set(bend, 0, lean)
    f.add(mesh(new THREE.CapsuleGeometry(thick, long * 0.5, 6, 14), skin, vec(0, -long * 0.25, 0)))
    tip.position.y = -long * 0.5
    tip.rotation.x = bend * 1.3
    tip.add(mesh(new THREE.CapsuleGeometry(thick * 0.94, long * 0.36, 6, 14), skin, vec(0, -long * 0.18, 0)))
    f.add(tip)
    hand.add(f)
  }
  ;[[-0.086, 0.135, 0.15], [-0.03, 0.155, 0.05], [0.03, 0.15, -0.04], [0.084, 0.12, -0.14]].forEach(([x, length, lean]) => finger(side * x, -0.165, length, 0.032, -side * lean, 0.14))
  finger(-side * 0.095, -0.05, 0.14, 0.037, -side * 0.62, 0.1)
  const which = side === -1 ? '' : 'Left'
  upper.name = 'arm' + which; lower.name = 'forearm' + which; hand.name = 'hand' + which
  lower.add(hand)
  upper.add(lower)
  return upper
}

const HIP = -2.75

function* addLegs(figure, person) {
  const suit = person.ski, kit = person.run ?? suit, bare = person.run && !person.hijab, dark = kit && matte(suit?.pants ?? '#191b22', 0.9)
  const jeans = dark || new THREE.MeshStandardMaterial({ map: denim(), roughness: 0.95 }), stitch = dark || matte('#8fa9cf', 0.9), cuff = dark || matte('#6e8ab6', 0.95)
  const white = new THREE.MeshPhysicalMaterial({ color: suit ? '#2a2e38' : '#f4f4f2', roughness: 0.55, clearcoat: 0.15 }), sole = matte('#d9dce2', 0.8), grey = matte('#c9ccd3', 0.7), lace = matte('#ffffff', 0.8)
  figure.add(loft([[0, -2.5, 0, 0.56, 0.41], [0, -2.72, 0, 0.55, 0.4], [0, -2.86, 0, 0.42, 0.33], [0, -2.9, 0, 0.2, 0.2]], jeans, { square: 2.3 }))
  for (const side of [-1, 1]) {
    // A leg that turns at the hip.
    const leg = new THREE.Group(), parts = new THREE.Group()
    leg.name = side === -1 ? 'leg' : 'legLeft'
    leg.position.y = HIP
    parts.position.y = -HIP
    leg.add(parts)
    figure.add(leg)
    const x = side * 0.285, creases = (a, y) => 0.028 * Math.sin(y * 21 + Math.sin(a + side) * 2.2) * smooth(-2.95, -3.2, y)
    if (bare) {
      // Running shorts, with the leg and a sock under them.
      parts.add(loft([[x * 0.95, -2.6, 0, 0.26, 0.34], [x * 0.97, -2.85, 0, 0.262, 0.3], [x, -3, 0, 0.255, 0.285], [x, -3.01, 0, 0.2, 0.2]], dark, { steps: 40 }))
      parts.add(loft([[x, -2.9, 0, 0.18, 0.19], [x, -3.05, 0, 0.165, 0.175], [x, -3.3, 0, 0.135, 0.145]], skinned({ color: person.skin })))
      parts.add(loft([[x, -3.17, 0, 0.158, 0.168], [x, -3.2, 0, 0.16, 0.17], [x, -3.34, 0, 0.145, 0.155]], matte('#22252d', 0.95)))
    } else {
      parts.add(loft([[x * 0.95, -2.6, 0, 0.26, 0.34], [x * 0.97, -2.85, 0, 0.255, 0.29], [x, -3.05, 0, 0.225, 0.24], [x, -3.24, 0, 0.215, 0.225], [x, -3.3, 0, 0.212, 0.222]], jeans, { fold: creases, steps: 60 }))
      parts.add(mesh(new THREE.CylinderGeometry(0.226, 0.23, 0.085, 48, 1, true), Object.assign(cuff, { side: THREE.DoubleSide }), vec(x, -3.275, 0), [1, 1, 1.05]))
      // The seam at the side, and the edge of a pocket.
      parts.add(tube([[0.545, -2.68, 0], [0.545, -2.85, 0], [0.516, -3.05, 0], [0.505, -3.23, 0]].map(([sx, y, z]) => vec(side * sx, y, z)), 0.007, stitch))
    }

    yield
    // A sneaker: the sole, the upper, the toe, the tongue and the laces.
    const shoe = new THREE.Group()
    const outline = (y, grow) => (u) => { const a = u * 2 * Math.PI, s = Math.sin(a), c = Math.cos(a); return vec(s * (0.185 + grow) * (1 + 0.09 * c), y, 0.12 + c * (0.34 + grow)) }
    const wall = (rings, material) => {
      const pile = new Pile(), lines = rings.map(([y, grow, back = 0]) => [outline(y, grow), back])
      pile.grid(56, rings.length - 1, (u, v) => { const [line, back] = lines[Math.round(v * (rings.length - 1))], p = line(u); p.z -= back * Math.max(0, p.z + 0.2); return p }, () => new THREE.Color('#fff'))
      material.side = THREE.DoubleSide
      return pile.mesh(material)
    }
    shoe.add(wall([[0, -0.19], [0, -0.012], [0.02, 0.004], [0.085, 0.002], [0.1, -0.012], [0.1, -0.05]], sole))
    shoe.add(wall([[0.09, -0.012], [0.13, -0.004], [0.18, -0.018, 0.1], [0.225, -0.045, 0.3], [0.265, -0.065, 0.5], [0.3, -0.075, 0.62], [0.31, -0.09, 0.64]], white))
    shoe.add(mesh(ball, grey, vec(0, 0.105, 0.33), [0.155, 0.075, 0.125]))
    shoe.add(tube(Array.from({ length: 40 }, (_, i) => outline(0.052, 0.006)(i / 40)), 0.008, matte('#2f55a4', 0.7), true, 80))
    for (let i = 0; i < 4; i++) {
      const z = 0.285 - i * 0.052, y = 0.2 + i * 0.031
      shoe.add(tube([vec(-0.075, y - 0.018, z), vec(0, y + 0.012, z - 0.008), vec(0.075, y - 0.018, z)], 0.0125, lace, false, 12))
    }
    shoe.position.set(side * 0.29, -3.58, 0)
    shoe.rotation.y = side * 0.14
    parts.add(shoe)
    yield
  }
}

/** `simple` leaves out three quarters of the triangles. `rough` leaves out more, for people in the distance. */
export const buildFigure = (person, detail) => finished(building(person, detail))

/** The same bit by bit, so a game can go on in the meantime, and other figures can be built in between. */
export function* building(person, { simple = false, rough = false } = {}) {
  const steps = assemble(person)
  let own = [rough ? 4 : simple ? 2 : 1, 7]
  while (true) {
    [coarse, seed] = own
    const { done, value } = steps.next()
    if (done) return value
    own = [coarse, seed]
    yield
  }
}

function* assemble(person) {
  const figure = new THREE.Group(), head = new THREE.Group()
  head.name = 'head'
  yield* addFace(head, person)
  yield
  if (person.hijab) yield* addHijab(head, person.hijab)
  else {
    yield* addHair(head, person.style, person.hair, !!(person.cap || person.ski))
    if (person.style.tail) addPonytail(head, person.style, person.hair)
    if (person.cap) yield* addCap(head, person.cap)
  }
  if (person.ski) yield* addHelmet(head, person.ski.helmet)
  yield* addBeard(head, person)
  if (person.glasses) addGlasses(head, person.glasses)
  if (person.shades) {
    // Sunglasses, pushed up into the hair.
    const up = new THREE.Group()
    addGlasses(up, person.shades)
    up.rotation.x = -0.98
    up.scale.set(1.02, 1.16, 1.16)
    head.add(up)
  }
  if (person.earrings) for (const side of [-1, 1]) head.add(mesh(new THREE.TorusGeometry(0.07, 0.014, 8, 24), new THREE.MeshStandardMaterial({ color: person.earrings, roughness: 0.25, metalness: 0.7 }), vec(side * 0.96, -0.3, 0.05)))
  figure.add(head)
  yield
  yield* addBody(figure, person)
  figure.traverse((o) => { if (o.isMesh && o.name !== 'glass' && o.name !== 'name') o.castShadow = o.receiveShadow = true })
  return figure
}
