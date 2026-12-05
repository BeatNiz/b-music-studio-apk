package com.beatdocs.bmusic;

/** Stable names also identify the saved place in the guide. */
enum Lesson {
    DEMO(Topic.LISTEN,"Abrir la muestra","Toca Abrir demo para preparar «Test track». La canción quedará en pausa."),
    PLAY(Topic.LISTEN,"Escuchar","Toca Reproducir para escuchar la muestra."),
    PAUSE(Topic.LISTEN,"Poner en pausa","Toca el mismo botón para pausar sin perder tu posición. El cuadrado vuelve al inicio. Si la muestra terminó, reprodúcela y vuelve a tocar el botón."),
    SEEK(Topic.LISTEN,"Moverte por la canción","Arrastra el círculo de la barra de tiempo y suéltalo para cambiar de posición."),
    SLOW(Topic.PRACTICE,"Escuchar más despacio","Toca el porcentaje bajo Velocidad y elige Más lenta · 75 %.","Elige 75 % para practicar más despacio con las mismas notas."),
    NORMAL(Topic.PRACTICE,"Recuperar la velocidad","Abre Velocidad otra vez y elige Normal · 100 %.","100 % es la velocidad de la grabación."),
    PITCH(Topic.PRACTICE,"Cambiar de tono","Toca Subir + o − Bajar. Cada toque mueve la canción un semitono, la distancia más pequeña entre dos teclas contiguas del piano."),
    ORIGINAL(Topic.PRACTICE,"Volver al tono original","Toca el valor entre Bajar y Subir. Cuando vuelva a decir Original, habrás recuperado el tono de la grabación."),
    START(Topic.LOOP,"Marcar dónde empieza","Lleva la barra de tiempo al extremo izquierdo y toca el botón de inicio A."),
    END(Topic.LOOP,"Marcar dónde termina","Mueve la barra unos segundos a la derecha y toca el botón de fin B. Los botones muestran los tiempos de inicio y fin."),
    COUNT_IN(Topic.LOOP,"Preparar la entrada","Marca Contar cuatro pulsos antes de cada vuelta. Oirás la cuenta antes de que entre la música."),
    REPEAT(Topic.LOOP,"Escuchar el fragmento","Toca Repetir para oír la cuenta y practicar el tramo que marcaste."),
    SAVE_FRAGMENT(Topic.LOOP,"Guardar tu fragmento","Abre Mis fragmentos, toca Guardar el tramo actual y dale un nombre, por ejemplo Coro. Toca Guardar."),
    OPEN_FRAGMENT(Topic.LOOP,"Volver a practicarlo","En Mis fragmentos, elige el nombre que guardaste y toca Practicar. Se recuperan el tramo, la velocidad, el tono y el metrónomo."),
    RELEASE(Topic.LOOP,"Salir de la repetición","Toca Quitar repetición para seguir hacia el resto de la canción. Ajustar a negras alinea los extremos A y B con el pulso."),
    STOP(Topic.LOOP,"Dejar la muestra en pausa","Toca Pausar. Si la canción ya terminó, puedes pasar al siguiente paso."),
    SEARCH(Topic.LIBRARY,"Buscar por nombre","Toca Buscar. Escribe Test track y confirma la búsqueda.","Escribe parte del título o el nombre del artista y toca Buscar."),
    CLEAR(Topic.LIBRARY,"Volver a todas tus canciones","Toca Quitar filtro para volver a ver la colección. Si ya está completa, toca Todas."),
    SAVE(Topic.LIBRARY,"Guardar en tu repertorio","Toca Guardar en el reproductor. Después encontrarás esta canción en Repertorio."),
    SAVED(Topic.LIBRARY,"Encontrar una favorita","Toca Repertorio para ver las canciones guardadas. Todas vuelve a la colección completa."),
    TRACK_MENU(Topic.LIBRARY,"Ver qué puedes hacer con una pista","Mantén el dedo sobre una canción de la biblioteca hasta que aparezcan sus opciones.","Al editar una pista importada, elige Conservar original y guardar copia para tener ambas versiones. Si eliges Reemplazar, tus listas usarán la nueva versión y el original quedará en la papelera. Para cambiar de formato, elige MP3, M4A o WAV. En las pistas importadas también aparece Mover a la papelera. Si la usas por error, toca Deshacer. Más adelante, abre Opciones de biblioteca (⋮) y elige Papelera para restaurar la pista."),
    EXPLORE(Topic.LIBRARY,"Explorar la colección","En Opciones de biblioteca (⋮), abre Explorar colección para ver otras maneras de encontrar tu música.","Elige artista, álbum, carpeta o género. También puedes actualizar la biblioteca, ver la carátula o abrir un vídeo local."),
    LISTS(Topic.LIBRARY,"Preparar una lista","Toca Listas en la barra superior.","Nueva lista te pide un nombre. Dentro, Añadir la canción seleccionada incorpora la pista del reproductor. Al terminar elige qué sonará después. Temporizador detiene la reproducción al cabo de los minutos que elijas."),
    BEAT(Topic.TOOLS,"Seguir el pulso","Abre Metrónomo en Practicar.","Activa el pulso para esta canción. Detecta el tempo o márcalo con toques. Elige negras para oír un clic por pulso y ajusta su volumen mientras suena la música."),
    KARAOKE(Topic.TOOLS,"Cantar con la letra","Toca la pestaña Karaoke, a la derecha de Reproductor.","Al reproducir, la pantalla de canto sigue la frase actual. Maximizar amplía la vista. Volver al ensayo recupera las herramientas. En Letra → Editar letra, pega una frase por línea. Toca Continuar y luego Reproducir. Toca Marcar esta línea ahora cuando empiece cada frase. Con letra sincronizada, toca Practicar una frase para cantarla en bucle. En Acompañamiento puedes bajar la voz, la batería o el bajo y escuchar una muestra antes de guardar."),
    MARKS(Topic.TOOLS,"Marcar una sección o letra","Toca Más opciones y después Secciones y letras.","Añadir sección o letra aquí guarda texto en la posición actual. Luego puedes tocar la marca para saltar al coro o editar la letra."),
    WAVE(Topic.TOOLS,"Ver el sonido de la canción","En Más opciones, toca Ver forma de onda y estimar el pulso. Espera a que se dibuje la onda.","Los picos representan partes fuertes. Toca un punto y elige Ir a la posición. Puedes ampliar la onda y ajustar los límites del fragmento."),
    OPTIONS(Topic.TOOLS,"Preparar el siguiente ensayo","Abre Más opciones de práctica.","Guardar velocidad y tono recuerda los cambios de esta canción. Entrar tras cuatro pulsos da una cuenta de entrada. Ajustar afinación fina mueve el tono en pasos menores que un semitono."),
    EQ(Topic.SOUND,"Escuchar el ecualizador","En Practicar, abre Ecualizador. Si esta salida no ofrece ecualización, puedes saltar el paso.","Toca Escuchar pista y alterna entre Ecualización activa y Sonido original. El interruptor conserva la curva. Pausa la muestra cuando termines."),
    EQ_PROFILE(Topic.SOUND,"Recordar la curva de una canción","Abre Ecualizador y toca Perfiles por canción. Vamos a ver cómo guardar la curva de Test track."),
    IMPORT(Topic.FILES,"Traer música a la tablet","En Biblioteca, abre Importar / exportar y toca Añadir a mi biblioteca.","Elige Audio del dispositivo y mantén pulsado un archivo para seleccionar varios. Al terminar, toca Añadir a una lista para organizarlos juntos. Si ya tienes la pista, usa Letra o gráficos para añadir un LRC, TXT, SRT, VTT o CDG. Para un KAR, MIDI con letra o ZIP con MP3 y CDG, elige Canción de karaoke y luego Abrir karaoke. Para traer audio de YouTube, elige Audio de YouTube."),
    EXPORT(Topic.EXPORTS,"Exportar una canción con su sonido","En Practicar, abre Más opciones y elige Exportar pista o fragmento.","La casilla Aplicar ecualizador empieza desmarcada. Márcala para incluir la curva actual en el WAV. Para ensayar sin crear un archivo, toca Cancelar. Si continúas, la copia completa se guarda en Modificadas."),
    EXPORT_AB(Topic.EXPORTS,"Exportar solo de A a B","Abre Más opciones → Exportar pista o fragmento y elige Fragmento A–B · WAV.","A y B delimitan la parte que se guarda con la velocidad y el tono actuales. Aplicar ecualizador también es opcional aquí. Toca Cancelar para terminar la prueba o Continuar para guardar en Fragmentos."),
    MIX(Topic.RECORD,"Mezclar dos pistas","Toca Mezclador en la barra superior.","Elige un WAV de 16 bits para cada pista. Volumen cambia cuánto se oye. Balance la mueve entre izquierda y derecha. Solo permite escuchar una pista. Escuchar mezcla previsualiza y Exportar WAV guarda el resultado."),
    VOICE(Topic.RECORD,"Afinar y grabar","En Practicar, toca Afinación y voz.","En Practicar entonación, elige una nota, escucha el ejemplo y cántala. El afinador también permite cantar libremente. Grabar ejercicio y Detener guardan una toma del micrófono. Para grabarte con una canción, abre Karaoke y toca Grabar mi voz."),
    SETTINGS(Topic.WIRELESS,"Dejar la app a tu gusto","Abre Ajustes en la barra superior.","Elige Claro u Oscuro, ajusta los sonidos de interacción, la pantalla y la reproducción al tocar una canción. El tema se ve al elegirlo. Con Volver a empezar el tutorial puedes repetir la guía desde el primer paso.");

    enum Topic {
        LISTEN("Tu primera canción"), PRACTICE("Velocidad y tonalidad"), LOOP("Repetir un fragmento"),
        LIBRARY("Biblioteca y listas"), TOOLS("Herramientas de ensayo"), SOUND("Ecualizador y perfiles"), FILES("Importar pistas y karaoke"), EXPORTS("Exportar canciones y fragmentos"),
        RECORD("Mezcla, voz y afinación"), WIRELESS("Ajustes");
        final String title;
        Topic(String title){this.title=title;}
    }
    final Topic topic;
    final String title,instruction,tip;
    Lesson(Topic topic,String title,String instruction){this(topic,title,instruction,null);}
    Lesson(Topic topic,String title,String instruction,String tip){
        this.topic=topic;this.title=title;this.instruction=instruction;this.tip=tip;
    }
    boolean demoExercise(){return topic==Topic.LISTEN || topic==Topic.PRACTICE || topic==Topic.LOOP || topic==Topic.SOUND || topic==Topic.EXPORTS;}
    boolean needsTrack(){return demoExercise() || topic==Topic.TOOLS || this==SAVE || this==EXPORT;}
    boolean library(){return topic==Topic.LIBRARY && this!=SAVE || this==IMPORT;}
    boolean guidedVisit(){return tip!=null && this!=SEARCH && this!=SLOW && this!=NORMAL;}
}
