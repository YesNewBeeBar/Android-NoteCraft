/* Copyright (c) 2026 Qyin24 | SPDX-License-Identifier: MIT */
package com.qyin.liquidglass;

import android.annotation.TargetApi;
import android.graphics.*;

/** Isolated API 33+ path. Shader coordinates are density-independent viewport pixels. */
@TargetApi(33)
final class GlassShader {
    private static final String SOURCE =
        "uniform shader scene;\n" +
        "uniform shader frosted;\n" +
        "uniform float density;\n" +
        "uniform float4 box;\n" +
        "uniform float2 stretch; uniform float2 light; uniform float2 atlasSize;\n" +
        "uniform float kind;\n" +
        "uniform float power;\n" +
        "uniform float pulse;\n" +
        "uniform float pixel;\n" +
        "uniform float bend;\n" +
        "uniform float focus;\n" +
        "uniform float finish;\n" +
        "uniform float thickness;\n" +
        "uniform float frost;\n" +
        "uniform float coat; uniform float darkInk;\n" +
        "float4 samplescene(float2 v){return float4(scene.eval(v*atlasSize*density));}\n" +
        "float4 samplefrosted(float2 v){return float4(frosted.eval(v*atlasSize*density));}\n" +
        "const float3 L=float3(.2126,.7152,.0722);\n" +
        "float sq(float a){return a*a;}\n" +
        "float sat(float a){return clamp(a,0.,1.);}\n" +
        "float band(float x,float w){return exp(-sq(x/w));}\n" +
        "float3 rich(float3 rgb,float k){\n" +
        " float y=dot(rgb,L);\n" +
        " float3 v=rgb-y;\n" +
        " // Increase chroma without throwing away the dark detail in the photograph.\n" +
        " float headroom=min(y/(.0001-min(0.,min(v.r,min(v.g,v.b)))),\n" +
        "                    (1.-y)/(.0001+max(0.,max(v.r,max(v.g,v.b)))));\n" +
        " return y+v*min(k,max(1.,headroom));\n" +
        "}\n" +
        "\n" +
        "// Only the reflected light goes through this curve. Preserve both the\n" +
        "float3 temper(float3 body,float3 gleam,float3 tint,float daylight,float pressure,float thin,float faint){\n" +
        " float energy=max(0.,dot(gleam,L));\n" +
        " float peak=mix(.563,.317,faint)+mix(.24,.187,faint)*daylight;\n" +
        " peak+=pressure*mix(.16,.119,faint)*(1.-.48*daylight);\n" +
        " float lobe=mix(mix(.395,.16,faint),1.,thin);\n" +
        " float intensity=(1.-exp(-energy*mix(1.41,1.23,faint)))*peak*lobe;\n" +
        " float3 silver=tint+.13*(gleam-float3(energy));\n" +
        " return body+max(float3(0.),1.-body)*intensity*silver;\n" +
        "}\n" +
        "float4 lens(float2 local){\n" +
        " bool thumb=kind>2.5,button=kind<.5||thumb,base=kind>.5&&kind<1.5,tab=kind>1.5&&kind<2.5;\n" +
        " float down=sat(power);\n" +
        " // The material follows the exact resting silhouette after the button's transform.\n" +
        " float2 b=box.zw/stretch;\n" +
        " float2 u=local/box.zw;\n" +
        " float2 model=local/stretch;\n" +
        " float r=min(b.x,b.y);\n" +
        " float2 circle=model-clamp(model,r-b,b-r);\n" +
        " float dist=length(circle);\n" +
        " float d=r-dist;\n" +
        " float2 normal=circle/stretch;\n" +
        " normal/=max(length(normal),.00001);\n" +
        " float aa=.62*pixel;\n" +
        " if(d < -aa){\n" +
        "  return float4(0.);\n" +
        " }\n" +
        " float2 world=local+box.xy;\n" +
        " // A spacious v_flat centre, then a rolled lip. Height controls the extent,\n" +
        " // optical travel controls how much scenery is visible inside the lip.\n" +
        " float height=min(.52*r,27.)*(1.+.20*down-.09*pulse);\n" +
        " float travel=min(.86*r,49.)*(1.+.12*down-.08*pulse);\n" +
        " if(base){height=min(24.,r*.68);travel=23.;}\n" +
        " if(tab){height=6.+6.*down;travel=4.+11.*down;}\n" +
        " height=max(0.01,min(r,height*thickness));\n" +
        " float t=sat(1.-max(0.,d)/height);\n" +
        " float arc=t*(1.+(button?.68:.22)*(1.-t));\n" +
        " float roll=1.-sqrt(max(0.,1.-arc*arc));\n" +
        " float path=bend*travel*roll;\n" +
        " float2 ray=world-normal*path;\n" +
        " if(thumb)ray=box.xy+(ray-box.xy)*float2(1.-bend*down*.09,1.-bend*down*(.39-.16*u.x*u.x));\n" +
        " float2 uv=(ray)/atlasSize;\n" +
        " // Blur before displacement. Even through a moving lens all samples\n" +
        " // belong to the underlying photo, never to the button's transform.\n" +
        " float3 v_soft=samplefrosted(uv).rgb;\n" +
        " float3 clear=samplescene(uv).rgb;\n" +
        " float3 c=mix(v_soft,clear,(.438+.13*down)*(1.-.44*t));\n" +
        " if(thumb)c=mix(v_soft,clear,.78+.22*down);\n" +
        " if(base||tab){\n" +
        "  float2 off=float2(4.3)/atlasSize;\n" +
        "  c=.28*v_soft+.18*(samplefrosted(uv+off).rgb+samplefrosted(uv-off).rgb+\n" +
        "    samplefrosted(uv+float2(off.x,-off.y)).rgb+samplefrosted(uv+float2(-off.x,off.y)).rgb);\n" +
        "  c=mix(c,v_soft,.20+(tab?.28*down:0.));\n" +
        " }\n" +
        " c=mix(clear,c,clamp(frost,0.,1.));\n" +
        " c=rich(c,button?1.40:1.29);\n" +
        " // Neutral density rises on white clouds, surf and snow. Edge glints are added later.\n" +
        " float bright=smoothstep(.29,.93,dot(c,L));\n" +
        " c*=1.-bright*mix(button?.34:.38,.055,darkInk);\n" +
        " float2 sun=normalize(float2(-.69,-.74)+light*.52);\n" +
        " float cosine=dot(normal,sun);\n" +
        " float alignment=abs(cosine);\n" +
        " float head=max(cosine,0.),tail=max(-cosine,0.);\n" +
        " float sheen=max(0.,dot(u,sun));\n" +
        " float rim=band(d-.58,aa+.43);\n" +
        " float v_sub=band(d-1.35,1.84);\n" +
        " float nd=1.-t;\n" +
        " float tilt=dot(normal,float2(-sun.y,sun.x));\n" +
        " float edgeWidth=.72+.22*tilt+.23*down-.07*pulse;\n" +
        " float line1=band(d-1.35*edgeWidth,.48+.35*pixel);\n" +
        " float line2=band(d-height*(.23+.048*tilt+.03*down),.65+.032*height);\n" +
        " float meniscus=band(d-height*.21,height*.205);\n" +
        " // Compress two nearby bands from this v_patch into the curved reflective edge.\n" +
        " float scan=nd*2.25+.08*tilt+.05*pulse-.06*down;\n" +
        " float glancing=band(.025+normal.y*(.484-scan*1.03)-.24*normal.x,.155);\n" +
        " float2 eye=box.xy+float2(.96*local.x,0.);\n" +
        " float3 horizon=samplefrosted((eye+float2(0.,-22.+6.*normal.y))/atlasSize).rgb;\n" +
        " float3 lake=samplefrosted((eye+float2(0.,19.-5.*normal.y))/atlasSize).rgb;\n" +
        " float3 wall=mix(lake*.72,horizon,glancing);\n" +
        " float haze=dot(c,L);\n" +
        " float2 spot=u-light;\n" +
        " float touch=exp(-3.2*dot(spot,spot))*down;\n" +
        " float mirror=band(nd-.215,.13);\n" +
        " float facet=pow(alignment,4.);\n" +
        " float3 reflection=samplefrosted((eye+float2(4.*normal.x,-15.*normal.y))/atlasSize).rgb;\n" +
        " bool toned=finish>.5;\n" +
        " float faint=step(1.5,finish);\n" +
        " // Integrate colours on both sides of the bevel. A continuous curve and\n" +
        " // prefiltered samples avoid a light/dark mode flip during a fast scroll.\n" +
        " float3 field=.34*v_soft+.22*horizon+.22*lake+.22*reflection;\n" +
        " float day=smoothstep(.048,.82,dot(field,L));\n" +
        " float3 tint=clamp(float3(.944,.974,1.)+(field-dot(field,L))*.52,.74,1.115);\n" +
        " float thin=max(band(d-.90,1.04+.45*aa),.56*line2);\n" +
        " float lift=toned?mix(.64,.36,faint):1.;\n" +
        " if(button){\n" +
        "  float large=smoothstep(34.,68.,r);\n" +
        "  // A narrow secondary reflection samples the environment opposite the light.\n" +
        "  float2 envPoint=box.xy+float2(.91*local.x,-1.4*local.y)-sun*(7.+r*.14);\n" +
        "  float3 env=samplefrosted((envPoint)/atlasSize).rgb;\n" +
        "  float2 spectral=normal*bend*roll*(2.4+2.9*large)/atlasSize;\n" +
        "  float3 through=float3(samplefrosted(uv+spectral).r,v_soft.g,samplefrosted(uv-spectral).b);\n" +
        "\n" +
        "  c+=(through-v_soft)*t*1.4;\n" +
        "  float3 transparentBody=c;\n" +
        "  if(toned){\n" +
        "   c=mix(c,tint,mix(.032,.019,faint)+mix(.033,.015,faint)*sheen*sheen);\n" +
        "   c+=tint*(1.-day)*mix(.029,.020,faint);\n" +
        "  }else c=mix(c,float3(.92,.96,1.),.032+.058*sheen*sheen);\n" +
        "  c=mix(transparentBody,c,coat);\n" +
        "  if(thumb)c=mix(c,tint,(.13-.09*down)*coat);\n" +
        "  c*=1.-.135*t*t-.075*band(nd-.32,.21);\n" +
        "  c=mix(c,env,.19*t*t*bend);\n" +
        "  c=mix(c,wall,(.465+.065*down)*meniscus*bend);\n" +
        "  // Fingertip light, with a v_soft shoulder to preserve the white symbols.\n" +
        "  c+=lift*(.046*down+.34*touch)*(1.-.72*smoothstep(.25,.93,haze));\n" +
        "  c*=1.-(.12-.09*darkInk)*exp(-dot(u,u)*2.8)*smoothstep(.38,.93,haze);\n" +
        "  float3 material=c;\n" +
        "  float spark=pow(max(0.,dot(normal,normalize(float2(-.82,-.49)+.38*light))),22.);\n" +
        "  float pool=pow(max(0.,dot(normal,normalize(float2(.26,.96)-.4*light))),7.);\n" +
        "  c+=float3(.92,.97,1.)*(.035+.27*head*head+.07*tail)*v_sub;\n" +
        "  c+=float3(.65,.86,1.)*(.03+.22*pool)*band(nd-.235-.035*pulse,.073);\n" +
        "  c+=float3(.93,.98,1.)*.55*spark*band(d-height*.17,1.27);\n" +
        "  c+=float3(.62,.75,1.)*pool*(.17+.05*down)*band(nd-.51,.27);\n" +
        "  c+=rim*(.06+.81*facet);\n" +
        "  float entry=pow(head,5.);\n" +
        "  float exitLight=pow(tail,11.);\n" +
        "  c+=reflection*mirror*(.062+.068*(1.-alignment));\n" +
        "  c+=float3(1.,.99,.95)*line1*(.64*entry+.12*exitLight);\n" +
        "  c+=float3(.83,.91,1.)*line2*(.55*exitLight+.21*spark);\n" +
        "  c+=float3(.86,.95,1.)*.125*sheen*sheen;\n" +
        "  c+=.14*band(nd-.47,.048)*spark;\n" +
        "  c+=float3(1.,.92,.83)*band(d-1.35,1.08)*(.36*pow(tail,15.));\n" +
        "  c+=float3(.82,.92,1.)*band(nd-.49,.20)*.19*pow(max(0.,dot(normal,normalize(float2(-.92,-.34)+.25*light))),9.);\n" +
        "  if(toned){\n" +
        "   float3 bounce=tint*pool*band(nd-.32,.13)*mix(.031,.016,faint)*(1.-day);\n" +
        "   c=temper(material+bounce,c-material,tint,day,down,thin,faint);\n" +
        "  }\n" +
        " }\n" +
        " if(base||tab){\n" +
        "  float proximity=band((world.x-focus)/max(1.,box.w*2.),1.22);\n" +
        "  c=mix(c,float3(.055,.066,.127),(.19-.102*darkInk)*coat);\n" +
        "  if(toned){\n" +
        "   c+=tint*(mix(.048,.033,faint)+mix(.025,.014,faint)*sheen*sheen);\n" +
        "  }else c+=float3(.88,.93,1.)*(.044+.066*sheen*sheen);\n" +
        "  c+=reflection*(base?.11:.13)*(t*t+.37*mirror);\n" +
        "  c=mix(c,wall,bend*meniscus*(base?.175:.18+.18*down));\n" +
        "  float3 dockBody=c;\n" +
        "  if(!toned)c+=line1*facet*.19;\n" +
        "  if(base){\n" +
        "   c+=lift*power*proximity*.24;\n" +
        "   c*=1.-.14*t;\n" +
        "   dockBody=c;\n" +
        "   if(toned)c+=line1*facet*.19;\n" +
        "   c+=float3(.88,.92,1.)*(rim*(.045+.59*alignment*alignment)+v_sub*(.04+.065*alignment));\n" +
        "   c+=float3(.6,.78,1.)*band(nd-.16,.165)*.16*tail;\n" +
        "   if(toned)c=temper(dockBody,c-dockBody,tint,day,down,thin,faint);\n" +
        "\n" +
        "  }else{\n" +
        "   // Foreground components draw their original text and glyphs independently.\n" +
        "   if(toned)c=mix(c,tint,mix( .142,.102,faint)*coat-.067*down*coat);\n" +
        "   else c=mix(c,float3(.85,.92,1.),(.14-.11*down)*coat);\n" +
        "   float glimmer=band(u.y+.40+.23*u.x,.47);\n" +
        "   c+=lift*horizon*(.046+.09*down)*glimmer;\n" +
        "   c+=lift*float3(.82,.91,1.)*(.035*glimmer+down*(.036+.245*exp(-3.7*dot(spot,spot))));\n" +
        "   dockBody=c;\n" +
        "   if(toned)c+=line1*facet*.19;\n" +
        "   c+=float3(.68,.88,1.)*line2*(.055+.27*tail*down);\n" +
        "   c*=1.-(.16+.24*down)*band(d-2.,3.+2.*down);\n" +
        "   c+=float3(.91,.96,1.)*(rim*(.035+alignment*alignment*(.61+.27*down))+\n" +
        "      v_sub*(.05+(.08+.1*down)*head));\n" +
        "   c+=float3(.65,.83,1.)*band(d-4.1,2.4)*(.19+.15*down)*tail;\n" +
        "   if(toned){\n" +
        "    dockBody*=1.-(.16+.24*down)*band(d-2.,3.+2.*down);\n" +
        "    c=temper(dockBody,c-dockBody,tint,day,down,thin,faint);\n" +
        "   }\n" +
        "  }\n" +
        " }\n" +
        " c*=1.-darkInk*day*(.105*rim+.058*v_sub); float alpha=smoothstep(-aa,aa,d);\n" +
        " return float4(clamp(c,0.,1.)*alpha,alpha);\n" +
        "}\n" +
        "half4 main(float2 p){\n" +
        " return half4(lens(p/density-box.xy));\n" +
        "}\n";
    private final RuntimeShader program=new RuntimeShader(SOURCE);
    private Bitmap sharp,blur;
    private BitmapShader source,soft;
    private BitmapShader texture(Bitmap bitmap) {
        BitmapShader s=new BitmapShader(bitmap,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
        s.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
        return s;
    }
    Shader bind(Bitmap bitmap,Bitmap filtered,float width,float height,float density,float sx,float sy,
            float power,float x,float y,float pulse,int kind,GlassStyle style) {
        if(sharp!=bitmap||filtered!=blur){
            sharp=bitmap;blur=filtered;source=texture(bitmap);soft=texture(filtered);
        }
        program.setInputShader("scene",source);
        program.setInputShader("frosted",soft);
        float w=bitmap.getWidth()/density,h=bitmap.getHeight()/density;
        program.setFloatUniform("density",density);
        program.setFloatUniform("box",w/2,h/2,width/(density*2),height/(density*2));
        program.setFloatUniform("atlasSize",w,h);
        program.setFloatUniform("stretch",sx,sy);
        program.setFloatUniform("light",x,y);
        program.setFloatUniform("kind",(float)kind);
        program.setFloatUniform("power",power);
        program.setFloatUniform("pulse",pulse);
        program.setFloatUniform("pixel",1f/density);
        program.setFloatUniform("bend",style.refraction);
        program.setFloatUniform("finish",(float)style.reflection.ordinal());
        program.setFloatUniform("focus",w/2);
        program.setFloatUniform("frost",style.frost);
        program.setFloatUniform("coat",style.opacity);
        program.setFloatUniform("darkInk",style.darkInk()?1f:0f);
        program.setFloatUniform("thickness",style.thickness);
        return program;
    }
}
