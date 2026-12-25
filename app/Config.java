import java.util.ArrayList;
import java.util.List;

/** Settings from the environment (app/Config.java), never in the code: PARTNER_URL, PARTNER_TOKEN and WEBHOOK_SECRET. Read at
 *  call time, so a new value needs no code change. On your free host, set them on the host's Environment page. A test may set
 *  a Java system property with the same name: it wins over the environment (an empty one counts as not set). */
public class Config {
    public static final List<String> NAMES = List.of("PARTNER_URL", "PARTNER_TOKEN", "WEBHOOK_SECRET");

    public static String get(String name) {
        String v = System.getProperty(name);
        if (v == null) v = System.getenv(name);
        return v == null ? "" : v;
    }

    /** The settings that are not set yet (names only, never values). */
    public static List<String> missing() {
        List<String> out = new ArrayList<>();
        for (String n : NAMES) if (get(n).isEmpty()) out.add(n);
        return out;
    }
}
