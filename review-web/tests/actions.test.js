import test from 'node:test';
import assert from 'node:assert/strict';
import {createBrowserApi} from '../dist/engine/browser-api.js';
import {getApp,registerNativeApps,routeAppAction} from '../dist/engine/app-actions.js';
import {createAudioRecorder,audioExtension} from '../dist/audio-recorder.js';

function setup(){
  const entries=new Map();
  const api=createBrowserApi({getItem:k=>entries.get(k)||null,setItem:(k,v)=>entries.set(k,v)});
  return {api,say:(text,confidence=1)=>api('/api/turn','POST',{text,confidence})};
}
test('app launch requires wake and specific positive confirmation',async()=>{
  const {api,say}=setup();
  assert.equal((await say('Open WhatsApp')).kind,'need_wake');
  await say('Start');
  const prompt=await say('వాట్సాప్ ఓపెన్ చెయ్');
  assert.equal(prompt.kind,'confirm_app');assert.equal(prompt.app.id,'whatsapp');
  assert.equal((await api('/api/state')).events.length,0);
  assert.equal((await say('Open',.3)).kind,'clarify');
  assert.equal((await say('కాల్ చెయ్')).kind,'cancelled');
  assert.equal((await api('/api/state')).events.length,0);
  await say('Start');await say('व्हाट्सऐप खोल दो');
  const opened=await say('खोल दो');
  assert.equal(opened.kind,'open_app');
  assert.equal(opened.app.url,'https://web.whatsapp.com/');
  assert.equal((await api('/api/state')).events[0].type,'app_launch_requested');
});
test('unsupported, ambiguous and negative app instructions never launch a destination',async()=>{
  const {api,say}=setup();
  await say('Start');assert.equal((await say('Open camera')).kind,'unsupported_app');
  await say('Start');assert.equal((await say('Open Gmail and YouTube')).kind,'clarify');
  assert.equal((await say('Do not open WhatsApp')).kind,'cancelled');
  assert.equal((await api('/api/state')).events.length,0);
  assert.equal(routeAppAction('Open Google Maps').appId,'maps');
  assert.equal(routeAppAction('Open https://example.com').kind,'unsupported_app');
});
test('native catalog only resolves registered launchable packages',async()=>{
  try{
    registerNativeApps([{packageName:'org.example.camera',label:'Camera'},{packageName:'com.whatsapp',label:'WhatsApp'},{packageName:'javascript:alert(1)',label:'Unsafe'}]);
    const {say}=setup();await say('Start');
    const prompt=await say('Open Camera');assert.equal(prompt.kind,'confirm_app');
    const opened=await say('Open');assert.equal(opened.app.nativePackage,'org.example.camera');
    assert.equal(getApp('installed:javascript:alert(1)'),null);
    assert.equal(getApp('whatsapp').nativePackage,'com.whatsapp');
  }finally{registerNativeApps([]);}
});
test('recording never starts without an explicit record confirmation',async()=>{
  const {api,say}=setup();
  await say('Start');
  assert.equal((await say('ఆడియో రికార్డ్ చెయ్')).kind,'confirm_record');
  assert.equal((await say('వద్దు')).kind,'cancelled');
  await say('Start');await say('आवाज़ रिकॉर्ड करो');
  assert.equal((await say('रिकॉर्ड करो')).kind,'start_recording');
  assert.equal((await say('Open WhatsApp')).kind,'recording_active');
  assert.equal((await say('रिकॉर्डिंग बंद करो')).kind,'stop_recording');
  assert.equal((await api('/api/state')).events.length,0);
  await api('/api/recording/saved','POST',{duration:3});
  assert.equal((await api('/api/state')).events[0].type,'audio_recorded');
});

function recorderFixture({permission='granted',pending=false}={}){
  let resolvePermission;
  const states=[],clips=[],errors=[];
  let stops=0,time=1000,scheduled;
  const stream={getTracks:()=>[{stop(){stops++;}}]};
  const mediaDevices={getUserMedia:()=>{
    if(pending)return new Promise(resolve=>{resolvePermission=resolve;});
    if(permission==='denied')return Promise.reject(Object.assign(new Error('denied'),{name:'NotAllowedError'}));
    return Promise.resolve(stream);
  }};
  class FakeRecorder{
    constructor(){this.state='inactive';this.mimeType='audio/webm';}
    start(){this.state='recording';}
    stop(){
      this.state='inactive';
      this.ondataavailable({data:new Blob(['sample recording'],{type:this.mimeType})});
      this.onstop();
    }
  }
  const recorder=createAudioRecorder({mediaDevices,Recorder:FakeRecorder,now:()=>time,schedule:(fn,delay)=>{scheduled={fn,delay};return 1;},unschedule:()=>{},onState:s=>states.push(s),onClip:c=>clips.push(c),onError:m=>errors.push(m)});
  return {recorder,states,clips,errors,stops:()=>stops,advance:ms=>time+=ms,scheduled:()=>scheduled,resolve:()=>resolvePermission(stream)};
}
test('audio captures, saves the blob and stops the microphone track',async()=>{
  const f=recorderFixture();assert.equal(await f.recorder.start(),true);
  assert.deepEqual(f.states,['requesting','recording']);
  f.advance(3000);f.recorder.stop();
  assert.equal(f.clips.length,1);assert.equal(f.clips[0].duration,3);
  assert.ok(f.clips[0].blob.size>0);assert.ok(f.stops()>0);
  assert.equal(f.recorder.active(),false);
  assert.equal(audioExtension('audio/mp4'),'m4a');
});
test('one-minute limit automatically releases audio',async()=>{
  const f=recorderFixture();await f.recorder.start();
  assert.equal(f.scheduled().delay,60000);
  f.advance(60000);f.scheduled().fn();
  assert.equal(f.clips[0].duration,60);assert.equal(f.recorder.active(),false);
});
test('permission refusal does not record or save anything',async()=>{
  const f=recorderFixture({permission:'denied'});
  assert.equal(await f.recorder.start(),false);assert.equal(f.clips.length,0);
  assert.match(f.errors[0],/denied/);assert.equal(f.recorder.active(),false);
});
test('canceling a pending permission request releases a later granted track',async()=>{
  const f=recorderFixture({pending:true});
  const start=f.recorder.start();f.recorder.stop();f.resolve();
  assert.equal(await start,false);assert.equal(f.clips.length,0);assert.ok(f.stops()>0);
});
