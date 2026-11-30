import {api,el,avatar,eventLabel} from './shared.js';
const $=id=>document.getElementById(id);
let config;
let state;
const makeId=()=>Math.random().toString(36).slice(2,10);
const field=(label,value,oninput,{type='text',placeholder='',max=90}={})=>{
  const wrap=el('label','field',label);
  const input=el('input');input.type=type;input.value=value||'';input.placeholder=placeholder;
  if(type==='text'||type==='tel')input.maxLength=max;
  input.addEventListener('input',()=>{oninput(input.value);$('save-status').textContent='Unsaved changes';updateDictionary();});
  wrap.append(input);return wrap;
};
const split=s=>s.split(',').map(x=>x.trim()).filter(Boolean);
function dictionary(){
  return [...new Set(config.contacts.flatMap(c=>[c.name,c.native.te,c.native.hi,...c.aliases]).concat(config.medicines.flatMap(m=>[m.name,m.native.te,m.native.hi,...m.aliases])).filter(Boolean))];
}
function updateDictionary(){
  $('dictionary').replaceChildren(...dictionary().map(word=>el('span','',word)));
  const pair={te:'Telugu + English',hi:'Hindi + English',en:'English (India)'}[config.language];
  $('flow-language').textContent='Recommended language selection: '+pair+'. Disable auto-detect if the Flow version offers it.';
}
function removeButton(label,handler){const b=el('button','remove',label);b.type='button';b.onclick=handler;return b;}
function renderContacts(){
  $('contacts').replaceChildren();
  for(const [index,c] of config.contacts.entries()){
    const card=el('div','contact-card'),heading=el('div','contact-heading'),portrait=el('div','contact-avatar');
    portrait.append(avatar(c));heading.append(portrait,el('b','',c.name||'New contact'),removeButton('Remove',()=>{config.contacts.splice(index,1);renderContacts();updateDictionary();$('save-status').textContent='Unsaved changes';}));
    const grid=el('div','form-grid');
    grid.append(
      field('Display name',c.name,v=>{c.name=v;heading.querySelector('b').textContent=v||'New contact';}),
      field('Relationship',c.relation,v=>c.relation=v),
      field('Telugu name',c.native.te,v=>c.native.te=v),
      field('Hindi name',c.native.hi,v=>c.native.hi=v),
      field('Nicknames / aliases (comma-separated)',c.aliases.join(', '),v=>c.aliases=split(v),{max:500}),
      field('Phone (optional; demo never dials)',c.phone,v=>c.phone=v,{type:'tel',max:20})
    );
    const photo=el('label','photo-field','Contact photo (optional)');
    const picker=el('input');picker.type='file';picker.accept='image/jpeg,image/png,image/webp';
    picker.addEventListener('change',()=>{
      const file=picker.files[0];if(!file)return;
      if(file.size>270000||!['image/jpeg','image/png','image/webp'].includes(file.type)){$('save-status').textContent='Choose a JPG, PNG or WebP under 270 KB.';return;}
      const reader=new FileReader();reader.onload=()=>{c.photo=reader.result;portrait.replaceChildren(avatar(c));$('save-status').textContent='Unsaved changes';};reader.readAsDataURL(file);
    });
    photo.append(picker);card.append(heading,grid,photo);$('contacts').append(card);
  }
}
function renderMedicines(){
  $('medicines').replaceChildren();
  for(const [index,m] of config.medicines.entries()){
    const card=el('div','medicine-card'),heading=el('div','contact-heading'),grid=el('div','form-grid');
    heading.append(el('b','',m.name||'New medicine'),removeButton('Remove',()=>{config.medicines.splice(index,1);renderMedicines();updateDictionary();$('save-status').textContent='Unsaved changes';}));
    grid.append(field('Medicine name',m.name,v=>{m.name=v;heading.querySelector('b').textContent=v||'New medicine';}),
      field('Aliases (comma-separated)',m.aliases.join(', '),v=>m.aliases=split(v),{max:500}),
      field('Telugu name',m.native.te,v=>m.native.te=v),field('Hindi name',m.native.hi,v=>m.native.hi=v),
      field('Morning (IST)',m.morning,v=>m.morning=v,{type:'time'}),
      field('Evening (IST)',m.evening,v=>m.evening=v,{type:'time'}));
    card.append(heading,grid);$('medicines').append(card);
  }
}
function item(title,detail,warning=false){
  const box=el('div','record-item'+(warning?' warning':''));box.append(el('strong','',title),el('span','',detail));return box;
}
function time(iso){return new Date(iso).toLocaleString('en-IN',{timeZone:'Asia/Kolkata',dateStyle:'medium',timeStyle:'short'});}
function records(){
  const stats=[[state.doses.length,'Doses recorded'],[state.reminders.filter(r=>!r.delivered).length,'Reminders scheduled'],[state.alerts.length,'Safety alerts']];
  $('stats').replaceChildren(...stats.map(([count,label])=>{const div=el('div','stat');div.append(el('strong','',String(count)),el('span','',label));return div;}));
  $('dose-log').replaceChildren(...(state.doses.length?state.doses.slice(0,12).map(d=>item(d.name+' · '+d.slot,time(d.at))):[el('p','','No doses recorded yet.')]));
  const upcoming=state.reminders.filter(r=>!r.delivered);
  $('reminder-log').replaceChildren(...(upcoming.length?upcoming.slice(0,12).map(r=>item(r.medicine,time(r.due)+' IST')):[el('p','','No reminders scheduled yet.')]));
  $('alerts').replaceChildren(...state.alerts.slice(0,5).map(a=>item('Suspected scam · '+a.channel,a.classification.reasons.join(' · '),true)));
  $('caregiver-events').replaceChildren(...(state.events.length?state.events.slice(0,15).map(e=>{const li=el('li');li.append(el('span','',eventLabel(e)),el('time','',new Date(e.at).toLocaleTimeString('en-IN',{timeZone:'Asia/Kolkata',hour:'2-digit',minute:'2-digit'})));return li;}):[el('li','','No activity yet.')]));
}
function render(){
  $('elder-name').value=config.elder;$('language').value=config.language;$('script').value=config.script;$('allow-cloud').checked=config.allowCloud;
  $('allow-cloud').disabled=!state.llmConfigured;
  $('allow-cloud').checked=state.llmConfigured&&config.allowCloud;
  $('llm-status').textContent=state.llmConfigured?'Optional review available; opt in to send text.':'Key not set · local processing is fully available.';
  renderContacts();renderMedicines();updateDictionary();records();
}
async function load(){
  try{state=await api('/api/state');config=structuredClone(state.config);render();}catch{$('save-status').textContent='Unable to load settings.';}
}
$('elder-name').oninput=()=>{config.elder=$('elder-name').value;$('save-status').textContent='Unsaved changes';};
$('language').onchange=()=>{config.language=$('language').value;updateDictionary();$('save-status').textContent='Unsaved changes';};
$('script').onchange=()=>{config.script=$('script').value;$('save-status').textContent='Unsaved changes';};
$('allow-cloud').onchange=()=>{config.allowCloud=$('allow-cloud').checked;$('save-status').textContent='Unsaved changes';};
$('add-contact').onclick=()=>{if(config.contacts.length>=20)return;config.contacts.push({id:makeId(),name:'',native:{te:'',hi:''},relation:'',aliases:[],phone:'',avatar:'son',photo:''});renderContacts();$('save-status').textContent='Unsaved changes';};
$('add-medicine').onclick=()=>{if(config.medicines.length>=20)return;config.medicines.push({id:makeId(),name:'',native:{te:'',hi:''},aliases:[],morning:'08:00',evening:'21:00'});renderMedicines();$('save-status').textContent='Unsaved changes';};
$('copy-dictionary').onclick=async()=>{const text=dictionary().join('\n');try{await navigator.clipboard.writeText(text);$('copy-status').textContent='Copied! Paste into your Flow dictionary as individual words.';}catch{$('copy-status').textContent='Clipboard unavailable. Select and copy words manually.';}};
$('settings-form').onsubmit=async e=>{
  e.preventDefault();
  if(config.contacts.some(c=>!c.name.trim())||config.medicines.some(m=>!m.name.trim())){$('save-status').textContent='Give every contact and medicine a name.';return;}
  try{
    const result=await api('/api/config','PUT',config);config=result.config;state=await api('/api/state');render();$('save-status').textContent=result.persistence?'Saved on this device. Return to the elder launcher.':'Browser storage unavailable or full. Changes may not persist.';
  }catch{$('save-status').textContent='Unable to save: check input sizes and try again.';}
};
$('reset-demo').onclick=async()=>{if(!window.confirm('Reset all sample settings and events?'))return;await api('/api/reset','POST',{});await load();$('save-status').textContent='Demo reset.';};
load();
