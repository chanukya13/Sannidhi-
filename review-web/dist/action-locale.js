const phrases={
  en:{
    appTitle:'Open {app}?',appQuestion:'Shall I open {app}? Say open. Or say no.',appYes:'Say “Open”',appNo:'Say “No”',appLaunch:'Opening {app}.',appDetail:'Your browser will open the supported destination.',
    recordTitle:'Record audio?',recordQuestion:'Shall I record your voice? Say record. Or say no.',recordYes:'Say “Record”',recordNo:'Say “No”',recordDetail:'Microphone permission is required. Audio stays on this device.',
    recordActive:'Recording audio',recordLive:'Recording…',recordLimit:'Up to one minute.',recordStop:'Say stop recording, or use the stop button.',recordStopManual:'Use Stop recording in the demo controls.',recordSaved:'Your recording is saved.',recordWait:'Allow microphone access to begin.',recordError:'Could not record audio.',unsupported:'That app is not supported on this browser.',noRecording:'There is no active recording.'
  },
  te:{
    appTitle:'{app} ఓపెన్ చేయనా?',appQuestion:'{app} ఓపెన్ చేయనా? ఓపెన్ చెయ్ అనండి. లేదంటే, వద్దు అనండి.',appYes:'“ఓపెన్ చెయ్” అనండి',appNo:'“వద్దు” అనండి',appLaunch:'సరే, {app} ఓపెన్ చేస్తున్నా.',appDetail:'మీ ఫోన్లో లేదా బ్రౌజర్లో ఓపెన్ అవుతుంది.',
    recordTitle:'ఆడియో రికార్డ్ చేయనా?',recordQuestion:'మీ మాట రికార్డ్ చేయనా? రికార్డ్ చెయ్ అనండి. లేదంటే, వద్దు అనండి.',recordYes:'“రికార్డ్ చెయ్” అనండి',recordNo:'“వద్దు” అనండి',recordDetail:'మైక్ పర్మిషన్ కావాలి. రికార్డింగ్ మీ ఫోన్లోనే ఉంటుంది.',
    recordActive:'రికార్డింగ్ చేస్తున్నా',recordLive:'రికార్డింగ్…',recordLimit:'ఒక నిమిషం వరకు.',recordStop:'ఆపాలంటే, రికార్డింగ్ ఆపు అని చెప్పండి లేదా స్టాప్ నొక్కండి.',recordStopManual:'ఆపాలంటే డెమో కంట్రోల్స్‌లో స్టాప్ నొక్కండి.',recordSaved:'మీ రికార్డింగ్ సేవ్ అయింది.',recordWait:'మైక్ పర్మిషన్ ఇవ్వండి.',recordError:'రికార్డింగ్ అవ్వలేదండి.',unsupported:'ఈ యాప్ బ్రౌజర్లో ఓపెన్ చేయలేనండి.',noRecording:'ఇప్పుడు రికార్డింగ్ అవ్వడం లేదు.'
  },
  hi:{
    appTitle:'{app} खोल दूँ?',appQuestion:'{app} खोल दूँ? खोल दो बोलिए। नहीं तो, मत करो बोलिए।',appYes:'“खोल दो” बोलिए',appNo:'“मत करो” बोलिए',appLaunch:'ठीक है जी, {app} खोल रही हूँ।',appDetail:'यह फ़ोन या ब्राउज़र में खुलेगा।',
    recordTitle:'आवाज़ रिकॉर्ड करूँ?',recordQuestion:'आपकी आवाज़ रिकॉर्ड करूँ? रिकॉर्ड करो बोलिए। नहीं तो, मत करो बोलिए।',recordYes:'“रिकॉर्ड करो” बोलिए',recordNo:'“मत करो” बोलिए',recordDetail:'माइक की अनुमति चाहिए। रिकॉर्डिंग इसी फ़ोन में रहेगी।',
    recordActive:'आवाज़ रिकॉर्ड हो रही है',recordLive:'रिकॉर्डिंग…',recordLimit:'एक मिनट तक।',recordStop:'रोकना हो तो रिकॉर्डिंग बंद करो बोलिए या स्टॉप दबाइए।',recordStopManual:'रोकने के लिए डेमो में स्टॉप दबाइए।',recordSaved:'आपकी रिकॉर्डिंग सेव हो गई।',recordWait:'माइक की अनुमति दीजिए।',recordError:'रिकॉर्डिंग नहीं हो पाई जी।',unsupported:'यह ऐप इस ब्राउज़र में नहीं खोल सकती।',noRecording:'अभी रिकॉर्डिंग चालू नहीं है।'
  },
  'te-latin':{
    appTitle:'{app} open cheyana?',appQuestion:'{app} open cheyana? Open chey anandi. Ledante, vaddu anandi.',appYes:'“Open chey” anandi',appNo:'“Vaddu” anandi',appLaunch:'Sare, {app} open chesthunna.',appDetail:'Mee phone lo leda browser lo open avuthundi.',
    recordTitle:'Audio record cheyana?',recordQuestion:'Mee mata record cheyana? Record chey anandi. Ledante, vaddu anandi.',recordYes:'“Record chey” anandi',recordNo:'“Vaddu” anandi',recordDetail:'Mic permission kavali. Recording mee phone lone untundi.',
    recordActive:'Recording chesthunna',recordLive:'Recording…',recordLimit:'Oka nimisham varaku.',recordStop:'Recording aapu anandi leda Stop nokkandi.',recordStopManual:'Aapalante demo controls lo Stop nokkandi.',recordSaved:'Mee recording save ayindi.',recordWait:'Mic permission ivvandi.',recordError:'Recording avvaledandi.',unsupported:'Ee app browser lo open cheyalenandi.',noRecording:'Ippudu recording avvadam ledu.'
  },
  'hi-latin':{
    appTitle:'{app} khol doon?',appQuestion:'{app} khol doon? Khol do boliye. Nahi to, mat karo boliye.',appYes:'“Khol do” boliye',appNo:'“Mat karo” boliye',appLaunch:'Theek hai ji, {app} khol rahi hoon.',appDetail:'Yeh phone ya browser mein khulega.',
    recordTitle:'Awaaz record karoon?',recordQuestion:'Aapki awaaz record karoon? Record karo boliye. Nahi to, mat karo boliye.',recordYes:'“Record karo” boliye',recordNo:'“Mat karo” boliye',recordDetail:'Mic ki anumati chahiye. Recording isi phone mein rahegi.',
    recordActive:'Awaaz record ho rahi hai',recordLive:'Recording…',recordLimit:'Ek minute tak.',recordStop:'Recording band karo boliye ya Stop dabaiye.',recordStopManual:'Rokne ke liye demo mein Stop dabaiye.',recordSaved:'Aapki recording save ho gayi.',recordWait:'Mic ki anumati dijiye.',recordError:'Recording nahi ho pai ji.',unsupported:'Yeh app is browser mein nahi khol sakti.',noRecording:'Abhi recording chalu nahi hai.'
  }
};
export function actionText(config,key,values={},native=false){
  const variant=config.language!=='en'&&config.script==='latin'&&!native?config.language+'-latin':config.language;
  return (phrases[variant]?.[key]||phrases.en[key]||key).replace(/\{(\w+)\}/g,(_,k)=>values[k]??'');
}
