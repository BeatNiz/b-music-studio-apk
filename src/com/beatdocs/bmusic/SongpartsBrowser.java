package com.beatdocs.bmusic;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.util.Base64;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.UUID;

/** Isolated official catalog. The remote document never has access to the studio's JS bridge. */
public final class SongpartsBrowser extends Activity {
    private static final String HOME="https://songparts.com/";
    private WebView web;
    private TextView status;
    private String token;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private static boolean official(String url){
        if(url==null)return false;
        Uri u=Uri.parse(url);return "https".equals(u.getScheme())&&"songparts.com".equalsIgnoreCase(u.getHost())&&(u.getPort()==-1||u.getPort()==443);
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(1);setContentView(layout);MidiStudio.fitBars(layout);
        LinearLayout actions=new LinearLayout(this);layout.addView(actions);
        button(actions,"Volver",()->finish());button(actions,"Navegador",()->{
            try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(official(web.getUrl())?web.getUrl():HOME)));}
            catch(ActivityNotFoundException e){status.setText("No hay navegador disponible.");}
        });
        button(actions,"Importar descarga",()->{setResult(RESULT_OK,new Intent().putExtra("pick",true));finish();});
        status=new TextView(this);status.setPadding(12,8,12,8);layout.addView(status);
        status.setText("Elige una versión y usa su botón de descarga MIDI.");
        web=new WebView(this);layout.addView(web,new LinearLayout.LayoutParams(-1,0,1));
        web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowContentAccess(false);web.getSettings().setAllowFileAccess(false);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return r.isForMainFrame()&&!official(r.getUrl().toString());}
            @Override public void onReceivedHttpError(WebView w,WebResourceRequest r,WebResourceResponse response){
                if(r.isForMainFrame())fallback();
            }
            @Override public void onReceivedError(WebView w,WebResourceRequest r,WebResourceError error){if(r.isForMainFrame())fallback();}
        });
        web.setDownloadListener((url,agent,disposition,type,size)->{
            if(size>MidiDocument.MAX){status.setText("El archivo supera los 2 MiB.");return;}
            if(!official(web.getUrl())||!(official(url)||url.startsWith("blob:"+HOME))){fallback();return;}
            String key="bms"+UUID.randomUUID().toString().replace("-","");token=key;
            status.setText("Recibiendo el MIDI…");
            String js="(async()=>{try{const r=await fetch("+JSONObject.quote(url)+");if(!r.ok||!r.body)throw 0;"
                +"let n=0,parts=[],reader=r.body.getReader();for(;;){let {done,value}=await reader.read();if(done)break;if((n+=value.length)>2097152){await reader.cancel();throw 0;}parts.push(value);}"
                +"let b=new Uint8Array(await new Blob(parts).arrayBuffer());if(b.length<14||b[0]!=77||b[1]!=84||b[2]!=104||b[3]!=100)throw 0;"
                +"let s='';for(let i=0;i<b.length;i+=8192)s+=String.fromCharCode(...b.subarray(i,i+8192));window."+key+"=btoa(s);"
                +"}catch(e){window."+key+"='!';}})()";
            String name=URLUtil.guessFileName(url,disposition,"audio/midi");
            java.util.List<String> parts=Uri.parse(web.getUrl()).getPathSegments();
            if((name.startsWith("download")||url.startsWith("blob:"))&&parts.size()>=3&&"songs".equals(parts.get(0)))
                name=parts.get(2).replace('-',' ')+" - "+parts.get(1).replace('-',' ')+".mid";
            web.evaluateJavascript(js,null);poll(key,name,0);
        });
        web.loadUrl(HOME);
    }
    private void button(LinearLayout bar,String label,Runnable action){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);bar.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnClickListener(v->action.run());
    }
    private void fallback(){status.setText("Puedes descargar desde Navegador y volver para tocar Importar descarga.");}
    private void poll(String key,String name,int attempt){
        handler.postDelayed(()->{
            if(!key.equals(token)||isFinishing()||isDestroyed())return;
            if(attempt>=90||!official(web.getUrl())){fallback();return;}
            web.evaluateJavascript("window."+key+"||null",raw->{
                if(!key.equals(token)||isFinishing()||isDestroyed())return;
                if("null".equals(raw)){poll(key,name,attempt+1);return;}
                try{
                    if(raw==null||raw.length()>2800000)throw new IOException();
                    String text=(String)new JSONTokener(raw).nextValue();
                    byte[] b=Base64.decode(text,Base64.DEFAULT);
                    if(b.length<14||b.length>MidiDocument.MAX||b[0]!=77||b[1]!=84||b[2]!=104||b[3]!=100)throw new IOException();
                    File f=File.createTempFile("songparts-",".mid",getCacheDir());
                    try(FileOutputStream out=new FileOutputStream(f)){out.write(b);}
                    catch(IOException e){f.delete();throw e;}
                    setResult(RESULT_OK,new Intent().putExtra("file",f.getName()).putExtra("name",name));finish();
                }catch(Exception e){fallback();}
            });
        },330);
    }
    @Override public void onBackPressed(){if(web.canGoBack())web.goBack();else super.onBackPressed();}
    @Override protected void onDestroy(){token=null;handler.removeCallbacksAndMessages(null);web.destroy();super.onDestroy();}
}
