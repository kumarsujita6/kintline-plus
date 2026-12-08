// SPDX-License-Identifier: Apache-2.0
package com.kumarsujita6.kintlineplus.app;
import android.content.Intent;
import android.net.Uri;
import org.json.*;
import java.net.*;
import java.io.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;
public final class UpdatesActivity extends GuideActivity {
    static final String REPO="https://github.com/kumarsujita6/kintline-plus";
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    boolean requested;
    static String assetUrl(String tag,String file){
        if(!tag.matches("v[0-9]+\\.[0-9]+\\.[0-9]+(?:-beta[0-9.]*)?") ||
            !file.equals("Kintline-Plus-"+tag+".apk"))throw new IllegalArgumentException("Unexpected release metadata");
        return REPO+"/releases/download/"+tag+"/"+file;
    }
    @Override void render(){surface("Project updates");try{body("Installed  "+getPackageManager().getPackageInfo(getPackageName(),0).versionName);}catch(Exception ignored){}
        body("Check the public GitHub release feed on demand. GitHub receives a network request. Your display settings stay on this phone.");
        button("Check for releases",()->{if(!requested){requested=true;body("Checking GitHub…");worker.execute(this::fetch);}});
    }
    void fetch(){HttpsURLConnection conn=null;try{
        conn=(HttpsURLConnection)new URL("https://api.github.com/repos/kumarsujita6/kintline-plus/releases?per_page=10").openConnection();
        conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(8000);conn.setReadTimeout(8000);conn.setRequestProperty("Accept","application/vnd.github+json");
        if(conn.getResponseCode()!=200)throw new IOException("GitHub returned "+conn.getResponseCode());
        JSONArray list;try(InputStream in=conn.getInputStream()){list=new JSONArray(ProfileCodec.read(in));}
        for(int i=0;i<list.length();i++){
            JSONObject r=list.getJSONObject(i);if(r.optBoolean("draft"))continue;
            String tag=r.getString("tag_name"),date=r.getString("published_at"),notes=r.optString("body","");
            JSONArray files=r.getJSONArray("assets");for(int n=0;n<files.length();n++){
                JSONObject a=files.getJSONObject(n);String name=a.getString("name");if(!name.equals("Kintline-Plus-"+tag+".apk"))continue;
                String link=assetUrl(tag,name),hash=a.optString("digest","");
                if(!link.equals(a.getString("browser_download_url"))||!hash.matches("sha256:[0-9a-f]{64}"))continue;
                runOnUiThread(()->{if(isDestroyed())return;surface("Latest published release");body(tag+"  ·  "+date);body(notes);body(hash);
                    button("Open APK download",()->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(link))));});return;
            }
        }throw new IOException("No verified release metadata found");
    }catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;requested=false;body("Could not check releases. Try again when online.");});}
    finally{if(conn!=null)conn.disconnect();}}
    @Override public void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
