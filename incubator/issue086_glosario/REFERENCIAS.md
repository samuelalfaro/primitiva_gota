# Referencias del estudio #86

A hombros de gigantes. Esta lista vive en su propio archivo para que no se pierda ni se vea afectada por las ediciones del README; el README del estudio y el de `rejilla/aporte_float` solo la enlazan. (Markdown no tiene inclusión de archivos: GitHub solo admite enlaces, así que los README apuntan aquí con un enlace relativo.)

Las citas están hechas de memoria salvo donde se indica un enlace; los años y las páginas deben comprobarse antes de citarlas en un texto formal.

## Color y pigmentos
- **Ronald van Wijnen, [spectral.js](https://github.com/rvanwijnen/spectral.js)** (MIT, copyright 2025). De aquí salen los 7 espectros base de `EspectralDatos`, las funciones de adaptación de color (CMF) y la concentración `factor² · tinte² · luminancia` de la mezcla. `EspectralG` es un port propio con bandas agrupadas. Sus datos no son pigmentos medidos.
- **Paul Kubelka y Franz Munk, 1931**, «Ein Beitrag zur Optik der Farbanstriche», Zeitschrift für technische Physik 12. El modelo de dos flujos (K y S).
- **Paul Kubelka, 1948**, «New contributions to the optics of intensely light-scattering materials, Part I», Journal of the Optical Society of America 38. La reflectancia de una capa de espesor óptico finito sobre un fondo (la fórmula con coth que usa `RejillaE`).
- **Björn Ottosson, 2020**, «A perceptual color space for image processing». El espacio Oklab de `Oklab.java`.

## Rejilla y composición
- **Loren Carpenter, 1984**, «The A-buffer, an antialiased hidden surface method» (SIGGRAPH). La Rejilla se parece a un A-buffer (lista de fragmentos por muestra, ordenados y compuestos); el término «fragmento» viene de ahí y de los fragment shaders de OpenGL.

## Ruido y texturas
- **Ken Perlin, 1985**, «An image synthesizer» (SIGGRAPH), y **2002**, «Improving noise» (SIGGRAPH). El ruido de gradientes y la interpolación quíntica de `PruebaRuidoGota`. La implementación es propia (gradientes por ángulo aleatorio y permutación), no el código de referencia de Perlin.
- **Ken Perlin, 2001**, «Noise hardware» (apuntes del curso de SIGGRAPH sobre shading en tiempo real): el ruido simplex. **Stefan Gustavson, 2005**, «Simplex noise demystified»: la descripción del algoritmo en 2D que sigue `PruebaRuidoSimplex` (deformación de la rejilla con F2 y G2, núcleo (0,5 − d²)⁴); la implementación es propia y con gradientes de ángulo aleatorio, no su código. Las dos citas, de memoria.
- **Andrey Mishkinis**, [«Advanced Terrain Texture Splatting»](https://gamedev.net/articles/programming/graphics/advanced-terrain-texture-splatting-r3287) (el año no se ha comprobado). La mezcla de texturas por altura con un ruido en la zona de transición, de la que parte la idea del pincel seco con borde duro pero irregular (suavizado estrecho de ruido − umbral). Idea de Samuel, con esta familia de técnicas como antecedente.

## Geometría de la gota
- Quilez, Asente, Berio, Kilgard, Schmidt, Russig y la patente de Adobe sobre *folding avoidance*: están en la sección «Referencias y aviso sobre patentes» de `ESTUDIO_SOLAPES.md` y no se repiten aquí. Samuel sigue los vídeos de Iñigo Quilez sobre campos de distancia como método de trabajo.

## Colaboradores
Las láminas y ejemplos de varios autores (ChatGPT, Grok, Gemini, Mistral Vibe, Claude y otros) están en el README del repositorio, con la convención de nombres `_by_<autor>`.
