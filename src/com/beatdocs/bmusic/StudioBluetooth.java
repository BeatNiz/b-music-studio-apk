package com.beatdocs.bmusic;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.BluetoothA2dp;
import android.content.*;
import android.net.Uri;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Android owns pairing, media routing, visibility and both ends of an OPP transfer. */
final class StudioBluetooth {
    private final Studio ui;
    private final BluetoothAdapter adapter=BluetoothAdapter.getDefaultAdapter();
    private static final String OPP="com.android.bluetooth";
    private static final String HISTORY="android.btopp.intent.action.OPEN_RECEIVED_FILES";

    StudioBluetooth(Studio ui){this.ui=ui;}

    void show(){
        if(adapter==null){ui.toast("Esta tablet no tiene adaptador Bluetooth.");return;}
        LinearLayout panel=ui.box(1);ui.pad(panel,14);
        final TextView status=ui.label(state(),16,ui.skin.text);
        panel.addView(status);
        ui.button(panel,"Conectar bocina o audífonos",()->launch(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        ui.button(panel,"Enviar la canción actual",()->sendCurrent());
        ui.button(panel,"Recibir una pista",()->receive());
        StudioDialog dialog=ui.skin.dialog().lesson(Lesson.BLUETOOTH).setTitle("Bluetooth").setView(panel)
                .setNegativeButton("Cerrar",null).create();
        BroadcastReceiver changes=new BroadcastReceiver(){
            public void onReceive(Context context,Intent intent){status.setText(state());}
        };
        IntentFilter events=new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        events.addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);
        ui.registerReceiver(changes,events);
        dialog.setOnDismissListener(d->ui.unregisterReceiver(changes));
        dialog.show();
    }
    private String state(){
        if(!adapter.isEnabled())return "Bluetooth está apagado.";
        if(adapter.getProfileConnectionState(BluetoothProfile.A2DP)==BluetoothProfile.STATE_CONNECTED)
            return "Dispositivo de audio conectado. Toca Reproducir en la canción.";
        return "Bluetooth está encendido. Conecta una bocina o audífonos para escuchar música.";
    }
    private void sendCurrent(){
        Track t=ui.e.track==null?Track.demo():ui.e.track;
        if(t.uri==null){
            ui.skin.dialog().setTitle("Enviar la demo").setMessage("Guarda la demo como archivo. Al terminar, toca Bluetooth para elegir quién la recibe.")
                .setPositiveButton("Guardar demo",(d,i)->ui.files.copyOriginal(t)).setNegativeButton("Cancelar",null).show();
            return;
        }
        ui.skin.dialog().setTitle("Enviar canción").setMessage(t.title+"\n\nSe enviará el archivo original. Para enviar tus cambios de velocidad y tono, usa Exportar en el reproductor.")
            .setPositiveButton("Elegir dispositivo",(d,i)->send(t.uri)).setNegativeButton("Cancelar",null).show();
    }
    void send(Uri uri){
        String mime=ui.getContentResolver().getType(uri);
        if(mime!=null && !mime.startsWith("audio/")){
            ui.toast("Selecciona una pista de audio para enviarla.");return;
        }
        Intent send=new Intent(Intent.ACTION_SEND).setType(mime==null?"audio/*":mime);
        send.putExtra(Intent.EXTRA_STREAM,uri);
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setPackage(OPP);
        if(send.resolveActivity(ui.getPackageManager())==null){
            send.setPackage(null);
            launch(Intent.createChooser(send,"Elige Bluetooth para enviar la pista"));
        }else launch(send);
    }
    private void receive(){
        LinearLayout panel=ui.box(1);ui.pad(panel,14);
        panel.addView(ui.label("En el otro equipo, comparte el archivo por Bluetooth y elige esta tablet. Acepta la transferencia en la notificación de Android.",16,ui.skin.text));
        ui.button(panel,"Hacer visible la tablet (2 min)",()->{
            Intent intent=new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
            intent.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION,120);launch(intent);
        });
        Intent history=new Intent(HISTORY).setPackage(OPP);
        if(!ui.getPackageManager().queryBroadcastReceivers(history,0).isEmpty()){
            ui.button(panel,"Ver archivos recibidos",()->{
                try{ui.sendBroadcast(history);}catch(SecurityException ex){ui.files.pick();}
            });
        }
        ui.button(panel,"Importar desde una carpeta",()->ui.files.pick());
        ui.skin.dialog().lesson(Lesson.RECEIVE).setTitle("Recibir por Bluetooth").setView(panel).setNegativeButton("Listo",null).show();
    }
    private void launch(Intent intent){
        try{ui.startActivity(intent);}catch(ActivityNotFoundException ex){ui.toast("Esta opción no está disponible en el sistema.");}
        catch(SecurityException ex){ui.toast("Android no permitió abrir esta opción de Bluetooth.");}
    }
}
