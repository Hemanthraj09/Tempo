// Bundle our local files for a double-clickable offline preview.
import {readFile,writeFile,mkdir} from 'node:fs/promises'
const read=file=>readFile('web/'+file,'utf8')
let html=await read('index.html')
let css=await read('app.css')
for(const [file,type] of Object.entries({
  'dm.woff2':'font/woff2','barlow.woff2':'font/woff2','tempo.webp':'image/webp','mark.svg':'image/svg+xml'
})) {
  const src='media/'+file
  const url='data:'+type+';base64,'+(await readFile('web/'+src)).toString('base64')
  css=css.replaceAll(src,url)
  html=html.replaceAll(src,url)
  if(file==='tempo.webp'||file==='mark.svg') html=html.replace('</head>',`<meta name="${file}" content="${url}"></head>`)
}
const code=(await Promise.all(['core.js','training.js','splits.js','builder.js','features.js','motion.js','welcome.js','icons.js','postcard.js','accounts.js','app.js'].map(read))).join('\n')
  .replace(/^import .*$/gm,'')
  .replace(/^export /gm,'')
  .replace("art.src='media/tempo.webp'",`art.src=document.querySelector('meta[name="tempo.webp"]').content`)
  .replace('src="media/mark.svg"','src="'+`$`+'{document.querySelector(\'meta[name="mark.svg"]\').content}"')
const leafletCSS=await read('vendor/leaflet.css')
const library=(await read('vendor/leaflet.js')).replace(/\/\/# sourceMappingURL=.*/g,'')
html=html.replace(/<link rel="preload".*\n/g,'')
  .replace(/<link rel="stylesheet".*\n/,()=>'<style>'+css+'\n'+(leafletCSS)+'</style>')
  .replace(/<script type="module".*\n/,'')
  .replace("default-src 'self';","default-src 'self'; font-src data:; script-src 'unsafe-inline';")
  .replace('</body>',()=>'<script>'+library+'</script><script type="module">'+code+'</script></body>')
await mkdir('dist',{recursive:true})
await writeFile('dist/Tempo.html',html)
