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
 * {@code YYYYMMDD_Titulo_con_palabras_render01_by_Autor.png}: sin la {@code L}, con el título en snake case (solo la
 * primera letra en mayúscula), un contador {@code renderNN} que <b>va siempre</b> entre el título y el autor, y el autor
 * tal cual. Si el archivo ya existe se guarda con el contador siguiente, sin tocar el anterior:
 * <pre>
 * 20261030_Paisaje_veraniego_render01_by_Autor.png
 * 20261030_Paisaje_veraniego_render02_by_Autor.png
 * 20261030_Paisaje_veraniego_render03_by_Autor.png
 * </pre>
 * Una clase que no sigue el patrón usa su nombre simple en snake case, con el contador al final
 * ({@code Flor_render01.png}, {@code Flor_render02.png}).
 *
 * <p>
 * Si una misma clase genera varias imágenes distintas (una por variante), se indica una <em>variante</em>, que va en
 * minúsculas detrás del título: {@code 20261125_Abecedario_detalle_render01_by_Vibe.png}.
 *
 * <p>
 * La carpeta es la primera de los argumentos del {@code main} ({@code args[0]}) o, si no hay, la carpeta actual:
 * <pre>
 * Exporta.imagen(L20261030_PaisajeVeraniego_by_Autor.class, im, args);
 * </pre>
 * Se crea si no existe.
 */
public final class Exporta {

    /** Qué hacer si el archivo ya existe. */
    public enum Modo {
        /** Por defecto: conserva el existente y guarda una versión nueva con contador ({@code _render02}, {@code _render03}...). */
        VERSION,
        /** Sustituye el archivo de la primera versión (el único modo que borra algo). */
        SOBREESCRIBIR
    }

    private static final Pattern LAMINA = Pattern.compile("L(\\d{8})_(.+)_by_([^_]+)");
    private static final int MAX_VERSIONES = 10_000;

    private Exporta() {
    }

    /** Guarda en la carpeta {@code args[0]} (o la actual si no hay argumentos), sin sobreescribir. */
    public static Path imagen(Class<?> clase, RenderedImage imagen, String[] args) {
        return imagen(clase, imagen, carpeta(args), Modo.VERSION);
    }

    /** Guarda en la carpeta {@code args[0]} (o la actual si no hay argumentos), con el modo indicado. */
    public static Path imagen(Class<?> clase, RenderedImage imagen, String[] args, Modo modo) {
        return imagen(clase, imagen, carpeta(args), modo);
    }

    /** Guarda una variante de la lámina en la carpeta {@code args[0]} (o la actual), sin sobreescribir. */
    public static Path imagen(Class<?> clase, RenderedImage imagen, String[] args, String variante) {
        return imagen(clase, imagen, carpeta(args), variante, Modo.VERSION);
    }

    /** Guarda una variante de la lámina en una carpeta concreta, sin sobreescribir. */
    public static Path imagen(Class<?> clase, RenderedImage imagen, Path carpeta, String variante) {
        return imagen(clase, imagen, carpeta, variante, Modo.VERSION);
    }

    /** Guarda en una carpeta concreta, sin sobreescribir. */
    public static Path imagen(Class<?> clase, RenderedImage imagen, Path carpeta) {
        return imagen(clase, imagen, carpeta, Modo.VERSION);
    }

    /**
     * Guarda en una carpeta concreta. Devuelve la ruta realmente escrita. Con {@link Modo#VERSION} la creación es
     * atómica ({@code CREATE_NEW}), de modo que dos procesos a la vez no se pisan: cada uno obtiene su versión.
     */
    public static Path imagen(Class<?> clase, RenderedImage imagen, Path carpeta, Modo modo) {
        return imagen(clase, imagen, carpeta, null, modo);
    }

    /** Como {@link #imagen(Class, RenderedImage, Path, Modo)}, con una variante (puede ser {@code null}) en el nombre. */
    public static Path imagen(Class<?> clase, RenderedImage imagen, Path carpeta, String variante, Modo modo) {
        try {
            Files.createDirectories(carpeta);
            if (modo == Modo.SOBREESCRIBIR) {
                Path destino = carpeta.resolve(nombre(clase, variante, 1));
                escribe(imagen, destino, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
                return destino;
            }
            for (int v = 1; v <= MAX_VERSIONES; v++) {
                Path destino = carpeta.resolve(nombre(clase, variante, v));
                try {
                    escribe(imagen, destino, StandardOpenOption.CREATE_NEW);
                    return destino;
                } catch (FileAlreadyExistsException ocupado) {
                    // existe: se prueba con la versión siguiente
                }
            }
            throw new IllegalStateException("Demasiadas versiones de " + nombre(clase, variante, 1) + " en " + carpeta);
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

    /** Nombre del archivo de la versión {@code version}: el contador va siempre ({@code render01}, {@code render02}...). */
    public static String nombre(Class<?> clase, int version) {
        return nombre(clase, null, version);
    }

    /** Como {@link #nombre(Class, int)}, con una variante opcional detrás del título (en minúsculas). */
    public static String nombre(Class<?> clase, String variante, int version) {
        String simple = clase.getSimpleName();
        String v = variante == null || variante.isBlank() ? "" : "_" + variante.strip().toLowerCase();
        String contador = String.format("_render%02d", version);
        Matcher m = LAMINA.matcher(simple);
        if (m.matches())
            return m.group(1) + "_" + snake(m.group(2)) + v + contador + "_by_" + m.group(3) + ".png";
        return snake(simple) + v + contador + ".png";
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

    /** Carpeta de salida: {@code args[0]} si existe y no está vacío; si no, la carpeta actual. */
    public static Path carpeta(String[] args) {
        return Path.of(args != null && args.length > 0 && !args[0].isBlank() ? args[0].strip() : ".");
    }
}
