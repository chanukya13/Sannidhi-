const strings={
  en:{
    brand:'Sannidhi',hello:'Namaste, {elder}',homeDetail:'I am here for you.',wake:'Say “Start”',wakeDetail:'I will listen when you speak.',footer:'Your family, always close.',
    listenLabel:'I AM LISTENING',listenTitle:'Tell me',listenDetail:'Speak naturally. Take your time.',listenCue:'Say what you need',stop:'Say “Stop” to end',listenVoice:'Listening…',
    confirmLabel:'CALL CONFIRMATION',confirmTitle:'Call {name}?',confirmDetail:'I will call only when you confirm.',yes:'Say “Call”',no:'Say “No”',confirmVoice:'Waiting for your voice',
    confirmSpeak:'Shall I call {name}? If you want to call, say call. Otherwise, say no.',chooseLabel:'ONE QUICK QUESTION',chooseTitle:'Who did you mean?',chooseDetail:'Say one name.',chooseSpeak:'Did you mean {first} or {second}? Say one name.',
    clarify:'I did not hear clearly. Please say it slowly once more.',cancel:'Okay. I have stopped.',called:'Call to {name} simulated.',notified:'Family alerted.',noFamily:'No family contact is set.',
    dose:'Dose logged.',duplicate:'That dose is already logged.',family:'Message to {name} recorded.',reminder:'Reminder at {time}.',resultLabel:'DONE',resultDemo:'Demo action only',returnHome:'Returning home…',
    alertLabel:'SAFETY ALERT',alertTitle:'DO NOT OPEN',alertDetail:'This message may be fake. Do not tap any link.',alertSay:'This message may be fake. Do not open it. Tell your family if you need help.',alertCue:'Say “Tell family”',alertCancel:'Say “No”',alertVoice:'I am listening for your reply',
    reminderLabel:'MEDICINE REMINDER',reminderTitle:'Time for {medicine}',reminderDetail:'Follow your usual prescription.',reminderSay:'It is time for your scheduled {medicine}. Follow your prescription.',replayCue:'Say “Repeat” to hear again',idleVoice:'Say Start to begin',previewSay:'Namaste. I am right here. Take your time. Would you like to call someone, or set a medicine reminder?'
  },
  te:{
    brand:'సన్నిధి',hello:'నమస్కారం {elder} గారూ!',homeDetail:'చెప్పండి, ఏం చేయమంటారు?',wake:'“స్టార్ట్” అనండి',wakeDetail:'చెప్పండి, వింటున్నా.',footer:'మీవాళ్లు మీకు దగ్గరే.',
    listenLabel:'వింటున్నాను',listenTitle:'చెప్పండి.',listenDetail:'తొందరేం లేదు, నెమ్మదిగా చెప్పండి.',listenCue:'ఏం చేయమంటారో చెప్పండి',stop:'ఆపాలంటే “వద్దు” అనండి',listenVoice:'వింటున్నా అండి…',
    confirmLabel:'ఒక్కసారి చెప్పండి',confirmTitle:'{name}కి కాల్ చేయనా?',confirmDetail:'మీరు చెబితేనే కాల్ చేస్తా.',yes:'“కాల్ చెయ్” అనండి',no:'“వద్దు” అనండి',confirmVoice:'చెప్పండి, వింటున్నా.',
    confirmSpeak:'{name}కి కాల్ చేయనా? చేయాలంటే, కాల్ చెయ్ అనండి. వద్దనుకుంటే, వద్దు అనండి.',chooseLabel:'ఒక్క నిమిషమండి',chooseTitle:'ఎవరికి కాల్ చేయాలి?',chooseDetail:'ఒకరి పేరు చెప్పండి.',chooseSpeak:'{first}కి కాల్ చేయనా, లేక {second}కి చేయనా? ఒకరి పేరు చెప్పండి.',
    clarify:'సరిగ్గా వినిపించలేదండి. ఇంకోసారి నెమ్మదిగా చెప్పండి.',cancel:'సరే అండి, ఆపేశా.',called:'సరేనండి. {name}కి ఫోన్ చేసే డెమో అయింది.',notified:'ఇంట్లో వాళ్లకి చెప్పే డెమో అయింది.',noFamily:'ఇంట్లో వాళ్ల పేర్లు ఇంకా చేర్చలేదండి.',
    dose:'మాత్ర వేసుకున్నట్టు రాసుకున్నా అండి.',duplicate:'అది ముందే రాసుకున్నా అండి.',family:'{name}కి మెసేజ్ రెడీగా ఉంది.',reminder:'{time} గుర్తు చేస్తా.',resultLabel:'సరేనండి',resultDemo:'డెమో మాత్రమే',returnHome:'ఇక మొదటి స్క్రీన్‌కి వెళ్తున్నా…',
    alertLabel:'జాగ్రత్త అండి',alertTitle:'ఈ మెసేజ్ తెరవకండి!',alertDetail:'ఈ మెసేజ్ మోసం కావొచ్చు. లింకు నొక్కకండి.',alertSay:'జాగ్రత్త అండి. ఈ మెసేజ్ మోసం కావొచ్చు. లింకు నొక్కకండి. ఇంట్లో వాళ్లకి చెప్పమంటే, ఇంట్లో వాళ్లకి చెప్పు అనండి.',alertCue:'“ఇంట్లో వాళ్లకి చెప్పు” అనండి',alertCancel:'“వద్దు” అనండి',alertVoice:'మీ మాట వింటున్నాను…',
    reminderLabel:'మాత్ర గుర్తు',reminderTitle:'{medicine} వేసుకునే టైమైంది',reminderDetail:'డాక్టరు చెప్పినట్టే తీసుకోండి.',reminderSay:'అండీ, {medicine} వేసుకునే టైమైంది. డాక్టరు చెప్పినట్టే తీసుకోండి.',replayCue:'“మళ్లీ చెప్పు” అనండి',idleVoice:'నాతో మాట్లాడాలంటే స్టార్ట్ అనండి',
    previewSay:'నమస్కారం అండి. చెప్పండి, ఏం చేయమంటారు? ఎవరికైనా కాల్ చేయాలా? మందుల టైము గుర్తు చేయాలా?'
  },
  hi:{
    brand:'सन्निधि',hello:'नमस्ते {elder} जी!',homeDetail:'बताइए जी, क्या कर दूँ?',wake:'“स्टार्ट” बोलिए',wakeDetail:'आराम से अपनी बात कहिए।',footer:'आपके अपने, आपके पास।',
    listenLabel:'जी, बोलिए',listenTitle:'जी, बताइए।',listenDetail:'कोई जल्दी नहीं है। आराम से बोलिए।',listenCue:'बताइए, क्या करना है?',stop:'रोकना हो तो “मत करो” बोलिए',listenVoice:'जी, बोलिए…',
    confirmLabel:'एक बार बता दीजिए',confirmTitle:'{name} को फ़ोन लगा दूँ?',confirmDetail:'आपके कहने पर ही फ़ोन लगेगा।',yes:'“कॉल करो” बोलिए',no:'“मत करो” बोलिए',confirmVoice:'आपके जवाब का इंतज़ार है।',
    confirmSpeak:'{name} को फ़ोन लगा दूँ? लगाना हो, तो कॉल करो बोलिए। नहीं लगाना हो, तो मत करो बोलिए।',chooseLabel:'एक बात बताइए',chooseTitle:'किसको फ़ोन लगाना है?',chooseDetail:'एक का नाम बता दीजिए।',chooseSpeak:'{first} को फ़ोन लगाऊँ या {second} को? एक नाम बता दीजिए।',
    clarify:'जी, ठीक से सुनाई नहीं दिया। एक बार फिर बोलिए।',cancel:'ठीक है जी, रोक दिया।',called:'ठीक है जी। {name} को फ़ोन लगाने का डेमो हो गया।',notified:'घर वालों को बताने का डेमो हो गया।',noFamily:'घर वालों की जानकारी अभी नहीं है।',
    dose:'ठीक है जी, दवा की बात लिख ली।',duplicate:'ये पहले ही लिख लिया था जी।',family:'{name} के लिए मैसेज तैयार है।',reminder:'{time} का रिमाइंडर लगा दिया।',resultLabel:'हो गया जी',resultDemo:'सिर्फ़ डेमो',returnHome:'फिर से होम स्क्रीन पर…',
    alertLabel:'ज़रा ध्यान दीजिए',alertTitle:'ये मैसेज मत खोलिए!',alertDetail:'ये नकली हो सकता है। लिंक पर मत दबाइए।',alertSay:'ज़रा ध्यान दीजिए। ये मैसेज धोखा हो सकता है। लिंक मत दबाइए। बताना हो, तो घर वालों को बता दो बोलिए।',alertCue:'“घर वालों को बता दो” बोलिए',alertCancel:'“मत करो” बोलिए',alertVoice:'जी, बताइए…',
    reminderLabel:'दवा की याद',reminderTitle:'{medicine} लेने का समय',reminderDetail:'डॉक्टर ने जैसा बताया है, वैसा ही लीजिए।',reminderSay:'जी, {medicine} लेने का वक्त हो गया है। डॉक्टर ने जैसा बताया है, वैसे ही लीजिए।',replayCue:'“फिर से बोलो” बोलिए',idleVoice:'कुछ चाहिए तो स्टार्ट बोलिए',
    previewSay:'नमस्ते जी। बताइए, क्या कर दूँ? किसी को फ़ोन लगा दूँ? या दवा की याद दिलाऊँ?'
  },
  'te-latin':{
    brand:'Sannidhi',hello:'Namaskaram {elder} garu!',homeDetail:'Cheppandi, em cheyamantaru?',wake:'“Start” anandi',wakeDetail:'Cheppandi, vintunna.',footer:'Meevallu meeku daggare.',
    listenLabel:'Vintunnanu',listenTitle:'Cheppandi.',listenDetail:'Tondarem ledu, nemmadiga cheppandi.',listenCue:'Em cheyamantaro cheppandi',stop:'Aapalante “Vaddu” anandi',listenVoice:'Vintunna andi…',
    confirmLabel:'Okkasari cheppandi',confirmTitle:'{name} ki call cheyana?',confirmDetail:'Meeru chebitene call chestha.',yes:'“Call chey” anandi',no:'“Vaddu” anandi',confirmVoice:'Cheppandi, vintunna.',
    confirmSpeak:'{name} ki call cheyana? Cheyalante, call chey anandi. Vaddanukunte, vaddu anandi.',chooseLabel:'Okka nimishamandi',chooseTitle:'Evariki call cheyali?',chooseDetail:'Okkari peru cheppandi.',chooseSpeak:'{first} ki call cheyana, leka {second} ki cheyana? Okkari peru cheppandi.',
    clarify:'Sariga vinipinchaledandi. Inkosari nemmadiga cheppandi.',cancel:'Sare andi, aapesa.',called:'Sarenandi. {name} ki phone chese demo ayindi.',notified:'Intlo vallaki cheppe demo ayindi.',noFamily:'Intlo valla perlu inka cherchaledandi.',
    dose:'Matra vesukunnattu rasukunna andi.',duplicate:'Adi munde rasukunna andi.',family:'{name} ki message ready ga undi.',reminder:'{time} gurthu chestha.',resultLabel:'Sarenandi',resultDemo:'Demo matrame',returnHome:'Ika modati screen ki velthunna…',
    alertLabel:'Jagratha andi',alertTitle:'Ee message teravakandi!',alertDetail:'Ee message mosam kavochu. Link nokkakandi.',alertSay:'Jagratha andi. Ee message mosam kavochu. Link nokkakandi. Intlo vallaki cheppamante, intlo vallaki cheppu anandi.',alertCue:'“Intlo vallaki cheppu” anandi',alertCancel:'“Vaddu” anandi',alertVoice:'Mee mata vintunnanu…',
    reminderLabel:'Matra gurthu',reminderTitle:'{medicine} vesukune time ayindi',reminderDetail:'Doctor cheppinatte teesukondi.',reminderSay:'Andi, {medicine} vesukune time ayindi. Doctor cheppinatte teesukondi.',replayCue:'“Malli cheppu” anandi',idleVoice:'Natho matladalante Start anandi'
  },
  'hi-latin':{
    brand:'Sannidhi',hello:'Namaste {elder} ji!',homeDetail:'Bataiye ji, kya kar doon?',wake:'“Start” boliye',wakeDetail:'Aaram se apni baat kahiye.',footer:'Aapke apne, aapke paas.',
    listenLabel:'Ji, boliye',listenTitle:'Ji, bataiye.',listenDetail:'Koi jaldi nahi hai. Aaram se boliye.',listenCue:'Bataiye, kya karna hai?',stop:'Rokna ho to “Mat karo” boliye',listenVoice:'Ji, boliye…',
    confirmLabel:'Ek baar bata dijiye',confirmTitle:'{name} ko phone laga doon?',confirmDetail:'Aapke kehne par hi phone lagega.',yes:'“Call karo” boliye',no:'“Mat karo” boliye',confirmVoice:'Aapke jawab ka intezar hai.',
    confirmSpeak:'{name} ko phone laga doon? Lagana ho, to call karo boliye. Nahi lagana ho, to mat karo boliye.',chooseLabel:'Ek baat bataiye',chooseTitle:'Kisko phone lagana hai?',chooseDetail:'Ek ka naam bata dijiye.',chooseSpeak:'{first} ko phone lagaun ya {second} ko? Ek naam bata dijiye.',
    clarify:'Ji, theek se sunai nahi diya. Ek baar phir boliye.',cancel:'Theek hai ji, rok diya.',called:'Theek hai ji. {name} ko phone lagane ka demo ho gaya.',notified:'Ghar walon ko batane ka demo ho gaya.',noFamily:'Ghar walon ki jankari abhi nahi hai.',
    dose:'Theek hai ji, dawa ki baat likh li.',duplicate:'Ye pehle hi likh liya tha ji.',family:'{name} ke liye message taiyar hai.',reminder:'{time} ka reminder laga diya.',resultLabel:'Ho gaya ji',resultDemo:'Sirf demo',returnHome:'Phir se home screen par…',
    alertLabel:'Zara dhyan dijiye',alertTitle:'Ye message mat kholiye!',alertDetail:'Ye nakli ho sakta hai. Link par mat dabaiye.',alertSay:'Zara dhyan dijiye. Ye message dhokha ho sakta hai. Link mat dabaiye. Batana ho, to ghar walon ko bata do boliye.',alertCue:'“Ghar walon ko bata do” boliye',alertCancel:'“Mat karo” boliye',alertVoice:'Ji, bataiye…',
    reminderLabel:'Dawa ki yaad',reminderTitle:'{medicine} lene ka samay',reminderDetail:'Doctor ne jaisa bataya hai, vaisa hi lijiye.',reminderSay:'Ji, {medicine} lene ka waqt ho gaya hai. Doctor ne jaisa bataya hai, vaise hi lijiye.',replayCue:'“Phir se bolo” boliye',idleVoice:'Kuch chahiye to Start boliye'
  }
};

export function translate(config,key,values={},forceNative=false){
  const lang=config.language || 'en';
  const variant=lang!=='en'&&config.script==='latin'&&!forceNative?lang+'-latin':lang;
  return (strings[variant]?.[key]||strings.en[key]||key).replace(/\{(\w+)\}/g,(_,name)=>values[name]??'');
}
export const displayName=(config,person,forceNative=false)=>(config.script==='native'||forceNative)&&person?.native?.[config.language] ? person.native[config.language] : person?.name||'';
