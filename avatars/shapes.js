// Simple shapes and drawn pictures, for the game.
import * as THREE from 'three'
import { mergeGeometries } from 'three/addons/utils/BufferGeometryUtils.js'

/** Does everything that is left of something that is made bit by bit, and gives what it makes. */
export function finished(steps) {
  while (true) {
    const { done, value } = steps.next()
    if (done) return value
  }
}

/** Collects shapes with a colour, and makes one mesh of them. */
export class Shapes {
  constructor() { this.parts = [] }

  add(geometry, color, [x = 0, y = 0, z = 0] = [], [rx = 0, ry = 0, rz = 0, order = 'XYZ'] = []) {
    // With an index, corners that touch are only worked out once.
    const part = geometry.index ? geometry : geometry.setIndex(Array.from({ length: geometry.attributes.position.count }, (_, i) => i))
    part.applyMatrix4(new THREE.Matrix4().makeRotationFromEuler(new THREE.Euler(rx, ry, rz, order)).setPosition(x, y, z))
    const c = new THREE.Color(color), n = part.attributes.position.count, colors = new Float32Array(n * 3)
    for (let i = 0; i < n; i++) c.toArray(colors, i * 3)
    part.setAttribute('color', new THREE.BufferAttribute(colors, 3))
    part.deleteAttribute('uv')
    this.parts.push(part)
    return this
  }

  box(w, h, d, color, at, turn) { return this.add(new THREE.BoxGeometry(w, h, d), color, at, turn) }
  rod(r, long, color, at, turn, sides = 10) { return this.add(new THREE.CylinderGeometry(r, r, long, sides), color, at, turn) }

  /** A rod from one point to another. */
  link(a, b, r, color, sides = 8) {
    const from = new THREE.Vector3(...a), to = new THREE.Vector3(...b), long = from.distanceTo(to)
    const q = new THREE.Quaternion().setFromUnitVectors(new THREE.Vector3(0, 1, 0), to.clone().sub(from).normalize()), e = new THREE.Euler().setFromQuaternion(q)
    return this.add(new THREE.CylinderGeometry(r, r, long, sides, 1, sides < 6), color, from.lerp(to, 0.5).toArray(), [e.x, e.y, e.z])
  }

  geometry() { return mergeGeometries(this.parts) }
}

/** A picture that is drawn when the page opens. */
export function drawn(width, height, draw) {
  const canvas = document.createElement('canvas')
  canvas.width = width; canvas.height = height
  draw(canvas.getContext('2d'), width, height)
  const map = new THREE.CanvasTexture(canvas)
  map.colorSpace = THREE.SRGBColorSpace
  map.anisotropy = 8
  return map
}

/** The parts of a figure that move in the games. */
const MOVING = new Set(['head', 'eye', 'arm', 'armLeft', 'forearm', 'forearmLeft', 'hand', 'handLeft', 'leg', 'legLeft', 'baton'])

/**
 * Joins the still parts of a figure that look alike, so a phone has far fewer things to draw. Nothing looks different.
 * Pictures and glass stay as they are.
 */
export const joined = (figure) => finished(joining(figure))

/** The same bit by bit. */
export function* joining(figure) {
  figure.updateMatrixWorld(true)
  const piles = new Map()
  figure.traverse((mesh) => {
    const m = mesh.material
    if (!mesh.isMesh || mesh.children.length || m.map || m.transparent || MOVING.has(mesh.name)) return
    let home = mesh.parent
    while (home !== figure && !MOVING.has(home.name)) home = home.parent
    const key = [home.id, m.type, m.side, m.flatShading, m.roughness, m.metalness, m.clearcoat, m.sheen, m.sheenRoughness, m.sheen ? m.sheenColor.getHexString() : '', m.emissive?.getHexString()].join()
    if (!piles.has(key)) piles.set(key, { home, meshes: [] })
    piles.get(key).meshes.push(mesh)
  })
  for (const { home, meshes } of piles.values()) {
    if (meshes.length < 2) continue
    yield
    const back = home.matrixWorld.clone().invert(), parts = meshes.map((mesh) => {
      const from = mesh.geometry, { position, normal, color } = from.attributes, count = position.count, to = new THREE.BufferGeometry(), paint = new Float32Array(count * 3), c = new THREE.Color()
      for (let i = 0; i < count; i++) {
        c.copy(mesh.material.color)
        if (mesh.material.vertexColors && color) c.multiply(new THREE.Color().fromBufferAttribute(color, i))
        c.toArray(paint, i * 3)
      }
      to.setAttribute('position', position.clone())
      to.setAttribute('normal', normal.clone())
      to.setAttribute('color', new THREE.BufferAttribute(paint, 3))
      const matrix = back.clone().multiply(mesh.matrixWorld), index = from.index ? Array.from(from.index.array) : Array.from({ length: count }, (_, i) => i)
      // A mirrored part has its triangles the other way around.
      if (matrix.determinant() < 0) for (let i = 0; i < index.length; i += 3) [index[i], index[i + 1]] = [index[i + 1], index[i]]
      to.setIndex(index)
      return to.applyMatrix4(matrix)
    })
    const material = meshes[0].material.clone()
    material.color.set('#ffffff')
    material.vertexColors = true
    for (const mesh of meshes) { mesh.removeFromParent(); mesh.geometry.dispose() }
    home.add(new THREE.Mesh(mergeGeometries(parts), material))
  }
  return figure
}

/** Gives back the memory of a figure that isn't needed any more. */
export function forget(figure) {
  figure.traverse((o) => { if (o.isMesh) { o.geometry.dispose(); o.material.map?.dispose(); o.material.dispose() } })
}
