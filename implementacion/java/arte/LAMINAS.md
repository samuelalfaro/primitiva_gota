# Láminas de arte: nombres y fechas

Patrón de nombre de clase: `LYYYYMMDD_Titulo_by_Autor`. La `L` hace válido el identificador Java y la fecha ordena las piezas cronológicamente.
## Imágenes generadas

Todas las láminas guardan su imagen con `pintado.Exporta`: el nombre sale de la clase (`LYYYYMMDD_PaisajeVeraniego_by_Autor` → `YYYYMMDD_Paisaje_veraniego_render01_by_Autor.png`), la carpeta es `args[0]` (o la actual) y **nunca se sobreescribe**: el contador va siempre y, si ya existe, se guarda `..._render02_by_Autor.png`, `..._render03_...`.

- Las láminas con varias imágenes añaden una variante en minúsculas tras el título (`Llama`/`Nube_by_Vibe`: `a_plotter`, `b_rejilla_n1`...; `Abecedario_by_Claude`: `suave`/`recto`; `Abecedario_by_Vibe`: `detalle`; `SerpienteEnroscada`: `plano`).
- Todas las láminas reciben la carpeta de salida en `args[0]`. `Abecedario_by_Vibe` y `SerpienteEnroscada` usan además `args[1]` como opción (`detalle`, `plano`); `Abecedario_by_Vibe detalle` admite después los glifos a mostrar.
- Los PNG ya versionados en `arte/` conservan su nombre antiguo (en minúsculas): no se han renombrado.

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

### Piezas sin firma que existían duplicadas en `arte` y `ejemplos`

Se renombran en `arte`; la copia de `ejemplos` conserva el nombre antiguo y lleva un comentario `FIXME COPIA DUPLICADA` en su primera línea, para borrarla más adelante.

| Nombre anterior | Nombre actual | Fecha | Nota |
|---|---|---|---|
| `Flor` | `L20261028_Flor_by_Claude` | 2026-10-28 | Autor atribuido por Samuel |
| `Hoja` | `L20261028_Hoja_by_Claude` | 2026-10-28 | Autor atribuido por Samuel |
| `Caracol` | `L20261108_Caracol_by_Claude` | 2026-11-08 | Autor atribuido por Samuel |
| `Pez` | `L20261108_Pez_by_Claude` | 2026-11-08 | Autor atribuido por Samuel |
| `Colibri` | `L20261108_Colibri_by_Claude` | 2026-11-08 | Autor deducido del historial (commit firmado o mensaje) |
| `Serpiente` | `L20261108_Serpiente_by_Claude` | 2026-11-08 | Autor deducido del historial (commit firmado o mensaje) |
| `SerpienteEnroscada` | `L20261108_SerpienteEnroscada_by_Claude` | 2026-11-08 | Autor deducido del historial (commit firmado o mensaje) |
| `Betta` | `L20261120_Betta_by_Claude` | 2026-11-20 | Autor deducido del historial (commit firmado o mensaje) |
| `Dalia` | `L20261120_Dalia_by_Claude` | 2026-11-20 | Autor deducido del historial (commit firmado o mensaje) |
| `Malva` | `L20261120_Malva_by_Claude` | 2026-11-20 | Autor deducido del historial (commit firmado o mensaje) |
| `Pluma` | `L20261120_Pluma_by_Claude` | 2026-11-20 | Autor deducido del historial (commit firmado o mensaje) |
| `Trebol` | `L20261120_Trebol_by_Claude` | 2026-11-20 | Autor deducido del historial (commit firmado o mensaje) |
| `Medusa` | `L20261120_Medusa_by_Vibe` | 2026-11-20 | Autor deducido del historial (commit firmado o mensaje) |
| `PezAbisal` | `L20261121_PezAbisal_by_Vibe` | 2026-11-21 | Autor deducido del historial (commit firmado o mensaje) |
| `Abecedario` | `L20261125_Abecedario_by_Vibe` | 2026-11-25 | Autor deducido del historial (commit firmado o mensaje) |
| `BallenaV1` | `L20261108_BallenaV1_by_Grok` | 2026-11-08 | Autor atribuido por Samuel |
| `BallenaV2` | `L20261108_BallenaV2_by_Grok` | 2026-11-08 | Autor atribuido por Samuel |
| `BallenaV3` | `L20261108_BallenaV3_by_Grok` | 2026-11-08 | Autor atribuido por Samuel |

## Autores

`Claude`, `Grok`, `Vibe` (antes `Mistral`), `ChatGPT` (antes `codex`), `Gemini` y `Copilot` (gpt-6 luna, vía GitHub Copilot).

## Láminas nacidas con nombre nuevo

Estas entraron ya con el patrón `LYYYYMMDD_Titulo_by_Autor`, así que no tienen equivalencia; se anotan por su técnica.

| Lámina | Fecha | Técnica |
|---|---|---|
| `L20261210_Puntillismo_by_Claude` | 2026-12-10 | Atardecer hecho solo de gotas diminutas; el color no se mezcla en la paleta sino al mirar |
| `L20261210_Luciernagas_by_Claude` | 2026-12-10 | Puntillismo con punto adaptativo al contraste local y pasada de afino en bordes |
| `L20261213_RelojDeCielos_by_Copilot` | 2026-12-13 | Reloj de arena con dos cielos; los granos que caen se vuelven estrellas |
| `L20261213_ZorroDeLuna_by_Copilot` | 2026-12-13 | Zorro dormido bajo luna creciente; el cielo es una sola gota enorme recortada por el papel |
| `L20261214_Relevo_by_Vibe` | 2026-12-14 | Dos manos pasan el testigo; homenaje al RELEVO.md de la #86; el testigo es una gota rígida (d < r1 + r2) |

## Otros movimientos de esta fase

- `Sol2_by_Claude` y `Muestrario_by_Claude` pasan al módulo `ejemplos` (no son láminas: copia de prototipo y estudio de pinceladas).
- `TrenzaAleatoria`, `Mayusculas_by_Claude` y `Minusculas_by_Claude` se eliminan de `arte`: las dos últimas eran idénticas a `Abecedario_Mayusculas_by_Claude` y `Abecedario_Minusculas_by_Claude`; `TrenzaAleatoria` ya está en `ejemplos`.
- Las 18 piezas sin firma duplicadas en `arte` y `ejemplos` se renombran en `arte` (ver arriba); sus copias en `ejemplos` quedan marcadas para borrar.
