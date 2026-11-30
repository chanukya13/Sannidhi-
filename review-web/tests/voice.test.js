import test from 'node:test';
import assert from 'node:assert/strict';
import {regionalVoices,selectRegionalVoice,naturalTime} from '../dist/voice.js';
import {translate} from '../dist/locale.js';
const voices=[
  {name:'Default US voice',lang:'en-US',voiceURI:'us'},
  {name:'Hindi voice',lang:'hi-IN',voiceURI:'hi'},
  {name:'Basic Telugu',lang:'te-IN',voiceURI:'te-basic'},
  {name:'Telugu natural',lang:'te-IN',voiceURI:'te-natural'},
  {name:'Indian English',lang:'en-IN',voiceURI:'english-in'}
];
test('foreign voice never reads Telugu or Hindi; regional natural voice first',()=>{
  assert.equal(selectRegionalVoice(voices,'te').voiceURI,'te-natural');
  assert.equal(selectRegionalVoice(voices,'te','te-basic').voiceURI,'te-basic');
  assert.equal(selectRegionalVoice(voices,'te','hi').voiceURI,'te-natural');
  assert.equal(selectRegionalVoice(voices.filter(v=>v.lang!=='te-IN'),'te'),null);
  assert.equal(selectRegionalVoice(voices,'hi').voiceURI,'hi');
  assert.equal(selectRegionalVoice(voices,'en').voiceURI,'english-in');
  assert.deepEqual(regionalVoices(voices,'hi').map(v=>v.voiceURI),['hi']);
});
test('medicine time is phrased like speech instead of 24-hour digits',()=>{
  assert.equal(naturalTime('21:00','te'),'రాత్రి తొమ్మిది గంటలకు');
  assert.equal(naturalTime('21:00','hi'),'रात नौ बजे');
  assert.equal(naturalTime('08:00','te'),'పొద్దున ఎనిమిది గంటలకు');
});
test('voice previews and confirmation remain localized even in Roman script',()=>{
  assert.match(translate({language:'te',script:'latin'},'previewSay',{},true),/చెప్పండి, ఏం చేయమంటారు/);
  assert.match(translate({language:'hi',script:'latin'},'previewSay',{},true),/नमस्ते जी/);
  assert.match(translate({language:'hi',script:'native'},'confirmTitle',{name:'चिन्ना'}),/चिन्ना को फ़ोन लगा दूँ/);
});

test('replacement greeting is short and conversational in the selected script',()=>{
  assert.equal(translate({language:'te',script:'native'},'homeDetail'),'చెప్పండి, ఏం చేయమంటారు?');
  assert.equal(translate({language:'te',script:'latin'},'homeDetail'),'Cheppandi, em cheyamantaru?');
  assert.equal(translate({language:'hi',script:'native'},'homeDetail'),'बताइए जी, क्या कर दूँ?');
  assert.equal(translate({language:'hi',script:'latin'},'homeDetail'),'Bataiye ji, kya kar doon?');
});

test('Telugu call confirmation uses the requested call cheyana wording',()=>{
  const native={language:'te',script:'native'};
  const latin={language:'te',script:'latin'};
  assert.equal(translate(native,'confirmTitle',{name:'చిన్నా'}),'చిన్నాకి కాల్ చేయనా?');
  assert.equal(translate(latin,'confirmTitle',{name:'Chinna'}),'Chinna ki call cheyana?');
  assert.match(translate(latin,'confirmSpeak',{name:'చిన్నా'},true),/^చిన్నాకి కాల్ చేయనా\?/);
});
