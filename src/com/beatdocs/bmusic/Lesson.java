package com.beatdocs.bmusic;

/** Stable names also identify the saved place in the guide. */
enum Lesson {
    DEMO(Topic.LISTEN,"Abrir la muestra","Toca Abrir demo para preparar «Estudio en La menor». La canción quedará en pausa."),
    PLAY(Topic.LISTEN,"Escuchar","Toca Reproducir para escuchar la muestra."),
    PAUSE(Topic.LISTEN,"Poner en pausa","Toca Pausar para detener la música en ese punto. Si la muestra ya terminó, toca Reproducir y luego Pausar."),
    SEEK(Topic.LISTEN,"Moverte por la canción","Arrastra el círculo de la barra de tiempo y suéltalo para cambiar de posición."),
    SLOW(Topic.PRACTICE,"Escuchar más despacio","Toca el porcentaje bajo Velocidad y elige Más lenta · 75 %.","Elige 75 % para practicar más despacio con las mismas notas."),
    NORMAL(Topic.PRACTICE,"Recuperar la velocidad","Abre Velocidad otra vez y elige Normal · 100 %.","100 % es la velocidad de la grabación."),
    PITCH(Topic.PRACTICE,"Cambiar de tono","Toca Subir + o − Bajar. Cada toque mueve la canción un semitono, la distancia más pequeña entre dos teclas contiguas del piano."),
    ORIGINAL(Topic.PRACTICE,"Volver al tono original","Toca Restablecer entre Bajar y Subir para recuperar las notas originales."),
    START(Topic.LOOP,"Marcar dónde empieza","Lleva la barra de tiempo al extremo izquierdo y toca Marcar inicio."),
    END(Topic.LOOP,"Marcar dónde termina","Mueve la barra unos segundos a la derecha y toca Marcar fin. Los botones muestran los tiempos de inicio y fin."),
    REPEAT(Topic.LOOP,"Escuchar el fragmento","Toca Repetir. Oirás solo el tramo que acabas de marcar."),
    RELEASE(Topic.LOOP,"Salir de la repetición","Toca Quitar repetición para seguir hacia el resto de la canción."),
    STOP(Topic.LOOP,"Dejar la muestra en pausa","Toca Pausar. Si la canción ya terminó, puedes pasar al siguiente paso."),
    SEARCH(Topic.LIBRARY,"Buscar por nombre","Toca Buscar. Escribe Estudio y confirma la búsqueda.","Escribe parte del título o el nombre del artista y toca Buscar."),
    CLEAR(Topic.LIBRARY,"Volver a todas tus canciones","Toca Quitar filtro para volver a ver la colección. Si ya está completa, toca Todas."),
    SAVE(Topic.LIBRARY,"Guardar en tu repertorio","Toca Guardar en el reproductor. Después encontrarás esta canción en Repertorio."),
    SAVED(Topic.LIBRARY,"Encontrar una favorita","Toca Repertorio para ver las canciones guardadas. Todas vuelve a la colección completa."),
    EXPLORE(Topic.LIBRARY,"Explorar la colección","Abre Explorar para ver otras maneras de encontrar tu música.","Elige artista, álbum, carpeta o género. También puedes actualizar la biblioteca, ver la carátula o abrir un vídeo local."),
    LISTS(Topic.LIBRARY,"Preparar una lista","Toca Listas en la barra superior.","Nueva lista te pide un nombre. Dentro, Añadir la canción seleccionada incorpora la pista del reproductor. Orden de reproducción y Temporizador controlan qué ocurre al terminar."),
    BEAT(Topic.TOOLS,"Seguir el pulso","Abre Metrónomo en Practicar.","Activa el pulso para esta canción. Puedes detectar su tempo, marcarlo con toques o elegir los pulsos por minuto (BPM). El clic sigue la velocidad de práctica."),
    MARKS(Topic.TOOLS,"Marcar una sección o letra","Toca Más opciones y después Secciones y letras.","Añadir sección o letra aquí guarda texto en la posición actual. Luego puedes tocar la marca para saltar al coro o editar la letra."),
    WAVE(Topic.TOOLS,"Ver el sonido de la canción","En Más opciones, toca Ver forma de onda y estimar el pulso. Espera a que se dibuje la onda.","Los picos representan partes fuertes. Toca un punto y elige Ir a la posición. Puedes ampliar la onda y ajustar los límites del fragmento."),
    OPTIONS(Topic.TOOLS,"Preparar el siguiente ensayo","Abre Más opciones de práctica.","Guardar velocidad y tono recuerda los cambios de esta canción. Entrar tras cuatro pulsos da una cuenta de entrada. Ajustar afinación fina mueve el tono en pasos menores que un semitono."),
    EQ(Topic.TOOLS,"Ajustar cómo suena","Abre Ecualizador junto a Reproducir. Si tu salida de audio no lo ofrece, toca Saltar.","Elige un ajuste de sonido o Personalizar bandas para modificar graves y agudos. Desactivado recupera el sonido sin ecualizar."),
    IMPORT(Topic.FILES,"Traer música a la tablet","Abre Importar en Mi biblioteca.","Si el archivo ya está en la tablet, elige Descargas, Música u otra carpeta. Al importar se guarda una copia. Abrir canción la prepara para escuchar."),
    EXPORT(Topic.FILES,"Guardar o compartir una copia","Toca Exportar junto a Reproducir.","El original conserva su formato. El WAV de práctica incluye la velocidad y el tono actuales de toda la canción. Después puedes elegir Compartir o Bluetooth."),
    MIX(Topic.RECORD,"Mezclar dos pistas","Toca Mezclador en la barra superior.","Elige un WAV de 16 bits para cada pista. Volumen cambia cuánto se oye. Balance la mueve entre izquierda y derecha. Solo permite escuchar una pista. Escuchar mezcla previsualiza y Exportar WAV guarda el resultado."),
    VOICE(Topic.RECORD,"Afinar y grabar","Toca Voz para conocer el afinador y la grabadora.","En Practicar entonación, elige una nota, escucha el ejemplo y cántala. El afinador también permite cantar libremente. Grabar voz inicia una toma y Detener la guarda. Para cantar con una canción usa auriculares. La toma guarda el sonido del micrófono."),
    BLUETOOTH(Topic.WIRELESS,"Escuchar en una bocina","Toca Bluetooth en la barra superior.","Conectar bocina o audífonos abre los ajustes de Android. Elige el dispositivo, vuelve y toca Reproducir. Enviar la canción actual permite entregar el archivo original a otro equipo."),
    RECEIVE(Topic.WIRELESS,"Recibir una canción","En Bluetooth, toca Recibir una pista.","Si el otro equipo no encuentra la tablet, toca Hacer visible la tablet. Acepta el envío en la notificación de Android y abre Ver archivos recibidos para importar la canción."),
    SETTINGS(Topic.WIRELESS,"Dejar la app a tu gusto","Abre Ajustes en la barra superior.","Elige Claro u Oscuro, ajusta los sonidos de interacción, la pantalla y la reproducción al tocar una canción. El tema se ve al elegirlo. Guardar lo conserva y Cancelar recupera el anterior.");

    enum Topic {
        LISTEN("Tu primera canción"), PRACTICE("Velocidad y tonalidad"), LOOP("Repetir un fragmento"),
        LIBRARY("Biblioteca y listas"), TOOLS("Herramientas de ensayo"), FILES("Importar y exportar"),
        RECORD("Mezcla, voz y afinación"), WIRELESS("Bluetooth y ajustes");
        final String title;
        Topic(String title){this.title=title;}
    }
    final Topic topic;
    final String title,instruction,tip;
    Lesson(Topic topic,String title,String instruction){this(topic,title,instruction,null);}
    Lesson(Topic topic,String title,String instruction,String tip){
        this.topic=topic;this.title=title;this.instruction=instruction;this.tip=tip;
    }
    boolean demoExercise(){return topic==Topic.LISTEN || topic==Topic.PRACTICE || topic==Topic.LOOP;}
    boolean needsTrack(){return demoExercise() || topic==Topic.TOOLS || this==SAVE || this==EXPORT;}
    boolean library(){return topic==Topic.LIBRARY && this!=SAVE || this==IMPORT;}
    boolean guidedVisit(){return tip!=null && this!=SEARCH && this!=SLOW && this!=NORMAL;}
}
