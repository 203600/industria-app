// Builds a cartoon figure out of simple shapes. people.js says how each person looks.
import * as THREE from 'three'

const HEAD = new THREE.Vector3(0.9, 1.02, 0.9)
const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v))
const smooth = (a, b, v) => { const t = clamp((v - a) / (b - a)); return t * t * (3 - 2 * t) }
const mix = (a, b, t) => a + (b - a) * t
const matte = (color, roughness = 0.75) => new THREE.MeshStandardMaterial({ color, roughness })

// Directions on the head: `az` is 0 in front and goes to ±π at the back, `el` is the height in radians.
const direction = (az, el) => new THREE.Vector3(Math.sin(az) * Math.cos(el), Math.sin(el), Math.cos(az) * Math.cos(el))

/** A point on the head, `out` in front of the skin. The cheeks are a little wider than a ball and the chin narrower. */
function onHead(az, el, out = 0) {
  const d = direction(az, el)
  const jaw = 1 - 0.1 * smooth(-0.35, -1.2, el)
  return new THREE.Vector3(d.x * (HEAD.x * jaw + out), d.y * (HEAD.y + out), d.z * (HEAD.z * mix(1, jaw, 0.6) + out))
}

/** A closed surface around the head. `place` gives the point for each direction. */
function shell(place, material, detail = 200) {
  const geometry = new THREE.SphereGeometry(1, detail, Math.round(detail * 0.7))
  const at = geometry.attributes.position
  for (let i = 0; i < at.count; i++) {
    const [x, y, z] = [at.getX(i), at.getY(i), at.getZ(i)]
    const p = place(Math.atan2(x, z), Math.asin(clamp(y, -1, 1)))
    at.setXYZ(i, p.x, p.y, p.z)
  }
  geometry.computeVertexNormals()
  return new THREE.Mesh(geometry, material)
}

function mesh(geometry, material, position, scale) {
  const m = new THREE.Mesh(geometry, material)
  if (position) m.position.copy(position)
  if (scale) m.scale.set(...scale)
  return m
}

const ball = new THREE.SphereGeometry(1, 32, 24)

/** A tube through points, for brows, mouths and glasses. */
const tube = (points, radius, material, closed = false) =>
  new THREE.Mesh(new THREE.TubeGeometry(new THREE.CatmullRomCurve3(points, closed), 40, radius, 10, closed), material)

/** Turns an object at `position` so that it lies flat on the head. */
function flat(object, position) {
  object.position.copy(position)
  object.lookAt(position.clone().multiplyScalar(2).setY(position.y * 1.6))
  return object
}

// ---- Hair ----

/** The height above which there is hair. */
function hairline(hair, az) {
  const a = Math.abs(az)
  const { front = 0.62, side = 0.02, back = -0.75, part = 0, sweep = 0, fringe = 0 } = hair
  let line = mix(front, side, smooth(0.62, 1.12, a))
  // Free around the ears.
  line += 0.28 * Math.exp(-(((a - 1.62) / 0.2) ** 2)) * (hair.long || hair.overEars ? 0 : 1)
  line = mix(line, back, smooth(1.75, 2.2, a))
  // Hair that is parted shows more of the forehead there.
  line += part * Math.exp(-(((az - sweep * 0.45) / 0.3) ** 2)) * (a < 1 ? 1 : 0)
  if (fringe && a < 1.05) line += fringe * (Math.abs(((az * 3.1 + 7 + sweep) % 1) - 0.5) - 0.25) * 1.2
  return line + sweep * az * 0.12 * (a < 1 ? 1 : 0)
}

function addHair(group, hair, color) {
  const material = matte(color, 0.62)
  const { top = 0.2, sides = 0.09, quiff = 0, waves = 0.018, strands = 26 } = hair
  const thickness = (az, el) => {
    const a = Math.abs(az)
    let t = mix(sides, top, smooth(0.35, 1.05, el))
    t += quiff * smooth(1.3, 0.2, a) * Math.exp(-(((el - 0.95) / 0.32) ** 2))
    t += waves * Math.sin(az * strands + Math.sin(el * 5) * (hair.messy ?? 1.2)) * smooth(1.5, 1.1, el)
    if (hair.messy) t += 0.05 * hair.messy * Math.sin(az * 7 + el * 9) * Math.cos(el * 8 - az * 4) * smooth(1.5, 1.2, el)
    return t
  }
  const cover = (az, el) => smooth(0, 0.11, el - hairline(hair, az))
  if (!hair.capOnly) group.add(shell((az, el) => onHead(az, el, mix(-0.12, thickness(az, el), cover(az, el))), material))

  if (hair.curls) {
    // Small balls all over the hair.
    const size = hair.curls, count = Math.round(5.2 / (size * size))
    const spots = []
    for (let i = 0; i < count; i++) {
      const y = 1 - (2 * (i + 0.5)) / count, turn = i * 2.39996
      const r = Math.sqrt(1 - y * y), az = Math.atan2(Math.sin(turn) * r, Math.cos(turn) * r), el = Math.asin(y)
      if (el - hairline(hair, az) < 0.07 || (hair.curlsOnTop && el < 0.42)) continue
      const wobble = Math.sin(i * 12.9898) * 0.5 + 0.5
      spots.push([onHead(az, el, thickness(az, el) - size * 0.25 + wobble * size * 0.35), size * (0.8 + wobble * 0.45)])
    }
    addBalls(group, spots, material)
  }
  if (hair.long) addLongHair(group, hair, material, color)
}

function addBalls(group, spots, material) {
  const balls = new THREE.InstancedMesh(new THREE.SphereGeometry(1, 12, 9), material, spots.length)
  const m = new THREE.Matrix4()
  spots.forEach(([p, s], i) => balls.setMatrixAt(i, m.makeScale(s, s, s).setPosition(p)))
  group.add(balls)
}

/** Hair that hangs behind the face, down to `long` below the middle of the head. */
function addLongHair(group, hair, material, color) {
  const rows = 40, columns = 90, open = hair.open ?? 0.95
  const positions = [], colors = [], index = []
  const from = new THREE.Color(color), to = new THREE.Color(hair.ends ?? color)
  const point = (u, v, inside) => {
    // u runs around the head from one side of the face to the other, v from the crown to the ends.
    const az = mix(open + 0.12 * Math.sin(v * 3), 2 * Math.PI - open - 0.12 * Math.sin(v * 3), u)
    const y = mix(0.55, -hair.long, v)
    const wave = (hair.wavy ?? 0.02) * Math.sin(v * 16 + Math.sin(az * 3)) + 0.018 * Math.sin(az * 30)
    const fall = smooth(0, 0.45, v), edge = Math.min(1, Math.min(u, 1 - u) * 14)
    const w = mix(0.86, 1.06, fall) - 0.12 * smooth(0.6, 1, v) + wave - (inside ? 0.13 : 0) * edge
    const depth = mix(0.82, 0.86, fall) + wave - (inside ? 0.13 : 0) * edge
    const front = Math.cos(az) > 0
    return [Math.sin(az) * w, y - 0.12 * Math.sin(az * 9) * smooth(0.85, 1, v), Math.cos(az) * (front ? depth * 0.8 : depth)]
  }
  for (const inside of [false, true]) {
    for (let r = 0; r <= rows; r++) for (let c = 0; c <= columns; c++) {
      positions.push(...point(c / columns, r / rows, inside))
      const shade = from.clone().lerp(to, smooth(0.45, 0.9, r / rows))
      colors.push(shade.r, shade.g, shade.b)
    }
  }
  const size = (rows + 1) * (columns + 1), id = (r, c, side) => side * size + r * (columns + 1) + c
  const quad = (a, b, c, d) => index.push(a, b, c, b, d, c)
  for (let r = 0; r < rows; r++) for (let c = 0; c < columns; c++) {
    quad(id(r, c, 0), id(r + 1, c, 0), id(r, c + 1, 0), id(r + 1, c + 1, 0))
    quad(id(r, c, 1), id(r, c + 1, 1), id(r + 1, c, 1), id(r + 1, c + 1, 1))
  }
  for (let c = 0; c < columns; c++) quad(id(rows, c, 0), id(rows, c, 1), id(rows, c + 1, 0), id(rows, c + 1, 1))
  const geometry = new THREE.BufferGeometry()
  geometry.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3))
  geometry.setAttribute('color', new THREE.Float32BufferAttribute(colors, 3))
  geometry.setIndex(index)
  geometry.computeVertexNormals()
  group.add(new THREE.Mesh(geometry, new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.62, side: THREE.DoubleSide })))
  if (hair.curls) {
    const spots = []
    for (let i = 0; i < 420; i++) {
      const u = (i * 0.61803) % 1, v = 0.12 + 0.9 * ((i + 0.5) / 420)
      spots.push([new THREE.Vector3(...point(u, v, false)), hair.curls * (0.75 + 0.5 * ((i * 0.37) % 1))])
    }
    addBalls(group, spots, material)
  }
}

// ---- Beard ----

/** The top of a beard, from the ears past the cheeks to under the lips. */
const beardLine = (a) => mix(-0.6, 0.02, smooth(0.32, 1.35, a))

function addBeard(group, person) {
  const { beard, hair } = person
  if (!beard) return
  const color = new THREE.Color(person.beardColor ?? hair)
  if (beard === 'stubble') return
  const material = matte(color, 0.85)
  if (beard !== 'moustache') {
    const wide = beard === 'chin' ? 0.62 : 1.45
    const out = beard === 'full' ? 0.07 : 0.05
    group.add(shell((az, el) => {
      const a = Math.abs(az)
      // Below a line from the ears, past the cheeks, to under the lips.
      const line = beardLine(a)
      const on = beard === 'goatee' ? smooth(1.08, 0.94, Math.hypot(az / 0.27, (el + 0.93) / 0.27))
        : smooth(0, 0.05, line - el) * smooth(wide + 0.1, wide, a) * smooth(-1.35, -1.15, el)
      return onHead(az, el, mix(-0.1, out, on))
    }, material, 220))
  }
  if (beard !== 'chin') {
    const thick = 0.05
    for (const side of [-1, 1]) {
      group.add(tube([0.02, 0.13, 0.25, 0.33].map((az, i) => onHead(side * az, [-0.325, -0.31, -0.36, -0.45][i], 0.012)), thick, material))
    }
  }
}

// ---- Face ----

function addFace(group, person) {
  const skin = matte(person.skin, 0.7)
  const shade = new THREE.Color(person.skin).multiplyScalar(0.82)
  const face = shell((az, el) => onHead(az, el), skin, 160)
  if (person.beard === 'stubble') {
    // Short stubble is only a darker skin.
    const at = face.geometry.attributes.position, colors = []
    const tone = new THREE.Color(person.skin), dark = tone.clone().lerp(new THREE.Color(person.beardColor ?? person.hair), 0.42)
    for (let i = 0; i < at.count; i++) {
      const p = new THREE.Vector3(at.getX(i), at.getY(i), at.getZ(i)).divide(HEAD).normalize()
      const az = Math.atan2(p.x, p.z), el = Math.asin(p.y), a = Math.abs(az)
      const lip = 0.55 * smooth(1.5, 0.5, Math.hypot(az / 0.36, (el + 0.36) / 0.09))
      const jaw = smooth(-0.04, 0.16, beardLine(a) - el) * smooth(1.6, 1.35, a)
      const c = tone.clone().lerp(dark, Math.max(lip, jaw))
      colors.push(c.r, c.g, c.b)
    }
    face.geometry.setAttribute('color', new THREE.Float32BufferAttribute(colors, 3))
    face.material = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.75 })
  }
  group.add(face)
  for (const side of [-1, 1]) {
    if (!person.hijab && !person.style.long) {
      group.add(mesh(ball, skin, new THREE.Vector3(side * 0.92, -0.03, -0.02), [0.13, 0.23, 0.17]))
      group.add(mesh(ball, matte(shade), new THREE.Vector3(side * 0.99, -0.03, 0.05), [0.06, 0.14, 0.09]))
    }
    addEye(group, person, side)
  }
  group.add(mesh(ball, matte(new THREE.Color(person.skin).lerp(new THREE.Color('#e0705a'), 0.12), 0.65), onHead(0, -0.13, 0.03), [0.105, 0.115, 0.12]))
  for (const side of [-1, 1]) {
    const cheek = new THREE.Mesh(new THREE.CircleGeometry(0.15, 24), new THREE.MeshBasicMaterial({ color: '#e8604c', transparent: true, opacity: person.blush ?? 0.13, depthWrite: false }))
    group.add(flat(cheek, onHead(side * 0.66, -0.3, 0.006)))
  }
  addMouth(group, person)
}

function addEye(group, person, side) {
  const eye = new THREE.Group()
  const lash = matte('#2a1c17')
  eye.add(mesh(ball, matte('#ffffff', 0.3), null, [0.135, 0.16, 0.05]))
  eye.add(mesh(ball, matte(person.eyes ?? '#5b3a24', 0.25), new THREE.Vector3(-side * 0.012, -0.005, 0.03), [0.108, 0.125, 0.036]))
  eye.add(mesh(ball, matte('#120d0b', 0.2), new THREE.Vector3(-side * 0.012, -0.005, 0.05), [0.068, 0.08, 0.024]))
  eye.add(mesh(ball, new THREE.MeshBasicMaterial({ color: '#ffffff' }), new THREE.Vector3(0.03, 0.05, 0.074), [0.028, 0.031, 0.01]))
  const lid = []
  for (let i = 0; i <= 8; i++) { const a = Math.PI * (0.06 + 0.88 * i / 8); lid.push(new THREE.Vector3(Math.cos(a) * 0.142, Math.sin(a) * 0.145, 0.03 + 0.02 * Math.sin(a))) }
  eye.add(tube(lid, person.lashes ? 0.026 : 0.02, lash))
  if (person.lashes) eye.add(tube([new THREE.Vector3(side * 0.135, 0.075, 0.03), new THREE.Vector3(side * 0.175, 0.11, 0.02), new THREE.Vector3(side * 0.205, 0.15, 0.0)], 0.013, lash))
  flat(eye, onHead(side * 0.355, 0.04, 0.005))
  eye.name = 'eye'
  group.add(eye)

  const brow = matte(person.brow ?? person.hair, 0.8), thick = person.brows ?? 0.03
  const lift = person.browLift ?? 0
  group.add(tube([[0.19, 0.3], [0.36, 0.34 + lift], [0.54, 0.27]].map(([az, el]) => onHead(side * az, el, 0.022)), thick, brow))
}

function addMouth(group, person) {
  const smile = person.smile ?? 0.5
  const lips = matte(person.lips ?? new THREE.Color(person.skin).lerp(new THREE.Color('#a8333a'), 0.5), 0.55)
  if (person.open) {
    // An open smile with teeth: a half moon that follows the head.
    const shape = (out, top, bottom, material) => {
      const geometry = new THREE.PlaneGeometry(1, 1, 30, 10), at = geometry.attributes.position
      for (let i = 0; i < at.count; i++) {
        const u = at.getX(i) * 2, v = at.getY(i) + 0.5
        const p = onHead(u * 0.3, mix(-0.44 + u * u * 0.075 - bottom * (1 - u * u), -0.44 + u * u * 0.075 - top * (1 - u * u), v), out)
        at.setXYZ(i, p.x, p.y, p.z)
      }
      geometry.computeVertexNormals()
      return new THREE.Mesh(geometry, material)
    }
    group.add(shape(0.012, 0, 0.17, matte('#6d1f27')))
    group.add(shape(0.02, 0.005, 0.09, matte('#ffffff', 0.35)))
    const edge = (depth) => [-1, -0.6, -0.2, 0.2, 0.6, 1].map((u) => onHead(u * 0.3, -0.44 + u * u * 0.075 - depth * (1 - u * u), 0.014))
    group.add(tube(edge(0), 0.016, lips), tube(edge(0.17), 0.02, lips))
  } else {
    group.add(tube([-1, -0.5, 0, 0.5, 1].map((u) => onHead(u * 0.22, -0.5 + (u * u - 0.4) * 0.15 * smile, 0.008)), person.lips ? 0.034 : 0.022, lips))
  }
}

function addGlasses(group, { glasses }) {
  if (!glasses) return
  const { shape = 'round', color = '#1b1b1d', thick = 0.02, top } = glasses
  const material = matte(color, 0.35)
  const [w, h, power] = shape === 'round' ? [0.245, 0.235, 2] : [0.27, 0.2, 3.6]
  for (const side of [-1, 1]) {
    const rim = (a) => {
      const c = Math.cos(a), s = Math.sin(a)
      const x = Math.sign(c) * Math.abs(c) ** (2 / power) * w, y = Math.sign(s) * Math.abs(s) ** (2 / power) * h
      return new THREE.Vector3(side * 0.32 + x, 0.04 + y, 1.0 - 0.16 * Math.abs(side * 0.32 + x) ** 2)
    }
    const ring = Array.from({ length: 28 }, (_, i) => rim((i / 28) * Math.PI * 2))
    group.add(tube(ring, thick, material, true))
    if (top) group.add(tube(Array.from({ length: 12 }, (_, i) => rim(Math.PI * (0.03 + (0.94 * i) / 11))), thick * 2, matte(top, 0.35)))
    group.add(tube([rim(side > 0 ? 0.35 : Math.PI - 0.35), new THREE.Vector3(side * 0.82, 0.1, 0.62), new THREE.Vector3(side * 0.95, 0.09, 0.05)], thick * 0.9, material))
  }
  group.add(tube([new THREE.Vector3(-0.1, 0.07, 0.99), new THREE.Vector3(0, 0.1, 1.02), new THREE.Vector3(0.1, 0.07, 0.99)], thick * 0.9, material))
}

// ---- What someone wears ----

function addHijab(group, color) {
  const material = new THREE.MeshStandardMaterial({ color, roughness: 0.85, side: THREE.DoubleSide })
  group.add(shell((az, el) => {
    // Open around the face.
    const face = Math.hypot(az / 0.86, (el + 0.02) / (el > 0 ? 0.62 : 0.98))
    const on = smooth(0.96, 1.06, face)
    const fold = 0.014 * Math.sin(az * 5 + el * 11)
    return onHead(az, el, mix(-0.14, 0.12 + fold, on))
  }, material, 220))
  // The part around the neck and over the shoulders.
  const drape = []
  for (let i = 0; i <= 16; i++) { const v = i / 16; drape.push(new THREE.Vector2(mix(0.55, 0.98, smooth(0, 1, v)) + 0.03 * Math.sin(v * 14), -0.72 - v * 0.72)) }
  const neck = new THREE.Mesh(new THREE.LatheGeometry(drape, 64), material)
  neck.scale.z = 0.78
  group.add(neck)
  group.add(tube([new THREE.Vector3(-0.66, -0.78, 0.3), new THREE.Vector3(-0.15, -1.06, 0.72), new THREE.Vector3(0.5, -1.05, 0.55), new THREE.Vector3(0.85, -1.2, 0.05)], 0.13, material))
}

function addCap(group, color) {
  const material = matte(color, 0.8)
  // Worn backwards, so the opening is in front and the peak at the back.
  group.add(shell((az, el) => {
    const on = smooth(0, 0.05, el - mix(0.5, 0.18, smooth(0.5, 2.2, Math.abs(az)))) * (1 - smooth(1, 0.9, Math.hypot(az / 0.42, (el - 0.5) / 0.3)))
    return onHead(az, el, mix(-0.1, 0.13, on))
  }, material, 220))
  const peak = mesh(ball, material, new THREE.Vector3(0, 0.1, -1.18), [0.62, 0.06, 0.5])
  peak.rotation.x = -0.3
  group.add(peak, mesh(ball, material, new THREE.Vector3(0, 1.16, 0), [0.07, 0.04, 0.07]))
  group.add(tube([-0.42, -0.2, 0, 0.2, 0.42].map((az) => onHead(az, 0.5, 0.13)), 0.045, material))
}

function label(text) {
  const canvas = document.createElement('canvas')
  canvas.width = 256; canvas.height = 128
  const pen = canvas.getContext('2d')
  pen.fillStyle = '#fff'; pen.textAlign = 'center'; pen.textBaseline = 'middle'
  let size = 64
  do pen.font = `800 ${size--}px sans-serif`; while (pen.measureText(text).width > 244)
  pen.fillText(text, 128, 64)
  const texture = new THREE.CanvasTexture(canvas)
  texture.colorSpace = THREE.SRGBColorSpace
  texture.anisotropy = 4
  return texture
}

const turned = (points, material, depth) => {
  const m = new THREE.Mesh(new THREE.LatheGeometry(new THREE.SplineCurve(points.map((p) => new THREE.Vector2(...p))).getPoints(40), 48), material)
  m.scale.z = depth
  return m
}

function addBody(figure, person) {
  const shirt = matte('#17181c', 0.85), skin = matte(person.skin, 0.7), trousers = matte('#2f4468', 0.9), shoe = matte('#f2f2f0', 0.6)
  const seam = matte('#2c2e35', 0.85)
  figure.add(mesh(new THREE.CylinderGeometry(0.3, 0.33, 0.5, 32), skin, new THREE.Vector3(0, -1.05, 0)))
  figure.add(turned([[0, -2.62], [0.5, -2.6], [0.64, -2.45], [0.64, -2.0], [0.7, -1.62], [0.62, -1.36], [0.36, -1.2], [0.3, -1.18]], shirt, 0.72))
  if (!person.tshirt && !person.hijab) {
    // The collar of the polo, open in front.
    for (const side of [-1, 1]) {
      const wing = [0.16, 0.6, 1.2, 2, 2.8, Math.PI].map((a) => new THREE.Vector3(side * Math.sin(a) * 0.37, -1.16 - 0.1 * Math.cos(a) - (a < 0.3 ? 0.06 : 0), Math.cos(a) * 0.35 + 0.02))
      figure.add(tube(wing, 0.075, seam))
    }
    for (const y of [-1.45, -1.62]) figure.add(mesh(ball, matte('#55585f'), new THREE.Vector3(0, y, 0.49 + (y < -1.5 ? 0.015 : 0)), [0.022, 0.022, 0.012]))
  } else if (person.tshirt) {
    figure.add(tube(Array.from({ length: 20 }, (_, i) => new THREE.Vector3(Math.sin(i / 20 * 2 * Math.PI) * 0.34, -1.19 - 0.05 * Math.cos(i / 20 * 2 * Math.PI), Math.cos(i / 20 * 2 * Math.PI) * 0.31)), 0.045, seam, true))
  }
  const name = new THREE.Mesh(new THREE.PlaneGeometry(0.4, 0.2), new THREE.MeshBasicMaterial({ map: label(person.shirt), transparent: true, depthWrite: false }))
  name.position.set(0.31, -1.68, 0.462)
  name.rotation.y = 0.42
  if (!person.hijab) figure.add(name)
  if (person.necklace) {
    figure.add(tube([[-0.27, -1.13, 0.2], [-0.16, -1.27, 0.36], [0, -1.35, 0.42], [0.16, -1.27, 0.36], [0.27, -1.13, 0.2]].map((p) => new THREE.Vector3(...p)), 0.013, matte(person.necklace, 0.3)))
    figure.add(mesh(ball, matte(person.necklace, 0.3), new THREE.Vector3(0, -1.38, 0.44), [0.035, 0.045, 0.02]))
  }
  for (const side of [-1, 1]) {
    const arm = new THREE.Group()
    arm.position.set(side * 0.6, -1.42, 0)
    arm.rotation.z = side * 0.26
    arm.add(mesh(new THREE.CapsuleGeometry(0.15, 0.62, 8, 20), person.hijab ? shirt : skin, new THREE.Vector3(0, -0.5, 0)))
    arm.add(mesh(new THREE.CapsuleGeometry(0.2, 0.22, 8, 24), shirt, new THREE.Vector3(0, -0.17, 0)))
    arm.add(mesh(ball, skin, new THREE.Vector3(0, -0.96, 0.02), [0.16, 0.18, 0.14]))
    arm.add(mesh(ball, skin, new THREE.Vector3(-side * 0.1, -0.9, 0.11), [0.055, 0.1, 0.06]))
    if (side === -1) arm.name = 'arm'
    figure.add(arm)
    figure.add(mesh(new THREE.CapsuleGeometry(0.235, 0.62, 8, 24), trousers, new THREE.Vector3(side * 0.28, -2.86, 0)))
    figure.add(mesh(ball, shoe, new THREE.Vector3(side * 0.29, -3.4, 0.1), [0.24, 0.16, 0.36]))
    figure.add(mesh(ball, matte('#b9bcc2'), new THREE.Vector3(side * 0.29, -3.49, 0.1), [0.25, 0.07, 0.37]))
  }
}

export function buildFigure(person) {
  const figure = new THREE.Group(), head = new THREE.Group()
  head.name = 'head'
  addFace(head, person)
  if (person.hijab) addHijab(head, person.hijab)
  else {
    addHair(head, person.style, person.hair)
    if (person.cap) addCap(head, person.cap)
  }
  addBeard(head, person)
  addGlasses(head, person)
  if (person.earrings) for (const side of [-1, 1]) head.add(mesh(new THREE.TorusGeometry(0.07, 0.014, 8, 24), matte(person.earrings, 0.3), new THREE.Vector3(side * 0.93, -0.33, 0.12)))
  figure.add(head)
  addBody(figure, person)
  return figure
}
