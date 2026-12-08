// SPDX-License-Identifier: Apache-2.0
package com.kumarsujita6.kintlineplus.app;

import com.kumarsujita6.kintlineplus.shared.*;
import org.json.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Portable settings are an allowlist. Paths, pairing, engine ports and executable actions have no representation. */
final class ProfileCodec {
    static final int MAX_BYTES=65536;
    static String read(InputStream in) throws IOException {
        if(in==null)throw new IOException("Document unavailable");
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buf=new byte[2048];int n;
        while((n=in.read(buf))!=-1){if(out.size()+n>MAX_BYTES)throw new IOException("Profile exceeds 64 KiB");out.write(buf,0,n);}
        return out.toString("UTF-8");
    }
    static JSONObject encode(Conf c,List<String> blocks) throws JSONException {
        JSONObject j=new JSONObject(),data=new JSONObject();
        Properties p=new Properties();c.layout.store(p);
        for(String key:new TreeSet<>(p.stringPropertyNames()))data.put(key,p.getProperty(key));
        j.put("format",1).put("geometry",data).put("edge",c.edge).put("keyboard",c.keyboard)
            .put("compensate",c.deadZone).put("accent",c.accent).put("aod",c.aod)
            .put("widgets",new JSONArray(blocks));return j;
    }
    static JSONObject encode(android.content.Context ctx, Conf c) throws JSONException {
        return encode(c,Settings.blocks(ctx)).put("buttons",new JSONArray(Settings.buttons(ctx)))
                .put("tiles",new JSONArray(Settings.tiles(ctx))).put("apps",new JSONArray(Settings.apps(ctx)));
    }
    static List<String> items(JSONObject j,String key,String[] valid,int max) throws JSONException {
        JSONArray a=j.getJSONArray(key); if(a.length()>max)throw new IllegalArgumentException("Too many "+key);
        List<String> values=new ArrayList<>();
        for(int i=0;i<a.length();i++){
            String item=a.getString(i);
            if(valid==null){if(item.isEmpty() || !Layout.checkedApps(item).equals(item) || item.contains(","))throw new IllegalArgumentException("Invalid package");}
            else if(!Arrays.asList(valid).contains(item))throw new IllegalArgumentException("Invalid "+key);
            values.add(item);
        }
        return values;
    }
    static void restoreStrip(android.content.Context ctx,String text) throws JSONException {
        Settings.setBlocks(ctx,apply(text,new Conf()));
        JSONObject o=new JSONObject(text);
        if(o.has("buttons")) Settings.setButtons(ctx,items(o,"buttons",Settings.ALL_BUTTONS,24));
        if(o.has("tiles")) Settings.setTiles(ctx,items(o,"tiles",Settings.ALL_TILES,24));
        if(o.has("apps")) Settings.setApps(ctx,items(o,"apps",null,Settings.MAX_APPS));
    }
    static List<String> apply(String text,Conf dst) throws JSONException {
        if(text.getBytes(StandardCharsets.UTF_8).length>MAX_BYTES)throw new IllegalArgumentException("Oversized profile");
        JSONObject j=new JSONObject(text);
        Set<String> allowed=new HashSet<>(Arrays.asList("format","geometry","edge","keyboard","compensate","accent","aod","widgets","buttons","tiles","apps"));
        for(Iterator<String> i=j.keys();i.hasNext();)if(!allowed.contains(i.next()))throw new IllegalArgumentException("Unknown profile field");
        if(!(j.get("format") instanceof Integer) || j.getInt("format")!=1)throw new IllegalArgumentException("Unsupported profile");
        JSONObject data=j.getJSONObject("geometry");Properties p=new Properties();
        for(Iterator<String> i=data.keys();i.hasNext();){
            String k=i.next();
            if(!k.matches("layoutVersion|layout|fullApps|fullLandscape|touchCalibration|rollback|margin\\.[0-3]|defects|defect\\.([0-9]|[12][0-9]|3[01])|mask\\.([0-9]|[12][0-9]|3[01])"))
                throw new IllegalArgumentException("Unknown geometry field");
            if(!(data.get(k) instanceof String))throw new IllegalArgumentException("Invalid geometry field");
            p.setProperty(k,data.getString(k));
        }
        if(!"1".equals(p.getProperty("layoutVersion")))throw new IllegalArgumentException("Unsupported geometry");
        Layout l=new Layout();l.read(p);
        Properties normal=new Properties(); l.store(normal);
        for(String key:p.stringPropertyNames())if(!p.getProperty(key).equals(normal.getProperty(key)))throw new IllegalArgumentException("Unexpected geometry entry");
        if(j.has("buttons"))items(j,"buttons",Settings.ALL_BUTTONS,24);
        if(j.has("tiles"))items(j,"tiles",Settings.ALL_TILES,24);
        if(j.has("apps"))items(j,"apps",null,Settings.MAX_APPS);
        String edge=j.getString("edge"),keyboard=j.getString("keyboard");
        if(Layout.edge(edge)<0||!(Conf.KEYBOARD_FULL.equals(keyboard)||Conf.KEYBOARD_COMPACT.equals(keyboard)))throw new IllegalArgumentException("Invalid mode");
        JSONArray w=j.getJSONArray("widgets");if(w.length()>24)throw new IllegalArgumentException("Too many widgets");
        List<String> widgets=new ArrayList<>();
        for(int i=0;i<w.length();i++){String name=w.getString(i);if(!Arrays.asList(Settings.ALL_BLOCKS).contains(name))throw new IllegalArgumentException("Unknown widget");widgets.add(name);}
        if(!(j.get("compensate") instanceof Boolean) || !(j.get("aod") instanceof Boolean) || !(j.get("accent") instanceof Integer))
            throw new IllegalArgumentException("Invalid switch or accent");
        boolean compensate=j.getBoolean("compensate"), aod=j.getBoolean("aod");int accent=j.getInt("accent");
        dst.layout=l;dst.edge=edge;dst.keyboard=keyboard;dst.deadZone=compensate;dst.aod=aod;dst.accent=accent|0xff000000;
        dst.strip=dst.ref=dst.band=0;
        for(Layout.Defect d:l.defects)if(d.edge==Layout.edge(edge)){
            dst.ref=d.ref;dst.band=d.last-d.first+1;dst.strip=d.edge%2==0?d.last+1:d.ref-d.first;break;}
        return widgets;
    }
}
