// Optional cloud review on a self-hosted Node server. Static Sites and
// Android assets have no endpoint, so the local key-free path always works.
import {routeIntent} from './intent.js';

let capability;
export function cloudAvailable(){
  if(!capability)capability=(async()=>{
    try{
      const response=await fetch('/api/ai/status',{signal:AbortSignal.timeout(1000)});
      return !!(response.ok&&(await response.json()).configured===true);
    }catch{return false;}
  })();
  return capability;
}
async function review(payload){
  if(!await cloudAvailable())return null;
  try{
    const response=await fetch('/api/ai/review',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(payload),signal:AbortSignal.timeout(2800)});
    return response.ok?await response.json():null;
  }catch{return null;}
}
export async function interpret(text,config,confidence,context) {
  const local=routeIntent(text,config,confidence,context);
  if(!config.allowCloud||local.kind!=='unknown'||confidence<.58||context?.mode!=='listen')return local;
  const response=await review({kind:'intent',text});
  // A model hint can clarify the request, never select a contact, approve
  // recording, launch an app, change a dose, or execute any other action.
  return {kind:'unclear',hint:['call','medicine','app','recording'].includes(response?.intent)?response.intent:undefined};
}
export async function reviewNotification(notification,risk,config) {
  if(!config.allowCloud||risk.verdict!=='suspected_scam'||risk.evidence.signals.otp)return risk;
  const response=await review({kind:'notification',text:notification.text});
  // Cloud review may corroborate but not downgrade a local warning.
  return {...risk,verification:response?.risk==='high'?'local + optional LLM review':'local evidence check'};
}
