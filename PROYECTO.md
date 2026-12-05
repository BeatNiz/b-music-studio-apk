# B-Music Studio 0.69

Aplicación local para practicar, escuchar y mezclar en Android. El dispositivo de referencia es la Lenovo TB336FU con Android 16. Esta edición requiere Android 11 o posterior. El instalador vigente está en `entrega/B-Music Studio.apk`. La aplicación conserva el repertorio y los puntos A–B de la versión anterior al actualizar con la misma firma.

El logo original está en `artwork/logo-bms.png`. Se usa en el lanzador, la barra superior, los diálogos y la notificación. Los temas claro y oscuro usan carbón, oro y plata. En **Ajustes → Sonido**, la opción **Sonidos de interacción** permite usar o silenciar los sonidos táctiles de Android. El metrónomo se controla desde cada canción.

En el reproductor, marca A y B y activa la repetición para ensayar ese tramo. Con la cuenta de entrada desactivada y la velocidad fija, la música vuelve a A sin reiniciar la salida de audio.

## Importar y exportar archivos

Al volver a BMS, toca **Continuar** para recuperar el último ensayo en pausa. Si marcaste un tramo A–B, volverás a A con la velocidad y la repetición que usabas. Para una canción sin tramo, volverás a la posición guardada. Toca **Reproducir** cuando estés listo.

Desde **Biblioteca → Importar / exportar → Añadir a mi biblioteca → Audio del dispositivo**, mantén pulsado el primer archivo en el selector de Android y toca las demás pistas. Se guardan copias en **Importadas**. En el reproductor, **Practicar → Más opciones → Exportar pista o fragmento** permite guardar el original en una ubicación elegida, la práctica en Modificadas y el tramo A–B en Fragmentos. Para sacar una copia de la biblioteca, mantén pulsada la pista y elige **Exportar archivo…**.

**Importar → Letra o gráficos** asocia un archivo LRC, TXT, SRT, WebVTT o CDG con la canción que indica el menú. También hay botones **Importar letra** y **Exportar letra** en Karaoke. Al importar puedes revisar la letra antes de aplicarla. LRC conserva los tiempos y TXT guarda las palabras. Las letras que todavía se están sincronizando se pueden guardar como TXT. En **Importar → Canción de karaoke**, elige un KAR/MID con letra o un ZIP con una sola pareja MP3+CDG del mismo nombre. Después pulsa **Abrir karaoke**.

Al terminar la importación puedes añadir todas las pistas válidas a una lista existente o crear una lista de ensayo. También puedes hacerlo manteniendo pulsada una pista. Volver a importar un audio con el mismo nombre y contenido reutiliza la copia existente. El menú **⋮** junto a **Importar** reúne Explorar colección, Gestión de biblioteca y Papelera.

En **Repetir un fragmento → Ajustar A y B a las negras**, puedes acercar cada extremo al pulso, moverlo una negra o activar la alineación para nuevas marcas. **Aplicar** guarda la selección por canción.

Las copias editadas se agrupan con su canción en Biblioteca. Toca la fila para abrir una versión. Mantén pulsada una pista y elige **Organizar versiones** para asociar o separar archivos anteriores. Las listas de ensayo conservan el orden y la versión elegidos.

**Mis fragmentos → Rutina por secciones** guarda una secuencia por canción. Añade tramos A–B o fragmentos guardados, ordena las secciones y elige sus vueltas, velocidad inicial e incremento por vuelta.

En Karaoke, abre **Letra → Tiempos por palabra** para elegir la frase y la palabra. Puedes escuchar el pasaje, marcar el inicio y el fin o ajustarlos en pasos de 50 ms. Los tiempos se conservan al exportar LRC.

**Calibrar voz** en Karaoke, o **Calibrar tomas de voz** en Afinación y voz, mide cuatro pulsos con el micrófono y guarda una compensación por salida. Puedes afinarla en pasos de 10 ms. BMS aplica el valor a las nuevas grabaciones con acompañamiento, incluidos los fragmentos para comparar tomas.

## Gestión de biblioteca

Los archivos nuevos se organizan dentro de Música/B-Music Studio: **Descargadas** para YouTube, **Importadas** para copias locales, **Fragmentos** para recortes, **Modificadas** para acompañamientos, mezclas y conversiones, y **Karaokes** para canciones y letras importadas. Si Android restringe la escritura pública de documentos de karaoke, BMS los guarda en su almacenamiento privado y los muestra en Karaokes. Las pistas de versiones anteriores conservan su ubicación.

En Biblioteca abre **Gestión de biblioteca** para navegar por carpetas, ver archivos ocultos, renombrar y mover pistas o acceder a la papelera. Desde **Ajustes → Biblioteca** puedes activar la agrupación por categorías.

## Guardar una edición

Al guardar cambios de una pista importada, **Conservar original y guardar copia** mantiene ambas versiones. **Reemplazar** pide confirmación, vincula la edición con las listas que usaban esa pista y envía el audio anterior a la papelera después de generar la nueva versión. Restaurarlo devuelve el anterior a la biblioteca como otra pista. En una mezcla puedes elegir qué entrada reemplazar. La demo integrada solo admite copias. Escuchar una muestra del acompañamiento o cambiar la velocidad durante la reproducción no reemplaza ningún archivo.

## Ensayo en pantalla adaptable

Al reproducir desde una lista, el panel de biblioteca muestra su orden de ensayo. El botón **Biblioteca** abre y cierra el panel de la sección activa. Reproductor muestra audios. Karaoke muestra canciones con letra o gráficos, documentos de karaoke y videos de ensayo. Atrás cierra Karaoke y, desde el reproductor, recupera la carpeta o lista de origen. Al salir de una letra con cambios puedes guardar un borrador por canción, descartarlo o seguir editando.

## Trabajos y respaldo portátil

Las descargas de YouTube, las conversiones de formato y las separaciones completas se procesan una por vez en un servicio de Android. Puedes salir de BMS o apagar la pantalla. La notificación muestra la etapa actual y permite cancelar. Desde **Gestión de biblioteca → Trabajos de audio** puedes consultar el estado y reintentar un trabajo interrumpido. El archivo se añade a su carpeta al terminar. Si pediste reemplazar el original, BMS completa ese paso al volver a la app.

En **Gestión de biblioteca → Respaldo portátil…** elige un ZIP con los audios o uno de ajustes, listas y letras. Mantén BMS abierta hasta que termine la copia o la restauración. El ZIP conserva el contenido de las carpetas gestionadas, los favoritos, marcas A–B, fragmentos, ajustes por canción, letras y gráficos asociados. La modalidad sin audio conserva los documentos de karaoke y permite vincular audios existentes por contenido al restaurar. La papelera queda fuera del respaldo. La restauración conserva los ajustes preexistentes y añade las listas distintas con otro nombre si hay conflicto.

## Descargas y conversiones en la Lenovo

En **Biblioteca → Importar / exportar → Añadir a mi biblioteca → Audio de YouTube**, pega el enlace a un video público. BMS selecciona la mejor pista de audio disponible y la guarda en Descargadas. Puedes conservar el audio original o activar la conversión a MP3 de alta calidad. Para convertir una pista de la biblioteca, mantenla presionada y elige **Convertir formato…**. Puedes guardar MP3, M4A o WAV.

Esta edición ARM64 incluye los ejecutables y bibliotecas para Android de youtubedl-android 0.19.0, yt-dlp 2026.11.23 y yt-dlp-ejs 0.8.0. Los prepara en el almacenamiento privado de la app la primera vez. La conversión de pistas locales funciona sin Internet. La descarga requiere acceso al video desde la red de la tablet.

## Mezclar partes y seguir acordes

En **Karaoke → Acompañamiento → Mezclar o quitar instrumentos → Mezclar las cuatro partes**, elige el tramo de ensayo (hasta 30 segundos) o la canción completa (hasta 30 minutos). Tras la preparación local, pulsa **Escuchar mezcla**. Ajusta el volumen de voz, batería, bajo y resto del acompañamiento mientras suenan. **Solo** permite escuchar una o varias partes y **Silenciar** quita su sonido. Los volúmenes se recuerdan por canción. El mezclador reproduce en bucle y no crea una copia exportada.

En **Karaoke → Ensayo → Acordes**, elige **Detectar acordes de la pista** para analizar el audio localmente. Toca una sugerencia para corregirla o eliminarla antes de guardar. N.C. señala pasajes sin un acorde estable identificado. También puedes marcar el acorde en la posición actual, en la tonalidad original. Toca una marca guardada para corregirla o eliminarla. El ensayo y la pantalla de canto muestran el acorde vigente y el siguiente; el cambio de semitonos transpone también los bajos de acordes como G/B.

## Acompañamientos de práctica

En **Karaoke → Acompañamiento** (o **Pista de apoyo** en ventanas estrechas), selecciona voz, bajo o batería y el volumen de esa parte. Marca A y B en el reproductor para probar hasta 30 segundos, o guarda la canción completa en **Modificadas**. La tablet separa el audio sin conexión con los modelos Open-Unmix HQ cuantizados. El máximo por canción completa es de 30 minutos.

La app procesa en bloques estéreo a 44,1 kHz y conserva en su caché privada hasta 256 MiB de partes para reutilizar al cambiar el volumen. Borrar la caché desde los ajustes de Android elimina las partes calculadas. Los originales y los acompañamientos de la biblioteca se guardan por separado.

## Práctica de entonación

En **Voz → Practicar entonación**, elige una nota y su octava. **Escuchar el piano** reproduce la nota en un piano de cola Yamaha C5. Las 48 notas, de Do2 a Si5, están incluidas en el APK y funcionan sin conexión. Los créditos y la licencia de las muestras se encuentran en `assets/piano/CREDITOS.txt`. Toca **Cantar la nota** y sostén una vocal. La pantalla indica si debes subir o bajar la voz. El ejercicio reconoce un segundo seguido dentro de ±25 centésimas de semitono y detiene el micrófono. Puedes repetir el intento o elegir otra nota. Esta práctica usa el micrófono en vivo y no crea una grabación.

Las listas y los canales del mezclador conservan las pistas temporalmente ausentes. Cuando Android vuelve a indexar un archivo en la misma ruta, la app actualiza la biblioteca. También puedes hacerlo desde **Explorar → Actualizar biblioteca**. Las listas mantienen el lugar de las pistas ausentes al reordenar las disponibles. En el mezclador puedes esperar a que una pista vuelva o elegir **Vacía** si quieres prescindir de ese canal.

## Estudio MIDI

La pestaña **MIDI** tiene su propia biblioteca. Importa una copia desde el selector de Android o crea una canción. El editor acepta SMF 0 y 1 con división musical PPQ, hasta 128 pistas, 120 000 eventos y 2 MiB. Elige pista, canal, sonido inicial y tempo. Para crear una frase, indica la nota, su intensidad, el pulso de inicio y su duración en negras. Selecciona una nota para modificarla o quitarla. Los cambios de tempo y programa posteriores al inicio y los demás eventos se conservan en el archivo. El canal 10 usa percusión.

**Guardar copia** conserva las dos versiones. **Guardar cambios** actualiza el archivo en la biblioteca privada de BMS previa confirmación. **Exportar .mid** permite elegir una ubicación externa antes de desinstalar la aplicación o para usar el archivo en otro secuenciador. **Papelera MIDI** permite restaurar archivos. Los controles y el editor de eventos son nativos de Android. MidiDriver 1.29 sintetiza el banco General MIDI con Sonivox EAS en la tablet, incluso sin conexión. El archivo MIDI contiene las instrucciones musicales y puede sonar distinto con otro sintetizador.

**SongParts** abre su catálogo oficial en una pantalla independiente. Elige una versión y usa la descarga que ofrece la página. Si la página no permite la transferencia en el navegador integrado, abre **Navegador**, descarga el archivo y vuelve a **Importar descarga**.

## Tutorial guiado

En la bienvenida, **Empezar** abre el recorrido desde el principio y **Elegir un tema** lleva al índice. Si ya usaste la app, abre **Ajustes** y busca la tarjeta **Tutorial**. El recuadro señala el control de cada ejercicio. En los paneles encontrarás una indicación junto a los controles reales. Usa **Anterior** para repetir, **Saltar** para pasar al siguiente ejercicio y **Salir** para guardar tu lugar. Al volver a abrir la app, **Continuar o elegir un tema** recupera el paso guardado.

En **Ajustes → Tutorial → Continuar o elegir un tema → Elegir un tema** puedes entrar directamente a **Ecualizador y perfiles** o **Exportar canciones y fragmentos**. Ambos recorridos usan **Test track**. Puedes cancelar el formulario de perfil o la confirmación de WAV para ensayar sin guardar nada.

## Importar y exportar canciones

En **Biblioteca → Importar / exportar → Añadir a mi biblioteca**, elige un archivo de Descargas, Música, otra carpeta de la tablet o una aplicación que ofrezca audio. También puedes elegir B-Music Studio al compartir un audio desde otra app. Una copia se guarda en `Music/B-Music Studio/Importadas`. **Abrir canción** la deja lista en el reproductor.

En el reproductor, **Practicar → Más opciones → Exportar pista o fragmento → Pista de audio original** abre el selector de Android para guardar una copia en su formato de origen. **Canción con velocidad y tono actuales · WAV** procesa la canción completa desde MP3 o WAV PCM de 16 bits y guarda el resultado en `Music/B-Music Studio`. Al terminar, **Compartir** abre el selector de Android. Puedes conservar ambas versiones.

## Audio y archivos por Bluetooth

Empareja la bocina o los audífonos desde los ajustes de Android. BMS utiliza la salida multimedia del sistema. Para enviar un archivo exportado, pulsa **Compartir** y elige un destino disponible en Android. Desde Archivos puedes compartir una o varias pistas con B-Music Studio para importarlas.

## Ajustes

En **Ajustes**, toca **Claro** u **Oscuro** para ver el cambio en la biblioteca, el reproductor y el panel abierto. Puedes alternar los temas antes de decidir. **Guardar** confirma la elección. **Cancelar**, Atrás o tocar fuera recuperan el tema guardado.

- **Mantener la pantalla encendida mientras uso la app** evita la suspensión mientras B-Music Studio está visible. Por defecto se respeta el tiempo de espera de Android.
- **Reproducir al seleccionar una canción** viene activado. Si lo desactivas, tocar una canción en la biblioteca la deja preparada y puedes iniciar la escucha con **Reproducir**. Los botones de reproducción de listas siguen iniciando sus pistas.

Las preferencias se guardan en la tablet. El tema inicial es claro.

## Interfaz

Los menús y diálogos usan controles nativos de B-Music Studio con el tema elegido. Puedes cerrar un menú con la × o con Atrás. Los avisos breves aparecen en la parte inferior de la ventana activa.

En horizontal, la biblioteca y el reproductor pueden compartir la pantalla. Karaoke distribuye la letra y sus herramientas en dos columnas cuando caben. En ventanas estrechas, coloca el escenario encima de las herramientas y permite elegir Letra, Ensayo o Voz. El reproductor compacto agrupa los controles en Pista, Práctica y Tramo A–B. Cuando hay altura disponible, aparecen accesos directos a Secciones y letras y Forma de onda. En Karaoke, Estilo de letra y Exportar letra también pueden abrirse directamente desde el panel Letra. En el ensayo y la pantalla de canto, ▶ y ⏸ comparten botón. Pausar conserva la posición. El cuadrado detiene y vuelve al inicio. Las flechas dobles saltan diez segundos y las flechas con barra navegan entre frases sincronizadas. En el Reproductor, las flechas con barra cambian de pista en el orden de la lista activa o de la biblioteca. Al cambiar de pista se mantiene el estado de pausa o reproducción. En vertical, las pestañas Biblioteca y Reproductor permiten cambiar de vista. Atrás devuelve del reproductor a la biblioteca en vertical. **Buscar** abre el teclado para escribir un título o artista. **Quitar filtro** recupera la colección que estabas viendo. **Guardar** añade la canción al repertorio y **En repertorio** la quita. La pantalla de reproducción muestra la carátula local cuando está disponible. Las ilustraciones alternativas y los iconos están incluidos en el APK.

En **Practicar → Metrónomo**, activa el pulso para la canción seleccionada. La muestra integrada es «Test track». **Detectar tempo** pausa la reproducción y analiza los ataques del audio en la tablet. Un clasificador ligero evalúa la regularidad del pulso. El análisis puede terminar a los 12 segundos de audio si dos tramos concuerdan en tempo y fase, o explorar hasta el primer minuto. Si este análisis rápido resulta ambiguo, Beat This! small0 examina la canción por bloques en la Lenovo. También puedes elegir **Seguir las negras de la canción** para analizar una interpretación con cambios de tempo. BMS guarda las posiciones de las negras aceptadas para reutilizarlas en reproducción, fragmentos y forma de onda. El BPM mostrado en este modo es orientativo. En pasajes sin marcas fiables el clic guarda silencio. Elegir un tempo o alinear el pulso manualmente vuelve al metrónomo de tempo fijo. La ventana de análisis permite cancelar. Puedes activarlo también en **Karaoke → Acompañamiento → Mezclar o quitar instrumentos → Detectar tempo y activar metrónomo**. También puedes elegir los BPM, marcarlos con toques o alinear un pulso con la posición actual. Cada pista recuerda sus ajustes. El clic acompaña la reproducción y sigue los cambios de velocidad. Para repetir un pasaje, mueve la barra al inicio y toca **Marcar inicio**. Haz lo mismo con **Marcar fin** y toca **Repetir**. El fragmento incluye A y termina justo antes de B. Si A coincide con una negra, ese clic abre cada vuelta, también después de la cuenta previa. **Quitar repetición** permite seguir escuchando la canción. Listas y Mezclador están en la barra superior. Karaoke tiene su propia pestaña a la derecha de Reproductor. Al reproducir se abre la pantalla de canto con desplazamiento de letras. Toca una frase para ensayarla, Maximizar o Contraer para ajustar la vista, o Volver al ensayo para recuperar las herramientas. Afinación y voz está en Practicar.

En la GT-P5110 se comprobó la navegación en ambas orientaciones. En ventanas de 21,9 s con «Orinoco Flow» al 100 %, la CPU media de la app fue de 13,9 % de un núcleo con tono original y de 66,3 % a −2 semitonos. El PSS máximo muestreado fue de 22,4 y 24,3 MiB, respectivamente. AudioFlinger registró cero escrituras retrasadas en ambas ventanas y el motor de tono registró cero vaciados. Las barras responden al dedo durante el arrastre; durante la reproducción, la posición visible se actualiza por segundo.

## Uso en la tablet

- **Explorar** filtra por artista, álbum, género o carpeta y permite buscar por título o artista. Desde aquí se puede consultar la carátula del álbum y abrir un vídeo local para verlo o escuchar su audio. Los formatos de reproducción dependen del decodificador instalado.
- **Listas y reproducción** crea y edita listas, cambia el orden y permite escoger canción siguiente, repetición o aleatorio. Incluye temporizador de 5, 15, 30 o 60 minutos. Durante la escucha aparecen controles de pausa y siguiente en la notificación. Al volver desde Inicio se recupera la misma pista.
- **Velocidad** ajusta del 25 al 250 %. **Bajar / Subir** cambia hasta doce semitonos en cada dirección. En **Más opciones** hay ajuste fino de −99 a +99 cents. Para conservar tempo y tono al volver a la canción, selecciona **Guardar velocidad y tono de esta canción**.
- **Más opciones → Secciones y letras** guarda texto en la posición actual. Al reproducir se muestra la línea correspondiente. Cada marca permite saltar a su posición, editarla o eliminarla.
- **Forma de onda** muestra los picos y el pulso estimado. Toca la onda, amplía hasta ×64 y fija A/B o ajusta la selección al pulso. **Metrónomo** permite introducir BPM o marcarlos con toques y alinear la cuadrícula a la posición de la pista. La cuenta de entrada se inicia desde **Más opciones → Entrar tras cuatro pulsos**.
- **Practicar → Más opciones → Exportar pista o fragmento** procesa la canción completa con tempo, semitonos y cents. Usa MP3 o WAV PCM de 16 bits como fuente. En **Practicar → Ecualizador**, escucha la canción, compara el sonido original con un perfil, ajusta cada frecuencia en dB o vuelve a cero. En **Perfiles por canción** puedes guardar una curva con nombre, vincularla a varias canciones o guardar una curva solo para la pista actual. Al editar las bandas de una canción vinculada, pasa a tener una curva propia. **Quitar asociación** recupera el ajuste general. La cantidad y el rango de las bandas dependen del dispositivo. Marca **Aplicar ecualizador** al exportar la canción o el fragmento A–B para incluir la curva actual en el WAV. La casilla empieza desmarcada en cada exportación. Las copias ecualizadas llevan «EQ» en el nombre. El WAV exportado vuelve a aparecer en la biblioteca.
- **Mezclador** admite dos WAV PCM de 16 bits, mono o estéreo, de 8 a 48 kHz. Cada entrada tiene volumen, balance, silencio y solo. Ambas parten de 0:00 y comparten el reloj de salida. Una pista más corta aporta silencio al terminar. Si sus frecuencias difieren, se interpola la de menor frecuencia. Para preparar un MP3 como pista de mezcla, expórtalo a WAV desde Práctica. Para exportar una pista individual, usa Solo. Los ajustes del mezclador se conservan al salir.
- **Practicar → Afinación y voz** ofrece afinador cromático, frecuencia, desviación en cents y grabación WAV mono a 16 kHz. **Karaoke → Grabar mi voz** reproduce el acompañamiento y guarda la entrada de micrófono. Usa auriculares para aislar la toma. La grabación se añade a la biblioteca y puede abrirse en el mezclador. El ajuste temporal de tomas independientes requiere que sus inicios estén alineados.
- Los archivos de exportación se guardan en **Music/B-Music Studio**. Los WAV incompletos se descartan si se cancela o falla la operación. El usuario inicia las funciones de micrófono expresamente.

## Rendimiento y alcance

El motor nativo reproduce la pista original. Para práctica se decodifica por bloques y se conservan los canales y la frecuencia de muestreo. La versión de Sonic calcula una tabla de coeficientes por relación de remuestreo y la reutiliza en ambos canales. La forma de onda conserva 2048 picos y comparte el detector de tempo del metrónomo. La estimación es orientativa y se puede ajustar manualmente.

Por encima del 150 % se prepara una copia PCM temporal en la caché privada de la aplicación. La primera escucha espera a que termine la preparación. Pausar y reanudar tras prepararla reutiliza esa copia. Cambiar el ajuste o la canción la descarta. El análisis y la exportación ceden tiempo de CPU y trabajan por bloques. En tiempo real, el motor también pasa a preparación previa si detecta tres vaciados del búfer o si su hilo de audio supera el 88 % de un núcleo durante dos ventanas consecutivas de dos segundos. Las salidas WAV reservan margen de almacenamiento durante la escritura.

Los tres archivos de Resources identificados con los nombres de Riff Studio, Lark Player y Moises tienen el mismo SHA-256, `F72B9F1BAE2D58E4B91651BD4CA410FA60F11D6915510515FFE88EF6861BB32C`. Su manifiesto identifica Aptoide. La implementación usa la especificación funcional y las dependencias indicadas en licencias. Esta edición exporta WAV. Quedan fuera de esta edición los codificadores MP3/FLAC, la extracción de vídeo a archivo, el fundido entre canciones y la transición sin interrupción garantizada. El proyecto excluye separación automática de instrumentos y transcripción automática.

## Mediciones de la integración en la GT-P5110

Se usó ADB en Android 4.0.3. Para CPU se tomó la diferencia de ticks de usuario y sistema del proceso a 100 Hz, dividida por el tiempo de la muestra. El 100 % equivale a un núcleo. La RAM es el mayor PSS de la app muestreado en cada ventana, en MiB. AudioFlinger cuenta escrituras retrasadas a nivel del sistema. En reproducción PCM en tiempo real se vigiló además el cabezal de lectura frente a los fotogramas enviados.

| Orinoco Flow | Ventana | CPU app | CPU mediaserver | RAM app | Nuevas escrituras retrasadas |
|---|---:|---:|---:|---:|---:|
| 100 %, +0 semitonos | 12.9 s | 15.4 % | 20.1 % | 18.9 MiB | 0 |
| 100 %, -2 semitonos | 12.9 s | 66.0 % | 9.9 % | 21.0 MiB | 0 |
| 100 %, +2 semitonos | 13.1 s | 60.8 % | 8.9 % | 21.0 MiB | 0 |
| 25 %, +0 semitonos | 12.9 s | 45.7 % | 11.4 % | 21.7 MiB | 0 |
| 250 %, reproducción preparada | 21,2 s | 12,3 % | 13,8 % | 21,8 MiB | 0 |

A 250 %, preparar la canción de 4:31 tomó 172,5 s y 18,3 MiB de caché. Durante la preparación la app promedió 75,6 % de un núcleo y alcanzó 21,7 MiB de PSS muestreado. El procesamiento directo anterior alcanzaba 95,0 % en una ventana de 16 s. Las pasadas de aproximadamente 46 s a −2 y +2 semitonos promediaron 63,2 % y 62,3 % de un núcleo, respectivamente, con cero vaciados detectados. En 0.3 estas pasadas rondaban el 99 %. Las medidas son de esta tablet y estas pistas. Los contadores no detectan todos los defectos audibles.

El mezclador reprodujo los 20 s completos de dos entradas de la demo a 22,05 kHz. En una ventana de 13 s promedió 11,0 % de CPU de la app y 14,3 % de mediaserver, con 23,7 MiB de PSS de la app, cero vaciados y cero escrituras retrasadas. En la tablet, la forma de onda identificó 96 BPM en la demo de 96 BPM.

Se compararon en la PC los 441 024 fotogramas de una mezcla estéreo exportada en la tablet. Con la demo en ambos canales, paneos opuestos y ganancias de 50 % y 25 %, todas las muestras coincidieron con los valores esperados. Otra exportación transformó 20,001 s en 15,993 s al 125 % y subió la nota inicial de 220 a 233 Hz a +1 semitono. Se verificó por separado la conversión de 16 a 44,1 kHz con 11 139 fotogramas, incluidos los límites de bloques y el final de entrada.

Se comprobó el avance de la canción y el servicio activo al volver desde Inicio. El detector del afinador se contrastó con silencio y tonos sintéticos de 82, 220, 440 y 784 Hz en la PC. La prueba de integración no incluyó una interpretación vocal real ni captura analógica de la salida.

## Compilación de prueba
Ejecutar build.ps1 en PowerShell con Python 3, JDK 17 y Android SDK (plataforma 34 y build-tools 34.0.0). La configuración del script usa las instalaciones disponibles en esta PC. El APK en entrega usa firma v1 para Android 4.0.3. En esta PC, la compilación usa la clave de producción de B-Music Studio si existe la carpeta local de firma. La huella SHA-256 del certificado de producción es `d1581b72b1d27f94118176223616a2c22b129854e4d153ede1697e3656e2f850`. Para actualizar esta edición en Android 4.0.3 hay que conservar la misma clave. La contraseña local está protegida con DPAPI del usuario de Windows. Para trasladar la firma a otra PC se necesitan el archivo PKCS#12 y su contraseña recuperada bajo la cuenta original. En una copia del proyecto sin la carpeta de firma, el script usa la firma de prototipo.

## Historial del prototipo 0.3

Los siguientes resultados y decisiones corresponden al prototipo anterior.

### Módulos y decisiones
- Track consulta MediaStore en segundo plano y entrega objetos con título, artista y URI. La demo original se genera con Python estándar.
- Engine recibe una pista y sus límites A/B. Prepara MediaPlayer de forma asíncrona, gestiona el foco de audio, las búsquedas, el efecto Equalizer por sesión y avisa a Studio cuando cambia el estado. Las búsquedas del reproductor y el temporizador de interfaz no ofrecen precisión a nivel de muestra.
- Studio usa vistas nativas, guarda el repertorio y los límites en SharedPreferences y coordina la sala de práctica.
- El control **Velocidad** permite elegir 75 %, 100 % o 125 %. El modo variable lee MP3 y WAV PCM de 16 bits en un hilo de audio, con uno o dos canales. El modo 100 % usa el reproductor nativo. En MP3, saltar lejos del inicio puede tardar porque se recorren las cabeceras de las tramas.
- TempoStream decodifica MP3 con JLayer 1.0.1 (LGPL 2.0 o posterior), conserva la frecuencia de muestreo, ajusta la duración con Sonic (Apache 2.0) y entrega PCM a AudioTrack. Las licencias están en licenses y los fuentes de JLayer en lib. Sonic proviene de github.com/waywardgeek/sonic, revisión b93885dcb70aae50c6f76b0fe4e0868f029a077e.
- El audio se procesa localmente. La aplicación no solicita permisos de red ni de micrófono.

## Tonalidad
Los botones Bajar y Subir bajan o suben la pista en pasos de un semitono hasta una octava en cada dirección. El botón central recupera la tonalidad original. El ajuste conserva la selección de tempo y actúa en el hilo de audio sobre MP3 y WAV PCM de 16 bits. Al elegir otra pista ambos ajustes vuelven a sus valores originales. Sonic recibe el factor de frecuencia 2 elevado a semitonos/12 y la velocidad de práctica por separado. A tono original y tempo 100 %, se utiliza MediaPlayer.

## Prueba de tempo en la GT-P5110
Android 4.0.3, MP3 local «Orinoco Flow», salida PCM a 44,1 kHz. Se reinició la pista para cada prueba y se muestrearon los tiempos de CPU de la app y del proceso de audio del sistema cada cinco segundos. Los porcentajes se expresan respecto a un núcleo. Se verificó CLK_TCK = 100 en el dispositivo.

| Tempo | Ventana | CPU de la app | CPU de mediaserver | Vaciados detectados | Nuevas escrituras retrasadas de AudioFlinger |
|---|---:|---:|---:|---:|---:|
| 75 % | 45,48 s | 61,26 % | 12,60 % | 0 | 0 |
| 125 % | 45,43 s | 67,31 % | 11,12 % | 0 | 0 |

La app compara los fotogramas entregados con la posición del cabezal antes de rellenar el búfer. El segundo indicador es el contador global del mezclador del dispositivo. Estas pruebas cubren reproducción continua y no miden ruido ni artefactos acústicos. En una comprobación separada en la PC, Sonic procesó ocho segundos de un tono de 440 Hz: se obtuvieron 10,667 s a 440,19 Hz y 6,400 s a 439,77 Hz, respectivamente, por conteo de cruces por cero en la zona central.

## Prioridades registradas en 0.3
1. Completar biblioteca, listas editables, controles de segundo plano y ecualización por bandas. Probar formatos con un corpus local conocido.
2. Ampliar pruebas con bibliotecas grandes y ensayos prolongados. Generar picos de forma de onda y persistir marcadores por pista.
3. Usar el mismo reloj de audio para mezclar dos pistas y grabar por micrófono; medir desfase y cortes antes de ampliar el número de canales. Exportar WAV primero.
4. Sobre esa captura, añadir afinador, seguimiento de frecuencia y letras temporizadas. Comparar consumo, estabilidad y latencia en ensayos prolongados.


## Prueba de tonalidad en la GT-P5110
Orinoco Flow, mismo tramo inicial, tempo al 100 %, Android 4.0.3. Ventanas de unos 45 segundos. CPU por proceso como porcentaje de un núcleo.

| Semitonos | Segundos | CPU app | CPU mediaserver | Vaciados del búfer propio | Nuevas escrituras retrasadas |
|---:|---:|---:|---:|---:|---:|
| +0 | 45.47 | 18.3 % | 20.1 % | N/A (nativo) | 0 |
| -2 | 45.34 | 99.89 % | 6.48 % | 0 | 0 |
| +2 | 45.4 | 99.32 % | 6.54 % | 0 | 0 |

El incremento incluye decodificación MP3 y DSP. En la PC el mismo motor transformó ocho segundos a 440 Hz en 392,025 Hz (−2) y 493,987 Hz (+2), con 8,000 s de salida en ambos casos. La prueba en la tablet midió reproducción continua; no se grabó la salida analógica ni se midió el transitorio al pulsar los controles.

## Transferencia de biblioteca

En **Biblioteca → Importar / exportar → Pasar mi biblioteca a otro equipo**, elige **Enviar por Wi-Fi** en el origen. En el destino abre **Recibir por Wi-Fi**, escribe la dirección con el puerto e introduce los ocho dígitos. También puedes abrir la dirección en un navegador, introducir el código y guardar el ZIP. Se necesita una red local de confianza que permita la comunicación entre equipos. El envío usa HTTP local sin cifrar y termina con la primera descarga completa, al cerrarlo o después de diez minutos sin iniciar la descarga.

**Enviar por Bluetooth** guarda un ZIP en la ubicación elegida y abre el servicio de intercambio de archivos del sistema cuando está disponible. En el destino usa **Importar ZIP recibido**. El mismo archivo sirve para el intercambio manual.

El ZIP de formato 2 lleva las pistas gestionadas por BMS, los MIDI activos, los videos de karaoke, las letras y gráficos asociados, las listas, los ajustes de práctica por pista y la curva de ecualización asociada. La pista de muestra está integrada en la aplicación. La papelera queda fuera. Al importar se verifica el SHA-256 de cada archivo, se conservan los archivos diferentes que compartan nombre y se vuelven a enlazar las listas a la biblioteca local. BMS 0.67 también lee los respaldos de formato 1.

## Cuenta local y proyección

En **Ajustes → Cuenta y dispositivos**, crea la cuenta en el primer equipo. En el segundo, elige **Vincular a una cuenta** e introduce la clave privada de seis grupos. Se guarda en el almacenamiento privado excluido del respaldo de Android. Puedes volver a consultarla desde el equipo vinculado.

Conecta ambos equipos a la misma red. En el origen, elige **Usar como emisor** y selecciona el modo. En el destino, abre **Usar como receptor** y selecciona el nombre del emisor. BMS descubre el servicio por DNS-SD y autentica la sesión cifrada usando la clave compartida. La disponibilidad depende de que la red permita descubrimiento multicast y comunicación entre sus clientes.

- **Transferir biblioteca con archivos** combina el respaldo portátil con la biblioteca del destino. Al terminar, el destino conserva el contenido para usarlo desconectado.
- **Proyectar biblioteca y controlar reproducción** muestra las pistas, los MIDI, los videos y las listas del emisor mientras la sesión está abierta. El receptor lee los tramos necesarios y reproduce allí. Ambos equipos tienen selección de pista, pausa, reanudación y desplazamiento. El receptor también puede ampliar la imagen de los videos. Finaliza la sesión para retirar la biblioteca proyectada.

El **Tutorial de vinculación** está disponible en Ajustes y en Cuenta y dispositivos. Ábrelo en ambos equipos para crear o vincular la cuenta y comprobar la conexión local. Puedes repetirlo y elegir después si quieres transferir archivos o proyectar.

## Bancos del Estudio MIDI

En el editor, **Banco · Sonivox** abre el selector común para **Escuchar** y **Probar sonido**. Sonivox viene incluido y es la opción inicial. Al elegir **Descargar FluidR3Mono_GM**, BMS descarga 14.563.174 bytes desde MuseScore 2.1, comprueba el SHA-256 y guarda el banco en el almacenamiento privado. Después funciona sin conexión. La selección se conserva en este dispositivo y el MIDI exportado mantiene sus programas General MIDI. FluidSynth 2.6.3 carga las muestras de los instrumentos utilizados; las licencias y procedencias se incluyen en los recursos del APK, en midi-licenses.
