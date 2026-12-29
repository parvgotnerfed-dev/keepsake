package com.keepsake.journal.offline;

import android.content.Intent;
import android.content.pm.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;

// Only explicit settings actions reach this class. Never accept a URL or a file from the WebView.
final class Updates {
    private static final String REPO="parvgotnerfed-dev/keepsake";
    private static final String PREFIX="https://github.com/"+REPO+"/releases/download/";
    private static final AtomicBoolean busy=new AtomicBoolean();
    private final MainActivity app;
    private volatile JSONObject offer;
    private volatile File verified;
    Updates(MainActivity app){this.app=app;}

    void run(int id,String op,String tag){
        if(app.away||app.gated||app.destroyed){app.reply(id,null,"Open KeepSake first.");return;}
        if("installPermission".equals(op)){
            app.runOnUiThread(()->{
                if(app.gated||app.away||app.destroyed)return;
                try{
                    app.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+app.getPackageName())));
                    app.reply(id,true,null);
                }catch(Exception e){app.reply(id,null,"Open Android settings and allow installs from KeepSake.");}
            });
            return;
        }
        if(!busy.compareAndSet(false,true)){app.reply(id,null,"An update check is in progress.");return;}
        new Thread(()->{
            try{
                if(op.equals("updates")){
                    offer=null;
                    JSONObject release=latest();
                    String latest=release.getString("tag_name");
                    if(!latest.matches("v[0-9]{1,8}([.][0-9]{1,8}){0,3}"))throw new IOException();
                    offer=release;
                    app.reply(id,new JSONObject().put("installed",BuildConfig.VERSION_NAME).put("latest",latest),null);
                }else if(op.equals("downloadUpdate")){
                    verified=null;
                    verified=download(tag);
                    app.reply(id,permission(),null);
                }else if(op.equals("installUpdate")){
                    File file=verified;
                    if(file==null||!file.isFile())throw new IOException();
                    JSONObject result=permission();
                    if(!result.getBoolean("allowed"))app.reply(id,result,null);
                    else app.runOnUiThread(()->{
                        if(app.gated||app.away||app.destroyed){app.reply(id,null,"Return to KeepSake and try again.");return;}
                        try{
                            Uri uri=FileProvider.getUriForFile(app,app.getPackageName()+".files",file);
                            app.startActivity(new Intent(Intent.ACTION_VIEW)
                                .setDataAndType(uri,"application/vnd.android.package-archive")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                            app.reply(id,result,null);
                        }catch(Exception e){app.reply(id,null,"Android could not open the installer.");}
                    });
                }
            }catch(Exception e){app.reply(id,null,"Update unavailable. Check for updates again.");}
            finally{busy.set(false);}
        },"KeepSake-updates").start();
    }

    private JSONObject permission()throws JSONException{
        return new JSONObject().put("allowed",app.getPackageManager().canRequestPackageInstalls());
    }
    private static HttpURLConnection open(URL target)throws IOException{
        for(int i=0;i<5;i++){
            String host=target.getHost();
            if(!target.getProtocol().equals("https")||target.getUserInfo()!=null||
                (target.getPort()!=-1&&target.getPort()!=443)||
                !(host.equals("api.github.com")||host.equals("github.com")||
                  host.equals("release-assets.githubusercontent.com")||host.equals("objects.githubusercontent.com")))throw new IOException();
            HttpURLConnection c=(HttpURLConnection)target.openConnection();
            c.setRequestProperty("User-Agent","KeepSake-Android");
            c.setRequestProperty("Accept-Encoding","identity");
            c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setUseCaches(false);
            c.setInstanceFollowRedirects(false);
            boolean ok=false;
            try{
                int code=c.getResponseCode();
                if(code==200){ok=true;return c;}
                if(code<300||code>399||c.getHeaderField("Location")==null)throw new IOException();
                target=new URL(target,c.getHeaderField("Location"));
            }finally{if(!ok)c.disconnect();}
        }
        throw new IOException();
    }
    private static JSONObject latest()throws Exception{
        HttpURLConnection c=open(new URL("https://api.github.com/repos/"+REPO+"/releases/latest"));
        try(InputStream in=c.getInputStream()){
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            byte[] buf=new byte[8192];
            for(int n;(n=in.read(buf))!=-1;){
                if(out.size()+n>524288)throw new IOException();
                out.write(buf,0,n);
            }
            return new JSONObject(out.toString("UTF-8"));
        }finally{c.disconnect();}
    }
    private File download(String tag)throws Exception{
        JSONObject release=offer;
        if(release==null||!tag.equals(release.getString("tag_name")))throw new IOException();
        JSONArray assets=release.getJSONArray("assets");
        JSONObject apk=null;
        for(int j=0;j<assets.length();j++){
            JSONObject asset=assets.getJSONObject(j);
            if(asset.getString("name").endsWith(".apk")){
                if(apk!=null)throw new IOException();
                apk=asset;
            }
        }
        if(apk==null)throw new IOException();
        String name=apk.getString("name"),url=apk.getString("browser_download_url");
        long size=apk.getLong("size");
        if(!name.matches("[a-zA-Z0-9._-]+[.]apk")||!url.equals(PREFIX+tag+"/"+name)||size<=0||size>100L*1024*1024)throw new IOException();
        File dir=new File(app.getCacheDir(),"updates");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
        File dest=new File(dir,"keep.apk");
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        HttpURLConnection c=open(new URL(url));
        boolean valid=false;
        try{
            long count=0;int last=-1;
            try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(dest)){
                byte[] buf=new byte[65536];
                for(int n;(n=in.read(buf))!=-1;){
                    count+=n;
                    if(count>size||app.destroyed)throw new IOException();
                    digest.update(buf,0,n);out.write(buf,0,n);
                    int percent=(int)(100*count/size);
                    if(percent!=last){last=percent;app.js("window.updateProgress && updateProgress("+percent+")");}
                }
            }
            StringBuilder hash=new StringBuilder("sha256:");
            for(byte b:digest.digest())hash.append(String.format(Locale.ROOT,"%02x",b&255));
            if(count!=size||!hash.toString().equals(apk.getString("digest")))throw new IOException();
            verifyPackage(dest,tag);
            valid=true;return dest;
        }finally{c.disconnect();if(!valid)dest.delete();}
    }
    @SuppressWarnings("deprecation")
    private void verifyPackage(File file,String tag)throws Exception{
        PackageManager pm=app.getPackageManager();
        int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo current=pm.getPackageInfo(app.getPackageName(),flags);
        PackageInfo candidate=pm.getPackageArchiveInfo(file.getAbsolutePath(),flags);
        if(candidate==null||!current.packageName.equals(candidate.packageName)||!tag.equals("v"+candidate.versionName))throw new IOException();
        Signature[] oldSigners,newSigners;
        if(Build.VERSION.SDK_INT>=28){
            if(candidate.getLongVersionCode()<=current.getLongVersionCode())throw new IOException();
            oldSigners=current.signingInfo.getApkContentsSigners();
            newSigners=candidate.signingInfo.getApkContentsSigners();
        }else{
            if(candidate.versionCode<=current.versionCode)throw new IOException();
            oldSigners=current.signatures;newSigners=candidate.signatures;
        }
        if(oldSigners==null||oldSigners.length==0||!Arrays.equals(oldSigners,newSigners))throw new IOException();
    }
}
