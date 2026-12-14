# Texturas en coordenadas de camino: qué faltó en el nautilo

Propuesta de Claude (14-12-2026), a debatir. El experimento está en `implementacion/java/ejemplos/.../TexturaCamino.java`
(`Textura_camino_render01.png` es su resultado). No toca la API.

## El caso
Los tabiques de `L20261214_Nautilo_by_Claude` son líneas a ángulos fijos de una espiral logarítmica, repartidas de forma geométrica.
Se pensaron como textura del `Grafo` y no se pudieron pedir con `(u, v)`; se acabaron dibujando como geometría.

## Qué se midió
1. **`v` del Grafo no es 0..1 a lo largo de la cadena.** Con `Reparto.GLOBAL` el cuerpo ocupa `[c1, c3]` de la tira (1/4..3/4 por defecto) y
   las tapas de los extremos libres, el resto. Quien lo ignora cuenta la mitad de tabiques.
2. **Con `v` convertido a longitud de camino `s` (px) el mapeo es limpio.** Rayas de 40 px en `s` cruzan el tubo de lado a lado, rectas y
   regulares: la información está, solo hay que exponerla (`Grafo.orden(Nodo)`, la tira de las opciones y los radios bastan).
3. **Las tapas (semidiscos) no tienen `s`.** En ellas `v` recorre el semidisco; una textura de camino debe saturar o ser transparente.
4. **Las líneas finas delatan las costuras entre gotas.** Cada píxel toma `v` de la gota más cercana, y entre dos gotas contiguas el
   mapeo salta unos píxeles en un tubo muy curvo: con 150 nodos los tabiques de 2 px salen cortados y quebrados; con 400 son continuos.
   Es un error de mapeo que una textura suave oculta y una línea fina no.
5. **Una línea de grosor fijo en `s` es una cuña en píxeles** (más ancha por fuera de la curva). Compensar con la curvatura firmada
   mejoró la continuidad pero no igualó el grosor; queda abierto.

## Necesidades, de menor a mayor
- **N1** `s` en píxeles y longitud total del camino. Hoy se obtiene con API pública, pero hace falta conocer `c1`/`c3` y los nodos.
- **N2** Semiancho local (px) en `s`, para trazos de grosor fijo y relieves proporcionales al tubo.
- **N3** Lado y curvatura firmada: de qué lado cae `u = 0` y el radio de curvatura del eje.
- **N4** Identidad de la gota y del nodo (índice), para patrones por nodo sin pasar por `s`.
- **N5** Tratamiento de las tapas definido en el contrato (saturar, transparente o su propio espacio).

## Decisiones de Samuel (14-12-2026)
- **Tapas transparentes.** La textura de camino no cubre los semidiscos de los extremos libres: queda compatible con una pincelada, que
  acaba donde acaba la cadena, y se evita definir un espacio de coordenadas en el semidisco. (N5 resuelto.)
- **El contexto, como record.** `Muestra(s, u, v, largo, semiancho)` hoy; puede ganar `curvatura` y `gota` (N3, N4) sin cambiar el tipo
  de la función: `TexturaCamino { int muestrea(Muestra m) }`. La demo ya lo usa, con un adaptador a la `Textura` de la tira.

## Forma posible, lo que queda
Que `Grafo.textura(TexturaCamino)` haga el adaptador por dentro y que el Grafo publique N3 y N4. La textura vectorial (recursiva)
queda fuera: solo es otra forma de generar `muestrea(...)`.

## Pendiente
Las costuras entre gotas en tubos muy curvos (punto 4; #29) y la cuña de las líneas de grosor fijo (punto 5).
