# B-Music Studio 0.15

Aplicación local para practicar, escuchar y mezclar en la Samsung GT-P5110 con Android 4.0.3. El instalador vigente está en `entrega/B-Music Studio.apk`. La aplicación conserva el repertorio y los puntos A–B de la versión anterior al actualizar con la misma firma.

El logo original está en `artwork/logo-bms.png`. Se usa en el lanzador, la barra superior, los diálogos y la notificación. Los temas claro y oscuro usan carbón, oro y plata. En **Ajustes → Sonido**, la opción **Sonidos de interacción** permite usar o silenciar los sonidos táctiles de Android. El metrónomo se controla desde cada canción.

## Práctica de entonación

En **Voz → Practicar entonación**, elige una nota y su octava. **Escuchar el piano** reproduce la nota en un piano de cola Yamaha C5. Las 48 notas, de Do2 a Si5, están incluidas en el APK y funcionan sin conexión. Los créditos y la licencia de las muestras se encuentran en `assets/piano/CREDITOS.txt`. Toca **Cantar la nota** y sostén una vocal. La pantalla indica si debes subir o bajar la voz. El ejercicio reconoce un segundo seguido dentro de ±25 centésimas de semitono y detiene el micrófono. Puedes repetir el intento o elegir otra nota. Esta práctica usa el micrófono en vivo y no crea una grabación.

Las listas y los canales del mezclador conservan las pistas temporalmente ausentes. Cuando Android vuelve a indexar un archivo en la misma ruta, la app actualiza la biblioteca. También puedes hacerlo desde **Explorar → Actualizar biblioteca**. Las listas mantienen el lugar de las pistas ausentes al reordenar las disponibles. En el mezclador puedes esperar a que una pista vuelva o elegir **Vacía** si quieres prescindir de ese canal.

## Tutorial guiado

Toca **Tutorial** para empezar con la canción de muestra o elegir un tema. El recuadro señala el control de cada ejercicio. En los paneles encontrarás una indicación junto a los controles reales. Usa **Anterior** para repetir, **Saltar** para pasar al siguiente ejercicio y **Salir** para guardar tu lugar. Puedes continuar desde **Tutorial** al volver a abrir la app.

## Importar y exportar canciones

En **Mi biblioteca → Importar**, elige un archivo de Descargas, Música, otra carpeta de la tablet o una aplicación que ofrezca audio. También puedes elegir B-Music Studio al compartir un audio desde otra app. Una copia se guarda en `Music/B-Music Studio/Importadas`. **Abrir canción** la deja lista en el reproductor.

En el reproductor, **Exportar → Guardar el archivo original** copia el archivo completo en su formato de origen a `Music/B-Music Studio/Exportadas`. **Guardar con velocidad y tono actuales (WAV)** procesa la canción completa desde MP3 o WAV PCM de 16 bits y guarda el resultado en `Music/B-Music Studio`. Al terminar, **Compartir** abre el selector de Android. Puedes conservar ambas versiones.

## Bluetooth

- Para escuchar, abre **Bluetooth → Conectar bocina o audífonos**, conecta el dispositivo para audio multimedia en los ajustes de Android y vuelve al reproductor. La reproducción, la práctica y el mezclador usan la salida musical del sistema.
- Para enviar el archivo original de la canción seleccionada, toca **Bluetooth → Enviar la canción actual** y elige el equipo que la recibirá. Para enviar los cambios de tempo y tono, exporta primero el WAV y toca **Bluetooth** al terminar.
- Para recibir un archivo, abre **Bluetooth → Recibir una pista**. Si el otro equipo necesita encontrar la tablet, toca **Hacer visible la tablet (2 min)** y confirma en Android. Acepta el archivo entrante en la notificación. En **Ver archivos recibidos**, toca la pista, elige B-Music Studio e impórtala. También puedes buscarla por carpeta.

## Ajustes

En **Ajustes**, toca **Claro** u **Oscuro** para ver el cambio en la biblioteca, el reproductor y el panel abierto. Puedes alternar los temas antes de decidir. **Guardar** confirma la elección. **Cancelar**, Atrás o tocar fuera recuperan el tema guardado.

- **Mantener la pantalla encendida mientras uso la app** evita la suspensión mientras B-Music Studio está visible. Por defecto se respeta el tiempo de espera de Android.
- **Reproducir al seleccionar una canción** viene activado. Si lo desactivas, tocar una canción en la biblioteca la deja preparada y puedes iniciar la escucha con **Reproducir**. Los botones de reproducción de listas siguen iniciando sus pistas.

Las preferencias se guardan en la tablet. El tema inicial es claro.

## Interfaz

Los menús y diálogos usan controles nativos de B-Music Studio con el tema elegido. Puedes cerrar un menú con la × o con Atrás. Los avisos breves aparecen en la parte inferior de la ventana activa.

En horizontal, la biblioteca y el reproductor comparten la pantalla. En vertical, las pestañas Biblioteca y Reproductor permiten cambiar de vista. Atrás devuelve del reproductor a la biblioteca en vertical. **Buscar** abre el teclado para escribir un título o artista. **Quitar filtro** recupera la colección que estabas viendo. **Guardar** añade la canción al repertorio y **En repertorio** la quita. La pantalla de reproducción muestra la carátula local cuando está disponible. Las ilustraciones alternativas y los iconos están incluidos en el APK.

En **Practicar → Metrónomo**, activa el pulso para la canción seleccionada. La demo tiene un tempo original de 96 BPM. Para una pista MP3 o WAV PCM de 16 bits, **Detectar tempo** pausa la reproducción y estima el tempo y la posición del pulso a partir de los primeros 45 segundos. También puedes elegir los BPM, marcarlos con toques o alinear un pulso con la posición actual. Cada pista recuerda sus ajustes. El clic acompaña la reproducción y sigue los cambios de velocidad. Para repetir un pasaje, mueve la barra al inicio y toca **Marcar inicio**. Haz lo mismo con **Marcar fin** y toca **Repetir**. **Quitar repetición** permite seguir escuchando la canción. Listas, Mezclador y Voz quedan accesibles desde la barra superior.

En la GT-P5110 se comprobó la navegación en ambas orientaciones. En ventanas de 21,9 s con «Orinoco Flow» al 100 %, la CPU media de la app fue de 13,9 % de un núcleo con tono original y de 66,3 % a −2 semitonos. El PSS máximo muestreado fue de 22,4 y 24,3 MiB, respectivamente. AudioFlinger registró cero escrituras retrasadas en ambas ventanas y el motor de tono registró cero vaciados. Las barras responden al dedo durante el arrastre; durante la reproducción, la posición visible se actualiza por segundo.

## Uso en la tablet

- **Explorar** filtra por artista, álbum, género o carpeta y permite buscar por título o artista. Desde aquí se puede consultar la carátula del álbum y abrir un vídeo local para verlo o escuchar su audio. Los formatos de reproducción dependen del decodificador instalado.
- **Listas y reproducción** crea y edita listas, cambia el orden y permite escoger canción siguiente, repetición o aleatorio. Incluye temporizador de 5, 15, 30 o 60 minutos. Durante la escucha aparecen controles de pausa y siguiente en la notificación. Al volver desde Inicio se recupera la misma pista.
- **Velocidad** ajusta del 25 al 250 %. **Bajar / Subir** cambia hasta doce semitonos en cada dirección. En **Más opciones** hay ajuste fino de −99 a +99 cents. Para conservar tempo y tono al volver a la canción, selecciona **Guardar velocidad y tono de esta canción**.
- **Más opciones → Secciones y letras** guarda texto en la posición actual. Al reproducir se muestra la línea correspondiente. Cada marca permite saltar a su posición, editarla o eliminarla.
- **Forma de onda** muestra los picos y el pulso estimado. Toca la onda, amplía hasta ×64 y fija A/B o ajusta la selección al pulso. **Metrónomo** permite introducir BPM o marcarlos con toques y alinear la cuadrícula a la posición de la pista. La cuenta de entrada se inicia desde **Más opciones → Entrar tras cuatro pulsos**.
- **Más opciones → Exportar práctica a WAV** procesa la canción completa con tempo, semitonos y cents. Usa MP3 o WAV PCM de 16 bits como fuente. El ecualizador actúa sobre la salida de escucha. El WAV exportado vuelve a aparecer en la biblioteca.
- **Mezclador** admite dos WAV PCM de 16 bits, mono o estéreo, de 8 a 48 kHz. Cada entrada tiene volumen, balance, silencio y solo. Ambas parten de 0:00 y comparten el reloj de salida. Una pista más corta aporta silencio al terminar. Si sus frecuencias difieren, se interpola la de menor frecuencia. Para preparar un MP3 como pista de mezcla, expórtalo a WAV desde Práctica. Para exportar una pista individual, usa Solo. Los ajustes del mezclador se conservan al salir.
- **Voz** ofrece afinador cromático, frecuencia, desviación en cents y grabación WAV mono a 16 kHz. **Grabar con la canción seleccionada** reproduce el acompañamiento y guarda la entrada de micrófono. Usa auriculares para aislar la toma. La grabación se añade a la biblioteca y puede abrirse en el mezclador. El ajuste temporal de tomas independientes requiere que sus inicios estén alineados.
- Los archivos de exportación se guardan en **Music/B-Music Studio**. Los WAV incompletos se descartan si se cancela o falla la operación. El usuario inicia las funciones de micrófono expresamente.

## Rendimiento y alcance

El motor nativo reproduce la pista original. Para práctica se decodifica por bloques y se conservan los canales y la frecuencia de muestreo. La versión de Sonic calcula una tabla de coeficientes por relación de remuestreo y la reutiliza en ambos canales. El análisis conserva 2048 picos y una envolvente de hasta dos minutos para estimar el BPM. La estimación es orientativa y se puede ajustar manualmente.

Por encima del 150 % se prepara una copia PCM temporal en la caché privada de la aplicación. La primera escucha espera a que termine la preparación. Pausar y reanudar tras prepararla reutiliza esa copia. Cambiar el ajuste o la canción la descarta. El análisis y la exportación ceden tiempo de CPU y trabajan por bloques. En tiempo real, el motor también pasa a preparación previa si detecta tres vaciados del búfer o si su hilo de audio supera el 88 % de un núcleo durante dos ventanas consecutivas de dos segundos. Las salidas WAV reservan margen de almacenamiento durante la escritura.

Los tres archivos de Resources identificados con los nombres de Riff Studio, Lark Player y Moises tienen el mismo SHA-256, `F72B9F1BAE2D58E4B91651BD4CA410FA60F11D6915510515FFE88EF6861BB32C`. Su manifiesto identifica Aptoide. La implementación usa la especificación funcional y las dependencias indicadas en licencias. Esta edición exporta WAV. Quedan fuera de esta edición los codificadores MP3/FLAC, la extracción de vídeo a archivo, el fundido entre canciones y la transición sin interrupción garantizada. El proyecto excluye separación automática de instrumentos y transcripción por IA.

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
