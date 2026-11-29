package org.sannidhi.nativeapp;

/** App-owned colors. Default preserves the original senior launcher.
 * Light and Dark apply to both home and caregiver screens. */
final class ThemePalette {
    static final String[] OPTIONS={"default","light","dark"};
    final String id;
    final int home,homeInk,homeAccent,homeMuted,settings,ink,card,field,primary,primaryInk,accent,accentInk,footer;
    final boolean lightChrome;
    private ThemePalette(String id,int home,int homeInk,int homeAccent,int homeMuted,int settings,int ink,int card,int field,int primary,int primaryInk,int accent,int accentInk,int footer,boolean lightChrome){
        this.id=id;this.home=home;this.homeInk=homeInk;this.homeAccent=homeAccent;this.homeMuted=homeMuted;this.settings=settings;this.ink=ink;this.card=card;this.field=field;this.primary=primary;this.primaryInk=primaryInk;this.accent=accent;this.accentInk=accentInk;this.footer=footer;this.lightChrome=lightChrome;
    }
    static ThemePalette of(String id){
        if("light".equals(id))return new ThemePalette("light",0xfffaf5e7,0xff163c31,0xff79520c,0xff415e51,0xfffaf5e7,0xff163c31,0xffffffff,0xffe6ede4,0xff14392e,0xfffff7e4,0xffffd990,0xff14392e,0xffe4ebdf,true);
        if("dark".equals(id))return new ThemePalette("dark",0xff101917,0xfff9f3df,0xffffd990,0xffb6cfc3,0xff141e1b,0xfff9f3df,0xff23322d,0xff293c34,0xff35604d,0xfffff7e4,0xffffd990,0xff14392e,0xff1e2d27,false);
        return new ThemePalette("default",0xff14392e,0xfffff7e4,0xffffd990,0xffc4dcd0,0xfffff7e4,0xff14392e,0xffffffff,0xffe4ebdf,0xff14392e,0xfffff7e4,0xffffd990,0xff14392e,0xffe6efe7,false);
    }
    private static double channel(int value){double v=value/255.0;return v<=0.04045?v/12.92:Math.pow((v+0.055)/1.055,2.4);}
    static double luminance(int c){return .2126*channel((c>>>16)&255)+.7152*channel((c>>>8)&255)+.0722*channel(c&255);}
    static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
}
