import {interpret} from './llm.js';
import {getApp} from './app-actions.js';

const response=(session,kind,extra={})=>({phase:session.phase,kind,...extra});
const home=(session,kind,extra={})=>{
  session.phase='home';session.pending=null;session.retries=0;
  return response(session,kind,extra);
};
export const newSession=()=>({phase:'home',pending:null,retries:0,lastSeen:Date.now()});
export function openAlert(session,alert) {
  session.phase='alert';session.pending={alertId:alert.id};session.retries=0;
  return response(session,'scam',{alert});
}
export function resetConversation(session){return home(session,'cancelled');}

function simulateCall(session,contact,store) {
  store.record('call_simulated',{contact:contact.name});
  return home(session,'called',{contact});
}

export async function turn(session,input,store) {
  const config=store.get().config;
  const text=String(input.text || '').trim().slice(0,1000);
  const confidence=typeof input.confidence==='number'?Math.max(0,Math.min(1,input.confidence)):1;
  const intent=await interpret(text,config,confidence,{mode:session.phase,candidates:session.pending?.candidates});
  if(session.phase==='recording'&&(intent.kind==='cancel'||intent.kind==='stop_recording'))return home(session,'stop_recording');
  if(intent.kind==='cancel') return home(session,'cancelled');
  if(intent.kind==='replay') return response(session,'replay');
  if(session.phase==='home') {
    if(intent.kind==='wake') {
      session.phase='listen';session.retries=0;
      return response(session,'listening');
    }
    return response(session,'need_wake');
  }
  if(session.phase==='recording')return response(session,'recording_active');
  if(session.phase==='listen'&&intent.kind==='open_app'){
    const app=getApp(intent.appId);
    if(!app)return home(session,'unsupported_app');
    session.phase='confirm_app';session.pending={appId:app.id};session.retries=0;
    return response(session,'confirm_app',{app});
  }
  if(session.phase==='confirm_app'&&intent.kind==='confirm_app'){
    const app=getApp(session.pending?.appId);
    if(!app)return home(session,'cancelled');
    store.record('app_launch_requested',{app:app.name});
    return home(session,'open_app',{app});
  }
  if(session.phase==='listen'&&intent.kind==='record_audio'){
    session.phase='confirm_record';session.pending=null;session.retries=0;
    return response(session,'confirm_record');
  }
  if(session.phase==='confirm_record'&&intent.kind==='confirm_record'){
    session.phase='recording';session.retries=0;
    return response(session,'start_recording');
  }
  if(session.phase==='listen'&&['unsupported_app','no_recording'].includes(intent.kind)){
    return home(session,intent.kind);
  }
  if(session.phase==='confirm' && intent.kind==='confirm') {
    const contact=config.contacts.find(c=>c.id===session.pending?.contactId);
    if(!contact)return home(session,'cancelled');
    store.record('call_simulated',{contact:contact.name});
    return home(session,'called',{contact});
  }
  if(session.phase==='alert' && intent.kind==='family_alert') {
    const contact=config.contacts[0];
    if(!contact)return home(session,'no_family');
    store.record('scam_alert_simulated',{contact:contact.name,alertId:session.pending.alertId});
    return home(session,'family_notified',{contact});
  }
  if(intent.kind==='call' && ['listen','choice'].includes(session.phase)) {
    const contact=config.contacts.find(c=>c.id===intent.contactId);
    if(contact)return simulateCall(session,contact,store);
  }
  if(intent.kind==='choice' && session.phase==='listen') {
    session.phase='choice';session.pending={candidates:intent.candidates};session.retries=0;
    return response(session,'choose_contact',{choices:config.contacts.filter(c=>intent.candidates.includes(c.id))});
  }
  if(intent.kind==='medicine' && session.phase==='listen') {
    const medicine=config.medicines.find(m=>m.id===intent.medicineId);
    const contact=config.contacts.find(c=>c.id===intent.contactId);
    if(!medicine || (intent.contactId && !contact))return home(session,'cancelled');
    const result=store.dose(medicine,contact,intent.remindAt,intent.slot);
    if(result.duplicate)return home(session,'already_logged',{medicine});
    return home(session,'medicine_logged',{medicine,contact,remindAt:intent.remindAt});
  }
  if(intent.kind==='wake') {
    // Repeated "Start" does not approve a pending action.
    return response(session,'replay');
  }
  session.retries++;
  if(session.retries>1)return home(session,'cancelled');
  return response(session,'clarify',{hint:intent.hint});
}
