/* Copyright (c) 2026 Qyin24 | SPDX-License-Identifier: MIT */
package com.qyin.liquidglass;

import android.content.res.Configuration;
import android.os.Build;
import android.animation.ValueAnimator;

/** Copy a style for a local override. All durations are dimensionless multipliers. */
public final class GlassStyle {
    public enum Reflection { CRYSTAL, SOFT, SUBTLE }
    public enum Appearance { PERSISTENT, INTERACTION }
    public enum Quality { AUTO, HIGH, STANDARD, LIGHT }
    public static final String VERSION = "2.0.0";
    public Reflection reflection = Reflection.SOFT;
    public Appearance appearance = Appearance.PERSISTENT;
    public Quality quality = Quality.AUTO;
    public boolean reduceMotion, play, highlight=true;
    public float thickness=1, refraction=1, frost=1, opacity=1;
    public float elasticity=1, stretch=1, follow=1, release=1;
    public int accent=0xff87e6cd, foreground=0xffffffff;
    public GlassStyle() {}
    public GlassStyle(GlassStyle other) {
        reflection=other.reflection; appearance=other.appearance; quality=other.quality;
        reduceMotion=other.reduceMotion; play=other.play; highlight=other.highlight; thickness=other.thickness;
        refraction=other.refraction; frost=other.frost; opacity=other.opacity;
        elasticity=other.elasticity; stretch=other.stretch; follow=other.follow; release=other.release;
        accent=other.accent;foreground=other.foreground;
    }
    public static GlassStyle themed(Configuration c, GlassStyle day, GlassStyle night) {
        return (c.uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES ? night : day;
    }
    public boolean darkInk(){
        return .213f*android.graphics.Color.red(foreground)+.715f*android.graphics.Color.green(foreground)
            +.072f*android.graphics.Color.blue(foreground)<128;
    }
    public boolean reduced(){
        return reduceMotion || (Build.VERSION.SDK_INT>=26 && !ValueAnimator.areAnimatorsEnabled());
    }
}
