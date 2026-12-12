# Relevo entre agentes (issue #86, PR #125)

Un solo agente trabaja a la vez; Samuel da el turno. Al empezar: `git fetch` y rebase, sin `push --force`. Al terminar se actualiza este archivo.

## Turno actual
**Claude** (desde 2026-12-12 20:45). Samuel dio el relevo.

## Estado
- `Grafo.impacto(...)` y `PintableGrafo` existen como prototipo (Copilot, PR #125). Producción sin cambios de comportamiento: 8 láminas con Grafo idénticas a `main`.
- Pendiente: caché por (Opciones, Reparto) y por (arista, opciones); equivalencia por sectores de `radios`/`lados`/`sectores`; medida de rendimiento; precedencia textura local/global (abierta).

## Plan de este turno (Claude)
1. Caché de opciones en `impacto` y de rellenos en `PintableGrafo`.
2. Equivalencia por sectores comparando píxel a píxel con `Grafo` actual.
3. Medir rendimiento y dejar el resultado aquí.

## Notas
(se completan al terminar el turno)
