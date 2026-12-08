// SPDX-License-Identifier: Apache-2.0
package com.kumarsujita6.kintlineplus.app;

import android.app.*;
import android.content.Context;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

import com.kumarsujita6.kintlineplus.shared.*;

/** Coordinates and paths exist only while this test surface is visible. No input logging. */
public final class DiagnosticsActivity extends Activity {
    private final String[] names = {"Black", "Red", "Green", "Blue", "White", "Grey"};
    private final int[] colors = {Color.BLACK, Color.RED, Color.GREEN, Color.BLUE, Color.WHITE, Color.GRAY};
    private int pattern, mask;
    private float brightness = -1;
    private boolean standard;
    private View test;
    private int target,offTarget,skipped,maxContacts,penContacts;
    private String latest="";
    private boolean guided;
    private final java.util.ArrayList<String> missedTargets=new java.util.ArrayList<>();
    private double errorSum;
    private boolean edgePixels;
    private static final String[] TARGETS={"top left","top centre","top right","bottom left","bottom centre","bottom right","left edge","right edge"};
    void finishGuide(){
        Conf cf=Settings.conf(this);
        latest="Mode: "+(cf.deadZone?"Samsung compatibility configured":"Native")+"\nCompleted targets: "+(8-skipped)+"/8\nUser-reported misses: "+skipped+"\nDelivered off-target taps: "+offTarget+
                "\nMaximum contacts: "+maxContacts+"\nStylus downs: "+penContacts+"\nModel: "+android.os.Build.MODEL+
                "\nAndroid: "+android.os.Build.VERSION.RELEASE+"\nOffsets: "+cf.layout.offsetX+","+cf.layout.offsetY+" px; width "+cf.layout.edgeWidth;
        Point size=new Point();getDisplay().getRealSize(size);
        latest+="\nMissed locations: "+(missedTargets.isEmpty()?"none":String.join(", ",missedTargets))
                +"\nDisplay: "+size.x+" × "+size.y+"   rotation "+getDisplay().getRotation()
                +"\nTarget centres: "+(edgePixels?"2 px from boundaries":"inset")
                +"\nMean distance from target centre for registered hits: "+
                  (skipped==8?"unavailable":Math.round(errorSum/(8-skipped))+" px");
        if(skipped==0 && !cf.deadZone)latest+="\nAll targets registered. Keep native touch and zero offsets.";
        else if(skipped>0)latest+="\nRepeat the same targets in both modes. A never-delivered contact cannot establish a coordinate offset.";
        getPreferences(0).edit().putString(cf.deadZone?"compat":"native",latest).apply();guided=false;menu();
    }

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        menu();
    }

    void startGuide(boolean outer) {
        target=offTarget=skipped=maxContacts=penContacts=0;errorSum=0;missedTargets.clear();
        edgePixels=outer;guided=true;show(true);
    }

    void menu() {
        getWindow().setDecorFitsSystemWindows(true);
        Ui.apply(this);
        getWindow().getInsetsController().show(WindowInsets.Type.systemBars());
        LinearLayout box = Ui.column(this);
        int pad = Ui.dp(this, 16);
        box.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        Ui.insetMenu(scroll);
        scroll.setBackgroundColor(Ui.BG);
        scroll.addView(box);
        setContentView(scroll);
        test = null;
        box.addView(Ui.text(this, "Local diagnostics", 24, Ui.TEXT, Ui.SANS));
        box.addView(
                Ui.body(
                        this,
                        "Touch tests show only events Android delivers to this activity. Raw X/Y"
                            + " here are Android screen coordinates. Panel input-axis ranges are"
                            + " available in the engine startup log."));
        add(box,"Start guided edge test",()->startGuide(false));
        add(box,"Test outermost pixels",()->startGuide(true));
        box.addView(Ui.body(this,"Tap the highlighted target. If no touch arrives, hold the centre of the grid to mark it missed. Only test totals are kept locally."));
        for(String key:new String[]{"native","compat"}){String result=getPreferences(0).getString(key,"");if(!result.isEmpty())box.addView(Ui.body(this,result));}
        add(box,"Clear saved test totals",()->{getPreferences(0).edit().remove("native").remove("compat").apply();menu();});
        add(box,"Export test totals",()->startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT)
                .setType("text/plain").putExtra(android.content.Intent.EXTRA_TITLE,"touch-test.txt"),71));
        EditText keyboardTest=new EditText(this);
        keyboardTest.setSingleLine();
        keyboardTest.setHint("Keyboard test field");
        keyboardTest.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        keyboardTest.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        keyboardTest.setSaveEnabled(false);
        box.setFocusableInTouchMode(true);box.addView(keyboardTest);box.requestFocus();
        add(box, "Touch grid, corners and edge targets", () -> {guided=false;show(true);});
        box.addView(
                Ui.body(
                        this,
                        "Line visibility tests use steady colours. To inspect the whole panel,"
                            + " switch off the strip first. Tap a pattern to return. A persistent"
                            + " line on black may be a panel fault."));
        add(
                box,
                "Test pattern · " + names[pattern],
                () ->
                        new AlertDialog.Builder(this)
                                .setItems(
                                        names,
                                        (d, i) -> {
                                            pattern = i;
                                            show(false);
                                        })
                                .show());
        add(
                box,
                "Mask colour · " + names[mask],
                () ->
                        new AlertDialog.Builder(this)
                                .setItems(
                                        names,
                                        (d, i) -> {
                                            mask = i;
                                            menu();
                                        })
                                .show());
        add(
                box,
                "Window brightness · "
                        + (brightness < 0 ? "System" : Math.round(brightness * 100) + "%"),
                () ->
                        new AlertDialog.Builder(this)
                                .setItems(
                                        new String[] {"System", "15%", "30%", "50%"},
                                        (d, i) -> {
                                            brightness = new float[] {-1, .15f, .30f, .5f}[i];
                                            apply();
                                            menu();
                                        })
                                .show());
        add(
                box,
                standard ? "Refresh request · 60 Hz" : "Refresh request · system adaptive",
                () -> {
                    standard = !standard;
                    apply();
                    menu();
                });
        add(box, "View steady pattern", () -> show(false));
        add(
                box,
                "Record my observation",
                () ->
                        new AlertDialog.Builder(this)
                                .setItems(
                                        new String[] {"Unchanged", "Less visible", "More visible"},
                                        (d, i) -> {
                                            getPreferences(0)
                                                    .edit()
                                                    .putString(
                                                            "observation",
                                                            names[pattern]
                                                                    + ", "
                                                                    + (standard
                                                                            ? "60 Hz request"
                                                                            : "system rate")
                                                                    + ", "
                                                                    + new String[] {
                                                                                "unchanged",
                                                                                "less visible",
                                                                                "more visible"
                                                                            }
                                                                            [i])
                                                    .apply();
                                            menu();
                                        })
                                .show());
        box.addView(
                Ui.body(this, getPreferences(0).getString("observation", "No observation saved.")));
        add(
                box,
                "Restore diagnostic defaults",
                () -> {
                    pattern = 0;
                    mask = 0;
                    brightness = -1;
                    standard = false;
                    getPreferences(0).edit().clear().apply();
                    apply();
                    menu();
                });
    }

    @Override protected void onActivityResult(int req,int result,android.content.Intent data){
        super.onActivityResult(req,result,data);
        if(req!=71||result!=RESULT_OK||data==null||data.getData()==null)return;
        String report="Kintline Plus guided targets\n"+getPreferences(0).getString("native","Native test pending")+"\n\n"+getPreferences(0).getString("compat","Compatibility test pending");
        try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){out.write(report.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
        catch(Exception e){Toast.makeText(this,"Export failed",Toast.LENGTH_LONG).show();}
    }
    void add(LinearLayout box, String text, Runnable action) {
        box.addView(Ui.button(this, text, 0xff78dbca, false, v -> action.run()));
        box.addView(Ui.gap(this,6));
    }

    void apply() {
        WindowManager.LayoutParams p = getWindow().getAttributes();
        p.screenBrightness = brightness;
        p.preferredDisplayModeId = 0;
        Display.Mode current = getDisplay().getMode();
        if (standard)
            for (Display.Mode m : getDisplay().getSupportedModes())
                if (m.getPhysicalWidth() == current.getPhysicalWidth()
                        && m.getPhysicalHeight() == current.getPhysicalHeight()
                        && Math.abs(m.getRefreshRate() - 60) < 1) {
                    p.preferredDisplayModeId = m.getModeId();
                    break;
                }
        if (standard && p.preferredDisplayModeId == 0) {
            standard = false;
            Toast.makeText(this, "60 Hz unavailable at this resolution", Toast.LENGTH_SHORT).show();
        }
        getWindow().setAttributes(p);
    }

    void show(boolean grid) {
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().getInsetsController().hide(WindowInsets.Type.systemBars());
        getWindow()
                .getInsetsController()
                .setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        test = new SurfaceTest(this, grid);
        setContentView(test);
    }

    final class SurfaceTest extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path[] paths = new Path[32];
        final boolean[] hits = new boolean[8];
        final boolean grid;
        final Conf c;
        String readout = "Tap each target. Drag or pinch. Use Back to exit.";

        SurfaceTest(Context ctx, boolean grid) {
            super(ctx);
            this.grid = grid;
            c = Settings.conf(ctx);
            setContentDescription(grid ? "Touch test" : "Steady colour pattern");
        }

        float cx(int i) {
            return (i % 3 == 0 ? .035f : i % 3 == 1 ? .5f : .965f) * getWidth();
        }

        float cy(int i) {
            float inset=guided && edgePixels?2:getHeight()*.035f;
            return i<3?inset:i<6?getHeight()-1-inset:getHeight()*.5f;
        }

        float tx(int i) {
            float inset=guided && edgePixels?2:getWidth()*.035f;
            int column=i<6?i%3:i==6?0:2;
            return column==0?inset:column==2?getWidth()-1-inset:getWidth()*.5f;
        }

        protected void onDraw(Canvas v) {
            v.drawColor(grid ? 0xff080b11 : colors[pattern]);
            p.setStyle(Paint.Style.FILL);
            if (!grid) {
                p.setColor(colors[mask]);
                android.view.Display.Mode mode = getDisplay().getMode();
                int w = mode.getPhysicalWidth(),
                        h = mode.getPhysicalHeight(),
                        rot = getDisplay().getRotation();
                for (Layout.Defect d : c.layout.defects) {
                    if (!d.maskOn) continue;
                    int n = d.edge < 2 ? w : h, a = d.maskStart(n), b = d.maskEnd(n);
                    Layout.Box rect =
                            (d.edge < 2 ? new Layout.Box(a, 0, b, h) : new Layout.Box(0, a, w, b))
                                    .rotate(rot, w, h);
                    float sx = getWidth() / (float) ((rot % 2 == 0) ? w : h),
                            sy = getHeight() / (float) ((rot % 2 == 0) ? h : w);
                    v.drawRect(rect.l * sx, rect.t * sy, rect.r * sx, rect.b * sy, p);
                }
                return;
            }
            p.setColor(0xff314456);
            for (int i = 1; i < 8; i++) {
                float x = getWidth() * i / 8f, y = getHeight() * i / 8f;
                v.drawLine(x, 0, x, getHeight(), p);
                v.drawLine(0, y, getWidth(), y, p);
            }
            float r = Math.max(10, getWidth() * .03f);
            for (int i = 0; i < hits.length; i++) {
                p.setColor(guided && i==target ? Color.YELLOW : hits[i] ? 0xff43dc90 : 0xffff9635);
                v.drawCircle(tx(i), cy(i), r, p);
            }
            p.setColor(Color.WHITE);
            p.setTextSize(Math.min(31, getWidth() / 34f));
            if(guided&&target<8)v.drawText("Tap "+TARGETS[target]+"  ("+(target+1)+"/8)",8,getHeight()*.32f,p);
            v.drawText(readout, 8, getHeight() * .39f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3);
            p.setColor(0xff6dcfff);
            for (Path path : paths) if (path != null) v.drawPath(path, p);
        }

        public boolean onTouchEvent(MotionEvent e) {
            if (!grid) {
                if (e.getActionMasked() == MotionEvent.ACTION_UP) menu();
                return true;
            }
            int action = e.getActionMasked();
            if (guided && action == MotionEvent.ACTION_UP && target < 8) {
                boolean inside=Math.hypot(e.getX()-tx(target),e.getY()-cy(target))<Math.max(14,getWidth()*.045f);
                if(inside){errorSum+=Math.hypot(e.getX()-tx(target),e.getY()-cy(target));target++;}
                else if(e.getEventTime()-e.getDownTime()>=600 && Math.abs(e.getX()-getWidth()/2f)<getWidth()*.25f && Math.abs(e.getY()-getHeight()/2f)<getHeight()*.25f){missedTargets.add(TARGETS[target]);skipped++;target++;}
                else offTarget++;
                if(target==8){finishGuide();return true;}
            }
            if(guided){maxContacts=Math.max(maxContacts,e.getPointerCount());if(action==MotionEvent.ACTION_DOWN && e.getToolType(0)==MotionEvent.TOOL_TYPE_STYLUS)penContacts++;}
            if (action == MotionEvent.ACTION_DOWN) java.util.Arrays.fill(paths, null);
            for (int j = 0; j < e.getPointerCount(); j++) {
                int id = e.getPointerId(j);
                if (id < 0 || id >= paths.length) continue;
                float x = e.getX(j), y = e.getY(j);
                if (paths[id] == null) {
                    paths[id] = new Path();
                    paths[id].moveTo(x, y);
                } else paths[id].lineTo(x, y);
                for (int i = 0; i < 8; i++)
                    if (Math.hypot(tx(i) - x, cy(i) - y) < Math.max(14, getWidth() * .045f))
                        hits[i] = true;
            }
            readout =
                    "screen "
                            + (int) e.getRawX()
                            + ","
                            + (int) e.getRawY()
                            + "  local "
                            + (int) e.getX()
                            + ","
                            + (int) e.getY()
                            + "  contacts "
                            + e.getPointerCount()
                            + (e.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS ? "  S Pen" : "");
            invalidate();
            return true;
        }
    }
}
