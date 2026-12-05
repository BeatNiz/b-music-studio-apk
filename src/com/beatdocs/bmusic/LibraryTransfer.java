package com.beatdocs.bmusic;

import android.content.*;
import android.content.pm.ResolveInfo;
import android.net.*;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.*;
import java.io.*;
import java.net.*;

final class LibraryTransfer {
    private static final String TITLE="Transferir biblioteca";
    static void menu(Studio ui){
        String[] choices={"Enviar por Wi-Fi","Recibir por Wi-Fi","Enviar por Bluetooth…","Importar ZIP recibido…","Exportar un ZIP…","Cuenta y dispositivos · sincronizar o proyectar"};
        ui.skin.dialog().setTitle(TITLE).setItems(choices,(dialog,i)->{
            switch(i){
                case 0: send(ui);break;
                case 1: receiver(ui);break;
                case 2: ui.skin.dialog().setTitle("Enviar por Bluetooth").setMessage("Guarda el ZIP y selecciona el dispositivo en el menú de Bluetooth. En el destino, acepta el archivo y elige «Importar ZIP recibido».")
                    .setNegativeButton("Cancelar",null).setPositiveButton("Guardar y compartir",(d,n)->LibraryBackup.pick(ui,LibraryBackup.BLUETOOTH)).show();break;
                case 3: ui.skin.dialog().setTitle("Importar biblioteca").setMessage("Se combinarán las pistas y listas con tu biblioteca. Las pistas distintas con el mismo nombre se guardan por separado.")
                    .setNegativeButton("Cancelar",null).setPositiveButton("Elegir ZIP",(d,n)->LibraryBackup.pick(ui,LibraryBackup.RESTORE)).show();break;
                case 4: LibraryBackup.pick(ui,LibraryBackup.FULL);break;
                default: AccountRoom.open(ui);
            }
        }).setNegativeButton("Cerrar",null).show();
    }
    static void bluetooth(Studio ui,Uri uri){
        Intent share=new Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM,uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        share.setClipData(ClipData.newRawUri("Biblioteca BMS",uri));
        for(ResolveInfo app:ui.getPackageManager().queryIntentActivities(share,0)){
            if(app.activityInfo.packageName.endsWith(".bluetooth")||app.activityInfo.name.contains(".bluetooth.opp.")){
                Intent direct=new Intent(share).setClassName(app.activityInfo.packageName,app.activityInfo.name);
                try{ui.startActivity(direct);return;}catch(ActivityNotFoundException|SecurityException ignored){}
            }
        }
        ui.skin.dialog().setTitle("ZIP guardado").setMessage("Si tu sistema ofrece Bluetooth, selecciónalo al compartir. También puedes llevar el ZIP al otro dispositivo desde la carpeta que elegiste.")
            .setPositiveButton("Compartir ZIP",(d,n)->{try{ui.startActivity(Intent.createChooser(share,"Compartir biblioteca"));}catch(ActivityNotFoundException e){ui.toast("El ZIP está en la carpeta que elegiste.");}})
            .setNegativeButton("Listo",null).show();
    }
    private static final class Route {
        final Network network;final LinkAddress link;
        Route(Network network,LinkAddress link){this.network=network;this.link=link;}
    }
    private static Route route(Studio ui,InetAddress destination)throws IOException{
        ConnectivityManager manager=ui.getSystemService(ConnectivityManager.class);
        for(Network network:manager.getAllNetworks()){
            NetworkCapabilities caps=manager.getNetworkCapabilities(network);
            if(caps==null||(!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&!caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)))continue;
            LinkProperties props=manager.getLinkProperties(network);
            if(props==null)continue;
            for(LinkAddress address:props.getLinkAddresses())
                if(address.getAddress() instanceof Inet4Address&&address.getPrefixLength()>0&&(destination==null||LibraryLan.onLink(address.getAddress(),destination,address.getPrefixLength())))return new Route(network,address);
        }
        throw new IOException("Conecta ambos equipos a la misma red Wi-Fi o Ethernet y comprueba la dirección.");
    }
    private static boolean live(Studio ui){return !ui.isFinishing()&&!ui.isDestroyed();}
    private static void message(Studio ui,String text){
        if(live(ui))ui.skin.dialog().setTitle(TITLE).setMessage(text).setPositiveButton("Listo",null).show();
    }
    private static String error(Exception e){
        return e.getLocalizedMessage()==null?"Revisa la conexión y el espacio libre.":e.getLocalizedMessage();
    }
    private static StudioDialog progress(Studio ui,String title){
        StudioDialog dialog=ui.skin.dialog().setTitle(title).setMessage("Mantén BMS abierta. Las bibliotecas con videos pueden tardar más.").create();
        dialog.setCancelable(false);dialog.show();dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);return dialog;
    }
    private static void send(Studio ui){
        StudioDialog wait=progress(ui,"Preparando biblioteca");
        new Thread(()->{
            File file=null;LibraryLan server=null;
            try{
                Route wifi=route(ui,null);
                file=File.createTempFile("envio-bms-",".zip",ui.getCacheDir());
                LibraryBackup.writeLibrary(ui,file,true);
                if(!live(ui))return;
                server=new LibraryLan((Inet4Address)wifi.link.getAddress(),wifi.link.getPrefixLength());
                final LibraryLan ready=server;
                final StudioDialog[] session={null};
                ui.runOnUiThread(()->{
                    if(!live(ui)){ready.close();return;}
                    wait.dismiss();
                    LinearLayout box=ui.box(1);
                    box.addView(ui.label("En el otro equipo, abre «Recibir por Wi-Fi» en BMS o escribe esta dirección en su navegador.",16,ui.skin.text));
                    TextView address=ui.label("http://"+ready.address(),21,ui.skin.text);address.setTextIsSelectable(true);box.addView(address);
                    TextView code=ui.label("Código   "+ready.code,21,ui.skin.text);code.setTextIsSelectable(true);box.addView(code);
                    box.addView(ui.label("Usa una red de confianza. El envío por red local va sin cifrar. El código sirve para una descarga y vence en 10 minutos.",14,ui.skin.muted));
                    StudioDialog dialog=ui.skin.dialog().setTitle("Enviar por Wi-Fi").setView(box).setNegativeButton("Cerrar envío",null).create();
                    session[0]=dialog;dialog.setOnDismissListener(d->ready.close());dialog.show();
                    dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                });
                String result=server.send(file);
                ui.runOnUiThread(()->{if(session[0]!=null&&session[0].isShowing()){session[0].dismiss();message(ui,result);}});
            }catch(Exception e){
                ui.runOnUiThread(()->{if(live(ui)&&wait.isShowing()){wait.dismiss();message(ui,error(e));}});
            }finally{if(server!=null)server.close();if(file!=null)file.delete();}
        },"Enviar biblioteca BMS").start();
    }
    private static void receiver(Studio ui){
        LinearLayout form=ui.box(1);
        form.addView(ui.label("En el otro equipo abre «Enviar por Wi-Fi». Usa la misma red de confianza. Las pistas y listas recibidas se combinarán con las tuyas.",15,ui.skin.muted));
        EditText address=new EditText(ui.skin.context);address.setSingleLine();address.setHint("Dirección y puerto");address.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);form.addView(address);
        EditText code=new EditText(ui.skin.context);code.setSingleLine();code.setHint("Código de ocho dígitos");code.setInputType(InputType.TYPE_CLASS_NUMBER);form.addView(code);
        StudioDialog dialog=ui.skin.dialog().setTitle("Recibir por Wi-Fi").setView(form).setNegativeButton("Cancelar",null).create();
        ui.button(form,"Recibir e importar",()->{
            InetSocketAddress endpoint;
            try{endpoint=LibraryLan.endpoint(address.getText().toString());}catch(IOException invalid){address.setError(invalid.getMessage());return;}
            String pin=code.getText().toString().trim();if(!pin.matches("[0-9]{8}")){code.setError("Introduce ocho dígitos.");return;}
            dialog.dismiss();receive(ui,endpoint,pin);
        });
        dialog.show();
    }
    private static void receive(Studio ui,InetSocketAddress endpoint,String code){
        StudioDialog wait=progress(ui,"Recibiendo biblioteca");
        new Thread(()->{
            File zip=null;
            try{
                Route wifi=route(ui,endpoint.getAddress());
                zip=File.createTempFile("recepcion-bms-",".zip",ui.getCacheDir());
                try(Socket socket=wifi.network.getSocketFactory().createSocket()){LibraryLan.download(socket,endpoint,code,zip);}
                String done=LibraryBackup.restore(ui,zip);
                ui.runOnUiThread(()->{if(live(ui)){wait.dismiss();ui.queue=new QueuePanel(ui);ui.browser.scan();message(ui,done);}});
            }catch(Exception e){ui.runOnUiThread(()->{if(live(ui)){wait.dismiss();message(ui,error(e));}});}
            finally{if(zip!=null)zip.delete();}
        },"Recibir biblioteca BMS").start();
    }
}
