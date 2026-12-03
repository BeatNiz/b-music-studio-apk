package com.beatdocs.bmusic;

import android.content.*;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;

/** Portable paths and hashes identify songs independently of Android's MediaStore IDs. */
final class LibraryBackup {
    static final int FULL=601, LIGHT=602, RESTORE=603;
    static final String[] BY_KEY={"A","B","speed","tone","fine","beatMap","beatOrigin","bpm","clickOn","star","cues"};
    static final String[] BY_REF={"routine.",Versions.GROUP,Versions.PRIMARY,"snap.","chords.","fragments.","karaoke.lrc.","karaoke.draft.","karaoke.editor.","karaoke.delay.","karaoke.textOnly.","hidden:"};
    private static final ExecutorService io=Executors.newSingleThreadExecutor();
    static boolean handles(int code){return code>=FULL&&code<=RESTORE;}
    static void menu(Studio ui){
        ui.skin.dialog().setTitle("Respaldo portátil").setItems(new String[]{"Exportar con los audios","Exportar ajustes, listas y letras","Restaurar desde un ZIP de BMS"},(d,i)->{
            if(i==2)ui.skin.dialog().setTitle("Restaurar biblioteca").setMessage("Se añadirán archivos y listas. Las listas distintas con el mismo nombre se guardan por separado. Se conservan los ajustes locales existentes. Un respaldo sin audio necesita las pistas originales.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Elegir respaldo",(w,n)->pick(ui,RESTORE)).show();
            else pick(ui,i==0?FULL:LIGHT);
        }).show();
    }
    static void pick(Studio ui,int code){
        Intent i=new Intent(code==RESTORE?Intent.ACTION_OPEN_DOCUMENT:Intent.ACTION_CREATE_DOCUMENT).setType(code==RESTORE?"*/*":"application/zip").addCategory(Intent.CATEGORY_OPENABLE);
        if(code!=RESTORE)i.putExtra(Intent.EXTRA_TITLE,"Biblioteca BMS "+new java.text.SimpleDateFormat("yyyy-MM-dd HH-mm",Locale.ROOT).format(new Date())+".zip");
        try{ui.startActivityForResult(i,code);}catch(ActivityNotFoundException e){ui.toast("El selector de documentos no está disponible.");}
    }
    static void selected(Studio ui,int code,Uri uri){
        StudioDialog progress=ui.skin.dialog().setTitle(code==RESTORE?"Restaurando biblioteca":"Exportando biblioteca").setMessage("Mantén BMS abierta hasta terminar.").create();
        progress.setCancelable(false);progress.show();
        io.execute(()->{
            File zip=null;String result;
            try{
                zip=File.createTempFile("biblioteca-",".zip",ui.getCacheDir());
                if(code==RESTORE){
                    try(InputStream in=ui.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(zip)){transfer(in,out,Long.MAX_VALUE,null);}
                    result=restore(ui,zip);
                }else{
                    List<Track> tracks=new ArrayList<>(Track.scan(ui));tracks.add(Track.demo());tracks.addAll(KaraokeFiles.companions(ui));
                    write(ui,zip,tracks,ui.prefs.getAll(),code==FULL);
                    try(InputStream in=new FileInputStream(zip);OutputStream out=ui.getContentResolver().openOutputStream(uri,"wt")){transfer(in,out,zip.length(),null);}
                    result="Respaldo guardado.";
                }
            }catch(Exception e){result="No se completó el respaldo: "+e.getMessage();}
            finally{if(zip!=null)zip.delete();}
            final String message=result;ui.runOnUiThread(()->{if(!ui.isDestroyed()&&!ui.isFinishing()){progress.dismiss();if(code==RESTORE){ui.queue=new QueuePanel(ui);ui.browser.scan();}ui.skin.dialog().setTitle("Respaldo portátil").setMessage(message).setPositiveButton("Listo",null).show();}});
        });
    }
    static long transfer(InputStream in,OutputStream out,long limit,MessageDigest hash)throws IOException{
        if(in==null||out==null)throw new IOException("Documento no disponible.");
        byte[] b=new byte[65536];long total=0;int n;
        while((n=in.read(b))!=-1){total+=n;if(total>limit)throw new IOException("Tamaño no válido.");out.write(b,0,n);if(hash!=null)hash.update(b,0,n);}
        return total;
    }
    private static String hex(byte[] bytes){StringBuilder out=new StringBuilder();for(byte b:bytes)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();}
    static String digest(File f)throws Exception{
        MessageDigest h=MessageDigest.getInstance("SHA-256");try(InputStream in=new FileInputStream(f)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)h.update(b,0,n);}return hex(h.digest());
    }
    private static String pack(ZipOutputStream zip,File file,String entry)throws Exception{
        zip.putNextEntry(new ZipEntry(entry));MessageDigest h=MessageDigest.getInstance("SHA-256");
        long length=file.length(),modified=file.lastModified();
        try(InputStream in=new FileInputStream(file)){if(transfer(in,zip,length,h)!=length||file.lastModified()!=modified)throw new IOException("El archivo cambió durante la copia.");}zip.closeEntry();return hex(h.digest());
    }
    static void write(Context ctx,File archive,List<Track> tracks,Map<String,?> prefs,boolean audio)throws Exception{
        JSONObject manifest=new JSONObject();JSONArray rows=new JSONArray();manifest.put("bmsBackup",1).put("tracks",rows);
        manifest.put("lists",new JSONObject(String.valueOf(prefs.containsKey("playlists")?prefs.get("playlists"):"{}")));
        try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(archive)))){
            zip.setLevel(1);
            for(Track t:tracks){
                int id=rows.length();JSONObject row=new JSONObject(),settings=new JSONObject();
                rows.put(row);row.put("ref",t.reference).put("key",t.key).put("settings",settings);
                for(String p:BY_KEY){Object value=prefs.get(p+t.key);if(value==null)value=prefs.get(p+t.reference);if(value!=null)settings.put(p,value);}
                for(String p:BY_REF)if(prefs.containsKey(p+t.reference))settings.put(p,prefs.get(p+t.reference));
                if(t.uri!=null){
                    File file=new File(Uri.parse(t.reference).getPath());row.put("category",t.categoryName()).put("name",file.getName()).put("size",file.length()).put("document",t.document);
                    boolean stored=audio||t.document;row.put("stored",stored);
                    row.put("hash",stored?pack(zip,file,"files/"+id):digest(file));
                }
                File cdg=CdgView.file(ctx,t.reference);if(cdg.isFile())row.put("cdg",pack(zip,cdg,"cdg/"+id));
            }
            zip.putNextEntry(new ZipEntry("biblioteca.json"));zip.write(manifest.toString().getBytes("UTF-8"));zip.closeEntry();
        }
    }
    private static void setting(SharedPreferences prefs,SharedPreferences.Editor edit,String key,String prefix,JSONObject settings)throws Exception{
        if(!settings.has(prefix)||prefs.contains(key))return;
        Object v=settings.get(prefix);
        if(Arrays.asList(Versions.PRIMARY,"snap.","clickOn","star","karaoke.textOnly.","hidden:").contains(prefix)){if(v instanceof Boolean)edit.putBoolean(key,(Boolean)v);}
        else if(Arrays.asList("routine.",Versions.GROUP,"beatMap","cues","chords.","fragments.","karaoke.lrc.","karaoke.draft.","karaoke.editor.").contains(prefix)){if(v instanceof String)edit.putString(key,(String)v);}
        else if(v instanceof Number)edit.putInt(key,((Number)v).intValue());
    }
    private static File extract(ZipFile z,String entry,File dir,String hash)throws Exception{
        ZipEntry e=z.getEntry(entry);if(e==null||e.getSize()<0||e.getSize()>dir.getUsableSpace()-16*1024*1024L)throw new IOException("Archivo incompleto o espacio insuficiente.");
        File f=new File(dir,entry.replace('/','-'));MessageDigest h=MessageDigest.getInstance("SHA-256");
        try(InputStream in=z.getInputStream(e);OutputStream out=new FileOutputStream(f)){if(transfer(in,out,e.getSize(),h)!=e.getSize())throw new IOException("Archivo incompleto.");}
        if(!hash.equals(hex(h.digest())))throw new IOException("La verificación del archivo falló.");return f;
    }
    private static Uri scan(Context c,File f)throws Exception{
        CountDownLatch latch=new CountDownLatch(1);Uri[] indexed={null};
        MediaScannerConnection.scanFile(c,new String[]{f.getPath()},null,(path,uri)->{indexed[0]=uri;latch.countDown();});
        if(!latch.await(20,TimeUnit.SECONDS)||indexed[0]==null)throw new IOException("Android no pudo registrar "+f.getName()+". Puedes reintentar.");
        return ContentUris.withAppendedId(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,ContentUris.parseId(indexed[0]));
    }
    static void linkRecoveredSettings(SharedPreferences prefs,Track t){
        if(!prefs.getBoolean("backup.pending."+t.reference,false))return;
        Map<String,?> saved=prefs.getAll();SharedPreferences.Editor edit=prefs.edit();
        for(String p:BY_KEY){
            Object v=saved.get(p+t.reference);if(v==null||prefs.contains(p+t.key))continue;
            if(v instanceof Integer)edit.putInt(p+t.key,(Integer)v);
            else if(v instanceof Boolean)edit.putBoolean(p+t.key,(Boolean)v);
            else if(v instanceof String)edit.putString(p+t.key,(String)v);
        }
        edit.remove("backup.pending."+t.reference).apply();
    }
    static String restore(Context ctx,File archive)throws Exception{
        SharedPreferences prefs=ctx.getSharedPreferences("practice",0);
        File stage=Files.createTempDirectory(ctx.getCacheDir().toPath(),"restaurar-").toFile();
        try(ZipFile zip=new ZipFile(archive)){
            ZipEntry header=zip.getEntry("biblioteca.json");if(header==null)throw new IOException("Elige un ZIP de BMS.");
            ByteArrayOutputStream json=new ByteArrayOutputStream();
            try(InputStream in=zip.getInputStream(header)){transfer(in,json,16*1024*1024,null);}
            JSONObject data=new JSONObject(json.toString("UTF-8"));if(data.getInt("bmsBackup")!=1)throw new IOException("Versión desconocida.");
            JSONArray rows=data.getJSONArray("tracks");JSONObject lists=data.getJSONObject("lists");
            List<Track> existing=new ArrayList<>(Track.scan(ctx));existing.addAll(KaraokeFiles.companions(ctx));
            Map<String,String> refs=new HashMap<>();int missing=0;SharedPreferences.Editor edit=prefs.edit();
            for(int i=0;i<rows.length();i++){
                JSONObject r=rows.getJSONObject(i);r.getJSONObject("settings");
                if(r.has("name")){
                    String name=r.getString("name");if(name.isEmpty()||name.startsWith(".")||name.contains("/")||name.contains("\\")||!Arrays.asList(Track.FOLDERS).contains(r.getString("category")))throw new IOException("Ruta del respaldo no válida.");
                    if(r.optBoolean("document")&&!KaraokeFiles.companion(new File(name)))throw new IOException("Documento no válido.");
                    if(r.getBoolean("stored"))extract(zip,"files/"+i,stage,r.getString("hash"));
                }else if(!"demo".equals(r.getString("ref"))&&!Track.DEMO_ID.equals(r.getString("ref")))throw new IOException("Pista no válida.");
                if(r.has("cdg")){ZipEntry graphics=zip.getEntry("cdg/"+i);if(graphics==null||graphics.getSize()>CdgView.MAX)throw new IOException("Gráficos no válidos.");extract(zip,"cdg/"+i,stage,r.getString("cdg"));}
            }
            for(int i=0;i<rows.length();i++){
                JSONObject r=rows.getJSONObject(i);String ref=r.getString("ref"),key=r.getString("key");boolean absent=false;
                if(r.has("name")){
                    String name=r.getString("name");boolean doc=r.optBoolean("document");
                    File dir=doc?KaraokeFiles.privateFolder(ctx):Track.folder(r.getString("category"));
                    TrackTrash.mkdir(dir);File dest=new File(dir,name);String hash=r.getString("hash");
                    boolean found=dest.isFile()&&dest.length()==r.getLong("size")&&digest(dest).equals(hash);
                    if(!found && !r.getBoolean("stored"))for(Track t:existing){
                        if(t.document!=doc)continue;File candidate=new File(Uri.parse(t.reference).getPath());
                        if(candidate.length()==r.getLong("size")&&digest(candidate).equals(hash)){dest=candidate;found=true;break;}
                    }
                    if(!found&&r.getBoolean("stored")){
                        File temp=File.createTempFile(".bms-restore-",doc?".tmp":".mp3",dir);
                        try{Files.copy(new File(stage,"files-"+i).toPath(),temp.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);dest=SongFiles.publish(temp,dir,name,true);}finally{temp.delete();}
                    }else if(!found){missing++;absent=true;if(dest.exists())dest=new File(dir,hash.substring(0,8)+"-"+name);}
                    ref=Uri.fromFile(dest).toString();key=doc||absent?ref:scan(ctx,dest).toString();
                }
                refs.put(r.getString("ref"),ref);refs.put(r.getString("key"),ref);
                JSONObject settings=r.getJSONObject("settings");
                for(String p:BY_KEY)setting(prefs,edit,p+key,p,settings);
                for(String p:BY_REF)setting(prefs,edit,p+ref,p,settings);
                if(absent)edit.putBoolean("backup.pending."+ref,true);
                if(r.has("cdg")&&!CdgView.file(ctx,ref).exists())CdgView.install(CdgView.file(ctx,ref),Files.readAllBytes(new File(stage,"cdg-"+i).toPath()));
            }
            JSONObject merged=new JSONObject(prefs.getString("playlists","{}"));
            for(Iterator<String> it=lists.keys();it.hasNext();){
                String name=it.next();JSONArray src=lists.getJSONArray(name),out=new JSONArray();
                for(int i=0;i<src.length();i++){String old=src.getString(i);out.put(refs.containsKey(old)?refs.get(old):old);}
                String dest=name;for(int n=2;merged.has(dest)&&!merged.get(dest).toString().equals(out.toString());n++)dest=name+" ("+n+")";
                merged.put(dest,out);
            }
            if(!edit.putString("playlists",merged.toString()).commit())throw new IOException("No se pudieron guardar los ajustes.");
            return "Biblioteca restaurada. Pistas sin audio disponible: "+missing+".";
        }finally{AndroidAudioEngine.clean(stage);}
    }
}
