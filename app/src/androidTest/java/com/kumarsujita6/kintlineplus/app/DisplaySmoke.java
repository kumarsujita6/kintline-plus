// SPDX-License-Identifier: Apache-2.0
package com.kumarsujita6.kintlineplus.app;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import com.kumarsujita6.kintlineplus.shared.*;
import java.io.*;
import java.net.Socket;
import java.util.function.BooleanSupplier;

/** Destructive-to-test-config smoke test. Run only on an expendable, clean emulator. */
public final class DisplaySmoke extends Instrumentation {
    private Context ctx;
    private String dir;
    private Conf original;
    private String sizeBefore, densityBefore;
    private boolean acquired;
    private android.widget.EditText findField(android.view.View v){
        if(v instanceof android.widget.EditText)return (android.widget.EditText)v;
        if(v instanceof android.view.ViewGroup){
            android.view.ViewGroup group=(android.view.ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){
                android.widget.EditText field=findField(group.getChildAt(i));if(field!=null)return field;
            }
        }
        return null;
    }
    private boolean imeVisible(Activity activity) {
        boolean[] visible=new boolean[1];
        runOnMainSync(()->{
            android.view.WindowInsets insets=activity.getWindow().getDecorView().getRootWindowInsets();
            visible[0]=insets!=null && insets.isVisible(android.view.WindowInsets.Type.ime());
        });
        return visible[0];
    }

    private void testKeyboard(String reduced){
        Activity a=startActivitySync(new android.content.Intent(ctx,DiagnosticsActivity.class)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
        android.widget.EditText field=findField(a.getWindow().getDecorView());
        if(field==null)throw new AssertionError("Keyboard test field unavailable");
        android.view.inputmethod.InputMethodManager ime=a.getSystemService(android.view.inputmethod.InputMethodManager.class);
        try{
            await("Diagnostics window has no focus",12,a::hasWindowFocus);
            for(int i=0;i<2;i++){
                runOnMainSync(()->{field.requestFocus();ime.showSoftInput(field,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);});
                await("Full keyboard failed to restore dimensions",25,()->
                        shell("wm size").equals(sizeBefore) && shell("wm density").equals(densityBefore) && imeVisible(a));
                // WM publishes its size override before the IME window finishes resizing.
                // Exercise the same Back action used by a person after the keyboard is visible.
                waitForIdleSync();
                shell("input keyevent KEYCODE_BACK");
                await("Back did not dismiss the visible IME",15,()->!imeVisible(a));
                await("IME dismissal lost calibration",25,()->shell("wm size").contains(reduced));
            }
        }finally{runOnMainSync(a::finish);}
    }
    private boolean migration;
    @Override public void onCreate(Bundle args){super.onCreate(args);migration="true".equals(args.getString("migration"));start();}
    private String shell(String command){
        try(ParcelFileDescriptor fd=getUiAutomation().executeShellCommand(command);
            BufferedReader input=new BufferedReader(new InputStreamReader(new FileInputStream(fd.getFileDescriptor())))){
            StringBuilder output=new StringBuilder();String line;while((line=input.readLine())!=null)output.append(line).append('\n');
            return output.toString().trim();
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    private void await(String label,long seconds,BooleanSupplier condition){
        long until=SystemClock.elapsedRealtime()+seconds*1000;
        do{if(condition.getAsBoolean())return;SystemClock.sleep(200);}while(SystemClock.elapsedRealtime()<until);
        throw new AssertionError(label);
    }
    private int request(byte op){
        try(Socket s=LocalEngine.connect(original,Proto.TRIAL_HELLO)){
            s.setSoTimeout(15000);s.getOutputStream().write(op);return s.getInputStream().read();
        }catch(IOException e){return -1;}
    }
    private void step(String message){
        Bundle update=new Bundle();update.putString("stream",message+"\n");sendStatus(1,update);
    }
    private void profileAndTileContracts() throws Exception {
        Conf tested=new Conf();tested.layout.defects.add(new Layout.Defect(0,479,479,1440));
        tested.layout.rollback=15;tested.layout.fullLandscape=true;
        org.json.JSONObject profile=ProfileCodec.encode(tested,java.util.Arrays.asList("clock","buttons"));
        Conf copy=new Conf();copy.token="preserved";
        if(ProfileCodec.apply(profile.toString(),copy).size()!=2 || !tested.layout.signature().equals(copy.layout.signature()) || !copy.token.equals("preserved"))throw new AssertionError("Profile round trip");
        profile.put("command","invalid");
        try{ProfileCodec.apply(profile.toString(),copy);throw new AssertionError("Unknown profile field accepted");}catch(IllegalArgumentException expected){}
        if(DisplayTile.state(false,true,true)!=0 || DisplayTile.state(true,true,false)!=1 || DisplayTile.state(true,true,true)!=2)throw new AssertionError("Tile states");
        if(!UpdatesActivity.assetUrl("v1.1.0-beta","Kintline-Plus-v1.1.0-beta.apk").endsWith(".apk"))throw new AssertionError("Release metadata");
        try{UpdatesActivity.assetUrl("../example","file");throw new AssertionError("Invalid tag accepted");}catch(IllegalArgumentException expected){}
    }
    @Override public void onStart(){
        Bundle result=new Bundle();boolean passed=false;
        try{
            if(!"1".equals(shell("getprop ro.boot.qemu")))throw new AssertionError("Disposable emulator required");
            ctx=getTargetContext();
            if(migration){
                try(FileInputStream in=new FileInputStream(new File(ctx.getFilesDir(),"migration.json"))){
                    Conf restored=new Conf();String legacy=ProfileCodec.read(in);ProfileCodec.apply(legacy,restored);
                    Layout.Box b=restored.layout.resolve(1440,3088);
                    if(b.width()!=960 || b.height()!=2059 || restored.layout.defects.size()!=2 || !restored.token.isEmpty())
                        throw new AssertionError("Legacy calibration lost during migration");
                }
                result.putString("stream","Legacy export imported\n");finish(Activity.RESULT_OK,result);return;
            }
            dir=Settings.dir(ctx).getAbsolutePath();original=Settings.conf(ctx);
            if(original.enabled || original.isConfigured() || !shell("pidof kintlineplus_eng").isEmpty())
                throw new AssertionError("Clean emulator app config and stopped engine required");
            step("Validate safe profile import, tile states and release URLs");profileAndTileContracts();
            acquired=true;sizeBefore=shell("wm size");densityBefore=shell("wm density");Starter.writeScript(ctx);
            step("Starting actual app_process engine");shell("sh "+dir+"/start.sh");
            await("Engine pairing failed",40,()->request((byte)'?')>=0);
            android.view.Display.Mode mode=ctx.getSystemService(android.hardware.display.DisplayManager.class).getDisplay(0).getMode();
            int w=mode.getPhysicalWidth(),h=mode.getPhysicalHeight();Conf next=Settings.conf(ctx);
            next.layout.defects.add(new Layout.Defect(0,w/3-1,w/3-1,w));next.layout.density=-1;next.enabled=true;
            File staging=new File(dir,"candidate");next.save(staging);Layout.Box box=next.layout.resolve(w,h);
            String expected="Override size: "+box.width()+"x"+box.height();
            String enginePid = shell("pidof kintlineplus_eng");
            step("Temporary two-edge preview and automatic rollback");request(Proto.PREVIEW);
            await("First preview never became active",22,()->request((byte)'?')==1);
            await("Reduced dimensions absent",22,()->shell("wm size").contains(expected));
            await("Preview did not expire",40,()->shell("wm size").equals(sizeBefore)&&shell("wm density").equals(densityBefore));
            if(enginePid.isEmpty() || !enginePid.equals(shell("pidof kintlineplus_eng")))
                throw new AssertionError("Engine exited during rollback");
            step("Confirm another preview");request(Proto.PREVIEW);await("Preview unavailable",22,()->request((byte)'?')==1);
            request(Proto.KEEP);await("Confirmation not persisted",15,()->Conf.load(Settings.dir(ctx)).enabled);
            step("Keyboard open and close, two cycles");testKeyboard(expected);
            step("Kill the engine; verify independent guardian");
            String killPid = shell("pidof kintlineplus_eng");
            if (!killPid.matches("[1-9][0-9]*") || !killPid.equals(enginePid))
                throw new AssertionError("Engine PID changed before kill");
            String journalQuery = "find /data/local/tmp -maxdepth 1 -name kintlineplus-undo.sh";
            if (!shell(journalQuery).endsWith("/kintlineplus-undo.sh"))
                throw new AssertionError("Recovery journal absent before kill");
            shell("kill -9 " + killPid);
            await("Engine did not exit after SIGKILL",5,()->shell("pidof kintlineplus_eng").isEmpty());
            await("Guardian did not restore display",40,()->shell("wm size").equals(sizeBefore)&&shell("wm density").equals(densityBefore)
                && shell(journalQuery).isEmpty() && !new File(dir, Conf.RECOVERY_MARKER).isFile());
            passed=true;result.putString("stream","Display smoke test passed\n");
        }catch(Throwable e){result.putString("stream","Display smoke test failed: "+e+"\n");}
        finally{
            if(acquired){
                shell("sh "+dir+"/recover.sh");
                try{original.save(Settings.dir(ctx));}catch(IOException e){passed=false;}
            }
        }
        finish(passed?Activity.RESULT_OK:Activity.RESULT_CANCELED,result);
    }
}
