// Recording is foreground-only, explicit and bounded. No audio is uploaded.
// The recorder holds the only stream it requests, and releases every track.
export function createAudioRecorder({
  mediaDevices,Recorder,now=Date.now,schedule=setTimeout,unschedule=clearTimeout,
  maxSeconds=60,onState=()=>{},onClip=()=>{},onError=()=>{}
}={}){
  let current=null;
  const release=stream=>stream?.getTracks().forEach(track=>track.stop());
  const active=()=>!!current;
  async function start(){
    if(current)return false;
    if(!mediaDevices?.getUserMedia||!Recorder){
      onError('Audio recording requires a supported browser and HTTPS or localhost.');return false;
    }
    const job={stream:null,recorder:null,parts:[],started:0,timer:null,stopping:false,discard:false};
    current=job;onState('requesting');
    try{
      const stream=await mediaDevices.getUserMedia({audio:true,video:false});
      if(current!==job){release(stream);return false;}
      job.stream=stream;
      const recorder=new Recorder(stream);
      job.recorder=recorder;
      recorder.ondataavailable=event=>{if(event.data?.size)job.parts.push(event.data);};
      recorder.onerror=()=>{
        if(current!==job)return;
        job.discard=true;
        stop();
        onError('The microphone stopped unexpectedly. Try recording again.');
      };
      recorder.onstop=()=>{
        unschedule(job.timer);release(stream);
        if(current!==job)return;
        current=null;
        const duration=Math.min(maxSeconds,Math.max(0,Math.round((now()-job.started)/1000)));
        const blob=new Blob(job.parts,{type:recorder.mimeType||job.parts[0]?.type||'audio/webm'});
        onState('idle');
        if(!job.discard&&blob.size)onClip({id:globalThis.crypto?.randomUUID?.()||String(now()),at:new Date().toISOString(),duration,blob});
        else if(!job.discard)onError('No audio was captured. Please try again.');
      };
      recorder.start();
      job.started=now();
      onState('recording');
      job.timer=schedule(stop,maxSeconds*1000);
      return true;
    }catch(error){
      if(current!==job)return false;
      current=null;release(job.stream);onState('idle');
      onError(error?.name==='NotAllowedError'?'Microphone permission was denied. No audio was recorded.':'Microphone is unavailable. No audio was recorded.');
      return false;
    }
  }
  function stop(){
    const job=current;
    if(!job||job.stopping)return;
    job.stopping=true;unschedule(job.timer);
    if(!job.recorder){
      current=null;release(job.stream);onState('idle');return;
    }
    onState('saving');
    if(job.recorder.state!=='inactive'){
      // MediaRecorder queues final data before the stop event. That event
      // saves the clip and releases the stream.
      try{job.recorder.stop();}catch{job.discard=true;current=null;release(job.stream);onState('idle');onError('Recording could not be saved.');}
    }else{
      current=null;release(job.stream);onState('idle');
    }
    // Release the capture track immediately; queued stop/data events still
    // deliver the recorded Blob. No background microphone stays open.
    release(job.stream);
  }
  return {start,stop,active};
}

function openDb(indexedDB){
  return new Promise((resolve,reject)=>{
    if(!indexedDB)return reject(new Error('Local audio storage unavailable'));
    const request=indexedDB.open('sannidhi-recordings-v1',1);
    request.onupgradeneeded=()=>request.result.createObjectStore('clips',{keyPath:'id'});
    request.onsuccess=()=>resolve(request.result);
    request.onerror=()=>reject(request.error);
  });
}
export function audioStore(indexedDB){
  const memory=new Map();
  async function transaction(mode,operation){
    const db=await openDb(indexedDB);
    try{return await new Promise((resolve,reject)=>{
      const tx=db.transaction('clips',mode);
      const request=operation(tx.objectStore('clips'));
      tx.oncomplete=()=>resolve(request.result);
      tx.onerror=()=>reject(tx.error);
      tx.onabort=()=>reject(tx.error);
    });}finally{db.close();}
  }
  return {
    async save(clip){memory.set(clip.id,clip);try{await transaction('readwrite',s=>s.put(clip));return true;}catch{return false;}},
    async list(){try{const entries=await transaction('readonly',s=>s.getAll());for(const entry of entries)if(!memory.has(entry.id))memory.set(entry.id,entry);}catch{}return [...memory.values()].sort((a,b)=>b.at.localeCompare(a.at));},
    async remove(id){await transaction('readwrite',s=>s.delete(id)).catch(()=>{});memory.delete(id);}
  };
}
export function audioExtension(type=''){
  if(type.includes('mp4'))return 'm4a';
  if(type.includes('ogg'))return 'ogg';
  if(type.includes('wav'))return 'wav';
  return 'webm';
}
