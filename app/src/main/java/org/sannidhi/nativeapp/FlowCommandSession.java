package org.sannidhi.nativeapp;

/**
 * One explicitly armed dictation session. The official Flow app commits text
 * into a normal editable field when dictation is finished. We wait for a
 * stable, non-composing bulk insertion, consume it once, and discard stale
 * sessions. Ordinary incremental typing needs the keyboard's Go action.
 */
final class FlowCommandSession {
    static final long STABLE_MS=1400, MAX_MS=120000;
    private boolean armed,bulk;
    private long started,changed;
    private String text="";
    void arm(long now){armed=true;bulk=false;started=changed=now;text="";}
    boolean active(){return armed;}
    boolean expired(long now){return armed&&now-started>=MAX_MS;}
    void cancel(){armed=false;bulk=false;text="";}
    void update(String value,int inserted,long now){
        if(!armed||expired(now))return;
        String next=value==null?"":value.trim();
        if(next.equals(text))return;
        boolean punctuation=inserted==1&&next.startsWith(text)&&next.length()==text.length()+1
            &&".!?।".indexOf(next.charAt(next.length()-1))>=0;
        bulk=inserted>=2||(bulk&&punctuation);
        text=next;changed=now;
        if(text.isEmpty())bulk=false;
    }
    boolean ready(long now,boolean composing){return armed&&!expired(now)&&bulk&&!composing&&!text.isEmpty()&&now-changed>=STABLE_MS;}
    boolean hasCandidate(){return armed&&bulk&&!text.isEmpty();}
    String consume(long now,boolean composing){
        if(!ready(now,composing))return "";
        String result=text;cancel();return result;
    }
    String consumeExplicit(String value,long now){
        if(!armed||expired(now))return "";
        String result=value==null?"":value.trim();if(result.isEmpty())return "";
        cancel();return result;
    }
}
