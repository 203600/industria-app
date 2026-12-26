// Makes the pages that both apps show, with the figures and the games: npm install, then npm run build.
import { build } from 'esbuild'
import { mkdirSync, writeFileSync } from 'node:fs'

const folder = '../app/src/main/assets/figures'
mkdirSync(folder, { recursive: true })
for (const [entry, file, title, style] of [
  ['viewer.js', 'index.html', '3D figure', 'html { background: transparent } body { background: radial-gradient(ellipse at 50% 52%, rgba(104, 146, 232, 0.5), rgba(104, 146, 232, 0) 68%) }'],
  ['ski.js', 'ski.html', 'Les Sybelles', ''],
]) {
  const { outputFiles } = await build({ entryPoints: [entry], bundle: true, loader: { '.png': 'dataurl' }, minify: true, format: 'iife', write: false, target: ['chrome87', 'safari17'] })
  const script = outputFiles[0].text.replaceAll('</script', '<\\/script')
  writeFileSync(`${folder}/${file}`, `<!DOCTYPE html>
<html lang="en">
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, user-scalable=no">
<title>${title}</title>
<style>html, body { margin: 0; height: 100%; overflow: hidden } ${style} canvas { display: block; -webkit-user-select: none; user-select: none }</style>
<body><script>${script}</script></body>
</html>
`)
}
