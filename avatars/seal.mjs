// Locks each figure with the name of its owner, so the apps only open the figure of the person who is logged in.
// Usage: node seal.mjs <people.js> <figures.json>. The first file has the names and stays outside the repository.
import { createCipheriv, pbkdf2Sync, randomBytes } from 'node:crypto'
import { writeFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { pathToFileURL } from 'node:url'

const [people, output] = process.argv.slice(2)
const looks = (await import(pathToFileURL(resolve(people)))).default
const sealed = Object.entries(looks).map(([who, look]) => {
  // The apps do the same in Figure.kt and Figure.swift.
  const name = who.normalize('NFD').toLowerCase().replace(/[^a-z]/g, '')
  const secret = pbkdf2Sync(name, 'industria-figure', 100_000, 48, 'sha256')
  const iv = randomBytes(12), cipher = createCipheriv('aes-256-gcm', secret.subarray(16), iv)
  // All the same length, so that the size tells nothing.
  const text = JSON.stringify({ shirt: who.split('_')[0].toUpperCase(), ...look }).padEnd(600)
  return [secret.subarray(0, 16).toString('hex'), Buffer.concat([iv, cipher.update(text, 'utf8'), cipher.final(), cipher.getAuthTag()]).toString('base64')]
})
writeFileSync(output, JSON.stringify(Object.fromEntries(sealed.sort(([a], [b]) => a < b ? -1 : 1)), null, 1) + '\n')
