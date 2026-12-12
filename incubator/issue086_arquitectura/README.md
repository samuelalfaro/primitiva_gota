# Prototipo de fronteras: Geometria, Pintable y color

Exploración aislada de la #86. No modifica ni propone aún la API de producción.

`PrototipoPintable.java` prueba dos formas de modelar la capacidad de pintado:

- **Envolvente:** `Pintable` lleva una `Forma` y una función que emite muestras. La misma forma puede envolverse con diferentes rellenos.
- **Capacidad:** `GotaConRelleno` implementa a la vez `Forma` y `Pintable`, aproximándose al modelo donde el objeto geométrico también es pintable.

En ambas opciones, `Forma` solo expone bounds, silueta y pertenencia; `Pintable` emite color ARGB, cobertura y altura sin recibir `Modelo`. `Escena` selecciona un modelo para todos sus elementos y convierte las muestras a `Aporte` en la frontera raster. La prueba comprueba que las dos opciones producen el mismo aporte y que cambiar el modelo de la escena cambia la representación convertida.

## Grafo y Plotter

`Gota` ya no almacena relleno ni textura: `Pintada` es el envoltorio existente. El acoplamiento importante está en `Grafo`: conserva colores de nodo y sector, funciones radiales, color de eje por arista, mezcla y textura; a la vez construye las gotas, decide la arista ganadora y calcula la cobertura.

El corte experimental añade `Grafo.impacto(...)`, que devuelve la gota/arista ganadora, sus nodos inicial/final en el sentido de la gota, el `Punto` local, cobertura, altura y opciones efectivas, sin devolver color. `PintableGrafo` mantiene fuera del Grafo rellenos por arista, funciones radiales por nodo (`radio` y `radios`), textura global y textura por nodo. Esta última reemplaza la global solo en la tapa del extremo abierto correspondiente; ambas usan el mismo `Textura` y las coordenadas `Uv` existentes. El reparto longitudinal sigue determinando esas coordenadas globales o por gota. `paraPlotter(...)` adapta un `Pintable` al `Geometria` que consume hoy `Plotter.raster`, convirtiendo el ARGB al modelo que pide el raster.

Las pruebas comparan el pintado externo con el `Grafo` actual para rellenos, texturas globales y degradados radiales simétricos; también comprueban que la textura de un nodo abierto solo sustituye a la global en su tapa. `radios(normal, contra)` se expresa respecto al marco local de cada gota en este prototipo; aún no replica la asignación sectorial de `Grafo.radios()` en nodos de grado 2.

Esto confirma un punto de extensión viable, no una separación terminada: el Grafo productivo aún conserva su configuración de aspecto y su método `aporta`. El prototipo externo cubre relleno por arista y textura, pero todavía no traslada las reglas actuales de color por nodo/sector, las funciones radiales ni `Arista.espina`. El siguiente paso de extracción sería mover esas reglas a `PintableGrafo` y dejar en `Grafo` topología, geometría, ganador y cobertura. El reparto longitudinal requiere un parámetro de consulta porque afecta a las coordenadas del impacto aunque sea una decisión de aspecto.

## Alcance y límites

- El caso de `Gota` usa relleno sólido; el caso de `Grafo` compara una sola arista. Aún no cubre `Grupo`, SVG, alambre ni reglas generales de orden entre geometrías.
- El color intermedio ARGB conserva la interfaz actual de `Relleno`; no demuestra que sea la mejor representación para modelos de N canales ni para color espectral.
- En la opción de capacidad, el ejemplo es un objeto adaptador (`GotaConRelleno`), no convierte ni modifica `Gota`.
- La interfaz geométrica del prototipo es una propuesta de comparación; no se llama `Geometria` para no confundirla con la interfaz productiva, que hoy también expone `aporta(..., Modelo, ...)`.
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
