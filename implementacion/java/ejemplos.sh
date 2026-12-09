#!/bin/sh
# Uso: ./ejemplos.sh Flor   (o Hoja, Figura8, EstrellaTapas, L20261129_Amapolas_by_Claude, ...). Las imágenes quedan en target/imagenes.
# Sabe leer las clases compiladas por "make" (target/...) o por "mvn" (biblioteca/target/..., ejemplos/target/...).
set -e
cd "$(dirname "$0")"
if [ -d target/test-classes ] && [ -d target/ejemplos-classes ] && [ -d target/espectral-classes ] && [ -d target/arte-classes ]; then
    CP=../classes:../test-classes:../espectral-classes:../ejemplos-classes:../arte-classes
elif [ -d biblioteca/target/test-classes ] && [ -d espectral/target/classes ] && [ -d ejemplos/target/classes ] && [ -d arte/target/classes ]; then
    CP=../../biblioteca/target/classes:../../biblioteca/target/test-classes:../../espectral/target/classes:../../ejemplos/target/classes:../../arte/target/classes
elif command -v mvn >/dev/null 2>&1; then
    mvn -q -DskipTests install
    CP=../../biblioteca/target/classes:../../biblioteca/target/test-classes:../../espectral/target/classes:../../ejemplos/target/classes:../../arte/target/classes
else
    make
    CP=../classes:../test-classes:../espectral-classes:../ejemplos-classes:../arte-classes
fi
mkdir -p target/imagenes
cd target/imagenes
exec java -Djava.awt.headless=true -cp "$CP" "${1:?falta el nombre del ejemplo}"
