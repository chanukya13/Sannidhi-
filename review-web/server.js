// Dependency-free HTTP entrypoint for Round 2. The exact same UI and local
// application engine used by the hosted prototype is served from dist/.
import http from 'node:http';
import {readFile} from 'node:fs/promises';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
import {isConfigured,review} from './cloud.js';
import {nativeIntegrations} from './native-integrations.js';
const root=fileURLToPath(new URL('./dist/',import.meta.url));
const mime={'.html':'text/html; charset=utf-8','.js':'text/javascript; charset=utf-8','.css':'text/css; charset=utf-8','.svg':'image/svg+xml','.json':'application/json; charset=utf-8'};
export function createServer(){
  const handleNative=nativeIntegrations();
  return http.createServer(async(req,res)=>{
    res.setHeader('X-Content-Type-Options','nosniff');
    res.setHeader('Referrer-Policy','no-referrer');
    res.setHeader('Permissions-Policy','microphone=(self), camera=()');
    res.setHeader('Content-Security-Policy',"default-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; script-src 'self'; media-src 'self' blob:; connect-src 'self'; object-src 'none'; base-uri 'none'; form-action 'self'");
    res.setHeader('Cache-Control','no-cache');
    try{
      const pathname=new URL(req.url,'http://localhost').pathname;
      if(pathname==='/api/native/answer')return await handleNative(req,res,'answer');
      if(pathname==='/api/native/videos')return await handleNative(req,res,'videos');
      if(pathname==='/api/ai/status'&&req.method==='GET'){
        res.writeHead(200,{'Content-Type':'application/json'});return res.end(JSON.stringify({configured:isConfigured()}));
      }
      if(pathname==='/api/ai/review'&&req.method==='POST'){
        // No cross-origin invocation or request-body streaming beyond the small payload.
        if(req.headers.origin && new URL(req.headers.origin).host!==req.headers.host){res.writeHead(403);return res.end();}
        if(!isConfigured()){
          res.writeHead(200,{'Content-Type':'application/json'});return res.end(JSON.stringify({configured:false}));
        }
        if(!(req.headers['content-type']||'').startsWith('application/json')){res.writeHead(415);return res.end();}
        let count=0;const chunks=[];
        for await(const chunk of req){count+=chunk.length;if(count>12000){res.writeHead(413);return res.end();}chunks.push(chunk);}
        const result=await review(JSON.parse(Buffer.concat(chunks).toString('utf8')));
        res.writeHead(200,{'Content-Type':'application/json'});return res.end(JSON.stringify(result||{}));
      }
      if(!['GET','HEAD'].includes(req.method)){res.writeHead(405);return res.end();}
      if(pathname==='/api/health'){
        res.writeHead(200,{'Content-Type':'application/json; charset=utf-8'});
        return res.end(req.method==='HEAD'?undefined:JSON.stringify({status:'ok',mode:'key-free prototype'}));
      }
      const filename=pathname==='/'?'index.html':pathname==='/caregiver'?'caregiver.html':pathname.slice(1);
      if(!/^(?:[a-zA-Z0-9_-]+\/)*[a-zA-Z0-9_.-]+$/.test(filename)||filename.split('/').some(p=>p.startsWith('.'))){
        res.writeHead(404);return res.end('Not found');
      }
      const file=path.resolve(root,filename);
      if(!file.startsWith(root)||!mime[path.extname(file)]){
        res.writeHead(404);return res.end('Not found');
      }
      const contents=await readFile(file);
      res.writeHead(200,{'Content-Type':mime[path.extname(file)]});
      return res.end(req.method==='HEAD'?undefined:contents);
    }catch(error){res.writeHead(error.code==='ENOENT'?404:500);return res.end('Not found');}
  });
}
if(process.argv[1] && path.resolve(process.argv[1])===fileURLToPath(import.meta.url)){
  const port=Number(process.env.PORT||3000);
  createServer().listen(port,'0.0.0.0',()=>console.log('Sannidhi ready at http://localhost:'+port));
}
