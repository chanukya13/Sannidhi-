// Play natural short clauses one at a time. The next clause and the listening
// state must wait for the audio engine, not an estimated duration from text.
export function splitSpokenPrompt(message) {
  return String(message||'').trim()
    .replace(/([.!?।]+)\s+/gu,'$1\u0000')
    .split('\u0000').map(s=>s.trim()).filter(Boolean);
}

export function createSpeechPlayer(engine,makeUtterance,{
  schedule=setTimeout,unschedule=clearTimeout,now=Date.now,
  gap=260,tail=550,pollInterval=500,initialGrace=15000,
  idleGrace=1800,stallLimit=90000
}={}) {
  let current=null;
  function clear(job) {
    if(job.timer!==null){unschedule(job.timer);job.timer=null;}
  }
  function cancel() {
    const job=current;
    if(!job)return;
    current=null;
    clear(job);
    // Invalidating first ensures canceled utterances cannot open the mic.
    job.utterance=null;
    try{engine.cancel();}catch{}
  }
  function play(message,{voice,rate=.94,pitch=1,onSegment=()=>{},onFinish=()=>{}}={}) {
    cancel();
    const job={segments:splitSpokenPrompt(message),index:0,timer:null,utterance:null,attempt:0};
    current=job;
    const isCurrent=()=>current===job;
    function finish(status,error) {
      if(!isCurrent())return;
      clear(job);
      current=null;
      job.utterance=null;
      onFinish({status,error});
    }
    function next() {
      if(!isCurrent())return;
      clear(job);
      if(job.index>=job.segments.length){
        // Keep the microphone paused while the sound device drains the last
        // syllable; do not call cancel() after a successful spoken prompt.
        job.timer=schedule(()=>finish('completed'),tail);
        return;
      }
      const text=job.segments[job.index];
      let utterance;
      try {
        utterance=makeUtterance(text);
        if(voice){utterance.voice=voice;utterance.lang=voice.lang;}
        utterance.rate=rate;
        utterance.pitch=pitch;
      } catch(error){finish('failed',String(error));return;}
      // Hold a strong reference until end/error; some implementations collect
      // an utterance without one during long playback.
      job.utterance=utterance;
      const startedWaiting=now();
      let started=false,idleSince=null,segmentDone=false;
      const sameSegment=()=>isCurrent()&&job.utterance===utterance&&!segmentDone;
      function advance(){
        if(!sameSegment())return;
        segmentDone=true;
        clear(job);
        job.utterance=null;job.index++;job.attempt=0;
        if(job.index===job.segments.length){
          job.timer=schedule(()=>finish('completed'),tail);
        }else{
          job.timer=schedule(next,gap);
        }
      }
      function fail(reason){
        if(!sameSegment())return;
        segmentDone=true;
        clear(job);
        job.utterance=null;
        // A transient device interruption retries only that sentence. Never
        // restart successful sentences or mark a failed prompt as completed.
        if(job.attempt===0&&['interrupted','canceled','audio-busy','synthesis-failed','network'].includes(reason)){
          job.attempt++;
          job.timer=schedule(next,gap+250);
        }else finish('failed',reason);
      }
      function watchdog() {
        if(!sameSegment())return;
        const currentTime=now();
        const active=engine.speaking||engine.pending||engine.paused;
        if(engine.speaking)started=true;
        if(active)idleSince=null;
        else if(started){
          if(idleSince===null)idleSince=currentTime;
          // Recovery for engines that don't emit onend. Require sustained
          // idle after real playback; a quiet moment between words is not end.
          if(currentTime-idleSince>=idleGrace){advance();return;}
        }
        if(!started&&!active&&currentTime-startedWaiting>=initialGrace){
          fail('speech-did-not-start');return;
        }
        // Only recover from a genuinely stuck service (90 seconds per short
        // sentence); a normal sentence is never canceled by text length.
        if(currentTime-startedWaiting>=stallLimit){
          segmentDone=true;clear(job);job.utterance=null;
          try{engine.cancel();}catch{}
          finish('failed','speech-service-stalled');return;
        }
        job.timer=schedule(watchdog,pollInterval);
      }
      utterance.onstart=()=>{if(sameSegment())started=true;};
      utterance.onend=advance;
      utterance.onerror=event=>fail(event?.error||'speech-error');
      onSegment({index:job.index+1,total:job.segments.length,text});
      try{engine.speak(utterance);}
      catch(error){fail('speech-error');return;}
      // Handle engines that emit an event synchronously while enqueueing.
      if(sameSegment())job.timer=schedule(watchdog,pollInterval);
    }
    next();
  }
  return {play,cancel,isPlaying:()=>current!==null};
}
