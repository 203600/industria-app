// The route planner for Les Sybelles: from where you are to a slope, a lift or a village, with what's closed left out. For in the game, and for on the mountain.
// The ways are found in route.js. The app tells where the phone is, only after someone asked for it.
import { LEVELS, Routes, place } from './route.js'
import { tellApp } from './students.js'

const WORDS = {
  en: {
    plan: 'Plan a route', from: 'From', to: 'To', pick: 'Choose where to go', search: 'Search a slope, lift or village', hardest: 'Hardest slope', me: 'Where I am now', here: 'Here in the game', hotel: 'Hotel', village: 'village', peak: 'peak', lift: 'lift',
    colors: { green: 'Green', blue: 'Blue', red: 'Red', black: 'Black' }, min: 'min', hour: 'h', about: (time, lifts) => `About ${time}, ${lifts} ${lifts === 1 ? 'lift' : 'lifts'}`, walk: 'Walk or slide', closed: 'Closed', shut: (name) => `${name} is closed`, open: (name) => `${name} is open again`,
    home: (time, lifts) => `From there back to the hotel: about ${time}, ${lifts} ${lifts === 1 ? 'lift' : 'lifts'}.`, noHome: 'From there I find no way back to the hotel with these choices.', there: 'You’re already there.',
    none: 'I find no way there with these choices.', easiest: (color) => `Show with ${color} slopes`, unrated: 'This route has a connection without a colour. It can be steeper than it looks.', play: 'Ski it in the game', guide: 'Guide me on the mountain', status: 'What’s open today?',
    warn: 'The app doesn’t know what’s open. Tap ✕ next to a slope or lift that’s closed. Times are estimates. Lifts close in the afternoon, so check the last ride up. The signs and the resort’s own map always come first.',
    tap: 'You can also tap the map.', looking: 'Looking for where you are…', denied: 'The app may not use your location. You can allow it in the settings of your phone.', off: 'Your location is turned off on this phone.', away: 'You’re not in Les Sybelles now, so choose another start.',
    now: 'Now', next: 'Then', left: (m) => `${m} m to go`, lost: 'You left the route, so I made a new one.', arrived: (name) => `You’re there: ${name}`, steps: 'All steps', stop: 'Stop', back: 'Go back', close: 'Close', route: 'Route here', rough: (m) => `Your location is only known to about ${m} m.`, sun: 'Your screen stays on. Stop at the side of the slope before you look.',
  },
  nl: {
    plan: 'Plan een route', from: 'Van', to: 'Naar', pick: 'Kies waar je heen wilt', search: 'Zoek een piste, lift of dorp', hardest: 'Moeilijkste piste', me: 'Waar ik nu ben', here: 'Hier in het spel', hotel: 'Hotel', village: 'dorp', peak: 'top', lift: 'lift',
    colors: { green: 'Groen', blue: 'Blauw', red: 'Rood', black: 'Zwart' }, min: 'min', hour: 'u', about: (time, lifts) => `Ongeveer ${time}, ${lifts} ${lifts === 1 ? 'lift' : 'liften'}`, walk: 'Stap of glijd', closed: 'Gesloten', shut: (name) => `${name} is gesloten`, open: (name) => `${name} is weer open`,
    home: (time, lifts) => `Van daar terug naar het hotel: ongeveer ${time}, ${lifts} ${lifts === 1 ? 'lift' : 'liften'}.`, noHome: 'Van daar vind ik met deze keuzes geen weg terug naar het hotel.', there: 'Je bent er al.',
    none: 'Met deze keuzes vind ik geen weg.', easiest: (color) => `Toon met ${color.toLowerCase()}e pistes`, unrated: 'Deze route heeft een verbinding zonder kleur. Die kan steiler zijn dan ze lijkt.', play: 'Ski ze in het spel', guide: 'Begeleid me op de berg', status: 'Wat is er vandaag open?',
    warn: 'De app weet niet wat open is. Tik op ✕ naast een piste of lift die gesloten is. De tijden zijn schattingen. Liften sluiten in de namiddag, dus kijk wanneer je laatst naar boven kunt. De borden en de kaart van het skigebied gaan altijd voor.',
    tap: 'Je kunt ook op de kaart tikken.', looking: 'Zoeken waar je bent…', denied: 'De app mag je locatie niet gebruiken. Je kunt dat toestaan in de instellingen van je gsm.', off: 'Je locatie staat uit op deze gsm.', away: 'Je bent nu niet in Les Sybelles, dus kies een ander begin.',
    now: 'Nu', next: 'Daarna', left: (m) => `nog ${m} m`, lost: 'Je ging van de route af, dus ik maakte een nieuwe.', arrived: (name) => `Je bent er: ${name}`, steps: 'Alle stappen', stop: 'Stop', back: 'Terug', close: 'Sluiten', route: 'Route hierheen', rough: (m) => `Je locatie is maar tot op ongeveer ${m} m bekend.`, sun: 'Je scherm blijft aan. Stop aan de kant van de piste voor je kijkt.',
  },
  fr: {
    plan: 'Planifier un itinéraire', from: 'De', to: 'Vers', pick: 'Choisis où aller', search: 'Cherche une piste, une remontée ou un village', hardest: 'Piste la plus dure', me: 'Où je suis', here: 'Ici dans le jeu', hotel: 'Hôtel', village: 'village', peak: 'sommet', lift: 'remontée',
    colors: { green: 'Vert', blue: 'Bleu', red: 'Rouge', black: 'Noir' }, min: 'min', hour: 'h', about: (time, lifts) => `Environ ${time}, ${lifts} ${lifts === 1 ? 'remontée' : 'remontées'}`, walk: 'Marche ou glisse', closed: 'Fermé', shut: (name) => `${name} : fermé`, open: (name) => `${name} : de nouveau ouvert`,
    home: (time, lifts) => `De là, retour à l’hôtel : environ ${time}, ${lifts} ${lifts === 1 ? 'remontée' : 'remontées'}.`, noHome: 'De là, je ne trouve pas de retour à l’hôtel avec ces choix.', there: 'Tu y es déjà.',
    none: 'Je ne trouve pas d’itinéraire avec ces choix.', easiest: (color) => `Montrer jusqu’au niveau ${color.toLowerCase()}`, unrated: 'Cet itinéraire a une liaison sans couleur. Elle peut être plus raide qu’elle n’en a l’air.', play: 'Le skier dans le jeu', guide: 'Guide-moi en montagne', status: 'Qu’est-ce qui est ouvert ?',
    warn: 'L’appli ne sait pas ce qui est ouvert. Touche ✕ à côté d’une piste ou d’une remontée fermée. Les durées sont des estimations. Les remontées ferment l’après-midi : vérifie la dernière montée. Les panneaux et le plan de la station passent toujours en premier.',
    tap: 'Tu peux aussi toucher le plan.', looking: 'Recherche de ta position…', denied: 'L’appli ne peut pas utiliser ta position. Tu peux l’autoriser dans les réglages du téléphone.', off: 'La localisation est désactivée sur ce téléphone.', away: 'Tu n’es pas aux Sybelles, choisis un autre départ.',
    now: 'Maintenant', next: 'Ensuite', left: (m) => `encore ${m} m`, lost: 'Tu as quitté l’itinéraire, j’en ai fait un nouveau.', arrived: (name) => `Tu y es : ${name}`, steps: 'Toutes les étapes', stop: 'Arrêter', back: 'Retour', close: 'Fermer', route: 'Itinéraire ici', rough: (m) => `Ta position n’est connue qu’à environ ${m} m.`, sun: 'Ton écran reste allumé. Arrête-toi au bord de la piste avant de regarder.',
  },
}
/** The resort's own page with what's open. */
const STATUS = 'https://www.sybelles.ski/en/live/opening-slopes-and-lifts'
export const PLANNER = `
.field { font: inherit; font-weight: 700; display: grid; grid-template-columns: 46px 1fr; align-items: center; gap: 6px; width: 100%; min-height: 48px; margin: 0 0 8px; padding: 4px 14px; border: 0; border-radius: 14px; background: #fff; color: #14161d; text-align: left } .field small { font-weight: 500; font-size: 14px; color: #5a6275 }
.levels { display: flex; gap: 6px; margin: 0 0 12px } .levels button { flex: 1; font: inherit; font-size: 14px; font-weight: 700; min-height: 44px; border: 2px solid transparent; border-radius: 14px; color: #fff; opacity: .5 } .levels button[aria-pressed=true] { opacity: 1; border-color: #fff }
.steps { list-style: none; margin: 0 0 10px; padding: 0 } .steps li { display: flex; align-items: center; border-top: 1px solid #ffffff24 }
.steps button { font: inherit; color: #fff; background: none; border: 0; min-height: 48px } .steps .go { flex: 1; min-width: 0; display: flex; align-items: center; gap: 9px; padding: 6px 0; text-align: left; font-weight: 700; font-size: 16px } .steps .go small { margin-left: auto; flex: none; font-weight: 500; font-size: 13px; color: #d5dbea }
.dot { display: inline-block; vertical-align: -2px }
.steps .shut { flex: none; width: 48px; font-size: 17px; color: #c3cadb } .dot.foot { width: 20px; height: 20px; border: 0; background: none; font-size: 15px; line-height: 20px; text-align: center }
#card input { font: inherit; box-sizing: border-box; width: 100%; min-height: 48px; margin: 0 0 8px; padding: 0 14px; border: 0; border-radius: 14px; background: #fff; color: #14161d }
.now { display: flex; align-items: center; gap: 10px; margin: 0 0 6px; font-size: 24px; font-weight: 800; line-height: 1.2 } .dot.big { width: 22px; height: 22px; min-height: 0 } .big.slim { min-height: 44px; font-size: 15px }`

/**
 * `ski` is what the game gives: { page, button, dot, show, atlas, map, net, nameOf, runs, lifts, labels, hotel, height, spot, close, play, lang, times }.
 * The hardest colour is kept with the slopes that are done.
 */
const LEVEL = '(hardest)'
export function planner(ski) {
  const words = WORDS[ski.lang] ?? WORDS.en, { page, button, dot, show, atlas, map, nameOf, runs, lifts, labels, hotel, spot, times } = ski
  const routes = new Routes({ runs, lifts }, ski.net.ways, ski.height), closed = new Set()
  let from = null, to = null, hardest = LEVELS[times[LEVEL] ?? 1], route = null, active = '', me = null, live = null, waiting = null, note = ''

  // ---- Places ----
  const clock = (time) => { const all = Math.max(1, Math.round(time / 60)); return all < 60 ? `${all} ${words.min}` : `${Math.floor(all / 60)} ${words.hour} ${String(all % 60).padStart(2, '0')}` }
  const arrow = () => page('span', { className: 'dot lift', textContent: '↑' }), icon = ({ run, lift }) => run !== undefined ? dot(runs[run].color) : lift !== undefined ? arrow() : page('span', { className: 'dot foot', textContent: '' })
  const once = (list) => list.filter(({ name }, i) => list.findIndex((one) => one.name === name) === i)
  const slope = (run) => { const { x, z } = ski.net.ways[run].at(0); return { id: `run ${run}`, name: nameOf(run), run, x, z, near: 60, kind: ski.short[runs[run].kind], icon: () => dot(runs[run].color) } }
  const up = (lift) => { const [x, z] = lifts[lift].line; return { id: `lift ${lift}`, name: lifts[lift].name, lift, x, z, near: 45, kind: words.lift, icon: arrow } }
  const sign = (textContent) => () => page('span', { className: 'dot foot', textContent })
  const home = { id: 'hotel', name: words.hotel, x: hotel[0], z: hotel[1], near: 600, icon: sign('⌂') }, mine = () => ({ id: 'me', name: words.me, x: me?.x, z: me?.z, near: 120, icon: sign('◎') }), here = () => ({ id: 'here', name: words.here, x: spot.x, z: spot.z, near: 60, icon: sign('⛷') })
  const towns = labels.filter(({ kind }) => kind === 'village').map(({ name, at: [x, z] }) => ({ id: name, name, x, z, near: 500, kind: words.village, icon: sign('⌂') }))
  // Only the peaks you can get close to.
  const peaks = labels.filter(({ kind, at: [x, z] }) => kind === 'peak' && routes.tops.some(([a, b]) => Math.hypot(a - x, b - z) < 350)).map(({ name, at: [x, z] }) => ({ id: name, name, x, z, near: 350, kind: words.peak, icon: sign('▲') }))
  const all = [home, ...towns, ...peaks, ...once(lifts.map((_, i) => up(i))), ...once(runs.map((run, i) => run.name && slope(i)).filter(Boolean))]
  const goalOf = (one) => one.run !== undefined ? { run: one.run } : one, search = (a, b, level = hardest) => routes.find(a, goalOf(b), { hardest: level, closed }) ?? (b.run !== undefined ? routes.find(a, { x: b.x, z: b.z, near: 400 }, { hardest: level, closed }) : null)

  // ---- The map ----
  /** The pieces of the route, and the walks between them. */
  function lines(steps, begin, end) {
    const list = []
    let last = begin && [begin.x, begin.z]
    for (const step of steps) {
      if (step.kind === 'walk') continue
      const line = routes.line(step)
      if (last && Math.hypot(last[0] - line[0][0], last[1] - line[0][1]) > 12) list.push({ line: [last, line[0]], walk: true })
      list.push({ line })
      last = line.at(-1)
    }
    if (end && last && steps.at(-1)?.kind === 'walk') list.push({ line: [last, [end.x, end.z]], walk: true })
    return list
  }
  function paint(whole = true) {
    map.route = route ? lines(route.steps, from, to) : null
    map.goal = to
    map.me = me
    map.chosen = -1
    const points = map.route?.length ? map.route.flatMap(({ line }) => line) : to ? [[to.x, to.z], ...(from?.x === undefined ? [] : [[from.x, from.z]])] : null
    if (whole && points) map.fit(points); else if (!points || !map.scale) map.focus(from?.x ?? hotel[0], from?.z ?? hotel[1], 0.06); else map.draw()
  }

  // ---- The cards ----
  const lights = ({ steps }) => steps.filter(({ kind }) => kind === 'lift').length
  function count() {
    route = from?.x !== undefined && to ? search(from, to) : null
    note = ''
  }
  const field = (which, label, value) => page('button', { className: 'field', onclick: () => choose(which) }, page('small', { textContent: label }), page('span', { textContent: value }))
  const what = (step) => step.kind === 'walk' ? words.walk : step.kind === 'lift' ? lifts[step.lift].name : runs[step.run].name || ski.link
  /** The steps to read. Pieces of the same slope are one line, and very short connections are left out. */
  function lined(steps) {
    const list = []
    for (const step of steps) {
      const long = step.kind === 'run' ? step.to - step.from : step.metres ?? 0
      if (step.kind === 'run' && !runs[step.run].name && long < 90) continue
      const last = list.at(-1)
      if (last && step.kind === 'run' && last.kind === 'run' && what(last) === what(step)) { last.long += long; last.time += step.time; last.ids.push(`run ${step.run}`) } else list.push({ ...step, long, ids: [`${step.kind} ${step[step.kind]}`] })
    }
    return list
  }
  function toggle(ids, name) {
    const shut = closed.has(ids[0])
    // A slope can have more than one piece with its name.
    const same = ids[0].startsWith('run') && runs[+ids[0].slice(4)].name ? runs.flatMap((run, i) => run.name === name ? [`run ${i}`] : []) : ids
    for (const id of same) if (shut) closed.delete(id); else closed.add(id)
    count()
    open()
    if (live) live.i = 0
  }
  const round = (m) => m > 950 ? `${(m / 1000).toLocaleString(ski.lang, { maximumFractionDigits: 1 })} km` : `${Math.max(10, Math.round(m / 10) * 10)} m`
  const step = (one) => page('li', {},
    page('button', { className: 'go', onclick: () => { const steps = route.steps.filter((other) => one.ids.includes(`${other.kind} ${other[other.kind]}`)); if (one.kind !== 'walk') map.fit(steps.flatMap((other) => routes.line(other))) } },
      one.kind === 'walk' ? page('span', { className: 'dot foot', textContent: '⇢' }) : icon(one), page('span', { textContent: what(one) + (runs[one.run]?.kind ? ` (${ski.short[runs[one.run].kind]})` : '') }), page('small', { textContent: one.kind === 'lift' ? clock(one.time) : round(one.long) })),
    one.kind === 'walk' ? page('span', { className: 'shut' }) : page('button', { className: 'shut', textContent: '✕', ariaLabel: words.shut(what(one)), onclick: () => toggle(one.ids, what(one)) }))
  /** The planner. With a goal, the route is there right away. */
  function open(goal) {
    active = 'plan'
    if (goal) { to = goal; from ??= start(); count() }
    from ??= start()
    atlas()
    const levels = page('div', { className: 'levels', role: 'group', ariaLabel: words.hardest }, ...LEVELS.map((color) => { const one = page('button', { textContent: words.colors[color], ariaPressed: String(color === hardest), onclick: () => { hardest = color; times[LEVEL] = LEVELS.indexOf(color); tellApp('ski', JSON.stringify(times)); count(); open() } }); one.style.background = ski.colors[color]; return one }))
    const list = route ? lined(route.steps) : [], shut = [...new Map([...closed].map((id) => { const [kind, i] = id.split(' '); return [kind === 'run' ? nameOf(+i) : lifts[+i].name, id] }))]
    const easy = !route && to && from.x !== undefined ? LEVELS.find((level) => search(from, to, level)) : null
    const back = route && to.id !== 'hotel' ? search({ x: to.x, z: to.z, near: 200 }, home) : null
    show(page('h1', { textContent: words.plan }), field('from', words.from, from.name), field('to', words.to, to?.name ?? words.pick), page('p', { className: 'small', textContent: words.hardest }), levels,
      ...(note ? [page('p', { textContent: note, role: 'status' })] : []),
      ...(route?.steps.length ? [page('p', {}, page('b', { textContent: words.about(clock(route.time), lights(route)) })), page('div', { className: 'row', style: 'margin: 0 0 12px' }, button(words.guide, guide, 'big slim'), button(words.play, play, 'big slim plain')), page('ul', { className: 'steps' }, ...list.map(step)),
        ...(route.steps.some(({ kind, run, from: a, to: b }) => kind === 'run' && runs[run].color === 'link' && b - a > 90) ? [page('p', { textContent: words.unrated })] : []),
        ...(to.id === 'hotel' ? [] : [page('p', { textContent: back ? words.home(clock(back.time), lights(back)) : words.noHome })])]
        : route ? [page('p', { textContent: words.there })] : to && from.x !== undefined ? [page('p', { textContent: words.none }), ...(easy && LEVELS.indexOf(easy) > LEVELS.indexOf(hardest) ? [button(words.easiest(words.colors[easy]), () => { hardest = easy; count(); open() })] : [])] : []),
      ...(shut.length ? [page('p', { className: 'small', textContent: words.closed }), page('div', { className: 'list' }, ...shut.map(([name, id]) => page('button', { className: 'chip', ariaLabel: words.open(name), onclick: () => toggle([id], name) }, `${name} ✕`)))] : []),
      page('div', { className: 'row' }, button(words.status, () => tellApp('web', STATUS), 'big slim plain'), button(words.close, close, 'big slim plain')), page('p', { className: 'small', textContent: words.warn }))
    paint()
  }
  const start = () => Math.hypot(spot.x - hotel[0], spot.z - hotel[1]) < 450 ? home : here()
  function close() { active = ''; route = null; live = null; map.route = map.goal = null; tellApp('locate', 'off'); map.me = me = null; if (from?.id === 'me' || from?.id === 'here') from = null; ski.close() }

  /** A list to search in. */
  function choose(which) {
    active = which
    const list = page('div', { className: 'steps' }), input = page('input', { type: 'search', placeholder: words.search, ariaLabel: words.search, autocomplete: 'off' })
    const flat = (text) => text.normalize('NFD').replace(/[\u0300-\u036f’' -]/g, '').toLowerCase()
    const fill = () => {
      const asked = flat(input.value), places = [...(which === 'from' ? [mine(), ...(start() === home ? [] : [here()])] : []), ...all].filter(({ name }) => flat(name).includes(asked))
      list.replaceChildren(...places.map((one) => page('button', { className: 'go', onclick: () => take(which, one) }, one.icon(), page('span', { textContent: one.name }), page('small', { textContent: one.kind ?? '' }))))
      for (const one of list.children) one.style.width = '100%'
    }
    input.oninput = fill
    fill()
    show(page('h1', { textContent: which === 'from' ? words.from : words.to }), page('p', { textContent: words.tap }), input, page('div', { className: 'row', style: 'margin: 0 0 8px' }, button(words.back, () => open(), 'big slim plain')), list)
    map.draw()
  }
  function take(which, one) {
    if (which === 'from') { from = one; if (one.id === 'me') return find(() => { from = mine(); count(); open() }) } else to = one
    count()
    open()
  }
  /** Someone tapped the map: a village, a slope or a lift. */
  function tap(x, z, reach) {
    if (!active || live) return false
    const near = [home, ...towns, ...peaks].map((one) => [Math.hypot(one.x - x, one.z - z), one]).sort((a, b) => a[0] - b[0])[0]
    let best = near[0] < reach ? near : null
    if (!best) {
      runs.forEach(({ name }, i) => { if (!name) return; const { far } = ski.net.ways[i].project(x, z); if (far < (best?.[0] ?? reach)) best = [far, slope(i)] })
      lifts.forEach(({ line: [a, b, c, d] }, i) => { const t = Math.max(0, Math.min(1, ((x - a) * (c - a) + (z - b) * (d - b)) / ((c - a) ** 2 + (d - b) ** 2))), far = Math.hypot(a + (c - a) * t - x, b + (d - b) * t - z); if (far < (best?.[0] ?? reach)) best = [far, up(i)] })
    }
    if (best) take(active === 'from' ? 'from' : 'to', best[1])
    return true
  }
  function play() { const { steps } = route, goal = to; active = ''; ski.play({ steps: steps.filter(({ kind }) => kind !== 'walk'), goal }) }
  /** A new way in the game, for someone who chose another slope. */
  const again = (place, goal) => { const next = search(place, goal, 'black'); return next && { steps: next.steps.filter(({ kind }) => kind !== 'walk'), goal } }

  // ---- On the mountain ----
  /** Asks the app where the phone is. */
  function find(then) {
    waiting = then
    note = words.looking
    open()
    tellApp('locate', 'on')
  }
  /** The app calls this with where the phone is, or with null and why it doesn't know. */
  window.located = (lat, lon, accuracy) => {
    if (!active) return tellApp('locate', 'off')
    if (lat === null) return fail(lon === 'off' ? words.off : words.denied)
    const at = place(lat, lon), first = waiting
    if (ski.net.ways.every((way) => way.project(at.x, at.z).far > 2500)) return fail(words.away)
    me = { ...at, accuracy }
    map.me = me
    waiting = null
    if (first) { note = ''; first(); if (!live) tellApp('locate', 'off') } else if (live) go()
  }
  function fail(why) { waiting = null; live = null; tellApp('locate', 'off'); map.me = me = null; if (from?.id === 'me') from = home; count(); note = why; open() }
  function guide() { find(() => { from = mine(); count(); if (!route?.steps.length) return open(); live = { i: 0, away: 0, seen: 0 }; active = 'live'; go(true) }) }
  /** Shows the step someone is at, and the one after it. */
  function go(first) {
    const { steps } = route, goal = to
    let where = routes.along(steps, me.x, me.z, live.i)
    live.away = where.far > Math.max(150, me.accuracy * 1.5) && Math.hypot(me.x - from.x, me.z - from.z) > 250 ? live.away + 1 : 0
    if (live.away > 2) {
      const next = search(mine(), goal)
      live.away = 0
      if (next?.steps.length) { from = mine(); route = next; live.i = 0; live.lost = Date.now(); where = routes.along(next.steps, me.x, me.z) }
    }
    live.i = where.i
    const real = route.steps, last = real.findLastIndex(({ kind }) => kind !== 'walk')
    if (Math.hypot(me.x - goal.x, me.z - goal.z) < Math.min(goal.near, 120) || live.i === last && where.far < 60 && where.left < 25) { const { name } = goal; live = null; tellApp('locate', 'off'); active = 'plan'; atlas(); show(page('h1', { textContent: words.arrived(name) }), button(words.plan, () => { from = to; to = null; route = null; open() })); return map.focus(me.x, me.z, 0.12) }
    const now = real[live.i], after = lined(real.slice(live.i + 1)).find((one) => one.kind !== 'walk' && what(one) !== what(now)), rest = where.far > 60 && live.i <= real.findIndex(({ kind }) => kind !== 'walk') ? { kind: 'walk' } : now
    const left = real.slice(live.i + 1).reduce((sum, { time }) => sum + time, 0) + now.time * Math.min(1, where.left / Math.max(1, now.kind === 'run' ? now.to - now.from : Math.hypot(lifts[now.lift].line[2] - lifts[now.lift].line[0], lifts[now.lift].line[3] - lifts[now.lift].line[1])))
    const big = (one) => { const mark = icon(one); mark.classList.add('big'); return mark }
    atlas()
    show(page('p', { className: 'small', textContent: `${words.now} · ${rest.kind === 'walk' ? `${words.walk} ${round(where.far)}` : words.left(Math.round(where.left / 10) * 10)}` }), page('div', { className: 'now', role: 'status' }, big(now), what(now)),
      ...(after ? [page('p', {}, `${words.next}: `, icon(after), ' ', page('b', { textContent: what(after) }))] : []), page('p', { textContent: `${goal.name}: ${words.about(clock(left), real.slice(live.i).filter(({ kind }) => kind === 'lift').length)}` }),
      ...(live.lost && Date.now() - live.lost < 20000 ? [page('p', { textContent: words.lost })] : []), ...(me.accuracy > 60 ? [page('p', { textContent: words.rough(Math.round(me.accuracy / 10) * 10) })] : []),
      page('div', { className: 'row' }, button(words.steps, () => { live = null; tellApp('locate', 'off'); open() }, 'big slim plain'), button(words.stop, close, 'big slim plain')), page('p', { className: 'small', textContent: words.sun }))
    map.route = lines(real, from, goal)
    map.goal = goal
    if (first) map.focus(me.x, me.z, 0.16); else if (Date.now() - (map.moved ?? 0) > 8000) map.focus(me.x, me.z, map.scale); else map.draw()
  }
  return { open, tap, again, slope, lines, words, get active() { return active }, leave() { active = ''; live = null; map.me = null } }
}
