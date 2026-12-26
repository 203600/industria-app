// Builds a cartoon figure. people.js says how each person looks.
import * as THREE from 'three'
import shield from './shield.png'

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
  const jaw = 1 - 0.16 * smooth(-0.15, -1.15, el)
  return vec(d.x * (HEAD.x * jaw + out), d.y * (HEAD.y + out), d.z * (HEAD.z * mix(1, jaw, 0.6) + out))
}

/** How far the nose, cheeks, lips and chin stand out from a smooth head. */
function relief(az, el) {
  const a = Math.abs(az)
  if (a > 1.6) return 0
  const nose = 0.05 * bump(az, el - 0.02, 0.08, 0.17) + 0.185 * bump(az, el + 0.15, 0.1, 0.088) + 0.07 * bump(a - 0.105, el + 0.18, 0.052, 0.052)
  const eyes = -0.055 * bump(a - 0.355, el - 0.04, 0.2, 0.17)
  const brow = 0.02 * bump(a - 0.36, el - 0.3, 0.26, 0.09)
  const cheeks = 0.04 * bump(a - 0.6, el + 0.3, 0.27, 0.2)
  const mouth = 0.03 * bump(az, el + 0.46, 0.3, 0.16) - 0.022 * bump(az, el + 0.63, 0.16, 0.05)
  const chin = 0.05 * bump(az, el + 0.84, 0.24, 0.16)
  return nose + eyes + brow + cheeks + mouth + chin
}
const onFace = (az, el, out = 0) => onHead(az, el, relief(az, el) + out)

/** Collects triangles with colours into one mesh. */
class Pile {
  constructor() { this.points = []; this.colors = []; this.index = [] }

  /** A grid of `rows` × `columns` squares. `place(u, v)` gives a point, `color(u, v)` its colour. */
  grid(columns, rows, place, color, flip = false) {
    const first = this.points.length / 3
    for (let r = 0; r <= rows; r++) for (let c = 0; c <= columns; c++) {
      const p = place(c / columns, r / rows), k = color(c / columns, r / rows)
      this.points.push(p.x, p.y, p.z)
      this.colors.push(k.r, k.g, k.b)
    }
    for (let r = 0; r < rows; r++) for (let c = 0; c < columns; c++) {
      const a = first + r * (columns + 1) + c, b = a + columns + 1
      if (flip) this.index.push(a, a + 1, b, a + 1, b + 1, b); else this.index.push(a, b, a + 1, a + 1, b, b + 1)
    }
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
    geometry.setIndex(this.index)
    geometry.computeVertexNormals()
    return new THREE.Mesh(geometry, material)
  }
}

/** A closed surface around the head, with more detail in the face. `place` gives the point for each direction. */
function shell(place, color, material, detail = 200) {
  const pile = new Pile(), rows = Math.round(detail * 0.7)
  const az = (u) => { const s = u * 2 - 1; return Math.PI * (0.45 * s + 0.55 * s ** 3) }
  const el = (v) => { const s = v * 2 - 1; return -Math.PI / 2 * (0.55 * s + 0.45 * s ** 3) }
  pile.grid(detail, rows, (u, v) => place(az(u), el(v)), (u, v) => color(az(u), el(v)))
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

/** Turns an object at `position` so that it lies flat on the head. */
function flat(object, position) {
  object.position.copy(position)
  object.lookAt(position.clone().multiplyScalar(2).setY(position.y * 1.6))
  return object
}

/** A round shape through rings of [x, y, z, half width, half depth], such as a sleeve. `fold` moves the surface a little. */
function loft(rings, material, { fold = () => 0, square = 2, around = 48, steps = 48 } = {}) {
  const curves = [0, 1, 2, 3, 4].map((k) => new THREE.CatmullRomCurve3(rings.map((r, i) => vec(r[k], i / (rings.length - 1), 0)), false, 'catmullrom', 0.5))
  const at = (v) => curves.map((c) => c.getPoint(v).x)
  const pile = new Pile(), white = new THREE.Color('#fff'), levels = Array.from({ length: steps + 1 }, (_, i) => at(i / steps))
  pile.grid(around, steps, (u, v) => {
    const [x, y, z, w, d] = levels[Math.round(v * steps)], a = u * 2 * Math.PI
    const c = Math.cos(a), s = Math.sin(a), out = 1 + fold(a, y)
    return vec(x + Math.sign(s) * Math.abs(s) ** (2 / square) * w * out, y, z + Math.sign(c) * Math.abs(c) ** (2 / square) * d * out)
  }, () => white, rings[0][1] < rings.at(-1)[1])
  const m = pile.mesh(material), uv = [], normal = m.geometry.attributes.normal
  for (let r = 0; r <= steps; r++) for (let c = 0; c <= around; c++) uv.push(c / around, r / steps)
  m.geometry.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2))
  for (let r = 0; r <= steps; r++) {
    const a = r * (around + 1), b = a + around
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

function addHair(group, hair, color, covered) {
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
  group.add(shell((az, el) => onHead(az, el, mix(-0.12, thickness(az, el) * under, cover(az, el))), (az, el) => {
    if (!short) return dark
    // Very short hair: fine dots, and lighter where it fades into the skin.
    return base.clone().multiplyScalar(0.86 + 0.22 * Math.abs(Math.sin(az * 91 + Math.sin(el * 63) * 3) * Math.sin(el * 87)))
  }, material, 220))

  const pile = new Pile()
  if (curly) addCurls(pile, hair, base, (az, el) => thickness(az, el))
  else if (!short) addLocks(pile, hair, base, thickness, covered)
  if (hair.long) addLongHair(group, pile, hair, base)
  if (pile.index.length) group.add(pile.mesh(material))
}

/** Locks from the crown to the hairline, in layers like roof tiles. */
function addLocks(pile, hair, base, thickness, covered) {
  const { quiff = 0, sweep = 0, messy = 0.35, part = 0, fringe = 0, long } = hair
  const shade = () => base.clone().multiplyScalar(random(0.86, 1.14))
  const crown = direction(Math.PI - sweep * 0.5, 1.12)
  const middle = sweep * 0.45
  const layers = covered ? [[0.45, 1, 90]] : [[0.4, 1.02, 92], [0.22, 0.8, 78], [0.0, 0.58, 60]]
  for (const [from, to, count] of layers) for (let i = 0; i < count; i++) {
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

function addCurls(pile, hair, base, thickness) {
  const size = hair.curls * 0.86, count = Math.round(8.5 / (size * size))
  for (let i = 0; i < count; i++) {
    const y = 1 - (2 * (i + 0.5)) / count, turn = i * 2.39996, r = Math.sqrt(1 - y * y)
    const az = Math.atan2(Math.sin(turn) * r, Math.cos(turn) * r), el = Math.asin(y)
    if (el - hairline(hair, az) < 0.03 || (hair.curlsOnTop && el < 0.42)) continue
    curl(pile, onHead(az, el, thickness(az, el) * 0.9 + random(-0.2, 0.3) * size), size * random(0.8, 1.15), base.clone().multiplyScalar(random(0.84, 1.16)))
  }
  if (!hair.curlsOnTop) return
  // Straight and short at the sides.
  for (let i = 0; i < 110; i++) {
    const az = random(-Math.PI, Math.PI), line = hairline(hair, az), el = random(line + 0.05, 0.6)
    if (el < line + 0.05) continue
    pile.lock([0, 0.5, 1].map((s) => onHead(az, el - s * 0.2, thickness(az, el) * 0.8 + 0.01 - 0.01 * s)), 0.05, 0.02, base.clone().multiplyScalar(random(0.85, 1.1)), { steps: 5 })
  }
}

/** Hair that hangs behind the face, down to `long` below the middle of the head. */
function addLongHair(group, pile, hair, base) {
  const open = hair.open ?? 0.95, ends = new THREE.Color(hair.ends ?? base), wavy = hair.wavy ?? 0.012
  const point = (u, v, out = 0) => {
    // u runs around the head from one side of the face to the other, v from the crown to the ends.
    const az = mix(open + 0.12 * Math.sin(v * 3), 2 * Math.PI - open - 0.12 * Math.sin(v * 3), u)
    const fall = smooth(0, 0.45, v)
    const w = mix(0.86, 1.04, fall) - 0.12 * smooth(0.6, 1, v) + out, depth = mix(0.82, 0.86, fall) + out
    return vec(Math.sin(az) * w, mix(0.55, -hair.long, v), Math.cos(az) * (Math.cos(az) > 0 ? depth * 0.8 : depth))
  }
  // A closed layer behind the locks.
  const sheet = new Pile(), dark = base.clone().multiplyScalar(0.62), darkEnds = ends.clone().multiplyScalar(0.62)
  sheet.grid(60, 24, (u, v) => point(mix(0.02, 0.98, u), v * 0.94, -0.07), (u, v) => dark.clone().lerp(darkEnds, smooth(0.45, 0.9, v)))
  group.add(sheet.mesh(hairy()))

  const count = hair.curls ? 64 : 84
  for (let layer = 0; layer < 2; layer++) for (let i = 0; i < count; i++) {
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
  if (hair.curls) return
  // From the parting over the temples and down, beside the face.
  const middle = (hair.sweep ?? 0) * 0.45
  for (const side of [-1, 1]) for (let i = 0; i < 22; i++) {
    const s = i / 21, az = mix(0.98, 1.75, s) + random(-0.03, 0.03), out = mix(0.05, 0.12, random()), end = -hair.long * random(0.9, 1.04), tone = random(0.86, 1.14)
    const hang = (y, w) => { const wave = wavy * 1.4 * Math.sin(y * 9 + Math.floor(i / 5)); return vec(side * (Math.sin(az) * w + wave), y, Math.cos(az) * 0.8 + 0.12 * (1 - s) + wave) }
    const path = [onHead(middle + side * 0.04, 1.42 - s * 0.5, 0.14), onHead(middle + side * mix(0.45, 0.9, s), 0.98 - s * 0.1, 0.15 + out * 0.4), onHead(side * mix(0.86, 1.5, s), 0.5, 0.11 + out * 0.6), onHead(side * az, 0.08, 0.1 + out * 0.6)]
    for (let k = 1; k <= 6; k++) { const y = mix(-0.1, end, k / 6); path.push(hang(y, mix(1.06, 0.92, k / 6) + out * 0.5)) }
    pile.lock(path, random(0.075, 0.105), random(0.035, 0.05), base.clone().multiplyScalar(tone), { steps: 34, tipColor: ends.clone().multiplyScalar(tone), root: 0.6, blunt: 9 })
  }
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

function addBeard(group, person) {
  const { beard, hair } = person
  if (!beard || beard === 'stubble') return
  const color = new THREE.Color(person.beardColor ?? hair), dark = color.clone().multiplyScalar(0.72), material = hairy(), pile = new Pile()
  const out = beard === 'full' ? 0.055 : 0.035
  if (beard !== 'moustache') {
    group.add(shell((az, el) => onHead(az, el, mix(-0.1, relief(az, el) + out, beardAt(beard, az, el))), () => dark, material, 220))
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

function addFace(group, person) {
  const tone = new THREE.Color(person.skin), red = tint(person.skin, '#d9503f', 0.5), blush = (person.blush ?? 0.13) * 2.4
  const beard = person.beardColor ?? person.hair, stubble = tint(person.skin, beard, 0.5)
  group.add(shell((az, el) => onFace(az, el), (az, el) => {
    const a = Math.abs(az)
    const c = tone.clone().lerp(red, clamp(blush * bump(a - 0.62, el + 0.27, 0.24, 0.17) + 0.16 * bump(az, el + 0.16, 0.1, 0.09)))
    // A little darker around the eyes and beside the nose.
    c.multiplyScalar(1 - 0.1 * bump(a - 0.355, el - 0.06, 0.2, 0.17) - 0.05 * bump(a - 0.15, el + 0.17, 0.04, 0.08))
    if (person.beard === 'stubble') {
      const lip = 0.7 * smooth(1.4, 0.5, Math.hypot(az / 0.34, (el + 0.35) / 0.08)), jaw = smooth(-0.04, 0.16, beardLine(a) - el) * smooth(1.6, 1.35, a)
      const dots = 0.72 + 0.28 * Math.sin(az * 173 + Math.sin(el * 131) * 4) * Math.sin(el * 157)
      c.lerp(stubble, Math.max(lip, jaw) * dots)
    }
    return c
  }, skinned({ vertexColors: true }), 260))

  const skin = skinned({ color: person.skin })
  for (const side of [-1, 1]) {
    if (!person.hijab && !person.style.long) addEar(group, person, side)
    addEye(group, person, side, skin)
    // The nostrils.
    group.add(flat(mesh(ball, matte(tint(person.skin, '#5a1f18', 0.55)), null, [0.026, 0.015, 0.012]), onFace(side * 0.055, -0.232, -0.004)))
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

/** The coloured part of an eye. */
const iris = (color) => picture(256, 256, (pen, w) => {
  const c = w / 2, base = new THREE.Color(color), css = (k, by = 0) => '#' + k.clone().offsetHSL(0, 0, by).getHexString()
  const glow = pen.createRadialGradient(c, c, 20, c, c, c)
  glow.addColorStop(0, css(base, 0.02)); glow.addColorStop(0.55, css(base, 0.1)); glow.addColorStop(0.84, css(base, -0.04)); glow.addColorStop(1, css(tint(color, '#0a0808', 0.78)))
  pen.fillStyle = glow; pen.fillRect(0, 0, w, w)
  for (let i = 0; i < 150; i++) {
    const a = random(0, 2 * Math.PI), from = random(46, 60), to = random(80, 112)
    pen.strokeStyle = css(base, random(-0.1, 0.2)); pen.globalAlpha = 0.5; pen.lineWidth = random(1, 3)
    pen.beginPath(); pen.moveTo(c + Math.cos(a) * from, c + Math.sin(a) * from); pen.lineTo(c + Math.cos(a + 0.05) * to, c + Math.sin(a + 0.05) * to); pen.stroke()
  }
  pen.globalAlpha = 1; pen.fillStyle = '#0b0908'
  pen.beginPath(); pen.arc(c, c, 58, 0, 2 * Math.PI); pen.fill()
})

const EYE = 0.19

/** Part of a ball around the eye: `angle` from the top or the bottom. */
function lidShape(angle, top) {
  const g = new THREE.SphereGeometry(EYE * 1.09, 40, 16, 0, 2 * Math.PI, 0, angle)
  return top ? g : g.rotateX(Math.PI)
}

function addEye(group, person, side, skin) {
  const eye = new THREE.Group(), lash = matte('#1d1411', 0.6)
  eye.add(mesh(new THREE.SphereGeometry(EYE, 40, 30), new THREE.MeshPhysicalMaterial({ color: '#fbf8f5', roughness: 0.25, clearcoat: 1, clearcoatRoughness: 0.08 })))
  // The coloured part lies on the ball, a little towards the nose.
  const look = new THREE.Group(), cap = new THREE.SphereGeometry(EYE * 1.012, 40, 14, 0, 2 * Math.PI, 0, 0.8).rotateX(Math.PI / 2)
  const at = cap.attributes.position, uv = cap.attributes.uv, wide = EYE * 1.012 * Math.sin(0.8)
  for (let i = 0; i < at.count; i++) uv.setXY(i, 0.5 + at.getX(i) / wide / 2, 0.5 + at.getY(i) / wide / 2)
  look.add(new THREE.Mesh(cap, new THREE.MeshPhysicalMaterial({ map: iris(person.eyes ?? '#5b3a24'), roughness: 0.3, clearcoat: 1, clearcoatRoughness: 0.03 })))
  const light = new THREE.MeshBasicMaterial({ color: '#ffffff' })
  look.add(mesh(ball, light, vec(0.05, 0.062, EYE * 0.925), [0.026, 0.03, 0.01]), mesh(ball, light, vec(-0.045, -0.05, EYE * 0.94), [0.012, 0.013, 0.006]))
  look.rotation.y = -side * 0.27
  eye.add(look)

  // The lids. The viewer closes the upper one when the figure blinks.
  const upper = new THREE.Group(), angle = 1.26, r = EYE * 1.09
  const lidSkin = skinned({ color: tint(person.skin, '#8c3427', 0.06) })
  upper.add(mesh(lidShape(angle, true), lidSkin))
  const edge = (from, to, out = 1) => Array.from({ length: 15 }, (_, i) => { const a = mix(from, to, i / 14); return vec(Math.sin(a) * r * out * Math.sin(angle), r * out * Math.cos(angle), Math.cos(a) * r * out * Math.sin(angle)) })
  upper.add(tube(edge(-1.5, 1.5), person.lashes ? 0.021 : 0.014, lash))
  if (person.lashes) {
    const pile = new Pile(), black = new THREE.Color('#1d1411')
    for (let i = 0; i < 9; i++) {
      const a = side * mix(-0.5, 1.25, i / 8), long = mix(0.045, 0.1, i / 8)
      const p = vec(Math.sin(a) * r * Math.sin(angle), r * Math.cos(angle), Math.cos(a) * r * Math.sin(angle)), d = vec(Math.sin(a), 0, Math.cos(a))
      pile.lock([p, p.clone().addScaledVector(d, long * 0.6).add(vec(0, long * 0.15, 0)), p.clone().addScaledVector(d, long * 0.9).add(vec(side * long * 0.3, long * 0.75, 0))], 0.011, 0.011, black, { steps: 5, sides: 5, root: 1 })
    }
    upper.add(pile.mesh(hairy()))
  }
  upper.name = 'lid'
  upper.userData.open = person.lashes ? -0.56 : -0.47
  upper.rotation.x = upper.userData.open
  const lower = mesh(lidShape(1.2, false), lidSkin)
  lower.rotation.x = 0.62
  lower.scale.setScalar(0.96)
  eye.add(upper, lower)
  eye.scale.set(1, 1.1, 1)
  flat(eye, onHead(side * 0.355, 0.035, -0.112))
  group.add(eye)

  // The brow, made of small hairs.
  const color = new THREE.Color(person.brow ?? person.hair), thick = (person.brows ?? 0.03) * 1.5, lift = person.browLift ?? 0, brow = new Pile()
  const line = (s) => [mix(0.16, 0.57, s), 0.325 + lift * Math.sin(Math.PI * s) + 0.055 * Math.sin(Math.PI * Math.min(1, s * 0.85 + 0.05)) - 0.035 * s]
  brow.lock([0, 0.25, 0.5, 0.75, 1].map((s) => { const [az, el] = line(s); return onFace(side * az, el, 0.006) }), thick * 0.95, 0.018, color.clone().multiplyScalar(0.85), { root: 0.7, steps: 16 })
  for (let i = 0; i < 24; i++) {
    const s = i / 24, [az, el] = line(s), size = thick * mix(1, 0.5, s), y = el + random(-0.5, 0.35) * size
    brow.lock([0, 0.5, 1].map((t) => onFace(side * (az + 0.085 * t), y + (mix(0.05, -0.02, s)) * t, 0.02)), 0.0125, 0.011, color.clone().multiplyScalar(random(0.85, 1.15)), { steps: 4, sides: 4 })
  }
  group.add(brow.mesh(hairy()))
}

function addMouth(group, person) {
  const smile = person.smile ?? 0.5, wide = person.open ? 0.3 : 0.235
  const color = new THREE.Color(person.lips ?? tint(person.skin, '#b5414a', 0.42))
  const lips = new THREE.MeshPhysicalMaterial({ color, roughness: 0.42, clearcoat: 0.25, clearcoatRoughness: 0.4 })
  const middle = (u) => -0.475 + (u * u - 0.35) * (person.open ? 0.09 : 0.14 * smile)
  /** A lip between two lines: round in the middle and pointed at the corners. */
  const lip = (from, to, out) => {
    const pile = new Pile()
    pile.grid(36, 12, (x, y) => {
      const u = x * 2 - 1, full = Math.sqrt(Math.max(0, 1 - Math.abs(u) ** 2.4))
      return onFace(u * wide, middle(u) + mix(from(u), to(u), y) * full, out * Math.sin(Math.PI * y) * full + 0.002)
    }, () => color)
    return pile.mesh(lips)
  }
  // The upper lip has a dip in the middle.
  const bow = (u) => 0.055 - 0.016 * bump(u, 0, 0.16, 1) + 0.008 * bump(Math.abs(u) - 0.24, 0, 0.18, 1)
  lips.side = THREE.DoubleSide
  if (person.open) {
    const deep = (u) => -0.145 - 0.01 * u
    const inside = (from, to, out, material) => {
      const pile = new Pile()
      pile.grid(36, 10, (x, y) => { const u = x * 2 - 1, full = Math.sqrt(Math.max(0, 1 - Math.abs(u) ** 2.4)); return onFace(u * wide * 0.97, middle(u) + mix(from, to, y) * full, out) }, () => new THREE.Color('#fff'))
      const m = pile.mesh(material); material.side = THREE.DoubleSide
      return m
    }
    group.add(inside(0.004, -0.15, 0.003, matte('#5c1720', 0.6)), inside(-0.105, -0.15, 0.006, matte('#c9565c', 0.5)))
    // Teeth with thin lines between them.
    const teeth = inside(0.0, -0.075, 0.012, new THREE.MeshPhysicalMaterial({ color: '#fffdf8', roughness: 0.3, clearcoat: 0.6, map: picture(512, 64, (pen, w, h) => {
      pen.fillStyle = '#fff'; pen.fillRect(0, 0, w, h); pen.strokeStyle = '#d5cdc6'; pen.lineWidth = 3
      for (const x of [0.5, 0.39, 0.61, 0.3, 0.7, 0.22, 0.78, 0.15, 0.85]) { pen.beginPath(); pen.moveTo(x * w, 0); pen.lineTo(x * w, h); pen.stroke() }
    }) }))
    const uv = []
    for (let r = 0; r <= 10; r++) for (let c = 0; c <= 36; c++) uv.push(c / 36, 1 - r / 10)
    teeth.geometry.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2))
    group.add(teeth, lip(bow, () => -0.004, 0.026), lip(deep, (u) => deep(u) - 0.058, 0.03))
  } else {
    group.add(lip((u) => bow(u) * 0.9, () => 0, 0.022), lip(() => 0, () => -0.066, 0.03))
    group.add(tube([-1, -0.6, -0.2, 0.2, 0.6, 1].map((u) => onFace(u * wide * 1.03, middle(u), 0.006)), 0.0085, matte(color.clone().multiplyScalar(0.45))))
  }
  // The corners of the mouth.
  for (const side of [-1, 1]) group.add(mesh(ball, matte(tint(person.skin, '#7a2f26', 0.4)), onFace(side * wide * 1.03, middle(1), -0.004), [0.016, 0.016, 0.012]))
}

function addGlasses(group, { glasses }) {
  if (!glasses) return
  const { shape = 'round', color = '#1b1b1d', thick = 0.02, top } = glasses
  const material = new THREE.MeshPhysicalMaterial({ color, roughness: 0.3, metalness: thick < 0.018 ? 0.6 : 0, clearcoat: 0.8 })
  const glass = new THREE.MeshPhysicalMaterial({ color: '#ffffff', transparent: true, opacity: 0.1, roughness: 0.03, side: THREE.DoubleSide, depthWrite: false })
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

function addHijab(group, color) {
  const material = new THREE.MeshPhysicalMaterial({ color, roughness: 0.85, side: THREE.DoubleSide, sheen: 0.5, sheenRoughness: 0.5, sheenColor: tint(color, '#ffffff', 0.4) })
  const white = new THREE.Color('#fff')
  group.add(shell((az, el) => {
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

function addCap(group, color) {
  const material = cloth(color), white = new THREE.Color('#fff'), seam = cloth(tint(color, '#ffffff', 0.16))
  // Worn backwards, so the opening is in front and the peak at the back.
  group.add(shell((az, el) => {
    const on = smooth(0, 0.05, el - mix(0.5, 0.18, smooth(0.5, 2.2, Math.abs(az)))) * (1 - smooth(1, 0.9, Math.hypot(az / 0.42, (el - 0.5) / 0.3)))
    return onHead(az, el, mix(-0.1, 0.13, on))
  }, () => white, material, 240))
  // The seams between the six parts.
  for (const az of [0.52, 1.57, 2.62, -0.52, -1.57, -2.62]) group.add(tube([0.62, 0.85, 1.1, 1.35, 1.55].map((el) => onHead(az, el, 0.132)), 0.009, seam))
  const peak = mesh(ball, material, vec(0, 0.1, -1.18), [0.62, 0.06, 0.5])
  peak.rotation.x = -0.3
  group.add(peak, mesh(ball, material, vec(0, 1.16, 0), [0.07, 0.04, 0.07]))
  group.add(tube([-0.42, -0.2, 0, 0.2, 0.42].map((az) => onHead(az, 0.5, 0.13)), 0.045, material))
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
const SHIRT = [[0, -2.66, 0, 0.53, 0.41], [0, -2.63, 0, 0.59, 0.45], [0, -2.4, 0, 0.575, 0.44], [0, -2.05, 0, 0.565, 0.435], [0, -1.72, 0, 0.615, 0.465], [0, -1.48, 0, 0.62, 0.43], [0, -1.33, 0, 0.5, 0.36], [0, -1.22, 0, 0.35, 0.29], [0, -1.12, 0, 0.275, 0.25]]

/** The shield of Industria, which is on the back of the praesidium's shirts. */
function addShield(figure, folds) {
  const curve = new THREE.CatmullRomCurve3(SHIRT.map(([, y, , w, d]) => vec(w, y, d)), false, 'catmullrom', 0.5)
  const rings = curve.getPoints(400), at = (y) => rings.reduce((a, b) => Math.abs(b.y - y) < Math.abs(a.y - y) ? b : a)
  const wide = 0.66, high = wide * 1.393, top = -1.47, pile = new Pile()
  pile.grid(24, 40, (u, v) => {
    const x = (0.5 - u) * wide, y = top - v * high, ring = at(y), a = Math.asin((Math.abs(x) / ring.x) ** 1.125)
    const depth = Math.cos(a) ** (2 / 2.25) * ring.z * (1 + folds(Math.PI - Math.sign(x) * a, y))
    return vec(x, y, -depth - 0.014)
  }, () => new THREE.Color('#fff'))
  const uv = []
  for (let r = 0; r <= 40; r++) for (let c = 0; c <= 24; c++) uv.push(c / 24, 1 - r / 40)
  const map = new THREE.TextureLoader().load(shield)
  map.colorSpace = THREE.SRGBColorSpace
  map.anisotropy = 8
  const m = pile.mesh(new THREE.MeshStandardMaterial({ map, color: '#e3bd90', roughness: 0.7, transparent: true, depthWrite: false, side: THREE.DoubleSide }))
  m.geometry.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2))
  m.name = 'name'
  figure.add(m)
}

function addBody(figure, person) {
  const black = '#1b1c21', shirt = cloth(black), trim = cloth('#2f323b'), skin = skinned({ color: person.skin })
  figure.add(loft([[0, -0.82, -0.02, 0.27, 0.27], [0, -1.05, -0.01, 0.255, 0.25], [0, -1.24, 0, 0.36, 0.3]], skin))
  // The shirt, with folds at the waist and under the arms.
  const folds = (a, y) => {
    const low = smooth(-1.9, -2.5, y), side = Math.abs(Math.sin(a))
    return 0.02 * low * Math.sin(a * 7 + y * 6) + 0.014 * side * Math.sin(y * 17 + Math.cos(a) * 3) * smooth(-1.5, -1.8, y)
  }
  figure.add(loft(SHIRT, shirt, { fold: folds, square: 2.25, around: 80, steps: 80 }))
  addShield(figure, folds)
  const hem = (y, out) => Array.from({ length: 60 }, (_, i) => { const a = i / 60 * 2 * Math.PI, c = Math.cos(a), s = Math.sin(a), k = 1 + folds(a, y); return vec(Math.sign(s) * Math.abs(s) ** 0.889 * (0.583 + out) * k, y, Math.sign(c) * Math.abs(c) ** 0.889 * (0.446 + out) * k) })
  figure.add(tube(hem(-2.55, 0.001), 0.007, trim, true, 120))

  if (!person.tshirt && !person.hijab) {
    // The strip with buttons, and the collar.
    const strip = new Pile(), chest = (x, y) => vec(x, y, 0.29 + 0.18 * smooth(-1.18, -1.62, y) + 0.012 - x * x * 0.5)
    strip.grid(8, 20, (u, v) => { const p = chest(mix(-0.055, 0.055, u), mix(-1.2, -1.78, v)); p.z += 0.012 * Math.min(1, 6 * Math.min(u, 1 - u)); return p }, () => new THREE.Color('#fff'))
    figure.add(strip.mesh(trim))
    for (const y of [-1.42, -1.56, -1.7]) figure.add(mesh(ball, matte('#8b8f99', 0.35), chest(0, y).add(vec(0, 0, 0.014)), [0.02, 0.02, 0.01]))
    const collar = new Pile(), sheet = cloth('#2f323b')
    sheet.side = THREE.DoubleSide
    for (const side of [-1, 1]) for (const under of [0, 1]) collar.grid(30, 10, (u, v) => {
      // From the opening in front, around the neck, to the back.
      const a = mix(0.1, Math.PI, u), tip = smooth(0.32, 0, u), bend = Math.sin(v * Math.PI * 0.62)
      const behind = smooth(0.35, 0.8, u)
      const r = mix(0.285 - 0.04 * behind, 0.405, v) + 0.035 * bend - under * 0.018, y = -1.1 - 0.07 * Math.cos(a) * 0.9 + 0.045 * bend - v * (0.13 + 0.15 * tip + 0.11 * behind) - under * 0.012
      return vec(side * Math.sin(a + tip * v * 0.32) * r * 1.03, y, Math.cos(a + tip * v * 0.32) * (r * 0.93 + tip * v * 0.075) + 0.01)
    }, () => new THREE.Color('#fff'), side > 0)
    figure.add(collar.mesh(sheet))
  } else if (person.tshirt) {
    figure.add(tube(Array.from({ length: 24 }, (_, i) => vec(Math.sin(i / 24 * 2 * Math.PI) * 0.325, -1.19 - 0.05 * Math.cos(i / 24 * 2 * Math.PI), Math.cos(i / 24 * 2 * Math.PI) * 0.29)), 0.035, trim, true, 60))
  }
  const name = new THREE.Mesh(new THREE.PlaneGeometry(0.4, 0.25, 12, 1), new THREE.MeshBasicMaterial({ map: label(person.shirt), transparent: true, depthWrite: false, color: '#e9ebf0' }))
  // Bent around the chest.
  const at = name.geometry.attributes.position
  for (let i = 0; i < at.count; i++) { const x = at.getX(i) + 0.3, k = Math.abs(x) / 0.632; at.setXYZ(i, x, at.getY(i), 0.468 * Math.max(0, 1 - k ** 2.25) ** (1 / 2.25) + 0.012) }
  name.position.y = -1.68
  name.name = 'name'
  if (!person.hijab) figure.add(name)
  if (person.necklace) {
    const gold = new THREE.MeshStandardMaterial({ color: person.necklace, roughness: 0.25, metalness: 0.7 })
    figure.add(tube([[-0.27, -1.12, 0.2], [-0.17, -1.24, 0.34], [0, -1.33, 0.4], [0.17, -1.24, 0.34], [0.27, -1.12, 0.2]].map((p) => vec(...p)), 0.011, gold), mesh(ball, gold, vec(0, -1.365, 0.425), [0.032, 0.04, 0.018]))
  }
  for (const side of [-1, 1]) figure.add(arm(person, side, skin, shirt, trim))
  addLegs(figure)
}

/** An arm that bends at the elbow, with a hand. */
function arm(person, side, skin, shirt, trim) {
  const upper = new THREE.Group(), lower = new THREE.Group(), hand = new THREE.Group()
  upper.position.set(side * 0.545, -1.42, 0)
  upper.rotation.z = side * 0.24
  const long = person.hijab, covered = long ? shirt : skin
  const crease = (a, y) => 0.03 * Math.sin(y * 26 + Math.cos(a) * 2) * smooth(-0.1, -0.25, y)
  upper.add(loft([[-side * 0.1, 0.13, 0, 0.03, 0.05], [-side * 0.05, 0.085, 0, 0.12, 0.15], [-side * 0.01, -0.02, 0, 0.17, 0.19], [0, -0.2, 0, 0.19, 0.2], [0, -0.37, 0, 0.203, 0.205], [0, -0.385, 0, 0.17, 0.17]], shirt, { fold: crease }))
  upper.add(mesh(new THREE.TorusGeometry(0.197, 0.014, 10, 48).rotateX(Math.PI / 2), trim, vec(0, -0.355, 0)))
  upper.add(loft([[0, -0.3, 0, 0.135, 0.14], [0, -0.45, 0, 0.13, 0.135], [0, -0.56, 0, 0.122, 0.126]], covered), mesh(ball, covered, vec(0, -0.55, 0), [0.123, 0.123, 0.127]))
  lower.position.y = -0.55
  lower.rotation.z = -side * 0.12
  lower.add(loft([[0, 0.02, 0, 0.122, 0.126], [0, -0.12, 0, 0.125, 0.128], [0, -0.28, 0, 0.1, 0.1], [0, -0.38, 0, 0.082, 0.078]], covered))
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
  if (side === -1) { upper.name = 'arm'; lower.name = 'forearm'; hand.name = 'hand' }
  lower.add(hand)
  upper.add(lower)
  return upper
}

function addLegs(figure) {
  const jeans = new THREE.MeshStandardMaterial({ map: denim(), roughness: 0.95 }), stitch = matte('#8fa9cf', 0.9), cuff = matte('#6e8ab6', 0.95)
  const white = new THREE.MeshPhysicalMaterial({ color: '#f4f4f2', roughness: 0.55, clearcoat: 0.15 }), sole = matte('#d9dce2', 0.8), grey = matte('#c9ccd3', 0.7), lace = matte('#ffffff', 0.8)
  figure.add(loft([[0, -2.5, 0, 0.56, 0.41], [0, -2.72, 0, 0.55, 0.4], [0, -2.86, 0, 0.42, 0.33], [0, -2.9, 0, 0.2, 0.2]], jeans, { square: 2.3 }))
  for (const side of [-1, 1]) {
    const x = side * 0.285, creases = (a, y) => 0.028 * Math.sin(y * 21 + Math.sin(a + side) * 2.2) * smooth(-2.95, -3.2, y)
    figure.add(loft([[x * 0.95, -2.6, 0, 0.26, 0.34], [x * 0.97, -2.85, 0, 0.255, 0.29], [x, -3.05, 0, 0.225, 0.24], [x, -3.24, 0, 0.215, 0.225], [x, -3.3, 0, 0.212, 0.222]], jeans, { fold: creases, steps: 60 }))
    figure.add(mesh(new THREE.CylinderGeometry(0.226, 0.23, 0.085, 48, 1, true), Object.assign(cuff, { side: THREE.DoubleSide }), vec(x, -3.275, 0), [1, 1, 1.05]))
    // The seam at the side, and the edge of a pocket.
    figure.add(tube([[0.545, -2.68, 0], [0.545, -2.85, 0], [0.516, -3.05, 0], [0.505, -3.23, 0]].map(([sx, y, z]) => vec(side * sx, y, z)), 0.007, stitch))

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
    figure.add(shoe)
  }
}

export function buildFigure(person) {
  seed = 7
  const figure = new THREE.Group(), head = new THREE.Group()
  head.name = 'head'
  addFace(head, person)
  if (person.hijab) addHijab(head, person.hijab)
  else {
    addHair(head, person.style, person.hair, !!person.cap)
    if (person.cap) addCap(head, person.cap)
  }
  addBeard(head, person)
  addGlasses(head, person)
  if (person.earrings) for (const side of [-1, 1]) head.add(mesh(new THREE.TorusGeometry(0.07, 0.014, 8, 24), new THREE.MeshStandardMaterial({ color: person.earrings, roughness: 0.25, metalness: 0.7 }), vec(side * 0.96, -0.3, 0.05)))
  figure.add(head)
  addBody(figure, person)
  figure.traverse((o) => { if (o.isMesh && o.name !== 'glass' && o.name !== 'name') o.castShadow = o.receiveShadow = true })
  return figure
}
