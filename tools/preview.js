import http from 'node:http'
import {readFile} from 'node:fs/promises'
import {fileURLToPath} from 'node:url'
import {extname,resolve,sep} from 'node:path'
const root=fileURLToPath(new URL('../web',import.meta.url))
const mime={'.html':'text/html','.js':'text/javascript','.css':'text/css','.woff2':'font/woff2','.svg':'image/svg+xml','.webp':'image/webp','.txt':'text/plain'}
export function serve(port=4173) {
  return http.createServer(async (req,res)=>{
    try {
      const path=new URL(req.url,'http://localhost').pathname
      const file=resolve(root,'.'+(path==='/'?'/index.html':path))
      if(!file.startsWith(root+sep) || !mime[extname(file)]) throw Error()
      const data=await readFile(file)
      res.writeHead(200,{'Content-Type':mime[extname(file)]})
      res.end(data)
    } catch { res.writeHead(404); res.end() }
  }).listen(port,'127.0.0.1')
}
if(process.argv[1]===fileURLToPath(import.meta.url)) {
  serve(Number(process.env.PORT)||4173).on('listening',function(){
    console.log('Tempo preview http://127.0.0.1:'+this.address().port)
  })
}
