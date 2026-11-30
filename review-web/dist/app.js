import {api,el,avatar,eventLabel} from './shared.js';
import {translate,displayName} from './locale.js';
import {voiceLocale as localeFor,languageName,voiceId,regionalVoices,selectRegionalVoice,naturalTime} from './voice.js';
import {routeIntent} from './engine/intent.js';
import {createSpeechPlayer} from './speech-player.js';
import {createAudioRecorder,audioStore,audioExtension} from './audio-recorder.js';
import {actionText} from './action-locale.js';
import {getApp,isStopRecording,registerNativeApps,availableApps} from './engine/app-actions.js';

const $=id=>document.getElementById(id);
const nativeBridge=window.SannidhiNative;
if(nativeBridge){
  try{registerNativeApps(JSON.parse(nativeBridge.listLaunchableApps()));}catch{}
}
let config={elder:'Lakshmi',language:'te',script:'native',contacts:[],medicines:[]};
let phase='home',lastSpeech='',lastRate=0.94,timeout,returnTimer,busy=false,speechGeneration=0,speaking=false;
let recognition,recognizing=false,micEnabled=false,holdTimer,turnGeneration=0;
const labels=['screen-label','headline','detail','orb-label'];
const voiceLocale=()=>localeFor(config.language);
const speechPlayer='speechSynthesis' in window && 'SpeechSynthesisUtterance' in window
  ?createSpeechPlayer(window.speechSynthesis,text=>new SpeechSynthesisUtterance(text)):null;
const t=(key,values)=>translate(config,key,values);
const nativeT=(key,values)=>translate(config,key,values,true);
const n=person=>displayName(config,person);
const nativeN=person=>displayName(config,person,true);
const action=(key,values)=>actionText(config,key,values);
const nativeAction=(key,values)=>actionText(config,key,values,true);
const pendingPhases=['confirm','choice','alert','confirm_app','confirm_record'];
let recordingState='idle',recordStarted=0,recordTick,recordingError='',clipUrls=[];
const clips=audioStore(window.indexedDB);
const audioRecorder=createAudioRecorder({
  mediaDevices:navigator.mediaDevices,Recorder:window.MediaRecorder,
  onState:handleRecordingState,
  onClip:handleClip,
  onError:message=>{
    recordingError=message;
    $('recording-status').textContent=message;
    note(message);
    if(recordingState==='idle')renderHome();
  }
});

function durationLabel(seconds){
  return String(Math.floor(seconds/60)).padStart(2,'0')+':'+String(seconds%60).padStart(2,'0');
}
async function refreshClips(){
  const entries=await clips.list();
  clipUrls.forEach(url=>URL.revokeObjectURL(url));clipUrls=[];
  const list=$('audio-clips');list.replaceChildren();
  if(!entries.length){list.append(el('p','help-text','No recordings yet.'));return;}
  for(const clip of entries){
    const card=el('div','clip-row');
    card.append(el('strong','',new Date(clip.at).toLocaleString('en-IN',{timeZone:'Asia/Kolkata'})+' · '+durationLabel(clip.duration)));
    const url=URL.createObjectURL(clip.blob);clipUrls.push(url);
    const audio=el('audio');audio.controls=true;audio.preload='metadata';audio.src=url;card.append(audio);
    const actions=el('div','clip-actions');
    const download=el('a','','Download');download.href=url;download.download='sannidhi-recording-'+clip.id+'.'+audioExtension(clip.blob.type);
    const remove=el('button','','Delete');remove.type='button';remove.onclick=async()=>{
      if(!window.confirm('Delete this local recording?'))return;
      await clips.remove(clip.id);await refreshClips();
    };
    actions.append(download,remove);card.append(actions);list.append(card);
  }
}
function handleRecordingState(state){
  recordingState=state;
  const active=state!=='idle';
  $('stop-recording').hidden=!active;
  $('stop-recording').disabled=state==='saving';
  $('stop-recording').textContent=state==='requesting'?'Cancel microphone request':state==='saving'?'Saving…':'Stop recording';
  $('voice-stop').disabled=active;
  $('record-indicator').hidden=state!=='recording';
  clearInterval(recordTick);
  if(state==='requesting'){
    phase='recording';
    render({label:action('recordTitle'),title:action('recordWait'),detail:action('recordDetail'),orbLabel:''});
    $('recording-status').textContent='Waiting for the browser microphone permission.';
  }else if(state==='recording'){
    phase='recording';recordStarted=Date.now();
    render({label:'● '+action('recordActive'),title:action('recordLive'),detail:action('recordLimit'),orbLabel:$('voice-stop').checked&&micEnabled?action('recordStop'):action('recordStopManual')});
    $('record-indicator').hidden=false;
    const update=()=>$('record-clock').textContent=durationLabel(Math.min(60,Math.floor((Date.now()-recordStarted)/1000)));
    update();recordTick=setInterval(update,250);
    $('recording-status').textContent=$('voice-stop').checked?'Recording. Say Stop, use the stop button, or wait up to 60 seconds. Voice recognition may use its own speech service.':'Recording locally. Use Stop recording or wait for the one-minute limit.';
    if($('voice-stop').checked)resumeRecognition();
  }else if(state==='saving'){
    pauseRecognition();$('recording-status').textContent='Saving the recording on this device…';
  }else{
    pauseRecognition();api('/api/cancel','POST',{}).catch(()=>{});
    phase='home';renderHome();resumeRecognition();
  }
}
async function handleClip(clip){
  const persisted=await clips.save(clip);
  await api('/api/recording/saved','POST',{duration:clip.duration}).catch(()=>{});
  await refreshClips();await updateActivity();
  $('recording-status').textContent=persisted?'Recording saved on this device. Play or download it below.':'Recording available for playback/download until this page closes. Browser storage unavailable.';
  if(phase==='home')resultScreen(action('recordSaved'),nativeAction('recordSaved'),{noteText:'Audio recorded locally · '+clip.duration+' seconds.'});
}
async function beginRecording(){
  stopSpeaking();pauseRecognition();clearTimeout(timeout);clearTimeout(returnTimer);
  recordingError='';
  if(!$('voice-stop').checked){
    // Do not send private audio to a speech recognizer while recording.
    // Resume the original wake-word listener after recording stops.
    pauseRecognition();
  }
  const started=await audioRecorder.start();
  if(!started){
    await api('/api/cancel','POST',{}).catch(()=>{});
    renderHome();resumeRecognition();
    if(recordingError)note(recordingError);
  }
}
function launchApp(app){
  const target=getApp(app?.id);
  if(!target)return;
  phase='home';
  render({label:t('resultLabel'),title:action('appLaunch',{app:n(target)}),detail:action('appDetail'),orbLabel:''});
  note('Opening '+target.name+'. Use Back to return to Sannidhi.');
  speak(nativeAction('appLaunch',{app:nativeN(target)}),{after:()=>{
    pauseRecognition();
    // Same-tab navigation works without an asynchronously blocked popup.
    // The OS decides whether the HTTPS link opens its installed application.
    if(target.nativePackage&&nativeBridge){
      try{
        if(nativeBridge.launchApp(target.nativePackage)){
          renderHome();note('Requested Android to open '+target.name+'.');return;
        }
      }catch{}
    }
    if(target.url)window.location.assign(target.url);
    else {renderHome();note('This installed app could not be opened. No other app was launched.');}
  }});
}
$('stop-recording').addEventListener('click',()=>audioRecorder.stop());
document.addEventListener('visibilitychange',()=>{if(document.hidden&&audioRecorder.active())audioRecorder.stop();});
window.addEventListener('pagehide',()=>{audioRecorder.stop();pauseRecognition();stopSpeaking();});

function note(message){$('operator-note').textContent=message;}
function showPhoneOnMobile(){
  if(matchMedia('(max-width:850px)').matches)$('launcher').scrollIntoView({behavior:'smooth',block:'start'});
}
const demoPhrases={
  te:{call:'రమేష్ కాదు, చిన్నాకి ఫోన్ చెయ్',medicine:'పొద్దున బీపీ మాత్ర వేసుకున్నా, రమేష్‌కి చెప్పు, రాత్రి మళ్లీ గుర్తు చెయ్',replay:'మళ్లీ చెప్పు',start:'స్టార్ట్',stop:'వద్దు'},
  hi:{call:'रमेश नहीं, चिन्ना को फ़ोन लगा दो',medicine:'सुबह बीपी की गोली ले ली, रमेश को बता दो, रात को फिर याद दिलाना',replay:'फिर से बोलो',start:'स्टार्ट',stop:'मत करो'},
  en:{call:'Ramesh—actually no, call Chinna',medicine:'I took my morning BP tablet, tell Ramesh, remind me at night',replay:'Repeat',start:'Start',stop:'Stop'}
};
const appExample=lang=>({te:'వాట్సాప్ ఓపెన్ చెయ్',hi:'व्हाट्सऐप खोल दो',en:'Open WhatsApp'}[lang]||'Open WhatsApp');
const recordExample=lang=>({te:'ఆడియో రికార్డ్ చెయ్',hi:'आवाज़ रिकॉर्ड करो',en:'Record audio'}[lang]||'Record audio');
const voicePrefsKey=()=> 'sannidhi.voice.'+config.language;
function voicePreference(){try{return localStorage.getItem(voicePrefsKey())||'';}catch{return '';}}
function availableVoices(){return 'speechSynthesis'in window?speechSynthesis.getVoices():[];}
function voiceStatus(message,state='ready'){
  const node=$('regional-voice-status');
  node.textContent=message;node.dataset.state=state;
}
function refreshVoiceOptions(){
  const preferred=voicePreference();
  const matches=regionalVoices(availableVoices(),config.language);
  const select=$('regional-voice');
  select.replaceChildren(new Option('Auto · best regional voice',''));
  for(const item of matches)select.add(new Option(item.name+' · '+item.lang,voiceId(item)));
  select.value=matches.some(v=>voiceId(v)===preferred)?preferred:'';
  const voice=selectRegionalVoice(matches,config.language,select.value);
  if(voice){
    voiceStatus(languageName(config.language)+' voice: '+voice.name+'. Tap Hear voice to compare.');
  }else{
    voiceStatus('No '+languageName(config.language)+' speaking voice found on this device. Add that language in your phone’s text-to-speech settings. No foreign-language voice will be used.','missing');
  }
  return voice;
}
function updateLanguageControls(){
  for(const button of document.querySelectorAll('[data-language]'))button.setAttribute('aria-pressed',String(button.dataset.language===config.language));
  const phrases=demoPhrases[config.language]||demoPhrases.en;
  $('call-example').textContent='“'+phrases.call+'”';
  $('medicine-example').textContent='“'+phrases.medicine+'”';
  $('replay-chip').dataset.phrase=phrases.replay;
  $('open-example').textContent=appExample(config.language);
  $('record-example').textContent=recordExample(config.language);
  $('supported-apps').textContent=(nativeBridge?'Installed apps and web destinations: ':'Supported web destinations: ')+availableApps().map(a=>a.name).join(', ');
  refreshVoiceOptions();
}
async function changeLanguage(language){
  if(busy||recordingState!=='idle'||!demoPhrases[language])return;
  busy=true;
  stopSpeaking();pauseRecognition();clearTimeout(timeout);clearTimeout(returnTimer);
  try {
    await api('/api/cancel','POST',{});
    const next=await api('/api/config','PUT',{...config,language,script:'native'});
    config=next.config;lastSpeech='';lastRate=.94;
    $('transcript-live').textContent='';
    renderHome();clock();updateLanguageControls();
    note(languageName(language)+' selected. Tap Hear voice, or try a localized scenario below.');
    await updateActivity();
  }catch{note('Could not switch the language. Refresh and try again.');}
  finally{busy=false;resumeRecognition();}
}
const compactLayout=matchMedia('(max-width:850px)');
function positionVoiceReview(){
  const slot=$(compactLayout.matches?'review-mobile-slot':'review-desktop-slot');
  if($('language-review').parentElement!==slot)slot.append($('language-review'));
}
positionVoiceReview();
compactLayout.addEventListener('change',positionVoiceReview);
for(const button of document.querySelectorAll('[data-language]'))button.addEventListener('click',()=>changeLanguage(button.dataset.language));
$('regional-voice').addEventListener('change',()=>{
  try{localStorage.setItem(voicePrefsKey(),$('regional-voice').value);}catch{}
  refreshVoiceOptions();
});
$('listen-preview').addEventListener('click',async()=>{
  if(busy||recordingState!=='idle')return;
  if(phase!=='home'){
    await api('/api/cancel','POST',{});
    renderHome();
  }
  speak(nativeT('previewSay'),{remember:false});
});
if('speechSynthesis'in window)speechSynthesis.addEventListener('voiceschanged',refreshVoiceOptions);

function syncMicLabel(){
  $('mobile-mic').textContent=micEnabled?'Disable mic':'Enable mic';
}
function render({label='',title,detail='',orbLabel='',cues=[],contact,choices,alert=false,clock=false}) {
  $('phone').classList.toggle('alerting',alert);
  $('clock-block').hidden=!clock;
  $('alert-shield').hidden=!alert;
  $('portrait').hidden=!contact;
  $('choice-list').hidden=!choices;
  $('portrait').replaceChildren();
  if(contact)$('portrait').append(avatar(contact));
  $('choice-list').replaceChildren();
  if(choices)for(const person of choices){
    const p=el('div','choice-person');
    const a=el('span','avatar');a.append(avatar(person));p.append(a,el('span','',n(person)));
    $('choice-list').append(p);
  }
  for(const [id,txt] of labels.map((id,i)=>[id,[label,title,detail,orbLabel][i]]))$(id).textContent=txt;
  $('screen-label').hidden=!label;
  $('voice-cues').replaceChildren(...cues.map((cue,i)=>el('div','voice-cue'+(i>0?' cancel':''),cue)));
  $('orb').classList.toggle('active',phase!=='home'||micEnabled);
  $('phone').setAttribute('data-phase',phase);
}
function renderHome(){
  phase='home';clearTimeout(timeout);clearTimeout(returnTimer);
  $('phone').lang=voiceLocale();
  $('hidden-settings').querySelector('small').textContent=t('brand');
  $('footer-text').textContent=t('footer');
  const elder=config.language==='en'||config.script==='latin'?config.elder:config.elder==='Lakshmi'?(config.language==='te'?'లక్ష్మి':'लक्ष्मी'):config.elder;
  render({title:t('hello',{elder}),detail:t('homeDetail'),clock:true,cues:[t('wake')],orbLabel:t('idleVoice')});
}
function clock(){
  const now=new Date();
  const short=new Intl.DateTimeFormat('en-IN',{timeZone:'Asia/Kolkata',hour:'numeric',minute:'2-digit',hour12:true}).format(now);
  $('clock').textContent=short.toUpperCase();
  $('top-time').textContent=short;
  $('date').textContent=new Intl.DateTimeFormat(config.script==='native'?voiceLocale():'en-IN',{timeZone:'Asia/Kolkata',weekday:'long',month:'long',day:'numeric'}).format(now);
}
setInterval(clock,1000);
if(navigator.getBattery)navigator.getBattery().then(b=>{
  const update=()=>$('battery').textContent=Math.round(b.level*100)+'%';
  update();b.addEventListener('levelchange',update);
}).catch(()=>{});

function pauseRecognition(){
  if(recognition&&recognizing){try{recognition.abort();}catch{}}
}
function resumeRecognition(){
  if(!micEnabled||!recognition||recognizing||speaking||busy||(recordingState!=='idle'&&(recordingState!=='recording'||!$('voice-stop').checked)))return;
  try{recognition.lang=voiceLocale();recognition.start();recognizing=true;}catch{}
}
function stopSpeaking(){
  speechGeneration++;speaking=false;$('orb').classList.remove('speaking');
  speechPlayer?.cancel();
}
function armTimeout(){
  clearTimeout(timeout);
  if(['home','recording'].includes(phase))return;
  timeout=setTimeout(async()=>{
    note('8 seconds of silence — safely returned home. No pending action executed.');
    try{await api('/api/cancel','POST',{});}catch{}
    renderHome();speak(nativeT('cancel'),{remember:false});
  },8000);
}
function speak(message,{remember=true,rate=0.94,after=()=>{}}={}){
  stopSpeaking();clearTimeout(timeout);
  if(remember){lastSpeech=message;lastRate=rate;}
  const generation=speechGeneration;
  speaking=true;pauseRecognition();$('orb').classList.add('speaking');
  let done=false;
  const finish=()=>{
    if(done||generation!==speechGeneration)return;
    done=true;speaking=false;$('orb').classList.remove('speaking');
    armTimeout();resumeRecognition();after();
  };
  if(!message){finish();return;}
  const voice=selectRegionalVoice(availableVoices(),config.language,$('regional-voice').value||voicePreference());
  if(!voice||!speechPlayer){
    refreshVoiceOptions();finish();return;
  }
  speechPlayer.play(message,{
    voice,rate,
    onSegment:({index,total})=>voiceStatus('Speaking with '+voice.name+' · '+index+'/'+total),
    onFinish:({status})=>{
      if(generation!==speechGeneration)return;
      if(status==='completed')refreshVoiceOptions();
      else{
        voiceStatus('The regional voice stopped unexpectedly. Try Hear voice again or another regional voice.','missing');
        // If actual playback failed mid-confirmation, cancel rather than
        // opening a confirmation window before the cancellation cue was heard.
        if(pendingPhases.includes(phase)){
          phase='home';
          api('/api/cancel','POST',{}).catch(()=>{});
          renderHome();
          note('The voice prompt was incomplete. Returned home safely; no action taken. Try the scenario again.');
        }
      }
      finish();
    }
  });
}
function resultScreen(display,spoken,{noteText}={}){
  phase='home';
  render({label:t('resultLabel'),title:display,detail:t('resultDemo'),orbLabel:t('returnHome')});
  if(noteText)note(noteText);
  speak(spoken,{after:()=>{clearTimeout(returnTimer);returnTimer=setTimeout(renderHome,2500);}});
}
function showResponse(result){
  clearTimeout(returnTimer);
  phase=result.phase;
  switch(result.kind){
    case 'need_wake':note('Say Start first to activate Sannidhi.');renderHome();break;
    case 'listening':
      render({label:t('listenLabel'),title:t('listenTitle'),detail:t('listenDetail'),cues:[t('listenCue'),t('stop')],orbLabel:t('listenVoice')});speak(nativeT('listenTitle')+' '+nativeT('listenDetail'));break;
    case 'confirm_call':
      render({label:t('confirmLabel'),title:t('confirmTitle',{name:n(result.contact)}),detail:t('confirmDetail'),contact:result.contact,cues:[t('yes'),t('no')],orbLabel:t('confirmVoice')});
      note('Awaiting explicit voice confirmation; nothing has been dialed.');speak(nativeT('confirmSpeak',{name:nativeN(result.contact)}));break;
    case 'confirm_app':
      render({label:t('confirmLabel'),title:action('appTitle',{app:n(result.app)}),detail:action('appDetail'),cues:[action('appYes'),action('appNo')],orbLabel:t('confirmVoice')});
      note('Sannidhi will open the supported destination only after explicit confirmation.');
      speak(nativeAction('appQuestion',{app:nativeN(result.app)}));break;
    case 'open_app':launchApp(result.app);break;
    case 'confirm_record':
      render({label:t('confirmLabel'),title:action('recordTitle'),detail:action('recordDetail'),cues:[action('recordYes'),action('recordNo')],orbLabel:t('confirmVoice')});
      speak(nativeAction('recordQuestion'));break;
    case 'start_recording':beginRecording();break;
    case 'stop_recording':audioRecorder.stop();break;
    case 'recording_active':break;
    case 'unsupported_app':resultScreen(action('unsupported'),nativeAction('unsupported'),{noteText:'Supported destinations: WhatsApp, YouTube, Maps, Gmail, Photos, Calendar and Google. Arbitrary installed apps require Android integration.'});break;
    case 'no_recording':resultScreen(action('noRecording'),nativeAction('noRecording'));break;
    case 'choose_contact':
      render({label:t('chooseLabel'),title:t('chooseTitle'),detail:t('chooseDetail'),choices:result.choices,cues:[t('no')],orbLabel:t('confirmVoice')});
      speak(nativeT('chooseSpeak',{first:nativeN(result.choices[0]),second:nativeN(result.choices[1])}));break;
    case 'clarify':
      note('Low confidence or unclear instruction. Asking once, then canceling safely.');speak(nativeT('clarify'),{remember:false,rate:.86});$('orb-label').textContent=t('clarify');break;
    case 'cancelled':
      renderHome();speak(nativeT('cancel'),{remember:false});note('Canceled. No pending call or alert was executed.');break;
    case 'replay':
      if(lastSpeech){note('Replaying the last spoken message.');speak(lastSpeech,{remember:false,rate:lastRate});}else{speak(nativeT('homeDetail'));}break;
    case 'called':resultScreen(t('called',{name:n(result.contact)}),nativeT('called',{name:nativeN(result.contact)}),{noteText:'Nickname resolved; call simulated directly (no real phone call placed).'});break;
    case 'medicine_logged':{
      const display=[t('dose'),result.contact?t('family',{name:n(result.contact)}):'',result.remindAt?t('reminder',{time:naturalTime(result.remindAt,config.language,config.script)}):''].filter(Boolean).join(' ');
      const speech=[nativeT('dose'),result.contact?nativeT('family',{name:nativeN(result.contact)}):'',result.remindAt?nativeT('reminder',{time:naturalTime(result.remindAt,config.language,'native')}):''].filter(Boolean).join(' ');
      resultScreen(display,speech,{noteText:'Dose logged in local storage'+(result.remindAt?', reminder at '+result.remindAt+' IST':'')+(result.contact?', family WhatsApp event simulated':'')+'.'});break;}
    case 'already_logged':resultScreen(t('duplicate'),nativeT('duplicate'),{noteText:'No duplicate dose, reminder or family message created.'});break;
    case 'scam':
      render({label:t('alertLabel'),title:t('alertTitle'),detail:t('alertDetail'),alert:true,cues:[t('alertCue'),t('alertCancel')],orbLabel:t('alertVoice')});
      note('FAKE MESSAGE demo — suspected scam; no link opened. '+result.alert.classification.reasons.join(' · '));speak(nativeT('alertSay'));break;
    case 'family_notified':resultScreen(t('notified'),nativeT('notified'),{noteText:'Caregiver warning recorded (simulated WhatsApp alert).'});break;
    case 'no_family':resultScreen(t('noFamily'),nativeT('noFamily'));break;
    default:renderHome();
  }
}
async function updateActivity(){
  try{
    const state=await api('/api/state');
    $('events').replaceChildren();
    if(!state.events.length)$('events').append(el('li','','No actions yet'));
    for(const event of state.events.slice(0,8)){
      const row=el('li');row.append(el('span','',eventLabel(event)),el('time','',new Date(event.at).toLocaleTimeString('en-IN',{timeZone:'Asia/Kolkata',hour:'2-digit',minute:'2-digit'})));$('events').append(row);
    }
  }catch{}
}
async function send(text,confidence=1){
  if(!text.trim()||busy)return;
  if(recordingState!=='idle'){
    const intent=routeIntent(text,config,confidence,{mode:'recording'});
    if(intent.kind==='cancel'||isStopRecording(text))audioRecorder.stop();
    return;
  }
  if(speaking&&pendingPhases.includes(phase)){
    const intent=routeIntent(text,config,confidence,{mode:phase});
    if(!['cancel','replay'].includes(intent.kind)){
      note('Wait until the full question ends, then say your reply. No action taken yet.');
      return;
    }
  }
  const generation=++turnGeneration;
  busy=true;clearTimeout(timeout);clearTimeout(returnTimer);stopSpeaking();pauseRecognition();
  $('transcript-live').textContent='“'+text.trim().slice(0,140)+'”';
  try{
    const result=await api('/api/turn','POST',{text,confidence});
    if(generation===turnGeneration){showResponse(result);await updateActivity();}
  }catch{note('Could not process the transcript. Returning safely to Home.');await api('/api/cancel','POST',{}).catch(()=>{});renderHome();}
  finally{busy=false;resumeRecognition();}
}
async function scenario(text){
  if(busy||recordingState!=='idle')return;
  if(phase!=='home'){await api('/api/cancel','POST',{});renderHome();}
  // The preset represents one operator-selected demo. Enter listening without
  // queuing a welcome sentence that would be immediately cut off.
  await api('/api/turn','POST',{text:(demoPhrases[config.language]||demoPhrases.en).start,confidence:1});
  await send(text);showPhoneOnMobile();
}
async function incoming(test){
  if(busy||recordingState!=='idle')return;
  busy=true;
  try{
    const result=await api('/api/notification','POST',test);
    if(result.kind==='silent')note('Normal / OTP-style message remained silent. Nothing appeared on the elder screen.');
    else{clearTimeout(timeout);stopSpeaking();pauseRecognition();showResponse(result);await updateActivity();showPhoneOnMobile();}
  }catch{note('Could not simulate the notification.');}
  finally{busy=false;resumeRecognition();}
}

$('submit-transcript').addEventListener('click',()=>{const text=$('transcript').value;$('transcript').value='';send(text);});
$('transcript').addEventListener('keydown',e=>{if(e.key==='Enter'){$('submit-transcript').click();}});
document.querySelectorAll('[data-phrase]').forEach(button=>button.addEventListener('click',()=>send(button.dataset.phrase)));
$('unclear-chip').addEventListener('click',async()=>{if(phase==='home')await send('Start');await send('…',.28);});
$('demo-call').addEventListener('click',()=>scenario((demoPhrases[config.language]||demoPhrases.en).call));
$('demo-open-app').addEventListener('click',()=>scenario(appExample(config.language)));
$('demo-record').addEventListener('click',()=>scenario(recordExample(config.language)));
$('demo-medicine').addEventListener('click',()=>scenario((demoPhrases[config.language]||demoPhrases.en).medicine));
$('demo-scam').addEventListener('click',()=>incoming({channel:$('notification-channel').value,sender:'DEMO-TEST',text:'[SIMULATED] ₹10,000 credited. KYC update required. Tap the link immediately.'}));
$('demo-otp').addEventListener('click',()=>incoming({channel:$('notification-channel').value,sender:'XX-DEMOXX',text:'[SIMULATED] Your OTP is 123456. Do not share it.'}));
function setupVoice(){
  const SpeechRecognition=window.SpeechRecognition||window.webkitSpeechRecognition;
  if(!SpeechRecognition){note('Speech recognition is unavailable in this browser. Use Wispr Flow or the transcript field.');return;}
  recognition=new SpeechRecognition();
  recognition.continuous=true;recognition.interimResults=false;
  recognition.onstart=()=>{recognizing=true;$('voice-status').textContent='Mic active · '+voiceLocale();};
  recognition.onresult=e=>{
    if(speaking||!micEnabled)return;
    for(let i=e.resultIndex;i<e.results.length;i++){
      if(!e.results[i].isFinal)continue;
      const result=e.results[i][0];
      const text=result.transcript.trim();
      if(recordingState!=='idle'){
        // Only an explicit stop command is acted on; all other recognised
        // content is discarded and never enters the transcript history.
        if($('voice-stop').checked&&(isStopRecording(text)||routeIntent(text,config,1,{mode:'recording'}).kind==='cancel'))audioRecorder.stop();
        continue;
      }
      // While idle the recognizer is only a wake-word detector. All other
      // captured audio is discarded without saving or submitting a transcript.
      if(phase==='home'&&!['wake','replay'].includes(routeIntent(text,config,1).kind))continue;
      send(text,Number.isFinite(result.confidence)?result.confidence:1);
      break;
    }
  };
  recognition.onend=()=>{recognizing=false;if(micEnabled&&!speaking)setTimeout(resumeRecognition,350);};
  recognition.onerror=e=>{
    if(['not-allowed','service-not-allowed','audio-capture','network','language-not-supported'].includes(e.error)){
      micEnabled=false;recognizing=false;$('mic-toggle').textContent='Enable mic';syncMicLabel();
      $('voice-status').textContent='Mic unavailable · transcript mode';
      note('Browser voice service unavailable or permission denied. Use Wispr Flow or typed commands.');
      $('orb').classList.toggle('active',phase!=='home');
    }
  };
  micEnabled=true;$('mic-toggle').textContent='Disable mic';resumeRecognition();
}
$('mic-toggle').addEventListener('click',()=>{
  if(micEnabled){micEnabled=false;pauseRecognition();$('mic-toggle').textContent='Enable mic';$('voice-status').textContent='Microphone disabled';$('orb').classList.toggle('active',phase!=='home');}
  else{setupVoice();$('orb').classList.toggle('active',micEnabled||phase!=='home');}
  syncMicLabel();
});
$('mobile-mic').addEventListener('click',()=>$('mic-toggle').click());
const settings=$('hidden-settings');
function beginHold(){if(recordingState!=='idle')return;clearTimeout(holdTimer);holdTimer=setTimeout(()=>location.href='/caregiver.html',3000);}
function endHold(){clearTimeout(holdTimer);}
settings.addEventListener('pointerdown',e=>{settings.setPointerCapture(e.pointerId);beginHold();});
['pointerup','pointercancel','lostpointercapture','blur'].forEach(e=>settings.addEventListener(e,endHold));
settings.addEventListener('keydown',e=>{if((e.key===' '||e.key==='Enter')&&!e.repeat){e.preventDefault();beginHold();}});
settings.addEventListener('keyup',endHold);
async function checkReminders(){
  if(phase!=='home'||busy||speaking||recordingState!=='idle')return;
  try{const {reminders}=await api('/api/reminders/due','POST',{});
    if(reminders.length){
      const record=reminders[0];const medicine=config.medicines.find(m=>m.id===record.medicineId)||{name:record.medicine};
      render({label:t('reminderLabel'),title:t('reminderTitle',{medicine:n(medicine)}),detail:t('reminderDetail'),orbLabel:t('replayCue')});
      speak(nativeT('reminderSay',{medicine:nativeN(medicine)}),{after:()=>{returnTimer=setTimeout(renderHome,5000);}});
    }
  }catch{}
}
async function init(){
  try{const state=await api('/api/state');config=state.config;await api('/api/cancel','POST',{});renderHome();clock();updateLanguageControls();await updateActivity();note(state.persistence?'Key-free demo ready. Settings and sample records stay in this browser.':'Key-free demo ready. Browser storage is unavailable; records may not persist.');checkReminders();}
  catch{note('Could not initialize the demo. Try refreshing this page.');renderHome();}
}
init();refreshClips();setInterval(checkReminders,15000);
