# Láminas de arte: nombres y fechas

Patrón de nombre de clase: `LYYYYMMDD_Titulo_by_Autor`. La `L` hace válido el identificador Java y la fecha ordena las piezas cronológicamente.
Los PNG generados **no cambian de nombre** en esta fase (los nombres de salida los resolverá más adelante una función de exportación).

## Cómo se ha fechado

La fecha es la del **primer commit del fichero** (fecha de autor, siguiendo renombrados con `git log --follow`): es una cota superior de la fecha de creación, no la fecha exacta.
Hay desfases posibles de horas o de un día. En las piezas subidas por Samuel en nombre de otros modelos, la fecha es la de subida. Pendiente cruzar con PR e issues.

## Equivalencias (nombre anterior → nombre actual)

| Nombre anterior | Nombre actual | Fecha | Nota |
|---|---|---|---|
| `Medusa_by_Grok` | `L20261120_Medusa_by_Grok` | 2026-11-20 |  |
| `Caballito_by_Claude` | `L20261121_Caballito_by_Claude` | 2026-11-21 |  |
| `Pulpo_by_Grok` | `L20261121_Pulpo_by_Grok` | 2026-11-21 |  |
| `Verdolaga_by_Grok` | `L20261121_Verdolaga_by_Grok` | 2026-11-21 |  |
| `Escarabajo_by_Gemini` | `L20261122_Escarabajo_by_Gemini` | 2026-11-22 |  |
| `Golondrina_by_Claude` | `L20261124_Golondrina_by_Claude` | 2026-11-24 |  |
| `Manta_by_Claude` | `L20261124_Manta_by_Claude` | 2026-11-24 |  |
| `Monarca_by_Claude` | `L20261124_Monarca_by_Claude` | 2026-11-24 |  |
| `Tortuga_by_Claude` | `L20261124_Tortuga_by_Claude` | 2026-11-24 |  |
| `AbecedarioMayusculas_by_Grok` | `L20261125_AbecedarioMayusculas_by_Grok` | 2026-11-25 |  |
| `AbecedarioMinusculas_by_Grok` | `L20261125_AbecedarioMinusculas_by_Grok` | 2026-11-25 |  |
| `Abecedario_Mayusculas_by_Claude` | `L20261125_Abecedario_Mayusculas_by_Claude` | 2026-11-25 |  |
| `Abecedario_Minusculas_by_Claude` | `L20261125_Abecedario_Minusculas_by_Claude` | 2026-11-25 |  |
| `Abecedario_by_Claude` | `L20261125_Abecedario_by_Claude` | 2026-11-25 |  |
| `Abecedario_by_codex` | `L20261127_Abecedario_by_ChatGPT` | 2026-11-27 |  |
| `Pulpo_by_Mistral` | `L20261127_Pulpo_by_Vibe` | 2026-11-27 |  |
| `Cintas_by_Grok` | `L20261128_Cintas_by_Grok` | 2026-11-28 |  |
| `Llama_by_Mistral` | `L20261128_Llama_by_Vibe` | 2026-11-28 |  |
| `Loto_by_Grok` | `L20261128_Loto_by_Grok` | 2026-11-28 |  |
| `Nube_by_Claude` | `L20261128_Nube_by_Claude` | 2026-11-28 |  |
| `Nube_by_Mistral` | `L20261128_Nube_by_Vibe` | 2026-11-28 |  |
| `Sol_by_Claude` | `L20261128_Sol_by_Claude` | 2026-11-28 |  |
| `Amapolas2_by_Claude` | `L20261129_Amapolas2_by_Claude` | 2026-11-29 |  |
| `Amapolas3_by_Claude` | `L20261129_Amapolas3_by_Claude` | 2026-11-29 |  |
| `Amapolas_by_Claude` | `L20261129_Amapolas_by_Claude` | 2026-11-29 |  |
| `Aurora2_by_Claude` | `L20261130_Aurora2_by_Claude` | 2026-11-30 |  |
| `Aurora_by_Claude` | `L20261130_Aurora_by_Claude` | 2026-11-30 |  |
| `Viento_by_Claude` | `L20261130_Viento_by_Claude` | 2026-11-30 |  |
| `Arce_by_Claude` | `L20261201_Arce_by_Claude` | 2026-12-01 |  |
| `Bambu2_by_Claude` | `L20261201_Bambu2_by_Claude` | 2026-12-01 |  |
| `Bambu_by_Claude` | `L20261201_Bambu_by_Claude` | 2026-12-01 |  |
| `Atardecer_by_Mistral` | `L20261202_Atardecer_by_Vibe` | 2026-12-02 |  |
| `NocheDeViento_by_ChatGPT` | `L20261202_NocheDeViento_by_ChatGPT` | 2026-12-02 |  |
| `PlumaSeca_by_Grok` | `L20261202_PlumaSeca_by_Grok` | 2026-12-02 |  |
| `Alba2_by_Claude` | `L20261203_Alba2_by_Claude` | 2026-12-03 |  |
| `Alba_by_Claude` | `L20261203_Alba_by_Claude` | 2026-12-03 |  |
| `Helecho_by_Mistral` | `L20261203_Helecho_by_Vibe` | 2026-12-03 |  |
| `Marea_by_Claude` | `L20261203_Marea_by_Claude` | 2026-12-03 |  |

## Autores

`Claude`, `Grok`, `Vibe` (antes `Mistral`), `ChatGPT` (antes `codex`) y `Gemini`.

## Otros movimientos de esta fase

- `Sol2_by_Claude` y `Muestrario_by_Claude` pasan al módulo `ejemplos` (no son láminas: copia de prototipo y estudio de pinceladas).
- `TrenzaAleatoria`, `Mayusculas_by_Claude` y `Minusculas_by_Claude` se eliminan de `arte`: las dos últimas eran idénticas a `Abecedario_Mayusculas_by_Claude` y `Abecedario_Minusculas_by_Claude`; `TrenzaAleatoria` ya está en `ejemplos`.
- Sin renombrar todavía (pendiente de decidir su ubicación): 18 piezas sin firma que existen, idénticas, en `arte` y en `ejemplos`.
