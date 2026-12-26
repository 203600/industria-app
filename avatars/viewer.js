// Shows one figure. The apps load this page once and call show() with the key of a person.
import * as THREE from 'three'
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js'
import { buildFigure } from './figure.js'
import './game.js'

let renderer, scene, camera, figure, turn = 0, speed = 0.35, dragged = false, waved = 0

function start() {
  renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: !!window.still })
  renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2.5))
  renderer.toneMapping = THREE.NeutralToneMapping
  renderer.shadowMap.enabled = true
  renderer.shadowMap.type = THREE.PCFSoftShadowMap
  document.body.append(renderer.domElement)
  scene = new THREE.Scene()
  // Soft light from all around, a sun with shadows, and a light from behind for the outline.
  const light = new THREE.PMREMGenerator(renderer)
  scene.environment = light.fromScene(new RoomEnvironment(), 0.04).texture
  scene.environmentIntensity = 0.55
  light.dispose()
  scene.add(new THREE.HemisphereLight('#ffffff', '#d9b8a8', 0.9))
  const sun = new THREE.DirectionalLight('#fff1e0', 2.1), rim = new THREE.DirectionalLight('#cfe0ff', 1.6)
  sun.position.set(2.6, 3.4, 5.2)
  sun.target.position.set(0, -1.2, 0)
  sun.castShadow = true
  sun.shadow.mapSize.set(2048, 2048)
  sun.shadow.radius = 5
  sun.shadow.normalBias = 0.025
  sun.shadow.bias = -0.0004
  Object.assign(sun.shadow.camera, { left: -2.6, right: 2.6, top: 3.2, bottom: -3.2, near: 0.5, far: 14 })
  rim.position.set(-4, 3, -4)
  scene.add(sun, sun.target, rim)
  addGround()
  camera = new THREE.PerspectiveCamera(24, 1, 0.1, 100)
  addEventListener('resize', fit)
  fit()

  let last = null, moved = 0
  const canvas = renderer.domElement
  canvas.style.touchAction = 'pan-y'
  canvas.addEventListener('pointerdown', (e) => { last = e.clientX; moved = 0; canvas.setPointerCapture(e.pointerId) })
  canvas.addEventListener('pointermove', (e) => {
    if (last === null) return
    turn += (e.clientX - last) * 0.012
    speed = (e.clientX - last) * 0.25
    moved += Math.abs(e.clientX - last)
    last = e.clientX
    dragged = true
  })
  const end = () => { if (last !== null && moved < 6) waved = performance.now(); last = null }
  canvas.addEventListener('pointerup', end)
  canvas.addEventListener('pointercancel', () => { last = null })
  let before = performance.now()
  if (!window.still) renderer.setAnimationLoop((now) => {
    const step = Math.min(0.05, (now - before) / 1000)
    before = now
    if (last === null) {
      turn += speed * step
      if (dragged) speed *= Math.exp(-2.2 * step)
    }
    draw(now)
  })
}

/** A soft shadow under the feet. */
function addGround() {
  const canvas = document.createElement('canvas')
  canvas.width = canvas.height = 128
  const pen = canvas.getContext('2d'), fade = pen.createRadialGradient(64, 64, 8, 64, 64, 64)
  fade.addColorStop(0, 'rgba(20, 24, 40, 0.42)'); fade.addColorStop(0.5, 'rgba(20, 24, 40, 0.16)'); fade.addColorStop(1, 'rgba(20, 24, 40, 0)')
  pen.fillStyle = fade; pen.fillRect(0, 0, 128, 128)
  const ground = new THREE.Mesh(new THREE.PlaneGeometry(2.5, 1.5), new THREE.MeshBasicMaterial({ map: new THREE.CanvasTexture(canvas), transparent: true, depthWrite: false }))
  ground.rotation.x = -Math.PI / 2
  ground.position.set(0, -3.6, 0.08)
  scene.add(ground)
}

function fit() {
  const [w, h] = [innerWidth || 300, innerHeight || 300]
  renderer.setSize(w, h)
  camera.aspect = w / h
  // The whole figure, from the hair to the shoes.
  const distance = Math.max(5.3 / (2 * Math.tan(0.2094)), 3.1 / (2 * Math.tan(0.2094) * camera.aspect))
  camera.position.set(0, -0.75, distance)
  camera.lookAt(0, -1.1, 0)
  camera.updateProjectionMatrix()
}

function draw(now) {
  if (!figure) return
  figure.rotation.y = turn
  figure.position.y = Math.sin(now / 700) * 0.02
  figure.getObjectByName('head').rotation.z = Math.sin(now / 1300) * 0.025
  const blink = Math.max(0, 1 - Math.abs((now % 3700) - 110) / 90)
  figure.traverse((o) => { if (o.name === 'eye') o.scale.y = 1 - blink * 0.88 })
  // A tap makes the figure wave.
  const t = (now - waved) / 1000, arm = figure.getObjectByName('arm')
  const up = waved && t < 1.9 ? Math.min(1, t * 4, (1.9 - t) * 4) : 0
  const ease = up * up * (3 - 2 * up)
  arm.rotation.z = -0.24 - ease * 1.45
  figure.getObjectByName('forearm').rotation.z = 0.12 - ease * (1.05 + 0.32 * Math.sin(t * 12))
  // The palm turns to the front.
  figure.getObjectByName('hand').rotation.y = ease * Math.PI
  renderer.render(scene, camera)
}

/** Shows the figure that `look` describes, see people.js. Gives false when this phone can't show 3D. */
window.show = (look) => {
  try { if (!renderer) start() } catch { return false }
  if (figure) {
    scene.remove(figure)
    figure.traverse((o) => { if (o.geometry && o.geometry.type !== 'SphereGeometry') o.geometry.dispose(); o.material?.map?.dispose(); o.material?.dispose() })
  }
  figure = buildFigure(look)
  scene.add(figure)
  turn = -0.35; speed = 0.35; dragged = false
  waved = performance.now() + 400
  if (window.still) draw(1000)
  return true
}
/** Only the head and shoulders, for a still picture. */
window.portrait = (look) => {
  window.show(look)
  turn = 0.32; waved = 0
  camera.position.set(0, 0.1, 9.6)
  camera.lookAt(0, -0.2, 0)
  draw(1000)
}
