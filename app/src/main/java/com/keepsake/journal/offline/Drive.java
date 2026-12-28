package com.keepsake.journal.offline;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

/** One snapshot in appDataFolder. No token persistence or background network calls. */
final class Drive {
    static final String SCOPE="https://www.googleapis.com/auth/drive.appdata";
    private static final String API="https://www.googleapis.com/drive/v3/files",NAME="KeepSake-v1.kps";
    private final String token;
    Drive(String access){token=access;}
    private HttpURLConnection request(String url,String method)throws Exception {
        URL target=new URL(url);
        if(!"https".equals(target.getProtocol())||!"www.googleapis.com".equals(target.getHost()))
            throw new IOException("Unexpected Google host.");
        HttpURLConnection c=(HttpURLConnection)target.openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(20000);c.setReadTimeout(90000);
        c.setRequestMethod(method);c.setRequestProperty("Authorization","Bearer "+token);return c;
    }
    private void check(HttpURLConnection c)throws Exception {
        int code=c.getResponseCode();
        if(code<200||code>=300)throw new IOException("Drive returned "+code+". Check access and available storage.");
    }
    private String lookup()throws Exception {
        String q=URLEncoder.encode("name = '"+NAME+"' and trashed = false","UTF-8");
        HttpURLConnection c=request(API+"?spaces=appDataFolder&pageSize=1&fields=files(id)&orderBy=modifiedTime%20desc&q="+q,"GET");
        try {
            check(c);ByteArrayOutputStream out=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()){Archive.copy(in,out);}
            JSONArray files=new JSONObject(out.toString("UTF-8")).getJSONArray("files");
            return files.length()==0?"":files.getJSONObject(0).getString("id");
        }finally{c.disconnect();}
    }
    void upload(File file)throws Exception {
        String id=lookup(),base="https://www.googleapis.com/upload/drive/v3/files";
        HttpURLConnection c=request(base+(id.isEmpty()?"":"/"+id)+"?uploadType=resumable","POST");
        String location;
        try{
            JSONObject body=new JSONObject().put("name",NAME);
            if(id.isEmpty())body.put("parents",new JSONArray().put("appDataFolder"));
            else c.setRequestProperty("X-HTTP-Method-Override","PATCH");
            c.setRequestProperty("Content-Type","application/json; charset=UTF-8");
            c.setRequestProperty("X-Upload-Content-Type","application/octet-stream");
            c.setRequestProperty("X-Upload-Content-Length",Long.toString(file.length()));
            c.setDoOutput(true);
            try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
            check(c);location=c.getHeaderField("Location");
        }finally{c.disconnect();}
        HttpURLConnection put=request(location,"PUT");
        try{
            put.setDoOutput(true);put.setFixedLengthStreamingMode(file.length());
            put.setRequestProperty("Content-Type","application/octet-stream");
            try(InputStream in=new FileInputStream(file);OutputStream out=put.getOutputStream()){Archive.copy(in,out);}
            check(put);
        }finally{put.disconnect();}
    }
    void download(File target)throws Exception {
        String id=lookup();
        if(id.isEmpty())throw new IOException("No KeepSake backup in this account.");
        HttpURLConnection c=request(API+"/"+id+"?alt=media","GET");
        try{
            check(c);
            try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(target)){Archive.copy(in,out);}
        }finally{c.disconnect();}
    }
}
