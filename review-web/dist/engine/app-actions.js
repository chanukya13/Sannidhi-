// Fixed destinations: never navigate to a URL extracted from an incoming SMS,
// WhatsApp notification, or arbitrary transcribed instruction.
export const appCatalog = Object.freeze([
  {id:'whatsapp',name:'WhatsApp',native:{te:'వాట్సాప్',hi:'व्हाट्सऐप'},url:'https://web.whatsapp.com/',aliases:['whatsapp','whats app','వాట్సాప్','వాట్సాప్‌','వాట్సాపు','व्हाट्सऐप','व्हाट्सएप','वॉट्सऐप','वाट्सऐप']},
  {id:'youtube',name:'YouTube',native:{te:'యూట్యూబ్',hi:'यूट्यूब'},url:'https://www.youtube.com/',aliases:['youtube','you tube','యూట్యూబ్','యూట్యూబు','यूट्यूब','यूटूब']},
  {id:'maps',name:'Google Maps',native:{te:'గూగుల్ మ్యాప్స్',hi:'गूगल मैप्स'},url:'https://maps.google.com/',aliases:['maps','google maps','మ్యాప్స్','గూగుల్ మ్యాప్స్','मैप्स','गूगल मैप्स']},
  {id:'gmail',name:'Gmail',native:{te:'జీమెయిల్',hi:'जीमेल'},url:'https://mail.google.com/',aliases:['gmail','జీమెయిల్','జిమెయిల్','जीमेल','जी मेल']},
  {id:'photos',name:'Google Photos',native:{te:'గూగుల్ ఫోటోలు',hi:'गूगल फ़ोटो'},url:'https://photos.google.com/',aliases:['google photos','photos','ఫోటోలు','ఫొటోలు','గూగుల్ ఫోటోలు','गूगल फोटो','गूगल फ़ोटो','फोटो','फ़ोटो']},
  {id:'calendar',name:'Google Calendar',native:{te:'క్యాలెండర్',hi:'कैलेंडर'},url:'https://calendar.google.com/',aliases:['calendar','google calendar','క్యాలెండర్','కేలెండర్','कैलेंडर']},
  {id:'browser',name:'Google',native:{te:'గూగుల్',hi:'गूगल'},url:'https://www.google.com/',aliases:['google','browser','chrome','గూగుల్','బ్రౌజర్','క్రోమ్','गूगल','ब्राउज़र','क्रोम']}
]);
// The optional trusted Android wrapper can discover the actual launcher
// activities on the user's device. No arbitrary package or URL from speech
// is ever handed to the operating system.
let installed=[];
const packageToId={
  'com.whatsapp':'whatsapp','com.whatsapp.w4b':'whatsapp',
  'com.google.android.youtube':'youtube','com.google.android.apps.maps':'maps',
  'com.google.android.gm':'gmail','com.google.android.apps.photos':'photos',
  'com.google.android.calendar':'calendar','com.android.chrome':'browser'
};
export function registerNativeApps(apps=[]){
  installed=[];
  if(!Array.isArray(apps))return;
  const seen=new Set();
  for(const app of apps.slice(0,500)){
    const pkg=String(app?.packageName||'');
    const label=String(app?.label||'').trim().slice(0,80);
    if(!/^[a-zA-Z][a-zA-Z0-9_]*(?:\.[a-zA-Z0-9_]+)+$/.test(pkg)||!label||seen.has(pkg))continue;
    seen.add(pkg);
    const known=appCatalog.find(a=>a.id===packageToId[pkg]);
    const id=known&&!installed.some(a=>a.id===known.id)?known.id:'installed:'+pkg;
    installed.push({id,name:known?.name||label,native:known?.native||{},url:known?.url||'',aliases:[...(known?.aliases||[]),label],nativePackage:pkg});
  }
}
export function availableApps(){return [...installed,...appCatalog.filter(a=>!installed.some(b=>b.id===a.id))];}
export const getApp=id=>availableApps().find(app=>app.id===id)||null;

const normalized=s=>String(s||'').normalize('NFKC').toLowerCase().replace(/[\u200c\u200d]/g,'').replace(/[\p{P}\p{S}]/gu,' ').replace(/\s+/g,' ').trim();
function contains(s,terms){
  return terms.some(term=>{
    const t=normalized(term);
    return (' '+s+' ').includes(' '+t+' ')||(/[\u0900-\u097f\u0c00-\u0c7f]/u.test(t)&&s.includes(t));
  });
}
const equals=(s,list)=>list.some(term=>s===normalized(term));
const openTerms=['open','launch','start app','open chey','open cheyyi','teruvu','teravandi','ఓపెన్','తెరువు','తెరవండి','తెరుచు','खोलो','खोल दीजिए','खोल दो','ओपन','ओपन करो','kholo','khol do'];
const negations=['do not','don t','dont','not open','never open','cancel','వద్దు','తెరవకు','ఓపెన్ చేయకు','mat kholo','मत खोलो','मत करो','नहीं खोलना'];
const recordTerms=['record audio','start recording','start audio recording','record my voice','record voice','voice recording','audio record chey','audio recording start chey','recording start chey','record chey','audio record cheyyi','voice record chey','రికార్డింగ్ మొదలుపెట్టు','రికార్డింగ్ స్టార్ట్ చెయ్','రికార్డ్ చెయ్','ఆడియో రికార్డ్ చెయ్','ఆడియో రికార్డింగ్ మొదలుపెట్టు','నా మాట రికార్డ్ చెయ్','रिकॉर्डिंग शुरू करो','आवाज़ रिकॉर्ड करो','ऑडियो रिकॉर्ड करो','आवाज रिकॉर्ड करो','audio record karo','recording shuru karo'];
const stopTerms=['stop recording','stop audio','finish recording','recording stop chey','recording aapu','రికార్డింగ్ ఆపు','రికార్డింగ్ ఆపేయ్','ఆడియో ఆపు','రికార్డింగ్ ఆపేయి','रिकॉर्डिंग बंद करो','रिकॉर्डिंग रोक दो','recording band karo'];
const appConfirm=['open','open it','open chey','open cheyyi','ఓపెన్ చెయ్','ఓపెన్ చేయి','ఓపెన్ చేయండి','తెరువు','ఖోలో','खोलो','खोल दो','ओपन करो','khol do'];
const recordConfirm=['record','start recording','record audio','record chey','record cheyyi','రికార్డ్ చెయ్','రికార్డ్ చేయి','రికార్డింగ్ మొదలుపెట్టు','రికॉर्ड करो','रिकॉर्ड करो','रिकॉर्डिंग शुरू करो','record karo'];
export const isStopRecording=text=>equals(normalized(text),stopTerms);
export function routeAppAction(text,mode='listen'){
  const s=normalized(text);
  if(mode==='confirm_app')return equals(s,appConfirm)?{kind:'confirm_app'}:{kind:'unclear'};
  if(mode==='confirm_record')return equals(s,recordConfirm)?{kind:'confirm_record'}:{kind:'unclear'};
  if(mode==='recording')return isStopRecording(s)?{kind:'stop_recording'}:{kind:'unclear'};
  if(mode!=='listen')return null;
  if(contains(s,negations))return {kind:'unclear'};
  if(isStopRecording(s))return {kind:'no_recording'};
  if(equals(s,recordTerms))return {kind:'record_audio'};
  if(contains(s,openTerms)){
    const matched=availableApps().filter(app=>contains(s,app.aliases));
    // "Google Maps" should not be ambiguous just because it contains Google.
    const matches=matched.some(a=>a.id!=='browser')?matched.filter(a=>a.id!=='browser'):matched;
    if(matches.length===1)return {kind:'open_app',appId:matches[0].id};
    if(matches.length>1)return {kind:'unclear'};
    return {kind:'unsupported_app'};
  }
  return null;
}
