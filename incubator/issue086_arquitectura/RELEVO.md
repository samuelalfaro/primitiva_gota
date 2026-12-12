# Relevo entre agentes (issue #86, PR #125)

Un solo agente trabaja a la vez; Samuel da el turno. Al empezar: `git fetch` y rebase, sin `push --force`. Al terminar se actualiza este archivo.

## Turno actual
**Samuel** (el turno de Claude terminó el 2026-12-12). Siguiente agente: lo decide Samuel.

## Estado
- `Grafo.impacto(...)` y `PintableGrafo` existen como prototipo (Copilot, PR #125). Producción sin cambios de comportamiento: 8 láminas con Grafo idénticas a `main`.
- Hecho por Claude: caché de opciones en `Grafo` por (Opciones, Reparto) y de rellenos en `PintableGrafo` por (arista, opciones); `Grafo.ramas(nodo)` e `invertida(arista)` (solo lectura); `PintableGrafo` replica `color/centro/lados/sectores/radio/radios/espina` y el disco; `pruebaSectores` (6 configuraciones x 2 repartos x PLANO/TRAZO, igualdad exacta); `BenchPintable` (x1,00-1,01, imágenes idénticas).
- Verificado: 20 suites sin fallos; 8 láminas con Grafo idénticas a `main`.

## Pendiente (para el siguiente turno)
- Precedencia textura local/global (abierta; el prototipo hace que la local sustituya a la global).
- `ajusteLateral`/`ajusteArco` (deprecados) no están replicados.
- Contrato público: nombres (`Rama`, `ramas`, `invertida`) y qué es estable; migración de la API fluida (`grafo.nodo(...).color(...)`).
- Decisiones D1 (nombres `…Geo`), D4/D5 (muestra y modelo en la preparación) siguen abiertas en la #86; no se tocaron.

## Notas de Claude
- Las ramas y sectores se exponen como `Grafo.Rama(arista, inicio, sectorContra, sectorNormal)`; el estilo replica la lógica de `Grafo.lateralDe`, así que si esta cambia hay que cambiar las dos (la prueba lo detecta).
- Solo se ha tocado `Grafo.java` en producción (caché, `ramas`, `invertida`); sin cambios de comportamiento.
