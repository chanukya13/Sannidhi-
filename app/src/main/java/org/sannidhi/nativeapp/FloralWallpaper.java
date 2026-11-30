package org.sannidhi.nativeapp;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Refined jade and ivory silk-inspired wallpaper. Restrained lotus and
 * engraved gold arcs live at the edges, away from large readable text. */
final class FloralWallpaper extends Drawable {
    private final ThemePalette palette;private final boolean settings;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    FloralWallpaper(ThemePalette palette){this(palette,false);}
    FloralWallpaper(ThemePalette palette,boolean settings){this.palette=palette;this.settings=settings;}
    private int blend(int a,int b,float f){return Color.rgb((int)(Color.red(a)*(1-f)+Color.red(b)*f),(int)(Color.green(a)*(1-f)+Color.green(b)*f),(int)(Color.blue(a)*(1-f)+Color.blue(b)*f));}
    private void lotus(Canvas c,float x,float y,float r,int ink,int opacity,int rotation){
        c.save();c.translate(x,y);c.rotate(rotation);p.setColor(ink);p.setAlpha(opacity);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,r*.012f));
        for(int i=0;i<12;i++){c.save();c.rotate(i*30f);Path petal=new Path();petal.moveTo(0,0);petal.cubicTo(-r*.35f,-r*.38f,-r*.29f,-r*.79f,0,-r);petal.cubicTo(r*.29f,-r*.79f,r*.35f,-r*.38f,0,0);c.drawPath(petal,p);c.restore();}
        c.drawCircle(0,0,r*.42f,p);c.drawCircle(0,0,r*.91f,p);c.drawCircle(0,0,r*1.1f,p);
        p.setStyle(Paint.Style.FILL);for(int i=0;i<36;i++){double a=i*Math.PI/18;c.drawCircle((float)Math.cos(a)*r*1.18f,(float)Math.sin(a)*r*1.18f,Math.max(1,r*.012f),p);}
        c.restore();
    }
    @Override public void draw(Canvas c){
        Rect b=getBounds();float w=b.width(),h=b.height();if(w<=0||h<=0)return;
        int base=settings?palette.settings:palette.home;boolean light=ThemePalette.luminance(base)>.4;
        int jade=light?0xffe8d8b6:0xff245d4a,depth=light?0xffd6e8d9:0xff071e1b;
        c.save();c.translate(b.left,b.top);
        p.setStyle(Paint.Style.FILL);p.setAlpha(255);
        p.setShader(new LinearGradient(0,0,w,h,new int[]{blend(base,jade,.26f),base,blend(base,depth,.27f)},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);
        p.setShader(new RadialGradient(w*.54f,h*.25f,Math.max(w,h)*.57f,new int[]{light?0x22fff5d6:0x222f9a78,0x00000000},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);p.setShader(null);
        float s=Math.min(w,h),r=s*.36f;int ink=light?0xff9b7136:0xffe9c883;
        lotus(c,-r*.21f,h*.11f,r,ink,light?31:42,15);
        lotus(c,w+r*.15f,h*.87f,r*1.35f,ink,light?34:45,0);
        p.setStyle(Paint.Style.STROKE);p.setColor(ink);p.setAlpha(light?26:34);p.setStrokeWidth(Math.max(1,s*.002f));
        for(int i=0;i<4;i++){float gap=i*s*.023f;c.drawRoundRect(new RectF(s*.018f+gap,s*.018f+gap,w-s*.018f-gap,h-s*.018f-gap),s*.12f,s*.12f,p);}
        p.setAlpha(255);c.restore();
    }
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
