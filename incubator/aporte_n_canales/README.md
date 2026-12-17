# Aporte de N canales (prueba aparte, no toca la API)

`AporteN(float[] c, float cantidad, cobertura, altura)` y una sola `RejillaN`; lo específico de cada modelo está en `Modelo`
(cuántos canales, cómo se inicia sobre el papel, cómo se apila una capa y cómo se resuelve el píxel).

| Modelo | N | cantidad | Frente a lo actual |
|---|---|---|---|
| sRGB | 3 | opacidad | idéntico a `RejillaF` (0 píxeles distintos) |
| KM espectral | 13 | s · espesor | idéntico a `RejillaE` (0 píxeles distintos) |
| CMYK | 4 | opacidad | nuevo: ingenuo, sin perfil ICC, src-over |
| Duotono | 2 | opacidad | nuevo: las tintas filtran, no tapan |
| Luz | 3 | opacidad | nuevo: suma; con oclusión, además tapa |

La escena lleva encima una gota desplazada que solo pinta su borde (escalón de transparente a opaco). La luz que solo
suma no puede dibujarlo: sumar negro es sumar cero. El duotono no tiene tinta negra y lo imita sobrecargando las dos.

![comparación](aporte_n.png)

Límites: la igualdad está comprobada en una escena de cuatro gotas; no se ha medido tiempo ni memoria.

Ejecutar desde esta carpeta:

    J=../../implementacion/java; O=$(mktemp -d)
    javac -d $O $(find $J/biblioteca/src/main/java $J/espectral/src/main/java -name '*.java') *.java
    java -cp $O PruebaN .

## Placas desajustadas (`PruebaPlacas`)

`RejillaN.entinta` deja un plano por canal y `Estampa.cmyk` los estampa sobre el papel, cada placa con su `Ajuste(dx, dy, giro)`.
El contorno en solo K se mantiene nítido; en negro compuesto (CMY) se deshace en flecos de color. Calar el negro deja filetes
claros que la sobreimpresión evita. Sin desajuste y sobre blanco coincide con la rejilla directa salvo 2 píxeles (1 nivel).
Sigue sin perfil ICC, trama ni ganancia de punto.

![placas](placas.png)

    java -cp $O PruebaPlacas .

## Trama (`PruebaTrama`)

Puntos de radio variable por placa, con los ángulos clásicos (C 15°, M 75°, Y 0°, K 45°). La trama va grabada en la
placa, así que se mueve y gira con ella. La lámina usa las tres gotas de color semitransparentes y muestra debajo
las cuatro placas por separado. Una tinta al 100 % queda maciza y no se trama.

![trama](trama.png)

Lo anterior apila las tintas con src-over, que promedia: una gota sin cian le quita cian a la de debajo. Con
`Modelo.Cmyk.acumulativa()` las tintas se acumulan, `1 − (1 − abajo)(1 − arriba)`:

![trama acumulativa](trama_acumula.png)

    java -cp $O PruebaTrama .

## Exportación a TIFF CMYK (`PruebaTiff`, `TiffCmyk`)

`Estampa.tintas` devuelve la cobertura de C, M, Y y K por píxel (trama y desajuste incluidos, sin pasar por RGB) y `TiffCmyk`
la escribe como TIFF de 8 bits, LZW, con el perfil ICC incrustado. El perfil **no** va en el repo: se pasa la ruta (la prueba se
ha hecho con `FOGRA39L_coated.icc` del paquete `colorprofiles` de TeX Live, licencia zlib/libpng).

Arriba, la simulación en RGB; abajo, los TIFF vistos a través de su perfil. El papel ya no es crema (en CMYK no hay papel), el
cian de la simulación queda fuera de gamut sRGB y se ve más apagado, y el K al 100 % solo es un negro algo pardo.

![comparación](comparacion_tiff.png)

    java -cp $O PruebaTiff <carpeta> <perfil_cmyk.icc>

## Lámina duotono para imprenta (`L20261216_Medusas_by_Claude`)

Dos tintas (azul de Prusia y coral), dos placas con trama a 45° y 15° y un pequeño desajuste, expresadas en CMYK mediante una receta
por tinta (`PRUSIA`, `CORAL`: son los únicos parámetros de color). Las medusas **calan** el fondo (la capa sustituye lo que hay
debajo) y las costillas y gónadas **sobreimprimen**; `Modelo.Placas` admite las dos cosas según el signo de la cantidad.
La salida es un TIFF CMYK con perfil; la imagen PNG es solo una vista, convertida con el perfil a sRGB.

![medusas](20261216_Medusas_render01_by_Claude_vista.png)

    java -Xmx1400m -cp $O L20261216_Medusas_by_Claude <carpeta> <perfil_cmyk.icc>   # ~1,5 min

## Lámina duotono sin tramas (`L20261216_ClaroDeSelva_by_Claude`)

Misma maquinaria que Medusas, pero con tintas planas (sin trama) y mandando las formas: un teal y un ocre cuyas hojas se superponen
(donde se cruzan nace el verde profundo) y cuyas nervaduras calan y dejan ver el papel. Una hoja ancha en el medio y en punta por los
dos lados no sale de una sola gota (el radio de una gota es monótono), así que cada hoja son dos gotas que comparten el vientre;
`union` las junta en una sola capa, en cada punto la de mayor cobertura, para que ese vientre no se imprima dos veces.

![claro de selva](20261216_ClaroDeSelva_render01_by_Claude_vista.png)

    java -Xmx1400m -cp $O L20261216_ClaroDeSelva_by_Claude <carpeta> <perfil_cmyk.icc>

## Trébol RGB → planchas CMY (`Trebol`)

Tres discos de luz (R, G, B) en trébol, centro blanco. Sus planchas ideales son los complementos: C = ¬R, M = ¬G, Y = ¬B; dentro de la
figura, plancha k = (disco a ∪ disco b) \ disco k. Fondo negro (luz) y fondo blanco (tinta) son lo mismo: aporte neutro, nada que sumar.
Cuatro caminos para obtenerlas, con la misma comprobación: con tintas ideales, `compuesto_canal = luz_canal + (1 − u)`, siendo `u` la
fracción cubierta por la unión de los discos.

| camino | cómo | resultado |
|---|---|---|
| 1. raster con calados | `RejillaN` + `Modelo.Placas`: sumar los discos a y b, calar el k (aporte con canales `NaN` = "no toca este canal") | error máx. 0,07 (borde, cobertura con antialias) |
| 2. campo implícito | unión = min, diferencia = max(a, −b) | identidad exacta (error 0) |
| 3. `java.awt.geom.Area` | `add`, `subtract`, `intersect` sobre `Ellipse2D` | diferencias ≤ 1 muestra de 6 en el borde (el `Ellipse2D` es de 4 cúbicas, no un círculo exacto: ~0,05 px) |
| 4. SVG | tres `<path>` (salidos de `Area`) con `mix-blend-mode:multiply` sobre blanco, renderizado en Chromium | igual al camino 3 salvo antialias del borde (máx. 87–104/255 en unos pocos px, ninguno > 128) |

No hay ninguna operación booleana propia: las hace `Area` (o el renderizador, en el caso del SVG).

Desajuste de planchas (C −2,−1,5; M +2,5,+1,5; Y 0,−3 px) y un choke simple (la plancha más oscura retrocede 5 px donde su borde
coincide con el de una más clara):

- Dentro de la figura ninguna región cambia de tinta al cruzar un borde: en cada borde interior solo acaba una plancha, y el
  desajuste da un flequillo de color, nunca un hueco de papel. Solo en el contorno exterior terminan dos planchas a la vez.
- **El choke de esta prueba no resuelve los vértices**, donde se juntan los arcos exteriores: allí el desajuste ya deja un hueco blanco
  (`trebol_vertice.png`, izquierda) y el choke lo agranda (derecha). En los arcos solo ensancha el flequillo de la tinta clara.
  Lo que hace falta ahí es extender la tinta clara por debajo de la oscura (spread, `TrebolSpread`): con 1,5 px el hueco se reduce
  a un píxel y con 3 px se cierra, a costa de una mota verde (C e Y por debajo de una M que se ha retirado) y de cambiar el color
  nominal en una banda del mismo ancho junto a cada borde. El resto del papel que asoma tras el desajuste está en el contorno
  exterior, contra el papel, y ninguna trampa de tintas lo arregla: es error de registro puro.

![spread](trebol_spread.png)

![planchas](trebol_planchas.png)
![zoom](trebol_zoom.png)

SVG: `trebol_planchas.svg`, `trebol_planchas_desajuste.svg`, `trebol_planchas_choke.svg`.

    java -cp $O Trebol <carpeta>
