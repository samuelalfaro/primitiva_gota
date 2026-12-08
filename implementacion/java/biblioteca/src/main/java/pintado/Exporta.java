package pintado;

import java.awt.image.RenderedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/**
 * Exportación segura de imágenes: el nombre del archivo sale de la clase que lo genera, la carpeta de salida de una
 * variable del sistema, y por defecto <b>nunca sobreescribe</b>.
 *
 * <p>
 * Una lámina se llama {@code LYYYYMMDD_Titulo_by_Autor} (el título en CamelCase) y su imagen
 * {@code YYYYMMDD_Titulo_con_palabras_by_Autor.png}: sin la {@code L}, con el título en snake case (solo la primera
 * letra en mayúscula) y el autor tal cual. Si el archivo ya existe se guarda con un contador entre el título y el
 * autor, sin tocar el anterior:
 * <pre>
 * 20261030_Paisaje_veraniego_by_Autor.png
 * 20261030_Paisaje_veraniego_render02_by_Autor.png
 * 20261030_Paisaje_veraniego_render03_by_Autor.png
 * </pre>
 * Una clase que no sigue el patrón usa su nombre simple en snake case, con el contador al final
 * ({@code Flor.png}, {@code Flor_render02.png}).
 *
 * <p>
 * La carpeta se resuelve con el valor de una variable: primero la propiedad de la JVM ({@code -Dgota.imagenes=...}) y
 * después la variable de entorno del mismo nombre en mayúsculas y con {@code _} ({@code GOTA_IMAGENES}); si no está
 * definida, la carpeta actual. Se crea si no existe.
 */
public final class Exporta {

    /** Qué hacer si el archivo ya existe. */
    public enum Modo {
        /** Por defecto: conserva el existente y guarda una versión nueva con contador ({@code _render02}, {@code _render03}...). */
        VERSION,
        /** Sustituye el archivo de la primera versión (el único modo que borra algo). */
        SOBREESCRIBIR
    }

    /** Variable que se consulta si no se indica otra. */
    public static final String VARIABLE = "gota.imagenes";

    private static final Pattern LAMINA = Pattern.compile("L(\\d{8})_(.+)_by_([^_]+)");
    private static final int MAX_VERSIONES = 10_000;

    private Exporta() {
    }

    /** Guarda en la carpeta de {@link #VARIABLE}, sin sobreescribir. */
    public static Path imagen(Class<?> clase, RenderedImage imagen) {
        return imagen(clase, imagen, VARIABLE, Modo.VERSION);
    }

    /** Guarda en la carpeta que da la variable indicada, sin sobreescribir. */
    public static Path imagen(Class<?> clase, RenderedImage imagen, String variable) {
        return imagen(clase, imagen, variable, Modo.VERSION);
    }

    /** Guarda en la carpeta que da la variable indicada, con el modo indicado. */
    public static Path imagen(Class<?> clase, RenderedImage imagen, String variable, Modo modo) {
        return imagen(clase, imagen, carpeta(variable), modo);
    }

    /**
     * Guarda en una carpeta concreta. Devuelve la ruta realmente escrita. Con {@link Modo#VERSION} la creación es
     * atómica ({@code CREATE_NEW}), de modo que dos procesos a la vez no se pisan: cada uno obtiene su versión.
     */
    public static Path imagen(Class<?> clase, RenderedImage imagen, Path carpeta, Modo modo) {
        try {
            Files.createDirectories(carpeta);
            if (modo == Modo.SOBREESCRIBIR) {
                Path destino = carpeta.resolve(nombre(clase, 1));
                escribe(imagen, destino, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
                return destino;
            }
            for (int v = 1; v <= MAX_VERSIONES; v++) {
                Path destino = carpeta.resolve(nombre(clase, v));
                try {
                    escribe(imagen, destino, StandardOpenOption.CREATE_NEW);
                    return destino;
                } catch (FileAlreadyExistsException ocupado) {
                    // existe: se prueba con la versión siguiente
                }
            }
            throw new IllegalStateException("Demasiadas versiones de " + nombre(clase, 1) + " en " + carpeta);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void escribe(RenderedImage imagen, Path destino, StandardOpenOption... opciones) throws IOException {
        // La apertura va fuera del try: si falla (p. ej. el archivo ya existe con CREATE_NEW) no se ha creado nada
        // y no hay que borrar nada, porque lo que hay allí es de otra exportación.
        OutputStream os = Files.newOutputStream(destino, opciones);
        boolean escrito = false;
        try (os) {
            escrito = ImageIO.write(imagen, "png", os);
        } finally {
            if (!escrito) Files.deleteIfExists(destino);       // lo creado por esta llamada no queda vacío ni a medias
        }
        if (!escrito) throw new IOException("No hay escritor PNG para la imagen");
    }

    /**
     * Nombre del archivo de la versión {@code version} (1 = sin contador; 2 en adelante = {@code render02}...).
     */
    public static String nombre(Class<?> clase, int version) {
        String simple = clase.getSimpleName();
        String contador = version <= 1 ? "" : String.format("_render%02d", version);
        Matcher m = LAMINA.matcher(simple);
        if (m.matches())
            return m.group(1) + "_" + snake(m.group(2)) + contador + "_by_" + m.group(3) + ".png";
        return snake(simple) + contador + ".png";
    }

    /**
     * {@code NocheDeViento} → {@code Noche_de_viento}; {@code BallenaV1} → {@code Ballena_v1}; respeta los guiones bajos
     * que ya haya ({@code Abecedario_Mayusculas} → {@code Abecedario_mayusculas}).
     */
    static String snake(String titulo) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < titulo.length(); i++) {
            char c = titulo.charAt(i);
            if (Character.isUpperCase(c) && i > 0) {
                char p = titulo.charAt(i - 1);
                if (Character.isLowerCase(p) || Character.isDigit(p)) sb.append('_');
            }
            sb.append(Character.toLowerCase(c));
        }
        if (sb.length() > 0) sb.setCharAt(0, Character.toUpperCase(sb.charAt(0)));
        return sb.toString();
    }

    /** Carpeta de salida: propiedad, después variable de entorno ({@code gota.imagenes} → {@code GOTA_IMAGENES}), después «.». */
    public static Path carpeta(String variable) {
        String v = System.getProperty(variable);
        if (v == null || v.isBlank()) v = System.getenv(variable.toUpperCase().replace('.', '_'));
        return Path.of(v == null || v.isBlank() ? "." : v.strip());
    }
}
