# Aporte en float (prototipo paralelo, #86)

No toca la API. Compila junto a `../prototipo/Rejilla.java` (reutiliza `Rejilla.Cobertura` y `Estadisticas`).

- `Aporte`: color Oklab (L, a, b) sin premultiplicar ni recortar + **opacidad** + **cobertura** + altura. Incluye el puente `Aporte.de(Geometria, Opciones)` (cualquier Gota, Grafo o Grupo actual aporta por su `capas`: el ARGB entra a Oklab y el alfa pasa a opacidad) y `Aporte.gota(...)`, que replica en float `Colores.cadenaLateral` (la espina se toma constante).
- `RejillaF`: el «Filtro» pasa a ser el **modelo de composición** (SRGB, LINEAL, OKLAB). Compone src-over con opacidad × cobertura, promedia N×N y recorta a sRGB solo en el prensado.
- `PruebaPigmentoF`: `PruebaPigmento` (croma PIGMENTO, alfa que sube) en float. Ejecuta con `PruebaPigmentoF <dir> [pigmento_4.png]`.

## Resultados (640×640, N=3 estrechada, 16 gotas)
- Enteros frente a float en sRGB: 5,1 % de píxeles distintos y **nunca más de 1** en un canal. La separación de canales y el float no cambian el resultado (la diferencia es cuantización).
- Modelo de composición: sRGB frente a LINEAL difiere hasta 36 niveles (media 4,1 en los píxeles que cambian) y frente a OKLAB hasta 33 (media 2,7). Se nota en los solapes, no en las gotas sueltas.
- Opacidad como canal propio (curva x³, centros casi transparentes y borde marcado): da el aro de pigmento acumulado sin tocar el croma.
- No medido: coste (esta versión crea un objeto por aporte, solo vale para estudiar), ni Grafos con color en float (solo entran por el puente ARGB).

## PruebaAcuarela (trazos curvos, Grafos y degradados)
Ocho trazos (Grafos de cuatro nodos en cadena, ancho en el medio y fino en los extremos, con un tono por nodo: el degradado a lo largo del trazo sale de los colores de los nodos) sobre cuatro manchas de fondo (Gotas en float, lavado de croma y opacidad baja). Cada nodo lleva su función radial (`Nodo.radio(Degradado)`, que el Grafo ya admite) con croma PIGMENTO y opacidad que sube al borde (x³). Los Grafos entran por el puente ARGB (8 bits) y no hacen nudos en las uniones; las manchas usan el color en float. Se compara el croma del pigmento (la opacidad es la misma en los tres): menor en el centro (0,35 → 1), idéntica (1) y mayor en el centro (1,5 → 1), en `acuarela_croma_comparacion.png` (modelo OKLAB, N=3; unos 12 s a 720×720). Lectura visual, sin medir: la idéntica da los colores más naturales; la menor sale pastel y grisácea; la mayor sale casi fluorescente en rosas, cianes y verdes (probable recorte de gamut al volver a sRGB, sin comprobar).
Pendiente de la propuesta de funciones por nodo: sectores en nodos de grado ≥ 3 y color en float en el Grafo.

## Referencias (a quién se parece lo que estamos haciendo)
No es una idea nueva, y conviene decirlo: la Rejilla se parece mucho al **A-buffer** (Carpenter, 1984): una lista de fragmentos por píxel (aquí, los aportes por muestra), con su cobertura y su profundidad (aquí, la altura), que se ordenan y se componen al final; el sobremuestreo N×N con cobertura es el equivalente de MSAA/SSAA, las franjas de h filas se parecen al renderizado por teselas (tile-based), y la emisión que echamos de menos en la aurora sería el equivalente de la mezcla aditiva/HDR. La diferencia de fondo es que aquí no hay etapa de vértices ni triángulos: cada muestra «pregunta» a las geometrías (modelo de extracción, como un shader de fragmentos o un trazado de campos de distancia) en vez de que las primitivas se rasterizen hacia el framebuffer. Para el pigmento por capas, la referencia clásica es Kubelka-Munk (no probado aquí). No hemos consultado estas fuentes para diseñar la Rejilla: se llegó a ella por las necesidades y la coincidencia es la señal.

## PruebaKM (pigmentos por capas, Kubelka-Munk)
`RejillaF.Modelo.KM`: dos flujos por canal en RGB lineal, con S = 1. El color del aporte es su reflectancia a espesor infinito (K/S = (1−R)²/(2R)), la opacidad se toma como espesor (× `RejillaF.XMAX`) y cada capa se apila sobre la reflectancia de lo que hay debajo (al principio, el papel de la imagen); la cobertura mezcla linealmente con lo de debajo. Imagen: `km_comparacion.png` (arriba la escena de PruebaAcuarela, abajo las 16 gotas de PruebaPigmentoF; izquierda src-over en Oklab, centro y derecha KM con XMAX 0,25 y 0,6).
Lectura visual, sin medir más que el tiempo (14–15 s en todos): con KM los solapes se oscurecen de forma sustractiva (rojo sobre magenta, azul sobre cian) en lugar de promediarse, las capas finas conservan la transparencia y los colores salen mucho más saturados y vivos, más cerca del guache o el rotulador que del lavado pastel de src-over. Con XMAX 1,5 o 3 todo se vuelve opaco. Limitaciones: tres canales son una aproximación muy tosca de KM (la teoría usa el espectro) y con reflectancias muy bajas en un canal el K/S se dispara, que explica en parte la saturación; XMAX hay que calibrarlo a ojo.

## PruebaMezclaKM (degradado entre dos pigmentos en sRGB, Oklab y K/S)
`Aporte.Color.MEZCLA` elige el espacio en que se mezclan dos colores de una función: lineal en Oklab (por defecto) o lineal en K/S de Kubelka-Munk (S = 1, por canal en RGB lineal). Imágenes: `mezcla_franjas.png` (franjas sin Rejilla en tres espacios, con pigmentos «de tubo» y con primarios RGB puros) y `mezcla_gotas_km.png` (tres gotas con un pigmento en cada extremo, compuestas en la RejillaF).
Lectura visual, sin medir: azul/amarillo en K/S pasa por un verde oscuro y apagado (en sRGB por un gris y en Oklab por un verde claro desaturado); rojo/azul se queda casi negro; rojo/amarillo se mantiene rojo hasta cerca del extremo amarillo (el pigmento que más absorbe domina); con los primarios puros de RGB el centro es negro, como cabía esperar con tres bandas y reflectancias casi 0. Con tres canales RGB la mezcla sustractiva funciona a medias: da el verde que src-over no da, pero oscuro, y el reparto a lo largo del degradado es muy poco uniforme. Para una mezcla creíble hace falta más información espectral (la razón de métodos como Mixbox) o calibrar los pigmentos de partida.

### Mezcla espectral de 38 bandas (port de la idea de spectral.js)
`Espectral.java` + `EspectralDatos.java`: un color sRGB se levanta a una reflectancia de 38 bandas (380–750 nm) como combinación de 7 espectros base (blanco, cian, magenta, amarillo, rojo, verde, azul), se mezcla en K/S por banda con concentración = factor² · luminancia, y se vuelve a XYZ y a RGB lineal. **Datos y método: spectral.js de Ronald van Wijnen (MIT, © 2025, https://github.com/rvanwijnen/spectral.js), que a su vez parte de Scott Allen Burns, «Generating Reflectance Curves from sRGB Triplets»**; aquí son un port a Java de la idea con sus tablas (copiadas con `gen.js` y atribuidas en `EspectralDatos`). `ValidaEspectral` reproduce 12 mezclas de spectral.js con una diferencia máxima de 5·10⁻⁶ en RGB lineal.
`Aporte.Color.MEZCLA = ESPECTRAL` lo usa para los degradados de las funciones. Imágenes: `mezcla_franjas.png` (cuatro espacios) y `mezcla_gotas_espectral.png`.
Lectura visual: azul/amarillo pasa por un verde azulado y luego verde y amarillo verdoso (también con los primarios RGB puros, que en 3 bandas daban negro); rojo/amarillo pasa por naranja; rojo/azul pasa por un morado oscuro y apagado, como en una paleta real. Límites: los espectros salen de colores sRGB, no de pigmentos medidos (no hay aquí calibración de una paleta real); la fuerza de tinte se deja en 1 y el reparto a lo largo del degradado sigue siendo no lineal en percepción.

### Menos bandas (PruebaBandas, EspectralG)
`EspectralG(g)` agrupa `g` bandas contiguas de las tablas de 38: los espectros base se promedian y las funciones de igualación del color se suman (el blanco sigue siendo blanco); el resto del modelo no cambia. Con `g = 1` coincide con `Espectral` (diferencia 1,3·10⁻¹⁵). Los grupos del final quedan más cortos cuando 38 no es múltiplo de `g` (5, 6 y 8), cosa que puede añadir algo de irregularidad.
`PruebaBandas` mide la distancia en Oklab (×100) a las 38 bandas sobre las mezclas de los pares de pigmentos de PruebaMezclaKM (76 mezclas) y sobre 3000 pares de colores sRGB aleatorios (semilla 86):

| bandas | tubo: media / p95 / máx | aleatorios: media / p95 / máx | ns por mezcla |
|---|---|---|---|
| 38 | referencia | referencia | 93,5 |
| 19 | 0,48 / 0,83 / 0,92 | 0,36 / 0,75 / 2,19 | 70,0 |
| 13 | 0,94 / 1,75 / 2,07 | 0,76 / 1,44 / 2,58 | 56,9 |
| 10 | 1,88 / 2,92 / 3,72 | 1,65 / 3,26 / 7,37 | 56,5 |
| 8 | 2,74 / 6,20 / 7,19 | 2,31 / 4,94 / 9,59 | 51,0 |
| 7 | 4,18 / 7,25 / 7,93 | 3,58 / 7,26 / 14,80 | 45,9 |
| 5 | 9,26 / 13,81 / 15,88 | 7,54 / 15,07 / 22,72 | 43,5 |

El tiempo es de una mezcla por muestra con los pigmentos ya preparados (K/S precalculado), un hilo, mejor de cinco tandas de un millón; sirve para comparar entre filas, no como cifra absoluta. **El coste no baja en proporción a las bandas**: de 38 a 10 baja a un 60 %, no a un 26 %; queda un coste fijo por mezcla que no hemos analizado. Imagen: `bandas_franjas.png`.
Lectura visual: hasta 13 bandas las franjas son indistinguibles de la referencia a simple vista; con 10 se nota un poco; con 8 o 7 los extremos puros se desplazan (el rojo tira a naranja) y aparecen verdes más vivos de lo debido; con 5 el degradado cambia de carácter. Referencia de orden de magnitud, citada de memoria: una diferencia apenas visible en Oklab ronda 2 en esta escala.
Límites: se mide contra las 38 bandas, no contra pigmentos reales; solo hay mezcla de dos colores; el error medio de tubo y aleatorios no tiene por qué representar tus paletas.

### TresPigmentos_by_Claude (mezcla espectral de 13 bandas en una lámina)
Paisaje pintado con solo azul, amarillo y rojo de «tubo»: cada pincelada es una gota con un pigmento en cada extremo y el degradado a lo largo de la gota se mezcla con `Aporte.Color.MEZCLA = ESPECTRAL` y `Aporte.Color.ESP = new EspectralG(3)` (13 bandas; por defecto sigue siendo 38). La composición entre pinceladas sigue siendo src-over en Oklab: la mezcla espectral solo actúa dentro de cada pincelada, no en las veladuras. `Aporte.Color.mezcla` devuelve el color tal cual cuando los dos son iguales o en t = 0 / 1 (si no, el ida y vuelta por espectro cambia un poco el pigmento puro).
`tres_pigmentos_comparacion.png`: a la izquierda la mezcla espectral de 13 bandas, a la derecha el mismo dibujo y la misma semilla con la mezcla lineal en Oklab. Lectura visual, sin medir: con Oklab, azul y amarillo dan un verde grisáceo y azulado, y el cielo sale rosado; con la mezcla espectral salen verdes y verdeazulados de verdad, y el cielo pasa por un rojo más saturado y un violeta grisáceo. Tiempo: unos 87 s por lámina en ambos casos, así que la mezcla de 13 bandas no se nota frente al resto del coste.

### Rejilla de 13 bandas (AporteE, RejillaE, TresPigmentosE_by_Claude, PruebaRejillaE)
Prototipo paralelo (no toca `Aporte` ni `RejillaF`): el aporte lleva su color como reflectancia de 13 bandas (`EspectralG(3)`) en lugar de tres números, y el espectro viaja de punta a punta. `AporteE.gota` mezcla las reflectancias de los extremos directamente en K/S (sin pasar por RGB, así que la mezcla no se «re-levanta» a un espectro distinto), y `RejillaE` compone las veladuras por capas de Kubelka-Munk banda a banda sobre el espectro del papel (espesor = opacidad × `RejillaE.XMAX`, 0,6 aquí), pasa cada muestra a RGB lineal solo al final y promedia las N×N. Cada fragmento guarda índice, opacidad y cobertura (float) y altura (`double`, sin recortar) y, según `RejillaE.Almacen`, la reflectancia en 13 floats, en 13 bytes lineales (0..255 → 0..1) o en 13 bytes con raíz (0..255 → √R, más fino en los oscuros). Con bytes, los coeficientes de Kubelka-Munk de cada banda salen de una tabla de 256 entradas.
Imagen: `tres_pigmentos_espectral_comparacion.png` (izquierda, la lámina de #101 con mezcla espectral solo dentro de la pincelada y veladuras en Oklab; derecha, la misma escena con la Rejilla de 13 bandas). Lectura visual, sin medir: la de la derecha es mucho más saturada y opaca, más guache que acuarela: el azul del cielo llega a ultramar pleno, el rojo se oscurece hacia el granate donde se acumula, el verde de las colinas y del prado es más profundo y las capas se superponen de forma sustractiva. No se ha ajustado `XMAX` (con otros valores el cielo volvería a ser más ligero).
Medido (960×680, N=3, 2 hilos), frente a la versión con floats:

| almacén | memoria por fragmento | subfila peor (11.060 fragmentos, capacidad 16.384) | diferencia máxima / media (niveles sRGB) | píxeles con >2 niveles | tiempo |
|---|---|---|---|---|---|
| 13 floats | 72 B | 1,18 MB | referencia | referencia | 91,7 s |
| 13 bytes lineales | 33 B | 0,54 MB | 8 / 0,76 | 1,81 % | 86,7 s |
| 13 bytes con raíz | 33 B | 0,54 MB | 5 / 0,31 | 0,08 % | 85,9 s |

Con 13 bytes lineales se notan bandas en los oscuros (el K/S crece muy deprisa cuando R es pequeña y un escalón de 1/255 pesa mucho); con la raíz, el error baja a menos de 5 niveles en toda la imagen. El tiempo no cambia de forma apreciable respecto a la lámina híbrida (unos 87 s): la composición por capas en 13 bandas no se nota frente al resto del coste. Límites: una sola escena; las diferencias se miden en niveles sRGB y no en Oklab; el papel se levanta a espectro desde su color sRGB (con el mismo método que los pigmentos, no medido); no se ha comprobado la ganancia de memoria en una imagen mayor.
