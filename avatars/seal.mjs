// Locks each figure with the name of its owner, so the apps only open the figure of the person who is logged in.
// 'team' has all figures together, for the relay in the game. Its key is in each figure, so only the praesidium can open it.
// Usage: node seal.mjs <people.js> <figures.json>. The first file has the names and stays outside the repository.
import { createCipheriv, pbkdf2Sync, randomBytes } from 'node:crypto'
import { writeFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { pathToFileURL } from 'node:url'

const [people, output] = process.argv.slice(2)
const looks = (await import(pathToFileURL(resolve(people)))).default
const lock = (text, key) => {
  const iv = randomBytes(12), cipher = createCipheriv('aes-256-gcm', key, iv)
  return Buffer.concat([iv, cipher.update(text, 'utf8'), cipher.final(), cipher.getAuthTag()]).toString('base64')
}
const team = randomBytes(32), all = Object.entries(looks).map(([who, look], id) => [who, { id, shirt: who.split('_')[0].toUpperCase(), ...look }])
const sealed = all.map(([who, look]) => {
  // The apps do the same in Figure.kt and Figure.swift.
  const name = who.normalize('NFD').toLowerCase().replace(/[^a-z]/g, '')
  const secret = pbkdf2Sync(name, 'industria-figure', 100_000, 48, 'sha256')
  // All the same length, so that the size tells nothing.
  const text = JSON.stringify({ ...look, team: team.toString('base64') }).padEnd(700)
  if (text.length > 700) throw new Error('A figure is longer than the others')
  return [secret.subarray(0, 16).toString('hex'), lock(text, secret.subarray(16))]
})
sealed.push(['team', lock(JSON.stringify(all.map(([, look]) => look)), team)])
writeFileSync(output, JSON.stringify(Object.fromEntries(sealed.sort(([a], [b]) => a < b ? -1 : 1)), null, 1) + '\n')
