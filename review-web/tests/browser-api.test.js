import test from 'node:test';
import assert from 'node:assert/strict';
import {createBrowserApi} from '../dist/engine/browser-api.js';
function storage(){const entries=new Map();return {getItem:k=>entries.get(k)||null,setItem:(k,v)=>entries.set(k,v)};}
function setup(){const cache=storage();return {cache,api:createBrowserApi(cache)};}
const say=(api,text,confidence=1)=>api('/api/turn','POST',{text,confidence});
test('wake, nickname correction and direct simulated calling',async()=>{
  const {api}=setup();
  assert.equal((await say(api,'Call Chinna')).kind,'need_wake');
  await say(api,'Start');
  assert.equal((await say(api,'Ramesh—actually no, Chinna ki call chey',.3)).kind,'clarify');
  assert.equal((await api('/api/state')).events.length,0);
  const result=await say(api,'Ramesh—actually no, Chinna ki call chey');
  assert.equal(result.contact.id,'chinna');assert.equal(result.kind,'called');
  assert.equal((await api('/api/state')).events[0].type,'call_simulated');
});
test('OTP and normal notifications stay silent; suspected scam can notify family',async()=>{
  const {api}=setup();
  assert.equal((await api('/api/notification','POST',{channel:'SMS',text:'Your OTP is 123456. Do not share.'})).kind,'silent');
  assert.equal((await api('/api/state')).events.length,0);
  assert.equal((await api('/api/notification','POST',{channel:'SMS',text:'[DEMO] KYC update required. Tap the link immediately.'})).kind,'scam');
  assert.equal((await say(api,'Family ki cheppu')).kind,'family_notified');
});
test('dose, reminder and settings persist across reload',async()=>{
  const {cache,api}=setup();
  await say(api,'Start');
  const result=await say(api,'Morning BP tablet vesukunna, Ramesh ki cheppu, night malli gurthu chey');
  assert.equal(result.kind,'medicine_logged');assert.equal(result.remindAt,'21:00');
  const reloaded=createBrowserApi(cache);
  const state=await reloaded('/api/state');
  assert.equal(state.doses.length,1);assert.equal(state.reminders.length,1);
  state.config.language='hi';state.config.allowCloud=true;
  await reloaded('/api/config','PUT',state.config);
  const next=await createBrowserApi(cache)('/api/state');
  assert.equal(next.config.language,'hi');assert.equal(next.config.allowCloud,false);
});
test('cancel clears a pending call; ambiguous choice and replay work',async()=>{
  const {api}=setup();await say(api,'Start');
  assert.equal((await say(api,'Call Ramesh or Chinna')).kind,'choose_contact');
  assert.equal((await say(api,'Malli cheppu')).kind,'replay');
  await api('/api/cancel','POST',{});
  assert.equal((await say(api,'Call chey')).kind,'need_wake');
  assert.equal((await api('/api/state')).events.length,0);
});

test('conversational Telugu recognizes phone, medicine and alert phrases safely',async()=>{
  const {api}=setup();
  await say(api,'స్టార్ట్');
  const result=await say(api,'రమేష్ కాదు, చిన్నాకి ఫోన్ చెయ్');
  assert.equal(result.contact.id,'chinna');assert.equal(result.kind,'called');
  await say(api,'స్టార్ట్');
  const dose=await say(api,'పొద్దున బీపీ మాత్ర వేసుకున్నా, రమేష్‌కి చెప్పు, రాత్రి మళ్లీ గుర్తు చెయ్');
  assert.equal(dose.kind,'medicine_logged');assert.equal(dose.remindAt,'21:00');
  assert.equal((await api('/api/state')).doses[0].slot,'morning');
  assert.equal((await api('/api/notification','POST',{channel:'SMS',text:'[DEMO] KYC update required. Tap the link immediately.'})).kind,'scam');
  assert.equal((await say(api,'ఇంట్లో వాళ్లకి చెప్పు')).kind,'family_notified');
});

test('conversational Hindi scenarios and direct call simulation',async()=>{
  const {api}=setup();
  const state=await api('/api/state');await api('/api/config','PUT',{...state.config,language:'hi'});
  await say(api,'स्टार्ट');
  const call=await say(api,'रमेश नहीं, चिन्ना को फ़ोन लगा दो');
  assert.equal(call.kind,'called');assert.equal(call.contact.id,'chinna');
  await say(api,'स्टार्ट');
  const dose=await say(api,'सुबह बीपी की गोली ले ली, रमेश को बता दो, रात को फिर याद दिलाना');
  assert.equal(dose.kind,'medicine_logged');assert.equal(dose.remindAt,'21:00');
  assert.equal((await api('/api/state')).doses[0].slot,'morning');
  assert.equal((await api('/api/notification','POST',{channel:'WhatsApp',text:'[DEMO] KYC update required. Tap the link immediately.'})).kind,'scam');
  assert.equal((await say(api,'घर वालों को बता दो')).kind,'family_notified');
});
