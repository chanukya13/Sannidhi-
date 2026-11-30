import test from 'node:test';
import assert from 'node:assert/strict';
import {createServer} from '../server.js';
test('key-free HTTP startup serves the launcher, caregiver, scripts and health check',async()=>{
  const server=createServer();
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  const base='http://127.0.0.1:'+server.address().port;
  try{
    const page=await fetch(base+'/');assert.equal(page.status,200);
    assert.match(await page.text(),/Sannidhi/);
    assert.equal((await fetch(base+'/caregiver.html')).status,200);
    assert.equal((await fetch(base+'/engine/app-actions.js')).status,200);
    assert.equal((await fetch(base+'/audio-recorder.js')).status,200);
    assert.equal((await (await fetch(base+'/api/health')).json()).status,'ok');
    assert.equal((await fetch(base+'/.env')).status,404);
    assert.equal((await (await fetch(base+'/api/ai/status')).json()).configured,false);
  }finally{await new Promise(resolve=>server.close(resolve));}
});
