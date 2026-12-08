// SPDX-License-Identifier: Apache-2.0
package com.kumarsujita6.kintlineplus.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import com.kumarsujita6.kintlineplus.shared.*;
import java.util.Locale;

/** Natural panel coordinates; display geometry is always resolved by the engine's model. */
final class PanelMap extends View {
    final Conf conf;
    final int width,height;
    final Layout.Box box;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    PanelMap(Context ctx, Conf conf, int width, int height) {
        super(ctx);this.conf=conf;this.width=width;this.height=height;
        Layout.Box area;
        try {area=conf.layout.resolve(width,height);} catch(RuntimeException invalid){area=null;}
        box=area; setContentDescription("Edit saved display geometry. "+caption());
    }
    String caption() {
        if(box==null)return "Saved boundaries need adjustment";
        return String.format(Locale.ROOT,"Saved area %.1f%%   ·   %d × %d\nL %d   R %d   T %d   B %d px\nPanel %.3f:1   ·   Fit %.3f:1 (H:W)",
            100d*box.width()*box.height()/width/height,box.width(),box.height(),box.l,width-box.r,box.t,height-box.b,
            (double)height/width,(double)box.height()/box.width());
    }
    @Override protected void onDraw(Canvas c){
        float s=Math.min(getWidth()*.8f/width,getHeight()*.88f/height);
        c.save(); c.translate((getWidth()-width*s)/2,(getHeight()-height*s)/2);c.scale(s,s);
        float rim=Ui.dp(getContext(),2)/s;
        paint.setColor(0xffb6d4df);
        c.drawRoundRect(-rim,-rim,width+rim,height+rim,3*rim,3*rim,paint);
        paint.setColor(0xff071723);c.drawRoundRect(0,0,width,height,6/s,6/s,paint);
        if(box!=null){
            paint.setColor(0xff77dcca);c.drawRect(box.l,box.t,box.r,box.b,paint);
            if(conf.layout.bottomBar && box.b<height){
                paint.setColor(0xff607f94);c.drawRect(box.l,box.b,box.r,height,paint);
            }
        }
        paint.setColor(0xffff937d);
        for(Layout.Defect d:conf.layout.defects){int n=d.edge<2?width:height;float a=d.start(n),b=Math.max(d.end(n)+1,a+1/s);
            if(d.edge<2)c.drawRect(a,0,b,height,paint);else c.drawRect(0,a,width,b,paint);}
        c.restore();
    }
}
