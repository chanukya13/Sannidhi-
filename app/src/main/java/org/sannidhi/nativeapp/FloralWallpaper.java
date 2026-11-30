package org.sannidhi.nativeapp;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Traditional lotus/rangoli inspired border. The central reading region
 * remains uncluttered and the original palette contrast is unchanged. */
final class FloralWallpaper extends Drawable {
    private final ThemePalette palette;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    FloralWallpaper(ThemePalette palette){this.palette=palette;}
    private void rosette(Canvas canvas,float x,float y,float r,int ink,int alpha){
        canvas.save();canvas.translate(x,y);
        paint.setColor(ink);paint.setAlpha(alpha);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,r*.025f));
        for(int i=0;i<8;i++){canvas.save();canvas.rotate(i*45f);RectF petal=new RectF(-r*.22f,-r,-r*-.22f,-r*.08f);canvas.drawOval(petal,paint);canvas.restore();}
        paint.setStyle(Paint.Style.FILL);canvas.drawCircle(0,0,r*.12f,paint);paint.setStyle(Paint.Style.STROKE);canvas.drawCircle(0,0,r*.28f,paint);canvas.restore();
    }
    private void vine(Canvas canvas,float x,float start,float end,float radius,int ink,int alpha,int direction){
        paint.setColor(ink);paint.setAlpha(alpha);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,radius*.07f));
        Path p=new Path();p.moveTo(x,start);for(float y=start;y<end-radius*2;y+=radius*2){p.quadTo(x+direction*radius*.7f,y+radius*.5f,x,y+radius);p.quadTo(x-direction*radius*.7f,y+radius*1.5f,x,y+radius*2);}canvas.drawPath(p,paint);
        for(float y=start+radius;y<end-radius;y+=radius*2.6f){rosette(canvas,x+direction*radius*.45f,y,radius*.52f,ink,alpha+4);}
    }
    @Override public void draw(Canvas canvas){
        Rect b=getBounds();canvas.drawColor(palette.home);float w=b.width(),h=b.height();if(w<=0||h<=0)return;
        canvas.save();canvas.translate(b.left,b.top);
        int ink=palette.homeAccent;int alpha=palette.id.equals("light")?30:37;
        float s=Math.min(w,h),corner=s*.165f;
        rosette(canvas,w*.05f,h*.07f,corner,ink,alpha);rosette(canvas,w*.95f,h*.07f,corner,ink,alpha);
        rosette(canvas,w*.04f,h*.93f,corner*1.12f,ink,alpha);rosette(canvas,w*.96f,h*.93f,corner*1.12f,ink,alpha);
        vine(canvas,w*.028f,h*.19f,h*.82f,s*.057f,ink,alpha-7,1);
        vine(canvas,w*.972f,h*.19f,h*.82f,s*.057f,ink,alpha-7,-1);
        for(int i=1;i<6;i++){rosette(canvas,w*i/6f,h*.98f,s*.047f,ink,alpha);}
        canvas.restore();paint.setAlpha(255);
    }
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
