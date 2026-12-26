// Shows one figure. The apps load this page once and call show() with the key of a person.
import * as THREE from 'three'
import { buildFigure } from './figure.js'

let renderer, scene, camera, figure, turn = 0, speed = 0.35, dragged = false, waved = 0

function start() {
  renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: !!window.still })
  renderer.setPixelRatio(Math.min(window.devicePixelRatio, 3))
  renderer.toneMapping = THREE.NoToneMapping
  document.body.append(renderer.domElement)
  scene = new THREE.Scene()
  scene.add(new THREE.HemisphereLight('#ffffff', '#b9a79c', 2.1))
  const sun = new THREE.DirectionalLight('#fff4e6', 1.9), rim = new THREE.DirectionalLight('#cfe0ff', 1.3)
  sun.position.set(2.5, 3.5, 5)
  rim.position.set(-4, 3, -4)
  scene.add(sun, rim)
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
  const blink = now % 3700 < 130 ? 0.08 : 1
  figure.traverse((o) => { if (o.name === 'eye') o.scale.y = blink })
  // A tap makes the figure wave.
  const t = (now - waved) / 1000, arm = figure.getObjectByName('arm')
  const up = waved && t < 1.9 ? Math.min(1, t * 4, (1.9 - t) * 4) : 0
  arm.rotation.z = -0.26 - up * (2.2 + 0.28 * Math.sin(t * 13))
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
  camera.lookAt(0, -0.22, 0)
  draw(1000)
}
