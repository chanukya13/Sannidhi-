// Same request interface used by the Round 2 Node app. All action records
// and caregiver settings stay in this site's browser-local storage.
import {createStore} from './store.js';
import {newSession,turn,resetConversation,openAlert} from './conversation.js';
import {verifyNotification} from './guardian.js';
import {cloudAvailable,reviewNotification} from './llm.js';

export function createBrowserApi(storage) {
  const store=createStore(storage);
  let session=newSession();
  let busy=false;
  return async function api(path,method='GET',data={}) {
    const req=String(method).toUpperCase();
    if(session.phase!=='recording'&&Date.now()-session.lastSeen>60000)resetConversation(session);
    session.lastSeen=Date.now();
    if(req==='GET'&&path==='/api/health')return {status:'ok',mode:'browser-demo',llmConfigured:await cloudAvailable()};
    if(req==='GET'&&path==='/api/state')return structuredClone({...store.get(),llmConfigured:await cloudAvailable(),persistence:store.persistent(),phase:session.phase});
    if(req==='PUT'&&path==='/api/config'){
      const config=store.saveConfig({...data,allowCloud:data.allowCloud===true&&await cloudAvailable()});
      resetConversation(session);
      return {config:structuredClone(config),persistence:store.persistent()};
    }
    if(req==='POST'&&path==='/api/turn'){
      if(busy)throw new Error('Please wait for the current turn');
      if(typeof data.text!=='string')throw new Error('Transcript required');
      busy=true;
      try{return structuredClone(await turn(session,data,store));}finally{busy=false;}
    }
    if(req==='POST'&&path==='/api/cancel')return resetConversation(session);
    if(req==='POST'&&path==='/api/notification'){
      if(typeof data.text!=='string'||!data.text.trim())throw new Error('Message required');
      const notification={sender:String(data.sender||'Unknown').slice(0,80),text:data.text.slice(0,2000),channel:data.channel==='WhatsApp'?'WhatsApp':'SMS'};
      const risk=await reviewNotification(notification,verifyNotification(notification),store.get().config);
      if(risk.verdict==='silent')return {kind:'silent',...risk,phase:session.phase};
      return structuredClone(openAlert(session,store.alert(notification,risk)));
    }
    if(req==='POST'&&path==='/api/recording/saved'){
      store.record('audio_recorded',{duration:Math.max(0,Math.min(60,Number(data.duration)||0))});
      return {ok:true};
    }
    if(req==='POST'&&path==='/api/reminders/due')return {reminders:structuredClone(store.due())};
    if(req==='POST'&&path==='/api/reset'){
      store.reset();session=newSession();return {ok:true};
    }
    throw new Error('Unknown local action');
  };
}
