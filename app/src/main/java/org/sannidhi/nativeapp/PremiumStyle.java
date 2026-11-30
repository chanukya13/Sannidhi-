package org.sannidhi.nativeapp;
import android.graphics.Color;
import android.graphics.drawable.*;

/** Translucent, softly illuminated Android-native surfaces. The text
 * itself remains opaque; there is no low-contrast system UI blur. */
final class PremiumStyle {
    private static int mix(int base,int other,float fraction){
        return Color.rgb(Math.round(Color.red(base)*(1-fraction)+Color.red(other)*fraction),
            Math.round(Color.green(base)*(1-fraction)+Color.green(other)*fraction),
            Math.round(Color.blue(base)*(1-fraction)+Color.blue(other)*fraction));
    }
    private static int alpha(int color,int a){return (color&0xffffff)|(a<<24);}
    static Drawable surface(int color,int radius,int stroke,boolean raised){
        boolean light=ThemePalette.luminance(color)>.45;
        int top=mix(color,Color.WHITE,light?.23f:.09f);
        int bottom=mix(color,light?0xffc0a884:Color.BLACK,light?.035f:.06f);
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{alpha(top,raised?250:242),alpha(color,raised?247:235),alpha(bottom,raised?250:244)});
        d.setCornerRadius(radius);d.setStroke(stroke,light?0x88ffffff:0x65ffffff);
        return d;
    }
    static Drawable orb(int color,int inset){
        GradientDrawable rim=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xaffff5d9,alpha(color,160),0x66ffffff});
        rim.setShape(GradientDrawable.OVAL);rim.setStroke(Math.max(1,inset/5),0xbffff4ce);
        GradientDrawable inner=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{mix(color,Color.WHITE,.32f),color,mix(color,0xffbc914b,.28f)});
        inner.setShape(GradientDrawable.OVAL);inner.setStroke(Math.max(1,inset/6),0xcaffffff);
        LayerDrawable d=new LayerDrawable(new Drawable[]{rim,inner});d.setLayerInset(1,inset,inset,inset,inset);return d;
    }
}
