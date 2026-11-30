import {routeAppAction} from './app-actions.js';
// The deterministic path is deliberately conservative. No contact is inferred
// from a fuzzy name alone; the user must resolve ambiguities by voice.
const normalize = s => String(s || '').toLowerCase().normalize('NFKC')
  .replace(/[\u200c\u200d]/g,'').replace(/[\p{P}\p{S}]/gu,' ').replace(/\s+/g,' ').trim();
export { normalize };

const terms = {
  wake: ['start','స్టార్ట్','మొదలు','शुरू','स्टार्ट','shuru','మొదలుపెట్టు','modalu pettu','शुरू करो','shuru karo'],
  stop: ['stop','ఆపు','స్టాప్','रुको','स्टॉप','band karo','ఆపేయ్','ఆపేయి','बस करो','बस','रहने दो','rehne do'],
  replay: ['malli cheppu','మళ్ళీ చెప్పు','మళ్లీ చెప్పు','మళ్ళి చెప్పు','phir se bolo','फिर से बोलो','dobara bolo','दोबारा बोलो','repeat','ఇంకోసారి చెప్పు','మరోసారి చెప్పు','inkosari cheppu','फिर बोलो','एक बार फिर बोलो'],
  cancel: ['vaddu','vaddhu','వద్దు','వద్దు చేయకు','mat karo','मत करो','नहीं','nahi','cancel','no','ఆపు','stop','వద్దండి','వద్దులే','చేయకు','ఫోన్ చేయకు','కాల్ చేయకు','रहने दो','रहने दीजिए','मत लगाओ','फ़ोन मत लगाओ','phone mat lagao','rehne do'],
  confirm: ['call','call chey','call cheyyi','కాల్ చెయ్','కాల్ చేయి','కాల్ చెయ్యి','call karo','कॉल करो','फोन करो','phone karo','dial','yes call','ఫోన్ చెయ్','ఫోన్ చేయి','ఫోన్ చెయ్యి','ఫోన్ పెట్టు','ఫోన్ చేయండి','కాల్ చేయండి','phone chey','phone cheyyi','phone pettu','फ़ोन करो','फ़ोन लगा दो','फोन लगा दो','फ़ोन लगाओ','फोन लगाओ','call laga do','phone laga do'],
  send: ['family ki cheppu','family ki cheppandi','ఇంట్లో చెప్పు','ఫ్యామిలీకి చెప్పు','घर वालों को बताओ','ghar walon ko batao','family ko batao','tell family','alert family','tell my family','ఇంట్లో వాళ్లకి చెప్పు','ఇంట్లో వాళ్ళకి చెప్పు','ఇంట్లో వాళ్లకి చెప్పండి','intlo vallaki cheppu','intlo vallaki cheppandi','घर वालों को बता दो','घर पर बता दो','घर में बता दो','ghar walon ko bata do','ghar pe bata do'],
  call: ['call','phone','dial','కాల్','ఫోన్','కాల్‌','कॉल','फोन','फ़ोन'],
  took: ['vesukunna','vesukunnanu','veskunnanu','teesukunna','tesukunna','teesukunnanu','తీసుకున్నా','తీసుకున్నాను','వేసుకున్నా','వేసుకున్నాను','వేసుకున్న','li hai','le li','kha li','खाई','ले ली','खा ली','ली है','took','taken','had my','వేసుకున్నాండి','తీసుకున్నాండి','వేసుకున్నానండి','తీసుకున్నానండి','खा लिया','ले लिया','खाली','लेली'],
  medicine: ['tablet','medicine','pill','dose','మాత్ర','టాబ్లెట్','दवा','गोली','टैबलेट','dawai'],
  tell: ['cheppu','cheppandi','చెప్పు','చెప్పండి','बता','बताओ','batana','batao','tell','message','whatsapp'],
  remind: ['gurthu','gurtu','gurthuchey','గుర్తు','గుర్తుచేయి','remind','reminder','याद','yaad','గుర్తుచెయ్','గుర్తు చెయ్','గుర్తు చెయ్యి'],
  evening: ['night','evening','రాత్రి','రాత్రికి','रात','raat','shaam','शाम'],
  correction: ['actually no','actually','i mean','sorry','kaadu','kadu','కాదు','नहीं','nahi','not']
};
const exact = (s, list) => list.some(w=>s===normalize(w));
const has = (s, list) => list.some(w=>{
  w=normalize(w);
  return w && (' '+s+' ').includes(' '+w+' ') || (
    /[\u0900-\u097f\u0c00-\u0c7f]/u.test(w) && s.includes(w)
  );
});
function findContacts(s, contacts) {
  return contacts.filter(c => [c.name,...Object.values(c.native || {}),...c.aliases]
    .filter(Boolean).some(a=>has(s,[a])));
}
function corrected(s) {
  let last = -1, length = 0;
  for (const w of terms.correction) {
    const term = normalize(w);
    const pos = (' '+s+' ').lastIndexOf(' '+term+' ');
    if (pos>=0 && pos+term.length > last+length) { last=pos; length=term.length; }
  }
  return last>=0 ? s.slice(last+length).trim() : s;
}

export function resolveChoice(text, candidates, contacts, confidence=1) {
  const s=normalize(text);
  if (confidence < 0.58) return {kind:'unclear'};
  if (exact(s, terms.cancel)) return {kind:'cancel'};
  const options=contacts.filter(c=>candidates.includes(c.id));
  const matched=findContacts(s,options);
  return matched.length===1 ? {kind:'call',contactId:matched[0].id} : {kind:'unclear'};
}

export function routeIntent(text, config, confidence=1, context={}) {
  const s=normalize(text);
  if (!s) return {kind:'unclear'};
  if (exact(s, terms.stop)||exact(s,terms.cancel)) return {kind:'cancel'};
  if (confidence < 0.58) return {kind:'unclear'};
  if (exact(s,terms.replay)) return {kind:'replay'};
  if (exact(s,terms.wake)) return {kind:'wake'};

  if (['confirm_app','confirm_record','recording'].includes(context.mode))return routeAppAction(s,context.mode);

  if (context.mode==='confirm') {
    return exact(s,terms.confirm) ? {kind:'confirm'} : {kind:'unclear'};
  }
  if (context.mode==='choice') return resolveChoice(s,context.candidates || [],config.contacts,confidence);
  if (context.mode==='alert') {
    if (exact(s,terms.send)) return {kind:'family_alert'};
    return {kind:'unclear'};
  }
  if (has(s,terms.took) && has(s,terms.medicine)) {
    if (has(s,['did not','have not','haven t','didn t','not taken','not took','maybe','might have','not sure','if i','తీసుకోలేదు','వేసుకోలేదు','ले नहीं','नहीं ली','नहीं खाई','shayad','शायद','नहीं लिया','kaaledu','vesukoledu','teesukoledu']))return {kind:'unclear'};
    const meds=config.medicines.filter(m=>has(s,[m.name,...Object.values(m.native || {}),...m.aliases]));
    if (meds.length!==1) return {kind:'unclear'};
    const matched=findContacts(corrected(s),config.contacts);
    const tell=has(s,terms.tell);
    if (tell && matched.length!==1) return {kind:'unclear'};
    const wantsReminder=has(s,terms.remind);
    const reminder=wantsReminder && has(s,terms.evening) ? meds[0].evening : null;
    if (wantsReminder && !reminder) return {kind:'unclear'};
    const morning=has(s,['morning','ఉదయం','పొద్దున','పొద్దుట','podduna','poddun','सुबह','subah']);
    const evening=has(s,terms.evening) && !wantsReminder;
    if(morning && evening)return {kind:'unclear'};
    return {kind:'medicine',medicineId:meds[0].id,contactId:tell?matched[0].id:null,
      remindAt:reminder,slot:morning?'morning':evening?'evening':'unspecified'};
  }
  const appAction=routeAppAction(s,context.mode||'listen');
  if(appAction)return appAction;
  if (has(s,terms.call)) {
    const matched=findContacts(corrected(s),config.contacts);
    if (matched.length===1) return {kind:'call',contactId:matched[0].id};
    if (matched.length===2) return {kind:'choice',candidates:matched.map(c=>c.id)};
    return {kind:'unclear'};
  }
  return {kind:'unknown'};
}
