// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Poelys
// Modified for Kintline Plus, December 2026.

package com.kumarsujita6.kintlineplus.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.kumarsujita6.kintlineplus.shared.Conf;
import com.kumarsujita6.kintlineplus.shared.Proto;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Settings and status. Every change is saved to the shared config and the engine reloads it. */
public final class MainActivity extends Activity {
    private static final int REQ_IMAGES = 10;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    private Conf conf;
    private boolean engineAlive;
    private boolean busy;

    private LinearLayout content;
    private TextView status;
    private Switch enabledSwitch;
    private LinearLayout bgThumbs;
    private SeekBar bgPos;
    private TextView notifAccess;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        conf = Settings.conf(this);
        Starter.writeScript(this);
        if (b != null) page = b.getInt("page",0);
        if (b == null && !getSharedPreferences("guide",0).getBoolean("seen", false)) {
            getSharedPreferences("guide",0).edit().putBoolean("seen", true).apply();
            startActivity(new Intent(this, GuideActivity.class));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        conf = Settings.conf(this);
        build();
        poll.run();
    }

    @Override
    protected void onPause() {
        super.onPause();
        main.removeCallbacks(poll);
    }

    @Override
    protected void onDestroy() {
        io.shutdown();
        super.onDestroy();
    }

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            io.execute(() -> {
                boolean alive = PanelService.engineConnected || EngineLink.alive(conf);
                main.post(() -> {
                    if (alive != engineAlive) {
                        engineAlive = alive;
                        if (alive) PanelService.start(MainActivity.this);
                    }
                    updateStatus();
                });
            });
            main.postDelayed(this, 3000);
        }
    };

    // ---------------------------------------------------------------- layout

    private LinearLayout root;
    private static final String[] PAGES = {"Home", "Display", "Touch", "Customise", "Settings"};
    private int page;
    private int tint() {
        if (android.os.Build.VERSION.SDK_INT >= 31 && getSharedPreferences("appearance",0).getBoolean("dynamic",false))
            return getColor(android.R.color.system_accent1_200);
        return conf.accent == 0xff39ff5a ? 0xff78dbca : conf.accent;
    }
    private void action(LinearLayout parent, String title, boolean primary, Runnable run) {
        parent.addView(Ui.button(this, title, tint(), primary, v -> run.run()));
        parent.addView(Ui.gap(this, 4));
    }
    private void open(Class<? extends Activity> screen) { startActivity(new Intent(this,screen)); }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("page",page);
    }


    private void build() {
        Ui.apply(this);
        conf = Settings.conf(this);
        status=null; enabledSwitch=null; notifAccess=null; startBox=null;
        LinearLayout shell=Ui.column(this);
        shell.setBackgroundColor(Ui.BG);
        shell.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom); return insets;
        });
        ScrollView scroll=new ScrollView(this);
        shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        root=Ui.column(this); scroll.addView(root);
        content=Ui.column(this);
        int pad=Ui.dp(this,16);
        content.setPadding(pad,pad,pad,pad);
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(Ui.maxWidth(this),-2);
        cp.gravity=Gravity.CENTER_HORIZONTAL; root.addView(content,cp);
        LinearLayout currentContent=content;
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int target=Math.min(r-l,Ui.dp(this,640));
            if (target>0 && currentContent.getLayoutParams().width!=target) currentContent.post(()->{
                LinearLayout.LayoutParams sz=(LinearLayout.LayoutParams)currentContent.getLayoutParams();
                if (sz.width!=target){sz.width=target;currentContent.setLayoutParams(sz);}
            });
        });
        sectionNo=0;
        TextView title=Ui.text(this,page==0?"Kintline Plus":PAGES[page],31,Ui.TEXT,Ui.SANS_MEDIUM);
        title.setPadding(0,pad,0,pad); content.addView(title);
        if(page==0) {
            android.view.Display.Mode mode=getDisplay().getMode();
            int w=mode.getPhysicalWidth(), h=mode.getPhysicalHeight();
            android.graphics.Point logical=new android.graphics.Point();getDisplay().getRealSize(logical);
            LinearLayout hero=Ui.column(this); hero.setPadding(pad,pad,pad,pad);
            hero.setBackground(Ui.rect(0xff172e47,0,0,24,this));content.addView(hero);
            hero.addView(Ui.text(this,Build.MODEL+"  ·  Android "+Build.VERSION.RELEASE,14,0xffb9d5e4,Ui.SANS));
            hero.addView(Ui.text(this,logical.x+" × "+logical.y,30,Color.WHITE,Ui.SANS_MEDIUM));
            hero.addView(Ui.text(this,"Current logical display",14,0xffb9d5e4,Ui.SANS));
            PanelMap map=new PanelMap(this,conf,w,h);hero.addView(map,new LinearLayout.LayoutParams(-1,Ui.dp(this,140)));
            map.setOnClickListener(v->open(BoundaryActivity.class));
            hero.addView(Ui.text(this,map.caption(),15,Color.WHITE,Ui.SANS));
            content.addView(Ui.gap(this,12)); statusCard();
            LinearLayout actions=section("Quick actions");
            action(actions,"Edit calibration",true,()->open(BoundaryActivity.class));
            action(actions,"Test edge targets",false,()->open(DiagnosticsActivity.class));
            action(actions,"Switch display profile",false,()->open(ProfilesActivity.class));
            action(actions,"Emergency recovery",false,()->open(GuideActivity.Recovery.class));
            LinearLayout details=section("Display details");
            details.addView(Ui.body(this,"Physical panel  "+w+" × "+h+"   ·   "+getResources().getDisplayMetrics().densityDpi+" dpi\n"+
                conf.layout.defects.size()+" saved defect bands   ·   "+conf.keyboard+" keyboard\n"+
                (conf.deadZone?"Samsung touch compatibility":"Native touch")+"   ·   "+ProfilesActivity.current(this,conf)));
        } else if(page==1) {
            LinearLayout c=section("Calibration");
            c.addView(Ui.body(this,"Mark the damaged pixels, then fit Android inside the healthy part of the panel."));
            action(c,"Defects, boundaries and aspect ratio",true,()->open(BoundaryActivity.class));
            action(c,"Saved profiles",false,()->open(ProfilesActivity.class));
        } else if(page==2) {
            LinearLayout c=section("Touch accuracy");
            c.addView(Ui.body(this,"Start with native touch. Test the right edge with your finger and S Pen before changing compensation."));
            action(c,"Guided targets and diagnostics",true,()->open(DiagnosticsActivity.class));
            action(c,"Adjust edge compensation",false,()->open(BoundaryActivity.class));
        } else if(page==3) {
            LinearLayout profiles=section("Display profiles");action(profiles,"Manage saved profiles",true,()->open(ProfilesActivity.class));
            keyboardCard();stripCard();backgroundCard();colourCard();messagesCard();
        } else {
            LinearLayout c=section("Setup and safety");
            action(c,"Setup guide",false,()->open(GuideActivity.class));
            action(c,"Recovery commands",false,()->open(GuideActivity.Recovery.class));
            action(c,"Stop shell engine",false,()->io.execute(()->EngineLink.oneShot(conf,Proto.QUIT)));
            LinearLayout appearance=section("Appearance");
            int choice=Ui.themeChoice(this);
            action(appearance,Ui.THEMES[choice],false,()->new AlertDialog.Builder(this).setTitle("App appearance")
                .setSingleChoiceItems(Ui.THEMES,choice,(dialog,which)->{Ui.chooseTheme(this,which);dialog.dismiss();recreate();}).show());
            preference(appearance,"Larger interface text","large");
            if(Build.VERSION.SDK_INT>=31) preference(appearance,"Use system accent","dynamic");
            preference(appearance,"Reduce screen transitions","reduce");
            LinearLayout about=section("About and licences");
            about.addView(Ui.body(this,"Based on Kintline, originally developed by Poelys."));
            action(about,"Attribution, privacy and licences",false,()->open(GuideActivity.About.class));
            action(about,"Check GitHub Releases",false,()->open(UpdatesActivity.class));
        }
        LinearLayout navigation = Ui.column(this);
        navigation.setBackgroundColor(Ui.WELL);
        shell.addView(navigation);
        // WM overrides and multi-window changes can resize this activity without resuming it.
        // Use the measured content width so the navigation always fits the actual window.
        navigation.addOnLayoutChangeListener((view,left,top,right,bottom,oldLeft,oldTop,oldRight,oldBottom)->{
            boolean narrow=right-left < Ui.dp(this,360);
            if (!Boolean.valueOf(narrow).equals(navigation.getTag()))
                navigation.post(()->renderNavigation(navigation,narrow));
        });
        renderNavigation(navigation,getResources().getConfiguration().screenWidthDp < 360);
        setContentView(shell);
        updateStatus();
    }

    private void renderNavigation(LinearLayout host, boolean narrow) {
        host.setTag(narrow);
        host.removeAllViews();
        if (narrow) {
            ButtonMenu.add(this,host,PAGES,page,selected->{page=selected;build();});
            return;
        }
        LinearLayout row=Ui.row(this);
        host.addView(row);
        for (int i=0;i<PAGES.length;i++) {
            final int index=i;
            TextView item=Ui.text(this,PAGES[i],13,i==page?Ui.ink(tint()):Ui.SUB,Ui.SANS_MEDIUM);
            item.setGravity(Gravity.CENTER);
            item.setMinHeight(Ui.dp(this,56));
            item.setSelected(i==page);
            item.setOnClickListener(v->{page=index;build();});
            row.addView(item,new LinearLayout.LayoutParams(0,-2,1));
        }
    }
    private void preference(LinearLayout group,String label,String key){
        android.content.SharedPreferences p=getSharedPreferences("appearance",0);
        Switch toggle=Ui.toggle(this,label,p.getBoolean(key,false),tint());
        group.addView(toggle);
        toggle.setOnCheckedChangeListener((v,on)->{p.edit().putBoolean(key,on).apply();build();});
    }
    static final class ButtonMenu {
        static void add(Activity a, LinearLayout parent, String[] names, int index,java.util.function.IntConsumer select) {
            parent.addView(Ui.button(a,"Sections  ·  "+names[index],0xff78dbca,false,v->
                new AlertDialog.Builder(a).setTitle("Go to section").setItems(names,(d,i)->select.accept(i)).show()));
        }
    }

    private int sectionNo;

    private LinearLayout section(String label) {
        return section(label, content);
    }

    private LinearLayout section(String label, LinearLayout into) {
        sectionNo++;
        LinearLayout sec = Ui.section(this, String.format("%02d", sectionNo), label, conf.accent);
        into.addView(sec);
        return Ui.body(sec);
    }

    /** The wordmark. */
    private void header() {
        LinearLayout words = Ui.column(this);
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.BOTTOM);
        TextView word = Ui.text(this, "Kintline Plus", 36, Ui.TEXT, Ui.SANS_LIGHT);
        word.setLetterSpacing(-0.02f);
        r.addView(word);
        View line = new View(this);
        line.setBackgroundColor(Ui.ink(conf.accent));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Math.max(2, Ui.dp(this, 1.5f)), Ui.dp(this, 34));
        lp.leftMargin = Ui.dp(this, 10);
        lp.bottomMargin = Ui.dp(this, 4);
        r.addView(line, lp);
        words.addView(r);
        TextView tag = Ui.mono(this, android.os.Build.MODEL+"  ·  Android "+android.os.Build.VERSION.RELEASE, 11, Ui.FAINT);
        tag.setLetterSpacing(0.18f);
        tag.setPadding(0, Ui.dp(this, 10), 0, 0);
        words.addView(tag);
        words.setPadding(0, 0, 0, Ui.dp(this, 30));
        content.addView(words);
    }

    private TextView statusText;
    private View statusLamp;
    private LinearLayout startBox;

    private void statusCard() {
        LinearLayout c = section("Display engine");
        LinearLayout lampRow = Ui.row(this);
        statusLamp = Ui.lamp(this, Ui.FAINT);
        lampRow.addView(statusLamp);
        statusText = Ui.mono(this, "", 12, Ui.TEXT);
        statusText.setLetterSpacing(0.1f);
        lampRow.addView(statusText);
        lampRow.setPadding(0, 0, 0, Ui.dp(this, 10));
        c.addView(lampRow);
        status = Ui.body(this, "");
        if(new File(BoundaryActivity.draftDir(this), Conf.FILE).isFile())
            c.addView(Ui.body(this,"A calibration draft is waiting for a confirmed preview."));
        enabledSwitch = Ui.toggle(this, "Use reduced display", conf.enabled, conf.accent);
        enabledSwitch.setOnCheckedChangeListener((v, on) -> {
            if (busy) return;
            if (on && !conf.isConfigured()) {
                v.setChecked(false);
                startActivity(new Intent(this, BoundaryActivity.class));
                return;
            }
            apply(k -> k.enabled = on);
        });
        c.addView(enabledSwitch);
        c.addView(status);
        if (!conf.isConfigured()) {
            c.addView(Ui.button(this, "Calibrate the line", conf.accent, true, v -> startActivity(new Intent(this, BoundaryActivity.class))));
        }
        // Engine off: one line and a way in; the details are folded away.
        startBox = Ui.column(this);
        startBox.setPadding(0, Ui.dp(this, 6), 0, 0);
        LinearLayout details = Ui.column(this);
        details.setVisibility(View.GONE);
        startBox.addView(Ui.button(this, "How to start it", conf.accent, true, v -> {
            details.setVisibility(details.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
        }));
        details.setPadding(0, Ui.dp(this, 18), 0, 0);
        startSteps(details);
        startBox.addView(details);
        c.addView(startBox);
    }

    /** How to start the engine: USB debugging and one command (or root). */
    private void startSteps(LinearLayout c) {
        c.addView(Ui.body(this, "Moving the whole screen needs a permission Android gives only to a computer "
                + "(USB debugging) or root. Start the engine once after each restart:"));
        String[] steps = {"Developer options → USB debugging on", "Connect to a computer with adb", "Run:"};
        for (int i = 0; i < steps.length; i++) {
            TextView t = Ui.text(this, (i + 1) + "   " + steps[i], 14, Ui.TEXT, Ui.SANS);
            t.setPadding(0, 0, 0, Ui.dp(this, 8));
            c.addView(t);
        }
        c.addView(Ui.command(this, Starter.adbCommand(this), conf.accent));
        c.addView(Ui.gap(this, 12));
        LinearLayout r = Ui.row(this);
        r.addView(Ui.button(this, "Copy", conf.accent, false, v -> {
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Kintline", Starter.adbCommand(this)));
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
        }));
        if (Starter.hasRoot()) {
            r.addView(Ui.gap(this, 10));
            r.addView(Ui.button(this, "Start with root", conf.accent, true, v -> {
                Toast.makeText(this, "Starting…", Toast.LENGTH_SHORT).show();
                io.execute(() -> {
                    String out = Starter.startWithRoot(this);
                    main.post(() -> Toast.makeText(this, out, Toast.LENGTH_LONG).show());
                });
            }));
        }
        c.addView(r);
        c.addView(Ui.gap(this, 14));
        c.addView(Ui.body(this, "No computer? Any adb shell on the phone works too (wireless debugging with "
                + "Shizuku's rish or LADB): sh " + Starter.scriptPathForShell(this)));
        c.addView(Ui.body(this, "Keep USB debugging on while you use Kintline: switching it off makes Android stop the engine."));
    }

    /** What is on the strip, and the way to arrange it. */
    private void stripCard() {
        LinearLayout c = section("Strip");
        List<String> blocks = Settings.blocks(this);
        List<String> names = new ArrayList<>();
        for (String b : blocks) names.add(Settings.blockLabel(b));
        String layout = Settings.layout(this);
        String theme = Settings.LAYOUT_CUSTOM.equals(layout) ? "Your own" : Character.toUpperCase(layout.charAt(0)) + layout.substring(1);
        c.addView(Ui.label(this, theme));
        TextView list = Ui.text(this, names.isEmpty() ? "Nothing yet" : String.join("  ·  ", names), 15, Ui.TEXT, Ui.SANS);
        list.setPadding(0, 0, 0, Ui.dp(this, 16));
        c.addView(list);
        c.addView(Ui.button(this, "Customize on the edge", conf.accent, true, v -> startActivity(new Intent(this, CustomizeActivity.class))));
        c.addView(Ui.gap(this, 14));
        Switch aod = Ui.toggle(this, "Dim strip on Always On Display", conf.aod, conf.accent);
        aod.setOnCheckedChangeListener((v, on) -> apply(k -> k.aod = on));
        c.addView(aod);
        TextView note = Ui.body(this, "When your phone's Always On Display is on: the date, battery and message icons, dimmed on black. "
                + "No pictures, video or buttons, and no message text. It changes only when something on it does.");
        note.setTextSize(12);
        c.addView(note);
    }

    /** The accent colour: the clock, the lit dots and what is on. */
    private void colourCard() {
        LinearLayout c = section("Colour");
        LinearLayout sw = Ui.row(this);
        sw.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 4));
        for (int col : Settings.ACCENTS) {
            View d = new View(this);
            d.setBackground(Ui.rect(col, col == conf.accent ? Ui.TEXT : Ui.EDGE, col == conf.accent ? 2 : 1, 2, this));
            d.setOnClickListener(v -> {
                apply(k -> k.accent = col);
                build();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 32), Ui.dp(this, 32));
            lp.rightMargin = Ui.dp(this, 10);
            sw.addView(d, lp);
        }
        android.widget.HorizontalScrollView colours=new android.widget.HorizontalScrollView(this);
        colours.addView(sw);c.addView(colours);
        c.addView(Ui.button(this,"Choose hex accent",tint(),false,v->{
            android.widget.EditText input=new android.widget.EditText(this); input.setSingleLine();input.setHint("#78DBCA");
            new AlertDialog.Builder(this).setTitle("Accent colour").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Save",(dialog,which)->{
                String hex=input.getText().toString().trim();
                if(!hex.matches("#?[a-fA-F0-9]{6}")){Toast.makeText(this,"Enter six hexadecimal digits",Toast.LENGTH_SHORT).show();return;}
                int col=Color.parseColor(hex.startsWith("#")?hex:"#"+hex);apply(k->k.accent=col);build();
            }).show();
        }));
    }

    private View stat(String label, String value) {
        LinearLayout col = Ui.column(this);
        col.addView(Ui.label(this, label));
        col.addView(Ui.mono(this, value, 18, Ui.TEXT));
        return col;
    }

    private void keyboardCard() {
        LinearLayout c = section("Keyboard");
        c.addView(Ui.body(this, "Compact keeps the keyboard beside the strip. Full widens the screen while you type."));
        c.addView(Ui.choices(this, new String[] {"Compact", "Full"}, Conf.KEYBOARD_FULL.equals(conf.keyboard) ? 1 : 0, conf.accent, i -> {
            apply(k -> k.keyboard = i == 1 ? Conf.KEYBOARD_FULL : Conf.KEYBOARD_COMPACT);
        }));
    }

    private void backgroundCard() {
        LinearLayout c = section("Background");
        c.addView(Ui.body(this, "Black, a picture or a vertical video, cropped to fit the strip. "
                + "A video plays once each time the screen turns on. Long-press to remove one."));
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        bgThumbs = Ui.row(this);
        hs.addView(bgThumbs);
        c.addView(hs);
        fillThumbs();
        c.addView(Ui.gap(this, 10));
        LinearLayout adds = Ui.row(this);
        adds.addView(Ui.button(this, "+ Picture", conf.accent, false, v -> pick(false)));
        adds.addView(Ui.gap(this, 10));
        adds.addView(Ui.button(this, "+ Video", conf.accent, false, v -> pick(true)));
        c.addView(adds);

        File cur = Settings.background(this);
        c.addView(Ui.gap(this, 18));
        c.addView(Ui.label(this, "Darken"));
        c.addView(slider(Settings.backgroundDim(this), 90, v -> {
            Settings.setBackgroundDim(this, v);
            PanelService.refresh(this);
        }, null));
        c.addView(Ui.label(this, "Part shown"));
        bgPos = slider(Settings.backgroundPosition(this, cur), 100, v -> {
            Settings.setBackgroundPosition(this, Settings.background(this), v);
            if (!Settings.isVideo(Settings.background(this))) PanelService.refresh(this);
        }, v -> {
            if (Settings.isVideo(Settings.background(this))) backgroundChanged();
        });
        c.addView(bgPos);
        Switch loop = Ui.toggle(this, "Loop videos while the screen is on", Settings.videoLoop(this), conf.accent);
        loop.setOnCheckedChangeListener((v, on) -> {
            Settings.setVideoLoop(this, on);
            backgroundChanged();
        });
        c.addView(loop);
        TextView note = Ui.body(this, "Looping uses more battery. Kintline stops videos by itself if the phone gets warm.");
        note.setTextSize(12);
        c.addView(note);
    }

    /** The selected background changed: tell the panel and, for videos, the engine. */
    private void backgroundChanged() {
        conf = Settings.conf(this);
        boolean reload = Settings.applyBackground(this, conf);
        PanelService.refresh(this);
        if (reload) io.execute(() -> {
            if (!PanelService.command(Proto.RELOAD)) EngineLink.oneShot(conf, Proto.RELOAD);
        });
    }

    private void fillThumbs() {
        bgThumbs.removeAllViews();
        File cur = Settings.background(this);
        bgThumbs.addView(thumb(null, cur == null));
        for (File f : Settings.backgrounds(this)) bgThumbs.addView(thumb(f, f.equals(cur)));
    }

    private LinearLayout.LayoutParams thumbParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 112));
        lp.rightMargin = Ui.dp(this, 10);
        return lp;
    }

    private View thumb(File f, boolean selected) {
        FrameLayout fr = new FrameLayout(this);
        fr.setBackground(Ui.rect(Ui.BG, selected ? Ui.ink(conf.accent) : Ui.EDGE, selected ? 2 : 1, 2, this));
        int p = Ui.dp(this, selected ? 4 : 3);
        fr.setPadding(p, p, p, p);
        if (f == null) {
            TextView t = Ui.mono(this, "NONE", 10, Ui.FAINT);
            t.setGravity(Gravity.CENTER);
            fr.addView(t, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            fr.setContentDescription("Plain black");
        } else {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            fr.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            boolean video = Settings.isVideo(f);
            io.execute(() -> {
                Bitmap bm = null;
                try {
                    if (video) {
                        bm = android.media.ThumbnailUtils.createVideoThumbnail(f, new android.util.Size(240, 480), null);
                    } else {
                        BitmapFactory.Options o = new BitmapFactory.Options();
                        o.inSampleSize = 8;
                        bm = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
                    }
                } catch (Exception ignored) {
                }
                Bitmap shown = bm;
                main.post(() -> iv.setImageBitmap(shown));
            });
            if (video) {
                TextView tag = Ui.mono(this, "▶", 10, Ui.TEXT);
                tag.setTextColor(Color.WHITE);
                tag.setBackgroundColor(0xB3000000);
                tag.setPadding(Ui.dp(this, 4), Ui.dp(this, 1), Ui.dp(this, 4), Ui.dp(this, 1));
                fr.addView(tag, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM | Gravity.START));
            }
            fr.setContentDescription(video ? "Video" : "Picture");
            fr.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this)
                        .setMessage("Remove this from Kintline? (The original in your gallery stays.)")
                        .setPositiveButton("Remove", (d, w) -> {
                            Settings.deleteBackground(this, f);
                            backgroundChanged();
                            fillThumbs();
                        })
                        .setNegativeButton("Keep", null)
                        .show();
                return true;
            });
        }
        fr.setOnClickListener(v -> {
            Settings.setBackground(this, f);
            if (bgPos != null) bgPos.setProgress(Settings.backgroundPosition(this, f));
            backgroundChanged();
            fillThumbs();
        });
        fr.setLayoutParams(thumbParams());
        return fr;
    }

    private static final int REQ_VIDEO = 11;

    private void pick(boolean video) {
        Intent i;
        if (Build.VERSION.SDK_INT >= 33) {
            i = new Intent(MediaStore.ACTION_PICK_IMAGES);
            i.setType(video ? "video/*" : "image/*");
            if (!video) i.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, 10);
        } else {
            i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType(video ? "video/*" : "image/*");
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, !video);
        }
        try {
            startActivityForResult(i, video ? REQ_VIDEO : REQ_IMAGES);
        } catch (RuntimeException e) {
            Toast.makeText(this, "No picker found", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if ((req != REQ_IMAGES && req != REQ_VIDEO) || res != RESULT_OK || data == null) return;
        boolean video = req == REQ_VIDEO;
        List<Uri> uris = new ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        if (uris.isEmpty()) return;
        Toast.makeText(this, video ? "Adding the video…" : "Adding " + uris.size() + (uris.size() == 1 ? " picture" : " pictures"),
                Toast.LENGTH_SHORT).show();
        io.execute(() -> {
            File last = null;
            for (Uri u : uris) {
                File f = video ? Settings.importVideo(this, u) : Settings.importBackground(this, u);
                if (f != null) last = f;
            }
            File chosen = last;
            main.post(() -> {
                if (chosen != null) {
                    Settings.setBackground(this, chosen);
                    if (bgPos != null) bgPos.setProgress(50);
                    backgroundChanged();
                } else {
                    Toast.makeText(this, video ? "Couldn't add that video (200 MB at most)" : "Couldn't add that picture",
                            Toast.LENGTH_LONG).show();
                }
                fillThumbs();
            });
        });
    }

    private void messagesCard() {
        LinearLayout c = section("Messages");
        Switch flash = Ui.toggle(this, "Flash the strip for new messages", Settings.flashMessages(this), conf.accent);
        Switch wake = Ui.toggle(this, "Also when the screen is off", Settings.wakeForMessages(this), conf.accent);
        flash.setOnCheckedChangeListener((v, on) -> {
            Settings.setFlashMessages(this, on);
            wake.setEnabled(on);
        });
        wake.setOnCheckedChangeListener((v, on) -> Settings.setWakeForMessages(this, on));
        wake.setEnabled(Settings.flashMessages(this));
        c.addView(flash);
        c.addView(wake);
        TextView note = Ui.body(this, "Silent chats and Do not disturb are respected. With the screen off, the screen comes on "
                + "for the flash and goes off again as usual, at most twice a minute.");
        note.setTextSize(12);
        note.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        c.addView(note);
        notifAccess = Ui.mono(this, "", 11, Ui.ink(conf.accent));
        notifAccess.setLetterSpacing(0.1f);
        notifAccess.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        c.addView(notifAccess);
    }

    /** Calibration, the engine and the safety net: folded away until asked for. */
    private void advanced() {
        View rule = new View(this);
        rule.setBackgroundColor(Ui.RULE);
        content.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 1))));
        LinearLayout body = Ui.column(this);
        body.setVisibility(advancedOpen ? View.VISIBLE : View.GONE);
        TextView head = Ui.mono(this, (advancedOpen ? "−" : "+") + "   ADVANCED", 11, Ui.SUB);
        head.setLetterSpacing(0.18f);
        head.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 26));
        head.setOnClickListener(v -> {
            advancedOpen = !advancedOpen;
            body.setVisibility(advancedOpen ? View.VISIBLE : View.GONE);
            head.setText((advancedOpen ? "−" : "+") + "   ADVANCED");
        });
        content.addView(head);
        content.addView(body);

        LinearLayout line = section("Line", body);
        if (conf.isConfigured()) {
            LinearLayout grid = Ui.row(this);
            grid.addView(stat("Edge", conf.edge.toUpperCase()), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            grid.addView(stat("Strip", conf.strip + " px"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            grid.addView(stat("Lines", Math.max(1, conf.band) + " px"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            grid.setPadding(0, 0, 0, Ui.dp(this, 16));
            line.addView(grid);
        }
        line.addView(Ui.button(this, conf.isConfigured() ? "Calibrate again" : "Calibrate", conf.accent, false,
                v -> startActivity(new Intent(this, BoundaryActivity.class))));

        startSteps(section("Engine", body));

        LinearLayout safe = section("If something looks wrong", body);
        safe.addView(Ui.body(this, "Hold the power dots for one second to restore your display. "
                + "If the screen is inaccessible, run the recovery command from an authorised computer."
                ));
        safe.addView(Ui.command(this, Starter.recoveryCommand(this), conf.accent));
        safe.addView(Ui.gap(this, 12));
        safe.addView(Ui.button(this, "Stop the engine", conf.accent, false, v -> io.execute(() -> {
            boolean ok = PanelService.command(Proto.QUIT) || EngineLink.oneShot(conf, Proto.QUIT);
            main.post(() -> Toast.makeText(this, ok ? "Engine shutdown requested" : "The engine is not running",
                    Toast.LENGTH_SHORT).show());
        })));


        LinearLayout priv = section("Privacy", body);
        priv.addView(Ui.body(this, "Kintline collects nothing. No accounts, analytics, ads or tracking, and no backups to "
                + "the cloud. Notifications are shown on the strip and kept only in memory. Your pictures and videos "
                + "stay in Kintline's own folder on this phone. The only connection it makes is to its own engine, "
                + "through a private local socket on this phone."));
    }

    private static boolean advancedOpen;

    // ---------------------------------------------------------------- state

    private void updateStatus() {
        if (notifAccess != null) {
            boolean has = NotifListener.hasAccess(this);
            notifAccess.setText(has ? "" : "Allow notification access");
            notifAccess.setVisibility(has ? View.GONE : View.VISIBLE);
            notifAccess.setOnClickListener(v -> startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")));
        }
        if (status == null) return;
        EngineLink.Geometry g = PanelService.lastGeometry;
        String head, s;
        int lamp;
        if (!engineAlive && BootReceiver.recoveryPending(this)) {
            head = "RECOVERY REQUIRED";
            s = "A display recovery is pending. From an authorised computer run "
                    + Starter.recoveryCommand(this);
            lamp = 0xFFFF3B30;
        } else if (!engineAlive) {
            head = "ENGINE OFF";
            s = "Start it once after each restart.";
            lamp = 0xFFFF3B30;
        } else if (!conf.isConfigured()) {
            head = "ENGINE ON · NOT CALIBRATED";
            s = "Show Kintline where the line is.";
            lamp = 0xFFFFC23D;
        } else if (!conf.enabled) {
            head = "ENGINE ON · STRIP OFF";
            s = "The screen is its normal size.";
            lamp = 0xFFFFC23D;
        } else if (g != null && !g.shiftOn) {
            head = "ENGINE ON · PAUSED";
            s = "Using the full-display keyboard or a compatibility profile.";
            lamp = conf.accent;
        } else {
            head = "ENGINE ON · STRIP ON";
            s = "Everything is running.";
            lamp = conf.accent;
        }
        statusText.setText(head);
        statusLamp.setBackgroundColor(lamp);
        status.setText(s);
        if (enabledSwitch != null && enabledSwitch.isChecked() != conf.enabled) {
            busy = true;
            enabledSwitch.setChecked(conf.enabled);
            busy = false;
        }
        if (startBox != null) startBox.setVisibility(engineAlive ? View.GONE : View.VISIBLE);

    }

    /**
     * Changes one thing in the config and asks the engine to apply it. Always starts from the file,
     * since the strip's OFF button and the notification can change it while this screen is open.
     */
    private void apply(java.util.function.Consumer<Conf> change) {
        if (busy) return;
        conf = Settings.conf(this);
        change.accept(conf);
        Settings.applyBackground(this, conf);
        Settings.save(this, conf);
        PanelService.refresh(this);
        io.execute(() -> {
            if (!PanelService.command(Proto.RELOAD)) EngineLink.oneShot(conf, Proto.RELOAD);
        });
        updateStatus();
    }

    private interface IntSink {
        void set(int v);
    }

    private SeekBar slider(int value, int max, IntSink sink, IntSink onRelease) {
        SeekBar s = new SeekBar(this);
        s.setMax(max);
        s.setProgress(value);
        s.setProgressTintList(android.content.res.ColorStateList.valueOf(conf.accent));
        s.setThumbTintList(android.content.res.ColorStateList.valueOf(conf.accent));
        s.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.EDGE));
        s.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 16));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int v, boolean fromUser) {
                if (fromUser) sink.set(v);
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {}

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                if (onRelease != null) onRelease.set(sb.getProgress());
            }
        });
        return s;
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }
}
