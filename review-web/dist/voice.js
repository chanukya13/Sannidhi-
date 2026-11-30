// Voice selection is language-safe: no Telugu text is sent to an English
// voice, even if the browser would otherwise pick its default voice.
export const voiceLocale=language=>({te:'te-IN',hi:'hi-IN',en:'en-IN'}[language]||'en-IN');
export const languageName=language=>({te:'Telugu',hi:'Hindi',en:'English'}[language]||'English');
const normalizeLang=tag=>String(tag||'').replaceAll('_','-').toLowerCase();
export const voiceId=v=>v.voiceURI||v.name+'|'+v.lang;
export function regionalVoices(voices,language) {
  const locale=normalizeLang(voiceLocale(language));
  const base=locale.split('-')[0];
  const rank=v=> (normalizeLang(v.lang)===locale?100:0) +
    (/natural|neural|premium|enhanced|wavenet/i.test(v.name||'')?30:0) +
    (/google|microsoft|samantha|lekha|heera/i.test(v.name||'')?8:0) +
    (v.localService?2:0);
  return Array.from(voices||[]).filter(v=>normalizeLang(v.lang).split('-')[0]===base)
    .sort((a,b)=>rank(b)-rank(a));
}
export function selectRegionalVoice(voices,language,preferred='') {
  const matches=regionalVoices(voices,language);
  return matches.find(v=>voiceId(v)===preferred)||matches[0]||null;
}

const hours={
  te:['పన్నెండు','ఒంటి','రెండు','మూడు','నాలుగు','ఐదు','ఆరు','ఏడు','ఎనిమిది','తొమ్మిది','పది','పదకొండు'],
  hi:['बारह','एक','दो','तीन','चार','पाँच','छह','सात','आठ','नौ','दस','ग्यारह']
};
export function naturalTime(time,language,script='native'){
  if(!/^\d{2}:\d{2}$/.test(time||''))return time||'';
  const [h,m]=time.split(':').map(Number);
  if(h>23||m>59)return time;
  const number=h%12||12;
  const period=h<12?'AM':'PM';
  if(language==='en')return number+':'+String(m).padStart(2,'0')+' '+period;
  if(script==='latin'){
    const part=language==='te'?(h<5?'tellavarujamuna':h<12?'poddupoota':h<17?'madhyahnam':h<20?'sayankalam':'ratri'):(h<5?'raat':h<12?'subah':h<17?'dopahar':h<20?'shaam':'raat');
    return language==='te'?part+' '+number+(m?':'+String(m).padStart(2,'0'):'')+' gantlaku':part+' '+number+(m?':'+String(m).padStart(2,'0'):'')+' baje';
  }
  if(language==='te'){
    const part=h<5?'తెల్లవారుజామున':h<12?'పొద్దున':h<17?'మధ్యాహ్నం':h<20?'సాయంత్రం':'రాత్రి';
    return part+' '+hours.te[h%12]+(m?' గంటల '+m+' నిమిషాలకు':h%12===1?' గంటకు':' గంటలకు');
  }
  const part=h<5?'रात':h<12?'सुबह':h<17?'दोपहर':h<20?'शाम':'रात';
  return part+' '+hours.hi[h%12]+' बजे'+(m?' '+m+' मिनट पर':'');
}
