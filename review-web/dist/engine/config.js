export const defaults = {
  elder: 'Lakshmi',
  language: 'te',
  script: 'native',
  allowCloud: false,
  contacts: [
    { id: 'chinna', name: 'Chinna', native: {te:'చిన్నా',hi:'चिन्ना'}, relation: 'Son', aliases: ['chinna','chinnaku','chinnaki','చిన్న','చిన్నా','చిన్నకి','चिन्ना','छोटू'], phone: '', avatar: 'son', photo: '' },
    { id: 'ramesh', name: 'Ramesh', native: {te:'రమేష్',hi:'रमेश'}, relation: 'Son', aliases: ['ramesh','rameshki','రమేష్','రమేష్ కి','रमेश'], phone: '', avatar: 'son2', photo: '' },
    { id: 'amma', name: 'Anjali', native: {te:'అంజలి',hi:'अंजलि'}, relation: 'Daughter', aliases: ['anjali','ammu','అంజలి','అమ్ము','अंजलि','अम्मू'], phone: '', avatar: 'daughter', photo: '' }
  ],
  medicines: [
    {id: 'bp', name: 'BP tablet', native: {te:'బీపీ మాత్ర',hi:'बीपी की गोली'}, aliases:['bp','బీపీ','బిపి','बीपी','blood pressure'], morning: '08:00', evening: '21:00'}
  ]
};

const clean = (v, max=80) => typeof v === 'string' ? v.trim().slice(0,max) : '';
const id = (v) => /^[a-z0-9_-]{1,45}$/i.test(v || '') ? v : '';
const time = v => /^([01]\d|2[0-3]):[0-5]\d$/.test(v || '') ? v : '';
const photo = v => typeof v === 'string' && v.length <= 400000 && /^data:image\/(jpeg|png|webp);base64,[A-Za-z0-9+/=]+$/.test(v) ? v : '';
const aliases = v => (Array.isArray(v) ? v : []).slice(0,30).map(x=>clean(x,80)).filter(Boolean);
const native = v => ({te:clean(v?.te),hi:clean(v?.hi)});

export function validateConfig(input) {
  if (!input || typeof input !== 'object') throw new Error('Invalid settings');
  const contacts = (Array.isArray(input.contacts) ? input.contacts : []).slice(0,20).map(c => ({
    id: id(c.id), name: clean(c.name), native: native(c.native),
    relation: clean(c.relation), aliases: aliases(c.aliases),
    phone: /^\+?[0-9 ()-]{7,20}$/.test(c.phone || '') ? c.phone : '',
    avatar: ['son','son2','daughter'].includes(c.avatar) ? c.avatar : 'son',
    photo: photo(c.photo)
  })).filter(c=>c.id && c.name);
  const medicines = (Array.isArray(input.medicines) ? input.medicines : []).slice(0,20).map(m => ({
    id: id(m.id), name: clean(m.name), native: native(m.native),
    aliases: aliases(m.aliases), morning: time(m.morning), evening: time(m.evening)
  })).filter(m=>m.id && m.name);
  if (new Set(contacts.map(c=>c.id)).size !== contacts.length ||
      new Set(medicines.map(m=>m.id)).size !== medicines.length) throw new Error('Duplicate IDs');
  return {
    elder: clean(input.elder) || 'Lakshmi',
    language: ['te','hi','en'].includes(input.language) ? input.language : 'te',
    script: input.script === 'latin' ? 'latin' : 'native',
    allowCloud: input.allowCloud === true,
    contacts, medicines
  };
}
