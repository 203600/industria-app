// The ski map of Les Sybelles, drawn from the real slopes, lifts and heights. You can drag it, zoom in and tap a slope.
import { COLORS, STEP, height, high, hotel, labels, lifts, pairs, runs, wide, woods } from './resort.js'

const W = () => wide * STEP, H = () => high * STEP

/** The mountain from above, with the light from the northwest. */
function relief() {
  const twice = 2, w = wide * twice, h = high * twice, canvas = Object.assign(document.createElement('canvas'), { width: w, height: h }), pen = canvas.getContext('2d'), image = pen.createImageData(w, h)
  for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
    const x = (i + 0.5) / twice * STEP, z = (j + 0.5) / twice * STEP, e = STEP * 0.6, dx = (height(x + e, z) - height(x - e, z)) / (2 * e), dz = (height(x, z + e) - height(x, z - e)) / (2 * e)
    const light = (1 + 0.9 * (dx + dz)) / Math.hypot(1, dx, dz), k = Math.floor(j / twice) * wide + Math.floor(i / twice), shade = Math.max(0, Math.min(1.12, 0.32 + 0.68 * light))
    const [r, g, b] = woods[k] ? [186, 208, 196] : [250, 252, 255]
    // Shadows on snow are blue.
    image.data.set([Math.min(255, r * (shade * 0.72 + 0.28)), Math.min(255, g * (shade * 0.6 + 0.4)), Math.min(255, b * (shade * 0.36 + 0.64)), 255], (j * w + i) * 4)
  }
  pen.putImageData(image, 0, 0)
  return canvas
}

export class SkiMap {
  /** `bottom()` is how much of the screen is under the card. `onPick` hears which slope was tapped, `done(i)` tells if it was skied. */
  constructor(canvas, { onPick, done, bottom }) {
    Object.assign(this, { canvas, pen: canvas.getContext('2d'), onPick, done, bottom, chosen: -1, here: null, me: null, goal: null, route: null, onPlace: null, paths: runs.map(({ line }) => pairs(line)), cables: lifts.map(({ line }) => pairs(line)) })
    this.boxes = this.paths.map((path) => { const xs = path.map(([x]) => x), zs = path.map(([, z]) => z); return [Math.min(...xs), Math.max(...xs), Math.min(...zs), Math.max(...zs)] })
    const all = this.boxes, room = innerHeight * 0.45
    this.least = Math.min((innerWidth - 24) / (Math.max(...all.map((b) => b[1])) - Math.min(...all.map((b) => b[0]))), room / (Math.max(...all.map((b) => b[3])) - Math.min(...all.map((b) => b[2]))))
    this.base = relief()
    const fingers = new Map()
    let moved = 0
    canvas.addEventListener('pointerdown', (e) => { fingers.set(e.pointerId, [e.clientX, e.clientY]); canvas.setPointerCapture(e.pointerId); if (fingers.size === 1) moved = 0 })
    canvas.addEventListener('pointermove', (e) => {
      const last = fingers.get(e.pointerId)
      if (!last) return
      const other = [...fingers].find(([id]) => id !== e.pointerId)?.[1]
      if (other) this.zoom(Math.hypot(e.clientX - other[0], e.clientY - other[1]) / Math.max(20, Math.hypot(last[0] - other[0], last[1] - other[1])), (e.clientX + other[0]) / 2, (e.clientY + other[1]) / 2)
      this.x -= (e.clientX - last[0]) / this.scale / fingers.size
      this.z -= (e.clientY - last[1]) / this.scale / fingers.size
      moved += Math.hypot(e.clientX - last[0], e.clientY - last[1])
      fingers.set(e.pointerId, [e.clientX, e.clientY])
      this.moved = Date.now()
      this.draw()
    })
    const lift = (tap) => (e) => { if (fingers.delete(e.pointerId) && tap && !fingers.size && moved < 9) this.tap(e.clientX, e.clientY) }
    canvas.addEventListener('pointerup', lift(true))
    canvas.addEventListener('pointercancel', lift(false))
    canvas.addEventListener('wheel', (e) => { this.zoom(Math.exp(-e.deltaY * 0.0015), e.clientX, e.clientY); this.draw(); e.preventDefault() }, { passive: false })
  }

  /** Shows a place, zoomed in so far. */
  focus(x, z, scale) {
    this.scale = Math.max(this.least, scale)
    this.x = x
    this.z = z + this.bottom() / 2 / this.scale
    this.draw()
  }

  /** The little map in the corner: what's around you, with the north up. */
  small(canvas, x, z, turn) {
    const size = 116, sharp = Math.min(devicePixelRatio, 2.5), pen = canvas.getContext('2d'), scale = 0.16
    if (canvas.width !== Math.round(size * sharp)) canvas.width = canvas.height = Math.round(size * sharp)
    pen.setTransform(sharp, 0, 0, sharp, 0, 0)
    pen.fillStyle = '#dfe8f6'; pen.fillRect(0, 0, size, size)
    pen.drawImage(this.base, size / 2 - x * scale, size / 2 - z * scale, W() * scale, H() * scale)
    pen.lineCap = pen.lineJoin = 'round'
    const far = size / scale * 0.75, trace = (path) => { pen.beginPath(); for (const [px, pz] of path) pen.lineTo((px - x) * scale + size / 2, (pz - z) * scale + size / 2); pen.stroke() }
    pen.lineWidth = 1.5; pen.strokeStyle = '#4b5365'
    for (const path of this.cables) trace(path)
    this.paths.forEach((path, i) => { const [a, b, c, d] = this.boxes[i]; if (a > x + far || b < x - far || c > z + far || d < z - far) return; pen.lineWidth = runs[i].name ? 4 : 2; pen.strokeStyle = COLORS[runs[i].color]; trace(path) })
    this.way(pen, (px) => (px - x) * scale + size / 2, (pz) => (pz - z) * scale + size / 2, 5)
    this.house(pen, (hotel[0] - x) * scale + size / 2, (hotel[1] - z) * scale + size / 2, 0.8)
    this.arrow(pen, size / 2, size / 2, turn)
  }

  arrow(pen, x, y, turn) {
    pen.save()
    pen.translate(x, y); pen.rotate(Math.PI - turn)
    pen.beginPath(); for (const [px, py] of [[0, -12], [8, 9], [0, 4.5], [-8, 9]]) pen.lineTo(px, py)
    pen.closePath(); pen.lineWidth = 4; pen.strokeStyle = '#fff'; pen.lineJoin = 'round'; pen.stroke(); pen.fillStyle = '#d23850'; pen.fill()
    pen.restore()
  }

  house(pen, x, y, size) {
    pen.save()
    pen.translate(x, y); pen.scale(size, size)
    pen.beginPath(); pen.arc(0, 0, 13, 0, 7); pen.fillStyle = '#0a1f5c'; pen.fill(); pen.lineWidth = 2.5; pen.strokeStyle = '#fff'; pen.stroke()
    pen.beginPath(); for (const [px, py] of [[0, -7.5], [8, -0.5], [5.5, -0.5], [5.5, 6.5], [-5.5, 6.5], [-5.5, -0.5], [-8, -0.5]]) pen.lineTo(px, py)
    pen.closePath(); pen.fillStyle = '#fff'; pen.fill()
    pen.restore()
  }

  /** Goes to the chosen slope and shows it as a whole. */
  show(i) {
    this.chosen = i
    const [a, b, c, d] = this.boxes[i], room = innerHeight - this.bottom()
    this.scale = Math.max(this.least, Math.min(0.3, (innerWidth - 90) / (b - a + 1), (room - 150) / (d - c + 1)))
    this.x = (a + b) / 2
    this.z = (c + d) / 2 + this.bottom() / 2 / this.scale
    this.draw()
  }

  /** Shows all these places. */
  fit(points) {
    const xs = points.map(([x]) => x), zs = points.map(([, z]) => z), [a, b, c, d] = [Math.min(...xs), Math.max(...xs), Math.min(...zs), Math.max(...zs)], room = innerHeight - this.bottom()
    this.scale = Math.max(this.least * 0.8, Math.min(0.3, (innerWidth - 70) / (b - a + 1), Math.max(60, room - 90) / (d - c + 1)))
    this.x = (a + b) / 2
    this.z = (c + d) / 2 + this.bottom() / 2 / this.scale
    this.draw()
  }

  /** The route: a wide purple line, with dots where you walk. */
  way(pen, sx, sy, wide) {
    if (!this.route) return
    pen.lineCap = pen.lineJoin = 'round'
    for (const [color, more] of [['#fff', 5], ['#8a1fc7', 0]]) for (const { line, walk } of this.route) {
      pen.beginPath(); for (const [x, z] of line) pen.lineTo(sx(x), sy(z))
      pen.setLineDash(walk ? [1, wide * 1.7] : []); pen.lineWidth = wide + more; pen.strokeStyle = color; pen.stroke()
    }
    pen.setLineDash([])
  }

  zoom(by, sx, sy) {
    const next = Math.max(this.least * 0.8, Math.min(0.9, this.scale * by)), k = 1 / this.scale - 1 / next
    this.x += (sx - innerWidth / 2) * k
    this.z += (sy - innerHeight / 2) * k
    this.scale = next
  }

  tap(sx, sy) {
    const x = this.x + (sx - innerWidth / 2) / this.scale, z = this.z + (sy - innerHeight / 2) / this.scale
    if (this.onPlace?.(x, z, 26 / this.scale)) return
    let best = 26 / this.scale, found = -1
    this.paths.forEach((path, i) => { if (runs[i].name) for (let k = 1; k < path.length; k++) {
      const [ax, az] = path[k - 1], [bx, bz] = path[k], t = Math.max(0, Math.min(1, ((x - ax) * (bx - ax) + (z - az) * (bz - az)) / ((bx - ax) ** 2 + (bz - az) ** 2 || 1))), d = Math.hypot(ax + (bx - ax) * t - x, az + (bz - az) * t - z)
      if (d < best) { best = d; found = i }
    } })
    if (found >= 0) this.onPick(found)
  }

  draw() {
    const { canvas, pen, scale } = this, sharp = Math.min(devicePixelRatio, 2.5), w = innerWidth, h = innerHeight
    if (canvas.width !== Math.round(w * sharp) || canvas.height !== Math.round(h * sharp)) { canvas.width = Math.round(w * sharp); canvas.height = Math.round(h * sharp) }
    // Stays on the map.
    this.x = Math.max(0, Math.min(W(), this.x)); this.z = Math.max(0, Math.min(H() + this.bottom() / scale, this.z))
    const sx = (x) => (x - this.x) * scale + w / 2, sy = (z) => (z - this.z) * scale + h / 2
    pen.setTransform(sharp, 0, 0, sharp, 0, 0)
    pen.fillStyle = '#dfe8f6'; pen.fillRect(0, 0, w, h)
    pen.imageSmoothingQuality = 'high'
    pen.drawImage(this.base, sx(0), sy(0), W() * scale, H() * scale)
    pen.lineCap = pen.lineJoin = 'round'
    const trace = (path) => { pen.beginPath(); path.forEach(([x, z]) => pen.lineTo(sx(x), sy(z))) }
    pen.lineWidth = Math.max(1, Math.min(2, scale * 18)); pen.strokeStyle = '#4b5365'
    for (const path of this.cables) { trace(path); pen.stroke() }
    const full = Math.max(2, Math.min(6, scale * 28)), chosen = this.chosen >= 0
    this.paths.forEach((path, i) => { const thick = runs[i].name ? full : full * 0.5; trace(path); pen.lineWidth = thick + 1.6; pen.strokeStyle = '#ffffffcc'; pen.stroke(); pen.lineWidth = thick; pen.strokeStyle = COLORS[runs[i].color]; pen.stroke() })
    this.way(pen, sx, sy, full + 3)
    // The chosen slope, with a flag at the end.
    const own = chosen && this.paths[this.chosen], color = chosen && COLORS[runs[this.chosen].color]
    if (chosen) {
    trace(own); pen.lineWidth = full + 9; pen.strokeStyle = '#fff'; pen.stroke()
    pen.lineWidth = full + 4; pen.strokeStyle = color; pen.stroke()
    const [ax, az] = own[0].map((v, k) => k ? sy(v) : sx(v)), [bx, bz] = own.at(-1).map((v, k) => k ? sy(v) : sx(v))
    pen.beginPath(); pen.arc(ax, az, 8, 0, 7); pen.fillStyle = '#fff'; pen.fill(); pen.lineWidth = 4; pen.stroke()
    pen.fillStyle = '#14161d'; pen.fillRect(bx - 1.5, bz - 24, 3, 25)
    for (let i = 0; i < 4; i++) for (let j = 0; j < 3; j++) { pen.fillStyle = (i + j) % 2 ? '#14161d' : '#fff'; pen.fillRect(bx + 1.5 + i * 5, bz - 24 + j * 5, 5, 5) }
    }
    this.house(pen, sx(hotel[0]), sy(hotel[1]), 1)
    if (this.goal) {
      const x = sx(this.goal.x), y = sy(this.goal.z)
      pen.beginPath(); pen.moveTo(x, y); pen.bezierCurveTo(x - 4, y - 12, x - 13, y - 15, x - 13, y - 25); pen.arc(x, y - 25, 13, Math.PI, 0); pen.bezierCurveTo(x + 13, y - 15, x + 4, y - 12, x, y); pen.closePath()
      pen.fillStyle = '#8a1fc7'; pen.fill(); pen.lineWidth = 2.5; pen.strokeStyle = '#fff'; pen.stroke()
      pen.beginPath(); pen.arc(x, y - 25, 4.5, 0, 7); pen.fillStyle = '#fff'; pen.fill()
    }
    if (this.me) {
      const x = sx(this.me.x), y = sy(this.me.z)
      pen.beginPath(); pen.arc(x, y, Math.max(16, this.me.accuracy * scale), 0, 7); pen.fillStyle = '#1a73e833'; pen.fill()
      pen.beginPath(); pen.arc(x, y, 9, 0, 7); pen.fillStyle = '#1a73e8'; pen.fill(); pen.lineWidth = 3; pen.strokeStyle = '#fff'; pen.stroke()
    } else if (this.here) this.arrow(pen, sx(this.here.x), sy(this.here.z), this.here.turn)

    const taken = [], write = (text, x, y, size, color, force) => {
      pen.font = `700 ${size}px system-ui, sans-serif`
      const wide = pen.measureText(text).width / 2 + 5
      if (force) x = Math.max(wide, Math.min(w - wide, x))
      const box = [x - wide, y - size, x + wide, y + 5]
      if (!force && taken.some((b) => box[0] < b[2] && box[2] > b[0] && box[1] < b[3] && box[3] > b[1])) return
      taken.push(box)
      pen.textAlign = 'center'; pen.textBaseline = 'alphabetic'; pen.lineWidth = 4; pen.strokeStyle = '#ffffffe6'; pen.strokeText(text, x, y); pen.fillStyle = color; pen.fillText(text, x, y)
    }
    for (const { name, kind, at: [x, z] } of labels) if (kind === 'village') write(name, sx(x), sy(z), 15, '#14161d', true)
    if (chosen) { const [mx, mz] = own[Math.floor(own.length / 2)]; write(runs[this.chosen].name, sx(mx), sy(mz) - 12, 15, color, true) }
    if (scale > 0.05) for (const { name, kind, at: [x, z] } of labels) if (kind === 'peak') { pen.fillStyle = '#4b5365'; pen.beginPath(); pen.moveTo(sx(x), sy(z) - 9); pen.lineTo(sx(x) + 6, sy(z)); pen.lineTo(sx(x) - 6, sy(z)); pen.fill(); write(`${name} ${Math.round(height(x, z))} m`, sx(x), sy(z) + 14, 11.5, '#3a4152') }
    // The names of the slopes come when you zoom in, and a tick for the ones you skied.
    this.paths.forEach((path, i) => {
      const [x, z] = path[Math.floor(path.length / 2)], px = sx(x), py = sy(z)
      if (px < -50 || px > w + 50 || py < 0 || py > h || i === this.chosen || !runs[i].name) return
      if (scale > 0.085) write(runs[i].name + (this.done(i) ? ' ✓' : ''), px, py - 6, 12.5, COLORS[runs[i].color])
      else if (this.done(i)) write('✓', px, py - 4, 14, COLORS[runs[i].color])
    })
    if (scale > 0.13) for (const { name, line: [a, b, c, d] } of lifts) write(name, sx((a + c) / 2), sy((b + d) / 2), 11.5, '#4b5365')
  }
}
