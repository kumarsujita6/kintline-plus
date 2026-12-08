// SPDX-License-Identifier: Apache-2.0
package com.kumarsujita6.kintlineplus.app;
import android.app.*;
import android.content.*;
import android.widget.*;
import com.kumarsujita6.kintlineplus.shared.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public final class ProfilesActivity extends GuideActivity {
    private static SharedPreferences profiles(Context c){return c.getSharedPreferences("profiles",0);}
    static String current(Context ctx,Conf conf){
        String last=profiles(ctx).getString("selected","");
        if(!last.isEmpty())try{
            Conf stored=new Conf();
            String encoded=profiles(ctx).getString("p."+last,"");
            ProfileCodec.apply(encoded,stored);
            if(conf.layout.signature().equals(stored.layout.signature())&&conf.keyboard.equals(stored.keyboard)&&conf.deadZone==stored.deadZone)return last;
        }catch(Exception ignored){}
        return "Current settings";
    }
    String selected;
    void error(Exception e){Toast.makeText(this,"Could not use profile: "+e.getMessage(),Toast.LENGTH_LONG).show();}
    interface Named {void accept(String name)throws Exception;}
    void name(String title,String initial,Named next){
        EditText field=new EditText(this);field.setSingleLine(true);field.setText(initial);field.selectAll();
        AlertDialog d=new AlertDialog.Builder(this).setTitle(title).setView(field).setPositiveButton("Save",null).setNegativeButton("Cancel",null).create();d.show();
        d.getButton(-1).setOnClickListener(v->{String n=field.getText().toString().trim();
            if(n.isEmpty()||n.length()>48||profiles(this).contains("p."+n)){field.setError("Choose an unused name, up to 48 characters");return;}
            try{next.accept(n);d.dismiss();render();}catch(Exception e){error(e);}});
    }
    @Override void render(){surface("Display profiles");body("Save your confirmed display and strip arrangement. Switching a profile opens the boundary editor for a timed preview. You can reuse the current physical defects or use the saved ones.");
        button("Save current configuration",()->name("Profile name","",n->profiles(this).edit().putString("p."+n,ProfileCodec.encode(this,Settings.conf(this)).toString()).apply()));
        button("Import JSON",()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),42));
        String pref=profiles(this).getString("default","");
        TreeSet<String> names=new TreeSet<>(profiles(this).getAll().keySet());
        if(!pref.isEmpty()&&names.remove("p."+pref))button(pref+"   ·   Default",()->manage(pref));
        for(String key:names)if(key.startsWith("p.")){String n=key.substring(2);button(n,()->manage(n));}
    }
    void manage(String n){
        String data=profiles(this).getString("p."+n,"");
        String[] items={"Open saved settings","Use with current physical defects","Update from current settings","Rename","Duplicate","Set as default","Export JSON","Delete"};
        new AlertDialog.Builder(this).setTitle(n).setItems(items,(d,i)->{try{
            SharedPreferences prefs=profiles(this);
            if(i<2){
                Conf current=Settings.conf(this);ArrayList<Layout.Defect> original=new ArrayList<>(current.layout.defects);
                ProfileCodec.apply(data,current);
                if(i==1){current.layout.defects.clear();current.layout.defects.addAll(original);}
                android.view.Display.Mode m=getDisplay().getMode();current.layout.resolve(m.getPhysicalWidth(),m.getPhysicalHeight());
                current.save(BoundaryActivity.draftDir(this));
                startActivity(new Intent(this,BoundaryActivity.class).putExtra("profile",n));
            }else if(i==2){new AlertDialog.Builder(this).setMessage("Replace this profile with current settings?").setNegativeButton("Cancel",null).setPositiveButton("Replace",(a,b)->{try{prefs.edit().putString("p."+n,ProfileCodec.encode(this,Settings.conf(this)).toString()).apply();}catch(Exception e){error(e);}}).show();}
            else if(i==3||i==4){name(items[i],i==3?n:n+" copy",nn->{SharedPreferences.Editor ed=prefs.edit().putString("p."+nn,data);if(i==3){ed.remove("p."+n);for(String k:new String[]{"selected","default"})if(n.equals(prefs.getString(k,"")))ed.putString(k,nn);}ed.apply();});}
            else if(i==5){prefs.edit().putString("default",n).apply();render();}
            else if(i==6){selected=n;startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").putExtra(Intent.EXTRA_TITLE,"display-profile.json"),41);}
            else new AlertDialog.Builder(this).setMessage("Delete "+n+"?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(a,b)->{SharedPreferences.Editor ed=prefs.edit().remove("p."+n);for(String k:new String[]{"selected","default"})if(n.equals(prefs.getString(k,"")))ed.remove(k);ed.apply();render();}).show();
        }catch(Exception e){error(e);}}).show();
    }
    static void confirmed(Context c,String name){
        if(name==null)return;
        String data=profiles(c).getString("p."+name,null);if(data==null)return;
        try{ProfileCodec.restoreStrip(c,data);profiles(c).edit().putString("selected",name).apply();PanelService.command(Proto.RELOAD);}catch(Exception ignored){}
    }
    @Override public void onSaveInstanceState(android.os.Bundle b){super.onSaveInstanceState(b);b.putString("export",selected);}
    @Override public void onCreate(android.os.Bundle b){super.onCreate(b);if(b!=null)selected=b.getString("export");}
    @Override protected void onActivityResult(int req,int res,Intent result){super.onActivityResult(req,res,result);if(res!=RESULT_OK||result==null||result.getData()==null)return;
        try{if(req==41){String data=profiles(this).getString("p."+selected,null);if(data==null)throw new IOException("Profile missing");try(OutputStream out=getContentResolver().openOutputStream(result.getData(),"wt")){out.write(data.getBytes(StandardCharsets.UTF_8));}}
            else if(req==42){String data;try(InputStream in=getContentResolver().openInputStream(result.getData())){data=ProfileCodec.read(in);}
                Conf test=new Conf();ProfileCodec.apply(data,test);android.view.Display.Mode m=getDisplay().getMode();test.layout.resolve(m.getPhysicalWidth(),m.getPhysicalHeight());
                name("Save imported profile","Imported",n->profiles(this).edit().putString("p."+n,data).apply());}
        }catch(Exception e){error(e);}
    }
}
