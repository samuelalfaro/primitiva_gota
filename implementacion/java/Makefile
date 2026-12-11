# Compila, prueba y ejecuta ejemplos y arte solo con el JDK (javac/java): Maven es una ayuda, no un requisito.
# Mismo reparto de directorios que Maven (target/classes, target/test-classes, target/imagenes), así que
# ./ejemplos.sh y "make" se pueden alternar con "mvn" sin recompilar de más.
#
#   make                         compila la biblioteca, las pruebas, el módulo espectral, los ejemplos y el arte
#   make test                    ejecuta los niveles rápidos: unitarias + regresion
#   make test NIVELES=estudio    un nivel concreto (unitarias, regresion, estudio); varios separados por comas
#   make test-todo               todos los niveles (las matrices de estudio tardan minutos)
#   make ejemplo EJ=Flor         ejecuta un ejemplo (o una pieza de arte: EJ=L20261129_Amapolas_by_Claude); la imagen queda en target/imagenes
#   make clean                   borra target/
#
# Variables: JAVAC, JAVA (por defecto los del PATH), OUT (target), RELEASE (vacío: el nivel del JDK; RELEASE=17
# fuerza el nivel 17, y necesita lib/ct.sym, que falta en algunos JDK de Ubuntu: en ese caso usa SOURCE=17).
# Solo hace falta un JDK 17 o posterior, y funciona sin entorno gráfico (java.awt.headless=true).

JAVAC   ?= javac
JAVA    ?= java
OUT     ?= target
RELEASE ?=
SOURCE  ?=
NIVELES ?= unitarias,regresion

JFLAGS  = -nowarn -encoding UTF-8 \
          $(if $(RELEASE),--release $(RELEASE)) \
          $(if $(SOURCE),-source $(SOURCE) -target $(SOURCE))
HEADLESS = -Djava.awt.headless=true

MAIN_SRC     := $(shell find biblioteca/src/main/java -name '*.java')
TEST_SRC     := $(shell find biblioteca/src/test/java -name '*.java')
ESPECTRAL_SRC := $(shell find espectral/src/main/java -name '*.java')
EJEMPLOS_SRC := $(shell find ejemplos/src/main/java -name '*.java')
ARTE_SRC     := $(shell find arte/src/main/java -name '*.java')
RESOURCES    := $(shell find biblioteca/src/test/resources -type f 2>/dev/null)

CLASSES          = $(abspath $(OUT))/classes
TEST_CLASSES     = $(abspath $(OUT))/test-classes
ESPECTRAL_CLASSES = $(abspath $(OUT))/espectral-classes
EJEMPLOS_CLASSES = $(abspath $(OUT))/ejemplos-classes
ARTE_CLASSES     = $(abspath $(OUT))/arte-classes
IMAGENES         = $(abspath $(OUT))/imagenes
SEP              = :

.PHONY: all test test-todo ejemplo clean

all: $(TEST_CLASSES)/.compilado $(ESPECTRAL_CLASSES)/.compilado $(EJEMPLOS_CLASSES)/.compilado $(ARTE_CLASSES)/.compilado

$(CLASSES)/.compilado: $(MAIN_SRC)
	@mkdir -p $(CLASSES)
	@echo "javac: biblioteca -> $(CLASSES)"
	@$(JAVAC) $(JFLAGS) -d $(CLASSES) $(MAIN_SRC)
	@touch $@

$(TEST_CLASSES)/.compilado: $(CLASSES)/.compilado $(TEST_SRC) $(RESOURCES)
	@mkdir -p $(TEST_CLASSES)
	@echo "javac: pruebas -> $(TEST_CLASSES)"
	@$(JAVAC) $(JFLAGS) -cp $(CLASSES) -d $(TEST_CLASSES) $(TEST_SRC)
	@if [ -d biblioteca/src/test/resources ]; then cp -r biblioteca/src/test/resources/. $(TEST_CLASSES)/; fi
	@touch $@

$(ESPECTRAL_CLASSES)/.compilado: $(CLASSES)/.compilado $(ESPECTRAL_SRC)
	@mkdir -p $(ESPECTRAL_CLASSES)
	@echo "javac: espectral -> $(ESPECTRAL_CLASSES)"
	@$(JAVAC) $(JFLAGS) -cp $(CLASSES) -d $(ESPECTRAL_CLASSES) $(ESPECTRAL_SRC)
	@touch $@

$(EJEMPLOS_CLASSES)/.compilado: $(CLASSES)/.compilado $(ESPECTRAL_CLASSES)/.compilado $(EJEMPLOS_SRC)
	@mkdir -p $(EJEMPLOS_CLASSES)
	@echo "javac: ejemplos -> $(EJEMPLOS_CLASSES)"
	@$(JAVAC) $(JFLAGS) -cp $(CLASSES)$(SEP)$(ESPECTRAL_CLASSES) -d $(EJEMPLOS_CLASSES) $(EJEMPLOS_SRC)
	@touch $@

$(ARTE_CLASSES)/.compilado: $(CLASSES)/.compilado $(ESPECTRAL_CLASSES)/.compilado $(ARTE_SRC)
	@mkdir -p $(ARTE_CLASSES)
	@echo "javac: arte -> $(ARTE_CLASSES)"
	@$(JAVAC) $(JFLAGS) -cp $(CLASSES)$(SEP)$(ESPECTRAL_CLASSES) -d $(ARTE_CLASSES) $(ARTE_SRC)
	@touch $@

# Todas lanza cada suite en su JVM, con target/imagenes como directorio de trabajo (hay que lanzarla desde aquí).
test: all
	@mkdir -p $(IMAGENES)
	$(JAVA) $(HEADLESS) -Dgota.fuentes=$(CURDIR)/biblioteca/src/main/java -cp $(CLASSES)$(SEP)$(TEST_CLASSES) \
	    common.Todas $(CLASSES)$(SEP)$(TEST_CLASSES) $(NIVELES)

test-todo:
	$(MAKE) test NIVELES=unitarias,regresion,estudio

ejemplo: all
	@test -n "$(EJ)" || { echo "uso: make ejemplo EJ=Flor"; exit 2; }
	@mkdir -p $(IMAGENES)
	cd $(IMAGENES) && $(JAVA) $(HEADLESS) -cp $(CLASSES)$(SEP)$(TEST_CLASSES)$(SEP)$(ESPECTRAL_CLASSES)$(SEP)$(EJEMPLOS_CLASSES)$(SEP)$(ARTE_CLASSES) $(EJ)

# Banco de escenas sintéticas para medir los motores de composición (no es una suite de pruebas).
# Uso: make rendimiento ARGS="-e apilado_64 -m Rejilla -r 5"
rendimiento: all
	@mkdir -p $(IMAGENES)
	cd $(IMAGENES) && $(JAVA) $(HEADLESS) -cp $(CLASSES)$(SEP)$(TEST_CLASSES) pintado.RendimientoEscenas $(ARGS)

clean:
	rm -rf $(OUT)
