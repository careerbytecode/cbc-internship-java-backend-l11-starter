import com.sun.net.httpserver.HttpServer;

/** Run the real server (app/Serve.java). Free hosts set PORT; the key comes from APP_KEY, never from the code.
 *  Start it with:  javac --release 17 -d build app/*.java  and then  PORT=8000 APP_KEY=your-key java -cp build Serve */
public class Serve {
    /** The hash the app keeps; an empty APP_KEY gives an empty hash. */
    public static String keyHash(String key) {
        return key == null || key.isBlank() ? "" : Auth.hash(key);
    }

    public static void main(String[] a) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8000"));
        String key = System.getenv().getOrDefault("APP_KEY", "");
        HttpServer s = Web.start(port, keyHash(key), Integer.parseInt(System.getenv().getOrDefault("RATE_PER_MINUTE", "30")), System.getenv().getOrDefault("DATA_DIR", "data"));   // DATA_DIR: a folder of its own for tests
        System.out.println("listening on port " + s.getAddress().getPort());
        System.out.flush();
    }
}
