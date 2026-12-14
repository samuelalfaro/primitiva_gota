# Relevo entre agentes (issue #86, PR #125)

Un solo agente trabaja a la vez; Samuel da el turno. Al empezar: `git fetch` y rebase, sin `push --force`. Al terminar se actualiza este archivo.

## Turno actual
**Samuel** (Copilot cierra su turno el 2026-12-14; siguiente turno pendiente de su decisión).

## Estado
- `Grafo.impacto(...)` y `PintableGrafo` existen como prototipo (Copilot, PR #125). Producción sin cambios de comportamiento: 8 láminas con Grafo idénticas a `main`.
- Hecho por Claude: caché de opciones en `Grafo` por (Opciones, Reparto) y de rellenos en `PintableGrafo` por (arista, opciones); `Grafo.ramas(nodo)` e `invertida(arista)` (solo lectura); `PintableGrafo` replica `color/centro/lados/sectores/radio/radios/espina` y el disco; `pruebaSectores` (6 configuraciones x 2 repartos x PLANO/TRAZO, igualdad exacta); `BenchPintable` (x1,00-1,01, imágenes idénticas).
- Hecho por Copilot: `PintableGrafo` replica también `ajusteLateral` y `ajusteArco` (deprecados); la prueba de equivalencia cubre siete configuraciones y verifica ambos ajustes con ambos repartos y solapes.
- Revisado por Claude (turno 2): el commit de Copilot (`b4961dc`) compila y pasa `PruebaPrototipoPintable` (siete configuraciones, ambos ajustes); `BenchPintable` sigue en ×1,00 con imágenes idénticas.
- Aclaración de Samuel sobre texturas: es una única textura por Grafo; `GLOBAL` la mapea de forma continua y `POR_GOTA` la reinicia en cada tramo entre nodos. No existen estilos de textura distintos por nodo. La prueba de tres nodos comprueba ambas distribuciones y que las tapas coloreadas solo aparecen en los extremos abiertos.
- Hecho por Copilot: eliminado el modelo incorrecto de textura distinta por nodo del prototipo; ampliada la comparación de textura a una cadena de tres nodos y documentada la diferencia `GLOBAL`/`POR_GOTA`.
- Verificado: 20 suites sin fallos; 8 láminas con Grafo idénticas a `main`.

- Turno 3 de Claude (13-12-2026, rama `estilo_grafo` desde esta, para PR de Samuel): `EstiloGrafo` en producción (paquete `geometria.composicion`, package-private) con el color de nodos, espina, mezcla y textura que estaba dentro de `Grafo`; `Grafo.Nodo`/`Arista` delegan en él y la API pública no cambia (sin `@Deprecated` nuevos). `Grafo.Rama` ganó `angulo`. 20 suites, 8 láminas idénticas, prototipo y `BenchPintable` sin cambios (×0,99).

- Turno 3b de Claude (13-12-2026, misma rama `estilo_grafo`): invalidación granular. Los cambios de color (`color/centro/lados/sectores/radio/radios/ajuste*`, `espina`, `mezcla`) ya no reconstruyen la geometría: `invalidaColor()` marca `estiloSucio` y descarta las preparaciones, y `construye()` rehace solo los rellenos (`reconstruyeEstilo()`); si falla, sigue sucio y el error se repite. `paso`, `tiradores`, `altura`, `reparto`, `ajustarPendientes` y la estructura siguen invalidando todo. Prueba nueva en `GrafoPruebas.invalidacion` (mismas gotas tras cambiar color/mezcla, error de sectores que se repite, disco). 20 suites sin fallos, 8 láminas idénticas.
- Turno 4 de Claude (14-12-2026, rama compartida): `Geometria.valida()` anticipa la validación de geometría/estilo; `Grupo` delega a sus miembros, `Grafo` fuerza su construcción y `Rejilla`/`RejillaF` llaman a `valida()` antes de consultar bounds. Añadidas pruebas de errores de configuración persistentes, corrección y propagación por `Grupo`.
- Turno de Copilot (14-12-2026): fetch y alineación con el head rebased `4687225`; se conservó la antigua referencia local como `explora-issue86-geometria-pintable-local-anterior-rebase`. `make -C implementacion/java test`: 20 suites, 0 fallos; `PruebaPrototipoPintable`: equivalencia exacta en las siete configuraciones y dos repartos. README actualizado para distinguir el prototipo de `EstiloGrafo` ya extraído en producción y documentar `Geometria.valida()`. Título y descripción de la PR corregidos para reflejar el estado actual y la aclaración de textura única.

- Turno 5 de Claude (14-12-2026, rama compartida): interpolación nativa opt-in (D4/D5). Decisiones de Samuel que recoge: nombres `GeomGota`/`GeomGrafo` (parte solo Geometria) y `Gota`/`Grafo` (Pintable) pendientes de migrar; Geometria no recibe el modelo en el diseño final; el aspecto actual es el defecto y la interpolación nativa es opt-in. Hecho en producción, sin cambiar el defecto: `Modelo.componentes/mezcla` (mezcla nativa de 3 componentes + opacidad: lineal con alfa premultiplicado en SRGB/LINEAL/OKLAB, K/S en KM con reflectancia mínima 0,02), `Degradado.en(x, modelo, out)` (los de `entre` interpolan en el modelo aunque se deformen), `color.RellenoModelo` (lo implementan las cadenas lateral y de funciones), `Grafo.interpolacionNativa(boolean)` (en `aporta`, sin textura). Pruebas `color.NativoPruebas` (16): con colores opacos la nativa = la mezcla entera del mismo modelo (≤ 2/255; OKLAB = LCH), 1001 valores distintos en un degradado de gris, apagada vuelve a los aportes de siempre exactamente. 21 suites sin fallos, 8 láminas idénticas. Demo: `ejemplos/InterpolacionNativa` (imagen `interpolacion_nativa.png`).
- Turno de Copilot (14-12-2026, head `ed57300`): fast-forward al commit de Claude; `make -C implementacion/java test` pasa 21 suites. README y descripción de la PR actualizados para registrar las APIs opt-in, sus rutas de fallback y que el modelo todavía llega por `Geometria.aporta(...)`; `prepara(modelo)` y la separación final siguen pendientes. Sin cambios de código productivo en este turno.

## Pendiente (para el siguiente turno)
- Interpolación nativa: llevarla al diseño con `prepara(modelo)` (hoy el modelo llega en `aporta`); texturas y `Combinacion` caen al ARGB; el alfa: `LCH` no premultiplica y la nativa sí (distintos solo con alfa < 1); KM nativo usa K/S con igual dispersión, no los pigmentos de `Pigmento`.
- `PintableGrafo` (prototipo) duplica parte de `EstiloGrafo`: cuando se decida el contrato público, evaluar si puede envolver el estilo de producción en lugar de copiarlo.
- Contrato público: nombres (`Rama`, `ramas`, `invertida`) y qué es estable; migración de la API fluida (`grafo.nodo(...).color(...)`).
- Decisiones D1 (nombres `…Geo`), D4/D5 (muestra y modelo en la preparación) siguen abiertas en la #86; no se tocaron.

## Notas de Claude
- Las ramas y sectores se exponen como `Grafo.Rama(arista, inicio, sectorContra, sectorNormal)`; el estilo replica la lógica de `Grafo.lateralDe`, así que si esta cambia hay que cambiar las dos (la prueba lo detecta).
- En los primeros turnos de Claude solo se tocó `Grafo.java` en producción (caché, `ramas`, `invertida`); después se extrajo `EstiloGrafo` y se añadieron `Geometria.valida()` y su llamada previa al pintado.
- Aclaración posterior de Samuel: hay una única textura por Grafo; `GLOBAL` la mapea de forma continua y `POR_GOTA` la reinicia en cada tramo. No hay texturas distintas asignadas a nodos.
