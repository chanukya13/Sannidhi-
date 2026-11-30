import {createBrowserApi} from './engine/browser-api.js';
let storage;
try {storage=window.localStorage;} catch {storage=null;}
export const api=createBrowserApi(storage);
export const el=(tag,cls,text)=>{
  const node=document.createElement(tag);
  if(cls)node.className=cls;
  if(text!==undefined)node.textContent=text;
  return node;
};
export function avatar(person) {
  if(person.photo){
    const img=el('img');img.src=person.photo;img.alt=person.name;return img;
  }
  // Original sample illustration; caregiver can replace it with a real photo.
  const wrap=el('span');wrap.setAttribute('aria-label','Sample avatar of '+person.name);
  const female=person.avatar==='daughter';
  const color=person.avatar==='son2'?'#b99161':female?'#996f87':'#739b87';
  const hair=female?'<path d="M24 56Q17 18 48 12Q83 5 80 63L70 80H29Z" fill="#2f2728"/>':'<path d="M29 39Q25 13 54 15Q81 13 79 42L69 31L49 28Z" fill="#2d2a28"/>';
  wrap.innerHTML='<svg viewBox="0 0 100 100" xmlns="http://www.w3.org/2000/svg" aria-hidden="true"><rect width="100" height="100" fill="'+color+'"/><circle cx="50" cy="51" r="39" fill="#ffffff24"/>'+hair+'<path d="M10 100Q13 76 38 77L50 84L62 77Q88 76 91 100" fill="#304c42"/><path d="M42 68H58V82Q50 89 42 82Z" fill="#b88461"/><ellipse cx="50" cy="47" rx="22" ry="28" fill="#d9a17b"/><path d="M30 38Q35 10 65 27L74 38Q58 37 48 27Q41 36 30 38" fill="#2d2a28"/><circle cx="42" cy="46" r="2" fill="#392b28"/><circle cx="59" cy="46" r="2" fill="#392b28"/><path d="M45 59Q50 63 56 59" fill="none" stroke="#83483b" stroke-width="2" stroke-linecap="round"/></svg>';
  return wrap;
}
export function eventLabel(event) {
  const labels={app_launch_requested:'Open requested · '+(event.app||''),audio_recorded:'Audio saved · '+(event.duration||0)+'s',settings:'Caregiver settings updated',dose:'Dose logged · '+(event.medicine||''),reminder:'Reminder set · '+(event.time||''),family_message_simulated:'WhatsApp demo · '+(event.contact||''),call_simulated:'Call demo · '+(event.contact||''),scam_warning:'Suspected scam warning · '+(event.channel||''),scam_alert_simulated:'Family warning demo · '+(event.contact||'')};
  return labels[event.type]||event.type;
}
