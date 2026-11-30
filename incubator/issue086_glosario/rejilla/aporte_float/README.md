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
