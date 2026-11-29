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
