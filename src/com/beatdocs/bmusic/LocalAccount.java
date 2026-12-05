package com.beatdocs.bmusic;

import android.content.Context;
import android.os.Build;
import android.util.AtomicFile;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.UUID;

/** Installation-private identity. Both devices receive the same random account key once. */
final class LocalAccount {
    private static final String ALPHABET="ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    final String name, device, id, key;
    LocalAccount(String name,String device,String id,String key){
        this.name=name;this.device=device;this.id=id;this.key=key;
    }
    static String newKey(){
        SecureRandom random=new SecureRandom();StringBuilder out=new StringBuilder();
        for(int i=0;i<24;i++)out.append(ALPHABET.charAt(random.nextInt(32)));
        return out.toString();
    }
    static String normalize(String input)throws IOException{
        String key=input.toUpperCase(Locale.ROOT).replaceAll("[-\\s]","");
        if(key.length()!=24)throw new IOException("Introduce los seis grupos de la clave de cuenta.");
        for(int i=0;i<key.length();i++)if(ALPHABET.indexOf(key.charAt(i))<0)throw new IOException("Revisa las letras y números de la clave.");
        return key;
    }
    String grouped(){return key.replaceAll("(.{4})(?!$)","$1-");}
    static String label(String input,String fallback){
        String clean=input.replaceAll("[\\p{Cntrl}|]"," ").trim();
        if(clean.isEmpty())clean=fallback;
        return clean.substring(0,Math.min(32,clean.length()));
    }
    static LocalAccount create(String name,String device,String key)throws IOException{
        return new LocalAccount(label(name,"Mi cuenta"),label(device,Build.MODEL),UUID.randomUUID().toString(),normalize(key));
    }
    private static AtomicFile storage(Context c){return new AtomicFile(new File(c.getNoBackupFilesDir(),"bms-account.json"));}
    static LocalAccount load(Context c)throws Exception{
        AtomicFile file=storage(c);if(!file.getBaseFile().exists())return null;
        JSONObject j=new JSONObject(new String(file.readFully(),StandardCharsets.UTF_8));
        return new LocalAccount(j.getString("name"),j.getString("device"),j.getString("id"),normalize(j.getString("key")));
    }
    void save(Context c)throws Exception{
        AtomicFile file=storage(c);byte[] body=new JSONObject().put("name",name).put("device",device).put("id",id).put("key",key).toString().getBytes(StandardCharsets.UTF_8);
        FileOutputStream out=file.startWrite();
        try{out.write(body);file.finishWrite(out);}catch(IOException e){file.failWrite(out);throw e;}
    }
    static void forget(Context c){storage(c).delete();}
}
