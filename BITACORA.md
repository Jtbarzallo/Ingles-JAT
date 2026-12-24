# Bitácora — Inglés JAT

> 📌 **Regla fija de Jorge (24 dic 2026), para todas las aplicaciones:** estar siempre a la vanguardia.
> En cada cambio: hacer lluvia de ideas, buscar mejoras en cualquier aspecto (no solo las que pide Jorge), avisarle y proponerle innovaciones. Lo propuesto se anota en la lista de mejoras y lo hecho, aquí.

## 2026-12-20 · v1.0 — primera versión

**Qué pidió Jorge**
- App personal y 100 % gratis para aprender inglés que lo corrija cuando habla.
- Código súper liviano y que gaste muy pocos tokens de IA.
- Que funcione como escalera (como sus otros programas de aprendizaje).
- Hablar fluido, como nativo, diciendo las frases de un solo golpe sin pensar.
- Entender conversaciones, películas y series sin subtítulos.
- Aprender con canciones usando las letras .lrc que ya usa el Reproductor JAT.
- Pares parecidos: le cuesta decir y oír bee / beer / bear (el celular confunde cuál dice).

**Decisiones**
- App nativa Android (Kotlin), igual que JAT Scanner: misma llave jat.keystore, mismo estilo (Reproductor JAT), mismo actualizador por GitHub Releases. Sin librerías pesadas: solo androidx.core y androidx.activity. APK encogido con R8 (minify + shrinkResources).
- Voz GRATIS del celular: TextToSpeech (lee en inglés) y SpeechRecognizer (escucha en inglés, en-US, 5 resultados). No se descargan voces ni audios.
- Gemini (nivel gratis, sin tarjeta) solo en 3 lugares: Hablar libre, revisar respuestas distintas en el Reto (solo si el parecido local está entre 30 % y 80 %) y Explicar una línea de canción. Siempre se manda UNA oración, respuesta en JSON corta (máx. 400 tokens). Modelo por defecto gemini-3.5-flash-lite; si Google lo cambia (error 404), la app busca sola el Flash-Lite más nuevo. La clave queda solo en el celular (no va al respaldo).
- Todo lo demás funciona sin Gemini: el puntaje de la sombra, el reto, los pares y el repaso se calculan en el celular.
- Contenido dentro de la app: 6 peldaños por situaciones de la vida real (no por gramática), 9 frases por peldaño agrupadas en bloques (moldes) y 2 diálogos escritos como hablan los nativos (gonna, wanna, ya, kinda, lemme). 8 grupos de pares parecidos con consejo de pronunciación en español.
- Escalera: cada peldaño tiene ① Oído primero, ② Bloques y sombra, ③ Reto de 5 segundos. Una frase se domina diciéndola bien 2 veces en el reto; el peldaño se supera con 80 % dominadas y abre el siguiente.
- Reto de 5 segundos: el reloj se detiene apenas Jorge empieza a hablar (así se corta la traducción mental).
- Comparación de voz: contracciones y formas habladas valen igual (I'm = I am, gonna = going to), números en dígitos valen como palabras, apóstrofo curvo aceptado. Sombra: % de palabras de la frase que se escucharon (verde/rojo). Reto: parecido que castiga lo que falta y lo que sobra.
- Pares: el celular dice cuál palabra entendió; si entendió otra del grupo, se muestran los consejos de ambas.
- Repaso inteligente: lo fallado vuelve a los 1, 3, 7, 14 y 30 días; al acertar en el día 30 sale del repaso.
- Canciones: Jorge elige su carpeta de música una vez; la app busca .lrc y el audio con el mismo nombre (hasta 4 carpetas adentro). La letra NO viene dentro de la app: se leen los archivos de Jorge. Letra oculta / brillando, tocar una línea para leerla despacio, repetirla (con puntaje), explicarla (Gemini) o guardarla al repaso.
- Series: entrenador de 3 fases (con subtítulos en inglés → sin subtítulos escena ya vista → sin subtítulos escena nueva). 3 "casi todo" seguidos suben de fase; 2 "poco" seguidos bajan una. Cada calificación suma 10 min a la meta.
- Meta diaria (10/15/20 min) y racha 🔥. Los minutos se cuentan solos en las pantallas de práctica (máx. 30 min por vez para no inflar).
- Regla fija de respaldo: progreso en la app (progreso.json) y SIEMPRE en Descargas/Ingles JAT/InglesJAT_respaldo.json. Al reinstalar, la app ofrece una vez "Recuperar" y abre el selector en esa carpeta; luego sigue escribiendo en ese mismo archivo.
- Ícono: sello de cera roja con burbuja "EN" en relieve, dibujado por código (vector). Firma JanOceans en Mi progreso.
- Accesibilidad: letra grande y en negrita, textos oscuros.

**Pruebas duras (corren en GitHub antes de crear el APK; si una falla no se publica)**
- LogicaTest (25 pruebas): contracciones, apóstrofo curvo, números, frase vacía, lo que sobra/falta, orden, marcar palabras, puntuación, pares bee/beer/bear (y que "beers" no cuente), .lrc (varias marcas, offset, BOM, palabra por palabra, basura), línea actual, intervalos de repaso, racha (hoy aún no cumple no la rompe), series (sube, baja, límites), escalera (80 %), respuesta de Gemini con ```json y rota, reducciones.
- ContenidoTest: 6 peldaños completos, cada frase y cada alternativa se reconoce al 100 %, ids únicos, cada palabra de los pares se reconoce como ella misma.

**Límites conocidos**
- El reconocimiento de voz es el de Google del celular: necesita la app Google activa (o el inglés descargado para usar sin internet).
- La voz del celular es de robot: por eso el último paso para películas es contenido real (entrenador de series).
- El reconocimiento de voz convierte a texto, no mide la pronunciación fonema por fonema: se usa "si el celular entendió la palabra correcta" como prueba de pronunciación.

**Compilación v1.0.1 (2026-12-20):** compiló a la primera en GitHub. Las 28 pruebas duras pasaron antes de crear el APK. APK final: 298 KB (súper liviano, con R8). Pendiente: prueba real en el Redmi Note 11 de Jorge (micrófono, voz, Gemini, canciones).


**Arreglo micrófono — código 5 (2026-12-20):** Jorge probó en su Redmi Note 11: en ② Bloques y sombra salía "No se pudo escuchar (código 5)" (ERROR_CLIENT del reconocedor). Causas típicas en Xiaomi: el reconocedor por defecto es el de Xiaomi (no entiende inglés) y abrir el micrófono justo después de cerrar el anterior. Cambios en Voz.kt: 1) se buscan los reconocedores instalados y se usa primero el de Google; 2) pausa de 250 ms antes de abrir el micrófono; 3) si falla con código 5, 8, 11, 12 o 13 antes de que Jorge hable, prueba solo con el siguiente reconocedor; 4) se recuerda el que funcionó; 5) se ignoran avisos de reconocedores viejos; 6) se quitó EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE; 7) mensajes más claros (falta inglés sin conexión, app Google). Checklist: revisar MEJORAS → cambiar solo Voz.kt → pruebas duras en GitHub → APK → Jorge prueba en su celular.

## 20 dic 2026 — 🔴 Ícono nuevo: sello de cera
- Ícono cambiado al sello de cera de JAT (dibujado por código, liviano): cera gruesa con relieve, brillo y burbujas; símbolo de la app en metal cromado. Colores por tipo: rojo = música, verde oscuro = estudio, azul = trabajo, negro = herramientas.
- Archivos: res/drawable/jat_sello_bg.xml, jat_sello_fg.xml, mipmap-anydpi-v26/jat_sello.xml y PNG por densidad (si es Android); .ico / favicon / sello.png según el programa. Los íconos viejos quedan sin usar.
