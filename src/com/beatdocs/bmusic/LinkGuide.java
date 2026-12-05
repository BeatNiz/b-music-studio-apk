package com.beatdocs.bmusic;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;

/** Explicit, repeatable pairing lesson shared by the tablet and TV screens. */
final class LinkGuide {
    private static final int NETWORK=1, ACCOUNT=2, FORM=3, ROLES=4, CHECK=5, COMPLETE=6;
    private final AccountRoom room;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable slowSearch=this::showSearchHelp;
    private boolean announcing;
    int step;

    LinkGuide(AccountRoom room){this.room=room;}
    boolean active(){return step!=0;}
    void reset(){main.removeCallbacks(slowSearch);step=0;}

    private LinearLayout page(int next,String title,String description){
        main.removeCallbacks(slowSearch);
        step=next;
        room.page(title,true);
        LinearLayout panel=room.content();
        TextView hint=room.text(panel,description,16);
        hint.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        return panel;
    }
    private void exit(LinearLayout panel){room.button(panel,"Salir del tutorial",room::home);}

    void start(){
        LinearLayout panel=page(NETWORK,"1 de 4 · Conectar a la red",
            "Abre este tutorial en los dos equipos desde Ajustes. Conéctalos a la misma red Wi-Fi o por cable al mismo router.");
        TextView status=room.text(panel,"",15);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        room.button(panel,"Comprobar mi red y continuar",()->{
            try{AccountDiscovery.NetworkRoute.get(room,null);credentials();}
            catch(IOException e){status.setText("BMS todavía no encuentra una conexión local. Revisa el Wi-Fi o el cable y vuelve a pulsar el botón.");}
        });
        exit(panel);
    }
    void credentials(){
        LocalAccount account=room.identity();
        LinearLayout panel=page(ACCOUNT,"2 de 4 · Compartir la cuenta",account==null
            ?"Crea la cuenta en un solo equipo. En el segundo, introduce la clave que muestra el primero."
            :"Este equipo se llama «"+account.device+"». Si el otro aún no tiene la cuenta, abre la clave aquí y escríbela allí en «Vincular a una cuenta».");
        if(account==null){
            room.button(panel,"Crear la cuenta en este equipo",()->room.form(false));
            room.button(panel,"Ya tengo la clave del primer equipo",()->room.form(true));
        }else{
            room.button(panel,"Ver la clave privada",room::showKey);
            room.button(panel,"Continuar a la comprobación",this::roles);
        }
        room.button(panel,"Atrás",this::start);exit(panel);
    }
    void formHint(boolean joining){
        step=FORM;
        room.text(room.content(),joining?"Paso 2 · Escribe los seis grupos de la clave del primer equipo. Ponle a este equipo un nombre que reconozcas en la pantalla."
            :"Paso 2 · Elige un nombre para este equipo. Al crear la cuenta podrás consultar la clave para el segundo equipo.",15);
    }
    void roles(){
        LinearLayout panel=page(ROLES,"3 de 4 · Encontrar el otro equipo",
            "En un equipo pulsa «Anunciar este equipo». En el otro pulsa «Buscar el primer equipo» y selecciona su nombre. Esta comprobación solo intercambia una confirmación.");
        room.button(panel,"Anunciar este equipo",()->check(true));
        room.button(panel,"Buscar el primer equipo",()->check(false));
        room.button(panel,"Atrás",this::credentials);exit(panel);
    }
    private void check(boolean announce){
        step=CHECK;announcing=announce;
        if(announce)room.host("check");else room.search();
        if(step==CHECK)main.postDelayed(slowSearch,20000);
    }
    private void showSearchHelp(){
        if(step!=CHECK)return;
        room.text(room.content(),"Si aún estás esperando, comprueba que ambos equipos tengan esta versión de la guía y la misma clave. Usa una red que permita la comunicación entre dispositivos. Puedes cancelar la comprobación y volver a intentarlo.",15);
    }
    void retry(String reason){
        LinearLayout panel=page(ROLES,"Volver a comprobar la vinculación",reason);
        room.button(panel,"Reintentar",()->check(announcing));
        room.button(panel,"Revisar la cuenta",this::credentials);exit(panel);
    }
    void success(String name){
        LinearLayout panel=page(COMPLETE,"4 de 4 · Vinculación comprobada",
            "«"+name+"» respondió desde la misma cuenta. Para usar la biblioteca, el equipo que tiene las canciones será el emisor. En el otro, elige recibir.");
        room.text(panel,"Transferir guarda una copia en el receptor. Proyectar reproduce allí mientras los equipos siguen conectados.",15);
        room.button(panel,"Terminar tutorial",room::home);
        room.button(panel,"Usar este equipo como emisor",()->{reset();room.chooseMode();});
        room.button(panel,"Usar este equipo como receptor",()->{reset();room.search();});
    }
    void back(){
        switch(step){
            case FORM: case ROLES: credentials();break;
            case ACCOUNT: start();break;
            default: room.home();break;
        }
    }
    void restore(int saved){
        if(saved==0){room.home();return;}
        if(saved==NETWORK){start();return;}
        if(saved>=ROLES&&room.identity()!=null){roles();return;}
        credentials();
    }
}
