import {defaults,validateConfig} from './config.js';

export function createStore(storage) {
  const key='sannidhi.round2.private.v1';
  const initial=()=>({config:structuredClone(defaults),doses:[],reminders:[],events:[],alerts:[]});
  let state=initial();
  let persistence=true;
  try {
    const saved=JSON.parse(storage.getItem(key)||'null');
    if(saved && typeof saved==='object'){
      const lists=Object.fromEntries(['doses','reminders','events','alerts'].map(k=>[k,Array.isArray(saved[k])?saved[k]:[]]));
      state={...state,...lists,config:validateConfig(saved.config)};
    }
  } catch { persistence=false; }
  let counter=0;
  function save(){
    try{storage.setItem(key,JSON.stringify(state));}
    catch{persistence=false;}
  }
  const record=(type,details={})=>{
    const e={id:Date.now()+'-'+(++counter),type,at:new Date().toISOString(),...details};
    state.events.unshift(e);
    state.events=state.events.slice(0,100);
    return e;
  };
  return {
    get:()=>state,
    persistent:()=>persistence,
    saveConfig(config){state.config=validateConfig(config);record('settings');save();return state.config;},
    record(type,details){const e=record(type,details);save();return e;},
    dose(medicine,contact,remindAt,slot) {
      const date=new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Kolkata',year:'numeric',month:'2-digit',day:'2-digit'}).format(new Date());
      const duplicate=state.doses.some(d=>d.medicineId===medicine.id&&d.date===date&&d.slot===slot);
      if(duplicate) return {duplicate:true};
      const entry={medicineId:medicine.id,name:medicine.name,date,slot,at:new Date().toISOString()};
      state.doses.unshift(entry);state.doses=state.doses.slice(0,200);
      record('dose',{medicine:medicine.name,slot});
      if(remindAt) {
        const now=new Date();
        let due=new Date(date+'T'+remindAt+':00+05:30');
        if(due<=now)due=new Date(due.getTime()+86400000);
        state.reminders.push({id:Date.now()+'-'+(++counter),medicine:medicine.name,medicineId:medicine.id,time:remindAt,due:due.toISOString(),delivered:false});
        record('reminder',{medicine:medicine.name,time:remindAt});
      }
      if(contact)record('family_message_simulated',{contact:contact.name,medicine:medicine.name});
      save();return {duplicate:false,entry};
    },
    alert(notification,classification) {
      const a={id:Date.now()+'-'+(++counter),sender:notification.sender,channel:notification.channel,
        text:notification.text,classification,at:new Date().toISOString()};
      state.alerts.unshift(a);state.alerts=state.alerts.slice(0,30);
      record('scam_warning',{sender:a.sender,channel:a.channel});save();return a;
    },
    due() {
      const now=Date.now();
      const due=state.reminders.filter(r=>!r.delivered && Date.parse(r.due)<=now);
      if(due.length){due.forEach(r=>r.delivered=true);save();}
      return due;
    },
    reset(){state=initial();save();}
  };
}
