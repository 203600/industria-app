// Makes the page with the 3D viewer that both apps show: npm install, then npm run build.
import { build } from 'esbuild'
import { mkdirSync, writeFileSync } from 'node:fs'

const { outputFiles } = await build({ entryPoints: ['viewer.js'], bundle: true, minify: true, format: 'iife', write: false, target: ['chrome87', 'safari17'] })
const script = outputFiles[0].text.replaceAll('</script', '<\\/script')
const folder = '../app/src/main/assets/figures'
mkdirSync(folder, { recursive: true })
writeFileSync(`${folder}/index.html`, `<!DOCTYPE html>
<html lang="en">
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, user-scalable=no">
<title>3D figure</title>
<style>html, body { margin: 0; height: 100%; overflow: hidden; background: transparent } canvas { display: block; -webkit-user-select: none; user-select: none }</style>
<body><script>${script}</script></body>
</html>
`)
