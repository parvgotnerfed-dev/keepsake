package com.keepsake.journal.offline;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/** Called only by the explicit Settings action. No account, journal or device identifiers. */
final class Updates {
    static final String RELEASES="https://github.com/parvgotnerfed-dev/keepsake/releases/latest";
    static String latest()throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(
                "https://api.github.com/repos/parvgotnerfed-dev/keepsake/releases/latest").openConnection();
        try{
            c.setConnectTimeout(7000);c.setReadTimeout(7000);c.setUseCaches(false);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent","KeepSake-Android");
            c.setRequestProperty("Accept","application/vnd.github+json");
            if(c.getResponseCode()!=200)throw new IOException();
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()){
                byte[] buf=new byte[4096];
                for(int n;(n=in.read(buf))!=-1;){
                    if(bytes.size()+n>524288)throw new IOException();
                    bytes.write(buf,0,n);
                }
            }
            return new JSONObject(bytes.toString(StandardCharsets.UTF_8.name())).getString("tag_name");
        }finally{c.disconnect();}
    }
}
