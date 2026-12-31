package com.keepsake.journal.offline;

import android.content.*;
import android.security.keystore.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.concurrent.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;

/** Tokens stay native. Serial disk queue for all SQLite work, separate queue for HTTPS. */
final class AiSync {
    private static final ScheduledExecutorService net=Executors.newSingleThreadScheduledExecutor();
    private static ScheduledFuture<?> queued;
    private static long epoch;
    private static HttpURLConnection current;
    private static final String ALIAS="keepsake.mcp.session";
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("ai_session",0);}
    static String serverUrl(){return configured()?BuildConfig.MCP_ORIGIN+"/mcp":"";}
    static void guideShown(Context c){prefs(c).edit().putBoolean("guideShown",true).apply();}
    private static boolean configured(){return !BuildConfig.MCP_ORIGIN.isEmpty()&&!BuildConfig.GOOGLE_WEB_ID.isEmpty();}
    private static boolean active(Context c){
        return configured()&&prefs(c).contains("session")&&BuildConfig.MCP_ORIGIN.equals(prefs(c).getString("origin",""));
    }
    static JSONObject state(Context c)throws Exception{
        SharedPreferences p=prefs(c);
        return new JSONObject().put("configured",configured()).put("enabled",active(c))
                .put("serverUrl",serverUrl()).put("guideShown",p.getBoolean("guideShown",false))
                .put("linked",p.contains("owner")).put("email",p.getString("email",""))
                .put("last",p.getLong("last",0)).put("status",p.getString("status","off"));
    }
    private static SecretKey key()throws Exception{
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        if(store.containsAlias(ALIAS))return (SecretKey)store.getKey(ALIAS,null);
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }
    private static String seal(String token)throws Exception{
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key());
        return Journal.b64(cipher.getIV())+":"+Journal.b64(cipher.doFinal(token.getBytes(StandardCharsets.UTF_8)));
    }
    private static String unseal(String value)throws Exception{
        String[] parts=value.split(":");
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Journal.bytes(parts[0])));
        return new String(cipher.doFinal(Journal.bytes(parts[1])),StandardCharsets.UTF_8);
    }
    static synchronized void off(Context c){
        epoch++;
        if(queued!=null)queued.cancel(false);
        if(current!=null)current.disconnect();
        prefs(c).edit().remove("session").remove("guideShown").putString("status","off").commit();
    }
    static synchronized void disconnect(MainActivity a,int id){
        String saved=active(a)?prefs(a).getString("session",""):"";
        off(a);
        net.execute(()->{
            try{
                if(!saved.isEmpty())post("disconnect",new JSONObject(),unseal(saved),-1);
                a.reply(id,state(a),"");
            }catch(Exception e){
                prefs(a).edit().putString("status","local").apply();
                a.reply(id,null,"Off locally. Server access may remain. Reconnect and disconnect online to revoke it.");
            }
        });
    }
    private static class Rejected extends IOException { final int status; Rejected(int s){status=s;} }
    private static JSONObject post(String action,JSONObject data,String token,long ticket)throws Exception{
        if(!configured())throw new IOException();
        HttpURLConnection conn=(HttpURLConnection)new URL(BuildConfig.MCP_ORIGIN+"/phone/"+action).openConnection();
        conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(12000);conn.setReadTimeout(20000);
        conn.setRequestMethod("POST");conn.setDoOutput(true);conn.setUseCaches(false);
        conn.setRequestProperty("Content-Type","application/json");
        conn.setRequestProperty("X-KeepSake-Format","3");
        if(token!=null)conn.setRequestProperty("Authorization","Bearer "+token);
        byte[] body=data.toString().getBytes(StandardCharsets.UTF_8);conn.setFixedLengthStreamingMode(body.length);
        if(ticket>=0)synchronized(AiSync.class){if(ticket!=epoch)throw new IOException();current=conn;}
        try{
            try(OutputStream out=conn.getOutputStream()){out.write(body);}
            int code=conn.getResponseCode();
            if(code!=200)throw new Rejected(code);
            try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[8192];int n;
                while((n=in.read(b))!=-1){if(out.size()+n>1024*1024)throw new IOException();out.write(b,0,n);}
                return new JSONObject(out.toString("UTF-8"));
            }
        }finally{
            synchronized(AiSync.class){if(conn==current)current=null;}
            conn.disconnect();
        }
    }
    static void prompt(MainActivity a,boolean erase){
        if(!configured()){a.cancel("This build needs a Worker address and Google client ID.");return;}
        if(erase&&(!prefs(a).contains("owner")||!a.request.optBoolean("confirmed"))){a.cancel("Confirm server deletion first.");return;}
        if(erase)off(a);
        net.execute(()->{
            try{
                String nonce=post("challenge",new JSONObject().put("action",erase?"erase":"login"),null,-1).getString("nonce");
                a.runOnUiThread(()->{
                    if(a.destroyed||a.pending==0)return;
                    if(a.gated){a.cancel("Unlock first.");return;}
                    a.aiNonce=nonce;a.aiErase=erase;
                    a.googleAccount(false,false);
                });
            }catch(Exception ex){a.runOnUiThread(()->a.cancel("Could not reach your AI server. Try again online."));}
        });
    }
    static void finish(MainActivity a,String idToken,String email){
        String nonce=a.aiNonce;boolean erase=a.aiErase;int id=a.pending;
        a.aiNonce=null;
        net.execute(()->{
            try{
                SharedPreferences p=prefs(a);
                JSONObject req=new JSONObject().put("nonce",nonce).put("token",idToken).put("owner",p.getString("owner",""));
                if(erase)req.put("confirm","ERASE_SERVER_ONLY");
                JSONObject result=post(erase?"erase":"login",req,null,-1);
                if(erase){
                    if(!result.getBoolean("erased"))throw new IOException();
                    SyncManager.local.submit(()->{
                        try(Journal j=new Journal(a,false)){AiStore.reset(j.db);}return true;
                    }).get();
                    p.edit().remove("last").putString("status","erased").commit();
                }else{
                    String owner=result.getString("owner");
                    if(!owner.equals(p.getString("owner",owner)))throw new Rejected(403);
                    String sealed=seal(result.getString("token"));
                    String generation=result.getString("generation");
                    if(!generation.equals(p.getString("generation",generation))){
                        // Another phone erased the server. Old revisions no longer refer to this dataset.
                        SyncManager.local.submit(()->{
                            try(Journal j=new Journal(a,false)){AiStore.reset(j.db);}return true;
                        }).get();
                    }
                    synchronized(AiSync.class){
                        epoch++;
                        p.edit().putString("generation",generation).putString("owner",owner).putString("origin",BuildConfig.MCP_ORIGIN)
                            .putString("session",sealed).putString("email",email).putString("status","pending").commit();
                        request(a,false);
                    }
                }
                JSONObject info=state(a);
                a.runOnUiThread(()->{a.pending=0;a.request=null;a.reply(id,info,"");});
            }catch(Exception ex){
                String message=ex instanceof Rejected&&((Rejected)ex).status==403?"Choose the original Google account.":
                    erase?"Server deletion could not be verified. Sync is off.":"AI sign-in failed. Check Google and Worker setup.";
                a.runOnUiThread(()->a.cancel(message));
            }
        });
    }
    static synchronized void poll(Context c,long now){
        long last=prefs(c).getLong("last",0);
        if((queued==null||queued.isDone())&&(now<last||now-last>=30000))request(c,false);
    }
    static synchronized void request(Context c,boolean edited){
        if(!active(c))return;
        Context app=c.getApplicationContext();
        long ticket=epoch;
        if(edited)prefs(app).edit().putString("status","pending").apply();
        if(queued!=null&&!queued.isDone())queued.cancel(false);
        queued=net.schedule(()->run(app,ticket),edited?750:0,TimeUnit.MILLISECONDS);
    }
    private static synchronized void check(Context c,long ticket)throws IOException{
        if(epoch!=ticket||!active(c))throw new IOException();
    }
    private static synchronized void status(Context c,long ticket,String value,boolean changed){
        if(epoch!=ticket)return;
        SharedPreferences.Editor editor=prefs(c).edit().putString("status",value);
        if(value.equals("ok"))editor.putLong("last",System.currentTimeMillis());
        if(value.equals("expired"))editor.remove("session");
        editor.apply();
        SyncManager.notifyUI(changed);
        if(changed){Widgets.refresh(c);SyncManager.driveEdited(c);}
    }
    private static void run(Context c,long ticket){
        boolean changed=false;
        try{
            check(c,ticket);
            status(c,ticket,"running",false);
            String token;
            try{token=unseal(prefs(c).getString("session",""));}
            catch(Exception ex){status(c,ticket,"expired",false);return;}
            for(int page=0;page<100;page++){
                JSONObject sent=SyncManager.local.submit(()->{
                    check(c,ticket);
                    try(Journal j=new Journal(c,false)){return new AiStore(j).batch();}
                }).get();
                JSONObject result=post("sync",sent,token,ticket);
                changed|=SyncManager.local.submit(()->{
                    check(c,ticket);
                    if(SyncManager.busy())throw new IOException();
                    try(Journal j=new Journal(c,false)){return new AiStore(j).merge(sent,result);}
                }).get();
                if(result.isNull("next")&&sent.getJSONArray("changes").length()<50){
                    status(c,ticket,"ok",changed);return;
                }
            }
            status(c,ticket,"pending",changed);
        }catch(Rejected e){status(c,ticket,e.status==401?"expired":"rejected",changed);}
        catch(Exception e){status(c,ticket,"pending",changed);}
    }
}
