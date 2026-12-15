# Prototipo de fronteras: Geometria, Pintable y color

Exploración de la #86. Incluye una extracción interna de estilo y algunos puntos de extensión públicos opt-in; no cierra todavía el contrato final de separación entre geometría y pintado.

`PrototipoPintable.java` prueba dos formas de modelar la capacidad de pintado:

- **Envolvente:** `Pintable` lleva una `Forma` y una función que emite muestras. La misma forma puede envolverse con diferentes rellenos.
- **Capacidad:** `GotaConRelleno` implementa a la vez `Forma` y `Pintable`, aproximándose al modelo donde el objeto geométrico también es pintable.

En ambas opciones, `Forma` solo expone bounds, silueta y pertenencia; `Pintable` emite color ARGB, cobertura y altura sin recibir `Modelo`. `Escena` selecciona un modelo para todos sus elementos y convierte las muestras a `Aporte` en la frontera raster. La prueba comprueba que las dos opciones producen el mismo aporte y que cambiar el modelo de la escena cambia la representación convertida.

## Grafo y Plotter

`Gota` ya no almacena relleno ni textura: `Pintada` es el envoltorio existente. El acoplamiento importante está en `Grafo`: conserva colores de nodo y sector, funciones radiales, color de eje por arista, mezcla y textura; a la vez construye las gotas, decide la arista ganadora y calcula la cobertura.

El corte experimental añade `Grafo.impacto(...)` (con caché de opciones), que devuelve la gota/arista ganadora, sus nodos inicial/final en el sentido de la gota, el `Punto` local, cobertura, altura y opciones efectivas, sin devolver color. `PintableGrafo` mantiene fuera del Grafo rellenos por arista, funciones radiales por nodo (`radio` y `radios`) y una única textura común. `Reparto.GLOBAL` la mapea de forma continua por el Grafo; `Reparto.POR_GOTA` reinicia esa misma textura en cada tramo entre nodos. Las tapas de la textura corresponden solo a los extremos abiertos del grafo; en los nodos internos se repite la zona UV del cuerpo. Ambos modos usan las coordenadas `Uv` existentes. `paraPlotter(...)` adapta un `Pintable` al `Geometria` que consume hoy `Plotter.raster`, convirtiendo el ARGB al modelo que pide el raster.

Las pruebas comparan el pintado externo con el `Grafo` actual para rellenos, textura y degradados radiales. Una escena lineal de tres nodos comprueba que la textura única produce el mapeo continuo o repetido esperado, conserva las tapas en los extremos abiertos y no repite sus colores en el nodo interno.

**Color por nodos y sectores (turno de Claude, 12-12-2026).** `Grafo` expone, solo en lectura, `ramas(nodo)` (arista, extremo y sectores contra/normal en orden de ángulo) e `invertida(arista)`. Con eso, `PintableGrafo` reproduce `Nodo.color/centro/lados/sectores/radio/radios`, `ajusteLateral`/`ajusteArco` (deprecados) y `Arista.espina`, replicando la lógica de `Grafo.lateralDe`. `pruebaSectores` compara, muestra a muestra y con igualdad exacta de `Aporte`, siete configuraciones (cadena con `lados`, nodo en Y con `sectores`, `radios` en un nodo de grado 2 con espina, los ajustes heredados, `radio(f)` con otra mezcla, disco, ciclo de tres nodos) con ambos repartos y con PLANO/TRAZO.

**Caché y rendimiento.** `Grafo` guarda las opciones por gota para (`Opciones`, `Reparto`) y `PintableGrafo` prepara una sola vez el relleno de cada (arista, opciones). `BenchPintable` (escena de 5 nodos a 600×600, mediana de 7 repeticiones alternadas, dos ejecuciones): Grafo actual 1284 y 1315 ms; `PintableGrafo` 1301 y 1312 ms (×1,01 y ×1,00), con imágenes idénticas. No se midió el prototipo sin caché.

Esto confirma un punto de extensión viable, no una separación terminada: el Grafo productivo aún conserva su configuración de aspecto y su método `aporta`. Lo que queda abierto es el contrato público (nombres, ramas/sectores mínimos y estables) y cómo se migraría la API fluida (`grafo.nodo(...).color(...)`). El reparto longitudinal requiere un parámetro de consulta porque afecta a las coordenadas del impacto aunque sea una decisión de aspecto.

**Extracción interna de estilo (turno de Claude, 13-12-2026).** `EstiloGrafo`, de alcance package-private, contiene la configuración de color por nodo y arista, espina, mezcla y textura que antes vivía en `Grafo`; los nodos y aristas delegan en él sin cambiar la API pública. El prototipo `PintableGrafo` aún duplica parte de esta lógica y sirve para probar el seam, no es todavía la implementación pública del estilo.

**Preparación anticipada (turno de Claude, 14-12-2026).** `Geometria.valida()` permite comprobar la geometría y su estilo antes del pintado; `Grupo` lo propaga a sus miembros y `Grafo` fuerza su construcción. `Rejilla` y `RejillaF` llaman a la validación antes de consultar los bounds, de modo que errores de configuración afloran antes del barrido de píxeles.

**Interpolación nativa (turno de Claude, 14-12-2026; opt-in).** `Grafo.interpolacionNativa(true)` hace que las cadenas laterales y de funciones entreguen componentes sin cuantizar directamente en el `Modelo` de la escena. El modo predeterminado sigue usando el camino ARGB existente. `Modelo.mezcla` interpola alfa premultiplicado en SRGB, LINEAL y OKLAB; en KM interpola K/S con dispersión común y reflectancia mínima 0,02. La conversión nativa es una aproximación de color genérica, no una mezcla de objetos `Pigmento`.

En producción el opt-in aún recibe el `Modelo` mediante `Geometria.aporta(...)`: es un experimento de transición. En el prototipo ya sigue el contrato acordado: `Pintable.prepara(Modelo)` devuelve un `Preparado` una vez por escena (`Escena.prepara()`), la forma no conoce el modelo, y `PintableGrafo.nativa(true)` interpola en él; `pruebaSectores` lo compara con igualdad exacta contra `Grafo.interpolacionNativa` en SRGB, OKLAB y KM. También caen al camino ARGB los rellenos que no implementan `RellenoModelo` (incluidas las texturas y `Combinacion`). Las comparaciones nativas y ARGB coinciden dentro del redondeo con colores opacos en SRGB/LINEAL/OKLAB; con alfa parcial pueden diferir, porque LCH no premultiplica. La demostración está en `implementacion/java/ejemplos/src/main/java/InterpolacionNativa.java`; la imagen de referencia, `interpolacion_nativa.png`.

## Alcance y límites

- El caso de `Gota` usa relleno sólido; los casos de `Grafo` incluyen varias topologías y configuraciones de estilo, pero no cubren `Grupo`, SVG, alambre ni reglas generales de orden entre geometrías.
- El camino ARGB sigue siendo el predeterminado y la ruta para rellenos que no implementan `RellenoModelo`; el experimento nativo no demuestra que su representación sea la adecuada para modelos de N canales ni para color espectral.
- En la opción de capacidad, el ejemplo es un objeto adaptador (`GotaConRelleno`), no convierte ni modifica `Gota`.
- La interfaz geométrica del prototipo es una propuesta de comparación; no se llama `Geometria` para no confundirla con la interfaz productiva, que hoy también expone `aporta(..., Modelo, ...)`. El requisito de la #86 es sacar el modelo de color de `Geometria` y prepararlo una vez por escena; en producción el commit opt-in aún no lo hace; el prototipo sí (`prepara(modelo)`).
- La generalización N canales se estudia aparte en la rama `aporte_n_canales`; estos dos experimentos no se han combinado.

## Ejecutar

Desde esta carpeta:

```sh
J=../../implementacion/java
O=$(mktemp -d)
javac -d "$O" $(find "$J/biblioteca/src/main/java" -name '*.java') *.java
java -cp "$O" issue086_arquitectura.PruebaPrototipoPintable
```

Solo requiere el JDK; no forma parte del ciclo Maven de producción.
