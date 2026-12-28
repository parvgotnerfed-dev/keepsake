package com.keepsake.journal.offline;

import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;
import androidx.core.content.FileProvider;
import org.json.JSONObject;
import java.io.*;
import java.util.Locale;

final class Media {
    final Journal j;
    final Context ctx;
    final File temp,view;
    MediaPlayer player;
    MediaRecorder recorder;
    File recording,decoded;
    String current="";
    Media(Context c,Journal journal){
        ctx=c;j=journal;temp=new File(ctx.getCacheDir(),"session");
        Journal.remove(temp);view=new File(temp,"view");view.mkdirs();
    }
    File tmp(String suffix)throws IOException{return File.createTempFile("ks-",suffix,temp);}
    void thumbnail(File src,File dest,boolean wallpaper)throws Exception {
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inJustDecodeBounds=true;BitmapFactory.decodeFile(src.getPath(),opts);
        if(opts.outWidth<=0||opts.outHeight<=0)throw new IOException("Unsupported image.");
        int limit=wallpaper?1440:720;opts.inSampleSize=1;
        while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>limit)opts.inSampleSize*=2;
        opts.inJustDecodeBounds=false;opts.inPreferredConfig=Bitmap.Config.RGB_565;
        Bitmap image=BitmapFactory.decodeFile(src.getPath(),opts);
        if(image==null)throw new IOException("Couldn’t read photo.");
        int o=1;
        try{o=new ExifInterface(src.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);}
        catch(IOException ignored){}
        if(o==6||o==3||o==8){
            Matrix mat=new Matrix();mat.postRotate(o==6?90:o==8?270:180);
            Bitmap turned=Bitmap.createBitmap(image,0,0,image.getWidth(),image.getHeight(),mat,true);
            image.recycle();image=turned;
        }
        try(OutputStream out=new FileOutputStream(dest)){
            if(!image.compress(Bitmap.CompressFormat.JPEG,86,out))throw new IOException("Couldn’t save photo.");
        }finally{image.recycle();}
    }
    void seal(File src,File dest,byte[] key)throws Exception {
        try(InputStream in=new FileInputStream(src);OutputStream out=new FileOutputStream(dest)){Seal.encrypt(in,out,key);}
    }
    JSONObject pick(Uri uri,String purpose)throws Exception {
        ContentResolver cr=ctx.getContentResolver();
        String name="Attachment",mime=cr.getType(uri);
        try(Cursor c=cr.query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null&&c.moveToFirst()&&!c.isNull(0))name=c.getString(0);
        }
        File src=tmp(".src");
        try{
            try(InputStream in=cr.openInputStream(uri);OutputStream out=new FileOutputStream(src)){
                if(in==null)throw new IOException("File unavailable.");
                Archive.copy(in,out);
            }
            if(purpose.equals("wall")){
                File wall=tmp(".jpg");thumbnail(src,wall,true);
                if(!wall.renameTo(new File(j.folder(),"wall.jpg")))throw new IOException("Couldn’t store wallpaper.");
                return new JSONObject().put("wall",System.currentTimeMillis());
            }
            return attach(src,name,mime==null?"application/octet-stream":mime);
        }finally{src.delete();}
    }
    JSONObject attach(File src,String name,String mime)throws Exception {
        String id=Journal.uuid();byte[] key=Seal.random(32);
        String type=mime.startsWith("image/")?"image":mime.startsWith("audio/")?"audio":"file";
        if(type.equals("image")){
            File thumb=tmp(".jpg");
            try{thumbnail(src,thumb,false);seal(thumb,new File(j.folder(),id+".thumb"),key);}
            finally{thumb.delete();}
        }
        seal(src,new File(j.folder(),id),key);
        String ext=name.contains(".")?name.substring(name.lastIndexOf('.')+1):"";
        if(!ext.matches("[A-Za-z0-9]{1,12}"))ext=MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
        JSONObject m=new JSONObject().put("id",id).put("key",Journal.b64(key)).put("type",type)
            .put("title",name).put("size",src.length()).put("ext",ext==null?"file":ext.toLowerCase(Locale.ROOT)).put("mime",mime);
        j.grants.put(id,new JSONObject(m.toString()));m.remove("key");return m;
    }
    JSONObject access(String id)throws Exception {
        JSONObject info=j.grants.get(Journal.checked(id));
        if(info==null)throw new IOException("Reopen this page.");return info;
    }
    InputStream preview(String id)throws Exception {
        JSONObject info=access(id);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(InputStream in=new FileInputStream(new File(j.folder(),id+".thumb"))){
            Seal.decrypt(in,out,Journal.bytes(info.getString("key")));
        }
        return new ByteArrayInputStream(out.toByteArray());
    }
    File extract(JSONObject m,File folder)throws Exception {
        String ext=m.getString("ext");
        File f=File.createTempFile("memory-",ext.matches("[a-z0-9]{1,12}")?"."+ext:".bin",folder);
        try(InputStream in=new FileInputStream(new File(j.folder(),Journal.checked(m.getString("id"))));
            OutputStream out=new FileOutputStream(f)){Seal.decrypt(in,out,Journal.bytes(m.getString("key")));}
        return f;
    }
    Intent viewer(String id)throws Exception {
        JSONObject m=access(id);
        Uri uri=FileProvider.getUriForFile(ctx,ctx.getPackageName()+".files",extract(m,view));
        return new Intent(Intent.ACTION_VIEW).setDataAndType(uri,m.getString("mime")).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }
    void record()throws Exception {
        stop();cancel();recording=tmp(".m4a");recorder=new MediaRecorder();
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        recorder.setAudioSamplingRate(44100);recorder.setAudioEncodingBitRate(96000);
        recorder.setOutputFile(recording.getPath());recorder.prepare();recorder.start();
    }
    void cancel(){
        if(recorder!=null){recorder.release();recorder=null;}
        if(recording!=null)recording.delete();
    }
    JSONObject finish()throws Exception {
        if(recorder==null)throw new IOException("Recording stopped.");
        try{recorder.stop();return attach(recording,"Voice note","audio/mp4");}finally{cancel();}
    }
    boolean play(String id,Runnable done)throws Exception {
        if(id.equals(current)&&player!=null){
            if(player.isPlaying()){player.pause();return false;}
            player.start();return true;
        }
        stop();decoded=extract(access(id),temp);player=new MediaPlayer();
        player.setDataSource(decoded.getPath());player.setOnCompletionListener(p->done.run());
        player.prepare();player.start();current=id;return true;
    }
    double position(String id){
        if(player==null||!id.equals(current))return 0;
        int duration=player.getDuration();
        return duration>0?(double)player.getCurrentPosition()/duration:0;
    }
    void stop(){
        if(player!=null){player.release();player=null;}
        if(decoded!=null)decoded.delete();current="";
    }
}
