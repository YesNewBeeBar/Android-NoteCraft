/* Copyright (c) 2026 Qyin24 | SPDX-License-Identifier: MIT */
package com.qyin.liquidglass;

import android.graphics.*;
import android.os.Build;
import static java.lang.Math.*;

/** One reusable painter per surface. All coordinates are local pixels. */
public final class GlassLens {
    public static final int BUTTON=0, BASE=1, PILL=2, THUMB=3;
    /** Paint a known background in the component's local coordinates, excluding the glass itself. */
    public interface Backdrop { void draw(Canvas local); }
    private final RectF bounds=new RectF(),inner=new RectF(),sample=new RectF();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Path path=new Path();
    private float[] vertices;
    private Bitmap bitmap,filtered,small;
    private Canvas input,output,mini;
    private GlassShader runtime;
    private boolean shaderFailed;
    private String pathUsed="layered";
    public String renderer(){return pathUsed;}
    public void release(){bitmap=filtered=small=null;input=output=mini=null;runtime=null;vertices=null;}
    private void patch(int w,int h,int divisor){
        int sw=max(1,w/divisor),sh=max(1,h/divisor);
        if(bitmap!=null && bitmap.getWidth()==w && bitmap.getHeight()==h && small.getWidth()==sw && small.getHeight()==sh)return;
        bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        filtered=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        small=Bitmap.createBitmap(sw,sh,Bitmap.Config.ARGB_8888);
        input=new Canvas(bitmap);output=new Canvas(filtered);mini=new Canvas(small);
    }
    private void project(Canvas c,float cx,float cy,float width,float height,float radius,float power,float d,int kind,GlassStyle style){
        // Deform a local patch along the capsule normal, keeping the center registered.
        p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);
        float u=bitmap.getWidth()/2f,v=bitmap.getHeight()/2f;
        float cell=d*(style.quality==GlassStyle.Quality.STANDARD?5.5f:3.5f);
        int nx=max(12,min(120,(int)ceil(2*u/cell))),ny=max(12,min(80,(int)ceil(2*v/cell)));
        int count=(nx+1)*(ny+1)*2;
        if(vertices==null||vertices.length<count)vertices=new float[count];
        float ax=width/2-radius,ay=height/2-radius;
        float rim=max(.01f,min(radius, min(22*d,radius*.65f)*max(0,style.thickness)));
        float gain=.52f*max(0,min(2,style.refraction))*min(1,max(0,style.thickness));
        float zoom=kind==THUMB?1+.56f*power:1;
        int n=0;
        for(int j=0;j<=ny;j++){
            float y=(2*v*j/ny-v)*zoom;
            float dy=y-max(-ay,min(ay,y));
            for(int i=0;i<=nx;i++){
                float x=2*u*i/nx-u,dx=x-max(-ax,min(ax,x));
                float f=max(0,min(1,((float)sqrt(dx*dx+dy*dy)-radius+rim)/rim));
                float k=gain*f*f*(3-2*f);
                vertices[n++]=cx+x+dx*k;vertices[n++]=cy+y+dy*k;
            }
        }
        Bitmap source=kind==THUMB||style.frost<.4f?bitmap:filtered;
        c.drawBitmapMesh(source,nx,ny,vertices,0,null,0,p);
        pathUsed="canvas";
    }
    public void draw(Canvas c, float cx,float cy,float width,float height,float sx,float sy,
                     float power,float lx,float ly,float pulse,int kind,GlassStyle style,
                     float density,Backdrop backdrop){
        float a=max(0,min(1,power)),w=width*sx,h=height*sy,rad=min(w,h)/2;
        if(w<1||h<1||(style.appearance==GlassStyle.Appearance.INTERACTION&&a<=0))return;
        int save=c.save();
        try{
            bounds.set(cx-w/2,cy-h/2,cx+w/2,cy+h/2);
            if(style.appearance==GlassStyle.Appearance.INTERACTION)c.saveLayerAlpha(bounds,(int)(255*a));
            path.reset();path.addRoundRect(bounds,rad,rad,Path.Direction.CW);
            c.clipPath(path);
            p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);p.setShader(null);
            boolean useBackdrop=backdrop!=null&&style.quality!=GlassStyle.Quality.LIGHT;
            float day=.3f;
            int tint=Color.rgb(203,219,245);
            pathUsed="layered";
            if(useBackdrop){
                // Keep allocation stable during press and stretch. Cap at a local 2 MP patch.
                int pad=(int)ceil(32*density);
                int pw=(int)ceil(width*1.65f)+2*pad,ph=(int)ceil(height*1.65f)+2*pad;
                useBackdrop=pw<=4096&&ph<=4096&&(long)pw*ph<=2097152L;
                if(useBackdrop){
                    patch(pw,ph,max(1,round(density*max(0,style.frost)*(kind==THUMB?1.9f:3.7f))));
                    bitmap.eraseColor(Color.TRANSPARENT);
                    int state=input.save();
                    input.translate(pw/2f-cx,ph/2f-cy);
                    try{backdrop.draw(input);}
                    catch(IllegalArgumentException|IllegalStateException unsupported){
                        // A hardware-only image, recycled source or temporary surface may not be readable.
                        useBackdrop=false;
                    }finally{input.restoreToCount(state);}
                }
                if(useBackdrop){
                    if(Build.VERSION.SDK_INT>=33&&c.isHardwareAccelerated()&&!shaderFailed&&style.quality!=GlassStyle.Quality.STANDARD){
                        try{if(runtime==null)runtime=new GlassShader();}
                        catch(RuntimeException ex){shaderFailed=true;}
                    }
                    small.eraseColor(Color.TRANSPARENT);filtered.eraseColor(Color.TRANSPARENT);
                    sample.set(0,0,small.getWidth(),small.getHeight());mini.drawBitmap(bitmap,null,sample,p);
                    sample.set(0,0,pw,ph);output.drawBitmap(small,null,sample,p);
                    if(c.isHardwareAccelerated()&&runtime!=null&&!shaderFailed&&style.quality!=GlassStyle.Quality.STANDARD){
                        int shaderSave=c.save();
                        try{
                            Shader sh=runtime.bind(bitmap,filtered,w,h,density,sx,sy,a,lx,ly,pulse,kind,style);
                            c.translate(cx-pw/2f,cy-ph/2f);
                            p.setShader(sh);c.drawRect(0,0,pw,ph,p);
                            p.setShader(null);pathUsed="agsl";return;
                        }catch(RuntimeException ex){shaderFailed=true;runtime=null;p.setShader(null);}
                        finally{c.restoreToCount(shaderSave);}
                    }
                    project(c,cx,cy,w,h,rad,a,density,kind,style);
                    int rgb=small.getPixel(small.getWidth()/2,small.getHeight()/2);
                    day=(Color.red(rgb)*.21f+Color.green(rgb)*.72f+Color.blue(rgb)*.07f)/255;
                    tint=Color.rgb(179+Color.red(rgb)/4,186+Color.green(rgb)/4,192+Color.blue(rgb)/4);
                }
            }
            float gain=style.reflection==GlassStyle.Reflection.CRYSTAL?1:
                 (style.reflection==GlassStyle.Reflection.SOFT?.55f:.29f)*(.85f+.28f*day);
            int base=kind==PILL?70:(kind==THUMB?52:39);
            p.setColor(tint);p.setAlpha((int)min(180,base*gain*style.opacity*(useBackdrop?.6f:1f)));
            c.drawRoundRect(bounds,rad,rad,p);
            if(useBackdrop&&day>.60f&&!style.darkInk()){p.setColor(0x38031624);c.drawPaint(p);}
            float ox=w*(.38f-.22f*lx),oy=h*(.44f-.24f*ly);
            p.setColor(Color.WHITE);
            p.setShader(new LinearGradient(cx-ox,cy-oy,cx+ox,cy+oy,0x62f4fbff,0x05244677,Shader.TileMode.CLAMP));
            p.setAlpha((int)(gain*160));c.drawPaint(p);
            if(a>.001f&&!style.reduced()){
                p.setShader(new RadialGradient(cx+lx*w*.44f,cy+ly*h*.44f,rad*1.45f,0x9fffffff,0x00e6f4ff,Shader.TileMode.CLAMP));
                p.setAlpha((int)(255*gain*a));c.drawPaint(p);
            }
            p.setShader(new LinearGradient(cx-ox,cy-oy,cx+ox,cy+oy,
                new int[]{Color.WHITE,0x60e8f6ff,0x167393ac,0x64b2cced,Color.WHITE},
                new float[]{0,.27f,.5f,.78f,1},Shader.TileMode.CLAMP));
            p.setAlpha((int)(gain*255));p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(density*(1.1f+.45f*a));inner.set(bounds);
            float gap=p.getStrokeWidth()*.5f;inner.inset(gap,gap);
            c.drawRoundRect(inner,max(0,rad-gap),max(0,rad-gap),p);
        }finally{p.setShader(null);c.restoreToCount(save);}
    }
}
