// SPDX-License-Identifier: Apache-2.0
package com.kumarsujita6.kintlineplus.app;

import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.net.Uri;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class GuideActivity extends Activity {
    LinearLayout page;
    int step;
    @Override public void onCreate(Bundle state){super.onCreate(state);step=state==null?0:state.getInt("step");render();}
    @Override public void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("step",step);}
    void surface(String heading){
        Ui.apply(this); ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(Ui.BG);page=Ui.column(this);
        int p=Ui.dp(this,20);page.setPadding(p,p,p,p);
        scroll.addView(page);scroll.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());v.setPadding(a.left,a.top,a.right,a.bottom);return i;});
        setContentView(scroll);page.addView(Ui.text(this,heading,29,Ui.TEXT,Ui.SANS_MEDIUM));page.addView(Ui.gap(this,16));
    }
    void body(String s){page.addView(Ui.body(this,s));}
    void button(String s,Runnable run){page.addView(Ui.button(this,s,0xff78dbca,false,v->run.run()));page.addView(Ui.gap(this,5));}
    void command(String s){page.addView(Ui.command(this,s,0xff78dbca));button("Copy command",()->{getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Display command",s));Toast.makeText(this,"Copied",Toast.LENGTH_SHORT).show();});}
    void render(){
        String[] titles={"Make room for the healthy screen","Activate the display engine","Calibrate your display","Check touch and confirm"};
        surface(titles[step]);body("Setup "+(step+1)+" of "+titles.length);
        switch(step){
            case 0:body("Kintline Plus moves Android into a healthy rectangle. A damaged OLED column can still glow on black. Mark the physical pixels by hand. Screenshots cannot locate a panel fault.");
                body("Based on Kintline, originally developed by Poelys. Independently maintained by Sujit Kumar Mishra. Notification access is optional for notification widgets.");break;
            case 1:body("Stop the upstream engine first. Run once per reboot from a computer with authorised USB or wireless ADB.");command(Starter.adbCommand(this));
                body("Inside LADB or Shizuku rish");command("sh "+Starter.scriptPathForShell(this));body("An existing root installation can use the dashboard launcher. Root is optional.");break;
            case 2:body("Place white on the first defective pixel and orange on the last. Save each line. Choose the recommended fit to keep the original proportions at the top right.");
                button("Open calibration",()->startActivity(new Intent(this,BoundaryActivity.class)));break;
            default:body("Try a timed preview and let it expire once. Confirm the next preview only when you can reach its controls. Test all four corners with your finger and S Pen.");
                button("Open touch tests",()->startActivity(new Intent(this,DiagnosticsActivity.class)));
        }
        button(step==3?"Finish setup":"Continue",()->{if(step==3)finish();else{step++;render();}});
        if(step>0)button("Previous step",()->{step--;render();});
        if(step<3)button("Go to dashboard",this::finish);
    }
    public static final class Recovery extends GuideActivity {
        @Override void render(){surface("Recovery and safety");body("Hold the restore control on the strip, or use an authorised computer even if touch is inaccessible. The independent guardian keeps the original size, density and reported projection in a shell journal.");
            command(Starter.recoveryCommand(this));body("After power loss, run recovery before restarting the engine. If the phone was already using a size or density override, the journal restores that value.");
            body("Factory display defaults only. Stop the engine first. These two commands can replace your personal overrides.");command("adb shell wm size reset");command("adb shell wm density reset");button("Done",this::finish);}
    }
    public static final class About extends GuideActivity {
        void asset(String name){try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open("legal/"+name),StandardCharsets.UTF_8))){
            StringBuilder out=new StringBuilder();String line;while((line=r.readLine())!=null)out.append(line).append('\n');
            new AlertDialog.Builder(this).setTitle(name).setMessage(out.toString()).setPositiveButton("Close",null).show();
        }catch(IOException e){Toast.makeText(this,"Document unavailable",Toast.LENGTH_LONG).show();}}
        void link(String name,String url){button(name,()->startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))));}
        @Override void render(){surface("About Kintline Plus");try{android.content.pm.PackageInfo p=getPackageManager().getPackageInfo(getPackageName(),0);body(p.versionName+"   ·   Build "+p.getLongVersionCode());}catch(Exception ignored){}
            body("Based on Kintline, originally developed by Poelys. Copyright 2026 Poelys. Licensed under Apache License 2.0.");
            body("This independent modification is maintained by Sujit Kumar Mishra. Neither the original developer, Samsung nor Google endorses this release.");
            for(String file:new String[]{"LICENSE","NOTICE","ATTRIBUTIONS.md","PRIVACY.md","CHANGELOG.md"})button(file,()->asset(file));
            link("Original Kintline project","https://github.com/manideepk90/kintline");
            link("Source and known limitations","https://github.com/kumarsujita6/kintline-plus");
            link("Report an issue","https://github.com/kumarsujita6/kintline-plus/issues/new/choose");}
    }
}
