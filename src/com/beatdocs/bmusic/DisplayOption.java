package com.beatdocs.bmusic;

import android.content.SharedPreferences;

enum DisplayOption {
    ART("Biblioteca","Mostrar miniaturas",true),
    ARTIST("Biblioteca","Mostrar el artista",true),
    DURATION("Biblioteca","Mostrar la duración",true),
    COMPACT("Biblioteca","Usar filas compactas",false),
    COVER("Reproductor","Mostrar la carátula",true),
    EQ("Reproductor","Mostrar acceso al ecualizador",true),
    EXPORT("Reproductor","Mostrar Exportar en Más opciones",true),
    LOOP_HELP("Reproductor","Mostrar indicaciones del tramo A–B",true),
    MIX("Barra superior","Mostrar acceso al mezclador",true),
    LISTS("Barra superior","Mostrar acceso a listas",true),
    ICONS("Barra superior","Usar solo iconos en la barra",false),
    CHORDS("Pantalla de canto","Mostrar acordes sincronizados",true),
    CLOCK("Pantalla de canto","Mostrar tiempo transcurrido y duración",true),
    LIGHTS("Pantalla de canto","Animar las luces al cambiar de frase",true),
    FULL("Pantalla de canto","Abrir maximizada",false);

    final String section,label,key;
    final boolean standard;
    DisplayOption(String section,String label,boolean standard){
        this.section=section;this.label=label;this.standard=standard;key="display.advanced."+name();
    }
    boolean enabled(Studio ui){return ui.prefs.getBoolean(key,standard);}
}

enum DisplayScale {
    NAMES("Biblioteca","Tamaño de los títulos","Pequeño","Normal","Grande"),
    WIDTH("Biblioteca","Ancho del panel en vista dividida","Estrecho","Automático","Amplio"),
    ARTWORK("Reproductor","Tamaño de la carátula","Pequeña","Normal","Grande");
    final String section,label,key;
    final String[] choices;
    DisplayScale(String section,String label,String... choices){
        this.section=section;this.label=label;this.choices=choices;key="display.scale."+name();
    }
    int read(Studio ui){return Math.max(0,Math.min(2,ui.prefs.getInt(key,1)));}
}
