// Simple shapes and drawn pictures, for the game.
import * as THREE from 'three'
import { mergeGeometries } from 'three/addons/utils/BufferGeometryUtils.js'

/** Collects shapes with a colour, and makes one mesh of them. */
export class Shapes {
  constructor() { this.parts = [] }

  add(geometry, color, [x = 0, y = 0, z = 0] = [], [rx = 0, ry = 0, rz = 0, order = 'XYZ'] = []) {
    const part = geometry.index ? geometry.toNonIndexed() : geometry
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
