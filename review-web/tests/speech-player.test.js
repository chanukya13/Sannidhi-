import test from 'node:test';
import assert from 'node:assert/strict';
import {createSpeechPlayer,splitSpokenPrompt} from '../dist/speech-player.js';
import {translate} from '../dist/locale.js';

const te=translate({language:'te',script:'native'},'confirmSpeak',{name:'చిన్నా'},true);
const hi=translate({language:'hi',script:'native'},'confirmSpeak',{name:'चिन्ना'},true);

function fakeClock(){
  let time=0,nextId=0;const tasks=new Map();
  const schedule=(fn,delay)=>{const id=++nextId;tasks.set(id,{at:time+delay,fn});return id;};
  const unschedule=id=>tasks.delete(id);
  function advance(ms){
    const target=time+ms;
    while(true){
      const next=[...tasks.entries()].filter(([,task])=>task.at<=target).sort((a,b)=>a[1].at-b[1].at)[0];
      if(!next)break;
      const [id,task]=next;tasks.delete(id);time=task.at;task.fn();
    }
    time=target;
  }
  return {schedule,unschedule,now:()=>time,advance};
}

function fixture(){
  const clock=fakeClock();
  const spoken=[];const finished=[];let cancels=0;
  const engine={
    speaking:false,pending:false,paused:false,
    speak(utterance){spoken.push(utterance);this.speaking=true;utterance.onstart?.();},
    cancel(){cancels++;this.speaking=false;spoken.at(-1)?.onerror?.({error:'canceled'});}
  };
  const player=createSpeechPlayer(engine,text=>({text}),clock);
  const end=()=>{engine.speaking=false;spoken.at(-1).onend();};
  const error=reason=>{engine.speaking=false;spoken.at(-1).onerror({error:reason});};
  const play=message=>player.play(message,{voice:{lang:'te-IN'},onFinish:r=>finished.push(r)});
  return {clock,engine,player,spoken,finished,end,error,play,cancels:()=>cancels};
}

test('Telugu and Hindi questions include a separate complete negative voice cue',()=>{
  const teParts=splitSpokenPrompt(te),hiParts=splitSpokenPrompt(hi);
  assert.equal(teParts.length,3);assert.equal(hiParts.length,3);
  assert.match(teParts[2],/వద్దు అనండి\.$/);
  assert.match(hiParts[2],/मत करो बोलिए।$/);
  assert.match(teParts[0],/చిన్నాకి కాల్ చేయనా\?/);
  assert.match(hiParts[0],/चिन्ना को फ़ोन लगा दूँ\?/);
});

test('a slow regional voice beyond the old 12-second limit is never interrupted',()=>{
  const f=fixture();f.play(te);
  assert.equal(f.spoken.length,1);
  f.clock.advance(22000); // speech is still genuinely active
  assert.equal(f.cancels(),0);
  assert.equal(f.spoken.length,1);
  assert.deepEqual(f.finished,[]);
  f.end();f.clock.advance(260);assert.equal(f.spoken.length,2);
  f.end();f.clock.advance(260);assert.equal(f.spoken.length,3);
  assert.match(f.spoken[2].text,/వద్దు అనండి/);
  f.clock.advance(15000);assert.equal(f.cancels(),0);assert.deepEqual(f.finished,[]);
  f.end();f.clock.advance(549);assert.deepEqual(f.finished,[]);
  f.clock.advance(1);assert.deepEqual(f.finished,[{status:'completed',error:undefined}]);
});

test('transient interruption retries the last sentence alone before finishing',()=>{
  const f=fixture();f.play(hi);
  f.end();f.clock.advance(260);
  f.end();f.clock.advance(260);
  const negative=f.spoken.at(-1).text;
  f.error('interrupted');f.clock.advance(510);
  assert.equal(f.spoken.length,4);
  assert.equal(f.spoken.at(-1).text,negative);
  assert.deepEqual(f.finished,[]);
  f.end();f.clock.advance(550);assert.equal(f.finished[0].status,'completed');
});

test('missing onend is recovered only after sustained idle and final audio tail',()=>{
  const f=fixture();f.play('No.');f.engine.speaking=false;
  f.clock.advance(1800);assert.deepEqual(f.finished,[]);
  f.clock.advance(1249);assert.deepEqual(f.finished,[]);
  f.clock.advance(1);assert.deepEqual(f.finished,[{status:'completed',error:undefined}]);
});

test('intentional stop invalidates stale callbacks instead of opening listening',()=>{
  const f=fixture();f.play(te);
  const first=f.spoken[0];
  f.player.cancel();
  first.onend();f.clock.advance(100000);
  assert.equal(f.cancels(),1);
  assert.equal(f.spoken.length,1);
  assert.deepEqual(f.finished,[]);
  assert.equal(f.player.isPlaying(),false);
});

test('a speech engine error is reported as failure, never as a completed prompt',()=>{
  const f=fixture();f.play(te);
  f.error('not-allowed');f.clock.advance(1000);
  assert.deepEqual(f.finished,[{status:'failed',error:'not-allowed'}]);
  assert.equal(f.spoken.length,1);
});
