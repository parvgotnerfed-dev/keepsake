package com.keepsake.journal.offline;

import android.app.job.*;
import android.content.*;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import org.json.*;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.LocalDate;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** A device-local schedule. Nothing here belongs to the synced journal preferences. */
public final class LocalBackups extends JobService {
    static final int JOB=2187;
    private static final String KEY="KeepSake.local.backup.v1";
    private static final int ACCESS=Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("scheduled_backup",0);}
    private static JobScheduler jobs(Context c){return c.getSystemService(JobScheduler.class);}
    private static boolean schedule(Context c,int days){
        JobInfo info=new JobInfo.Builder(JOB,new ComponentName(c,LocalBackups.class))
            .setPeriodic(days*86400000L).setPersisted(true).setRequiresStorageNotLow(true).build();
        return jobs(c).schedule(info)==JobScheduler.RESULT_SUCCESS;
    }
    static JSONObject state(Context c)throws JSONException{
        SharedPreferences p=prefs(c);
        return new JSONObject().put("on",p.contains("tree")).put("days",p.getInt("days",7))
            .put("folder",p.getString("name","")).put("last",p.getLong("last",0))
            .put("error",p.getBoolean("error",false));
    }
    static void checkSchedule(Context c){
        SharedPreferences p=prefs(c);
        if(!p.contains("tree"))return;
        try{if(jobs(c).getPendingJob(JOB)==null&&!schedule(c,p.getInt("days",7)))
            p.edit().putBoolean("error",true).apply();}
        catch(RuntimeException ignored){p.edit().putBoolean("error",true).apply();}
    }
    static Intent picker(){
        return new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(Intent.EXTRA_LOCAL_ONLY,true)
            .addFlags(ACCESS|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
    }
    private static KeyStore store()throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);return ks;
    }
    private static byte[] wrap(char[] pass)throws Exception{
        KeyStore ks=store();
        if(!ks.containsAlias(KEY)){
            KeyGenerator generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            generator.generateKey();
        }
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,ks.getKey(KEY,null));
        ByteBuffer plain=StandardCharsets.UTF_8.encode(CharBuffer.wrap(pass));
        try{
            byte[] iv=cipher.getIV(),sealed=cipher.doFinal(plain.array(),plain.arrayOffset(),plain.remaining());
            return ByteBuffer.allocate(iv.length+sealed.length).put(iv).put(sealed).array();
        }finally{Arrays.fill(plain.array(),(byte)0);}
    }
    private static char[] unwrap(String saved)throws Exception{
        byte[] bytes=Journal.bytes(saved);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,store().getKey(KEY,null),new GCMParameterSpec(128,bytes,0,12));
        byte[] plain=cipher.doFinal(bytes,12,bytes.length-12);
        try{
            CharBuffer decoded=StandardCharsets.UTF_8.decode(ByteBuffer.wrap(plain));
            char[] pass=new char[decoded.remaining()];decoded.get(pass);Arrays.fill(decoded.array(),'\0');return pass;
        }finally{Arrays.fill(plain,(byte)0);}
    }
    private static void release(Context c,String folder){
        if(folder!=null)try{c.getContentResolver().releasePersistableUriPermission(Uri.parse(folder),ACCESS);}
        catch(RuntimeException ignored){}
    }
    static void disable(Context c)throws Exception{
        SharedPreferences p=prefs(c);
        String old=p.getString("tree",null);
        if(!p.edit().clear().commit())throw new IOException("Could not turn off backups.");
        jobs(c).cancel(JOB);release(c,old);
        store().deleteEntry(KEY);
    }
    static void configure(Context c,Uri tree,int days,char[] pass)throws Exception{
        SharedPreferences p=prefs(c);
        String old=p.getString("tree",null);
        boolean saved=false;
        try{
            if((days!=1&&days!=7)||pass.length<12||!DocumentsContract.isTreeUri(tree))
                throw new IOException("Choose a local folder and a passphrase of at least 12 characters.");
            c.getContentResolver().takePersistableUriPermission(tree,ACCESS);
            String name=DocumentsContract.getTreeDocumentId(tree);
            name=name.substring(Math.max(name.lastIndexOf('/'),name.lastIndexOf(':'))+1);
            String wrapped=Journal.b64(wrap(pass));
            if(!schedule(c,days))throw new IOException("Android could not schedule backups.");
            if(!p.edit().clear().putString("tree",tree.toString()).putString("name",name)
                    .putInt("days",days).putString("wrapped",wrapped).commit())
                throw new IOException("Could not save backup settings.");
            saved=true;
            if(!tree.toString().equals(old))release(c,old);
        }finally{
            Arrays.fill(pass,'\0');
            if(!saved&&!tree.toString().equals(old))release(c,tree.toString());
        }
        write(c,null);
    }
    static String digest(InputStream source)throws Exception{
        if(source==null)throw new IOException("Backup unavailable.");
        try(InputStream in=source){
            MessageDigest d=MessageDigest.getInstance("SHA-256");
            byte[] buffer=new byte[65536];int n;
            while((n=in.read(buffer))!=-1)d.update(buffer,0,n);
            return Journal.b64(d.digest());
        }
    }
    // Only prune a file we created in this schedule, if its bytes are still unchanged.
    static void remember(ContentResolver resolver,SharedPreferences p,Uri file,String digest)throws Exception{
        JSONArray history=new JSONArray(p.getString("history","[]"));
        history.put(new JSONObject().put("uri",file.toString()).put("digest",digest));
        JSONObject oldest=history.length()>3?(JSONObject)history.remove(0):null;
        if(!p.edit().putLong("last",System.currentTimeMillis()).putBoolean("error",false)
                .putString("history",history.toString()).commit())throw new IOException("Could not save backup status.");
        if(oldest!=null)try{
            Uri old=Uri.parse(oldest.getString("uri"));
            if(!file.equals(old)&&oldest.getString("digest").equals(digest(resolver.openInputStream(old))))
                DocumentsContract.deleteDocument(resolver,old);
        }catch(Exception ignored){/* Keep unavailable or altered files. */}
    }
    static void write(Context c,LocalBackups job)throws Exception{
        SharedPreferences p=prefs(c);
        if(!p.contains("tree"))throw new IOException("Set up automatic backups first.");
        ContentResolver resolver=c.getContentResolver();
        File work=new File(c.getCacheDir(),"auto-backup");
        Uri output=null;
        try{
            Journal.remove(work);
            if(!work.mkdirs())throw new IOException("Backup storage unavailable.");
            File encrypted=new File(work,"snapshot.kps");
            try(Journal journal=new Journal(c,false)){
                char[] pass=unwrap(p.getString("wrapped",""));
                try{new Archive(journal,work).backup(encrypted,pass);}
                finally{Arrays.fill(pass,'\0');}
            }
            if(job!=null&&job.active==null)throw new InterruptedIOException();
            Uri tree=Uri.parse(p.getString("tree",""));
            Uri parent=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
            String name="KeepSake-"+LocalDate.now()+"-"+Journal.uuid().substring(0,8)+".kps";
            output=DocumentsContract.createDocument(resolver,parent,"application/octet-stream",name);
            if(output==null)throw new IOException("Choose a writable folder.");
            try(InputStream in=new FileInputStream(encrypted);OutputStream out=resolver.openOutputStream(output,"w")){
                if(out==null)throw new IOException("Folder unavailable.");
                Archive.copy(in,out);
            }
            String hash=digest(new FileInputStream(encrypted));
            if(!hash.equals(digest(resolver.openInputStream(output))))throw new IOException("The copy was incomplete.");
            remember(resolver,p,output,hash);output=null;
        }catch(Exception ex){
            p.edit().putBoolean("error",true).apply();
            throw new IOException("Backup failed. Check free space and folder access, then retry.");
        }finally{
            if(output!=null)try{DocumentsContract.deleteDocument(resolver,output);}catch(Exception ignored){}
            Journal.remove(work);
        }
    }
    private volatile JobParameters active;
    @Override public boolean onStartJob(JobParameters params){
        active=params;
        SyncManager.local.execute(()->{
            boolean retry=false;
            try{
                SharedPreferences p=prefs(this);
                long elapsed=System.currentTimeMillis()-p.getLong("last",0);
                if(active==params&&p.contains("tree")&&(elapsed<0||elapsed>3600000L||p.getBoolean("error",false)))write(this,this);
            }catch(Exception ex){retry=true;}
            boolean failed=retry;
            new android.os.Handler(getMainLooper()).post(()->{if(active==params){active=null;jobFinished(params,failed);}});
        });
        return true;
    }
    @Override public boolean onStopJob(JobParameters params){active=null;return true;}
}
