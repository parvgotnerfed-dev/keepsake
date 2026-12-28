package com.keepsake.journal.offline;

import java.io.*;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/** Versioned AES-GCM stream. Each 64 KiB record authenticates its position.
 * A final empty record is mandatory, including for empty files. */
final class Seal {
    private static final int MAGIC=0x4b533031, BLOCK=65536;
    private static final SecureRandom RNG=new SecureRandom();

    static byte[] random(int n) {
        byte[] b=new byte[n];
        RNG.nextBytes(b);
        return b;
    }
    static byte[] derive(char[] secret,byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec=new PBEKeySpec(secret,salt,600000,256);
        try {return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}
        finally {spec.clearPassword();Arrays.fill(secret,'\0');}
    }
    private static byte[] record(int mode,byte[] key,byte[] nonce,long index,byte[] bytes,int count) throws IOException {
        try {
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
            c.init(mode,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,nonce));
            c.updateAAD(java.nio.ByteBuffer.allocate(12).putInt(MAGIC).putLong(index).array());
            return c.doFinal(bytes,0,count);
        } catch(GeneralSecurityException ex) {throw new IOException("Wrong passphrase or damaged data.",ex);}
    }
    static void encrypt(InputStream src,OutputStream dest,byte[] key) throws IOException {
        DataOutputStream out=new DataOutputStream(dest);
        out.writeInt(MAGIC);
        byte[] buf=new byte[BLOCK];
        long i=0;
        while(true) {
            int n=0,size;
            while(n<BLOCK&&(size=src.read(buf,n,BLOCK-n))!=-1)n+=size;
            byte[] nonce=random(12);
            byte[] sealed=record(Cipher.ENCRYPT_MODE,key,nonce,i++,buf,n);
            out.writeInt(sealed.length);
            out.write(nonce);out.write(sealed);
            if(n==0)break;
        }
        out.flush();
    }
    static void decrypt(InputStream src,OutputStream dest,byte[] key) throws IOException {
        DataInputStream in=new DataInputStream(src);
        if(in.readInt()!=MAGIC)throw new IOException("Unknown archive version.");
        byte[] data=new byte[BLOCK+16],nonce=new byte[12];
        long i=0;
        for(;;) {
            int n=in.readInt();
            if(n<16||n>data.length)throw new IOException("Invalid record.");
            in.readFully(nonce);in.readFully(data,0,n);
            byte[] plain=record(Cipher.DECRYPT_MODE,key,nonce,i++,data,n);
            if(plain.length==0)break;
            dest.write(plain);
        }
        if(in.read()!=-1)throw new IOException("Unexpected trailing bytes.");
        dest.flush();
    }
    static byte[] transform(byte[] data,byte[] key,boolean seal) throws IOException {
        ByteArrayInputStream in=new ByteArrayInputStream(data);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        if(seal)encrypt(in,out,key);else decrypt(in,out,key);
        return out.toByteArray();
    }
    static void archive(File input,File output,char[] password,boolean seal) throws Exception {
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(input)));
            OutputStream out=new BufferedOutputStream(new FileOutputStream(output))) {
            byte[] salt=random(16);
            if(seal)out.write(salt);else in.readFully(salt);
            byte[] key=derive(password,salt);
            try {if(seal)encrypt(in,out,key);else decrypt(in,out,key);}
            finally {Arrays.fill(key,(byte)0);}
        }
    }
}
