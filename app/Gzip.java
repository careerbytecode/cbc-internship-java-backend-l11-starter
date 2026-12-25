import com.sun.net.httpserver.HttpExchange;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.zip.GZIPOutputStream;

/** gzip (app/Gzip.java, Level 10 Optimizer): big answers (1 KB or more) are sent compressed when the browser says it can
 *  read gzip. Small answers stay plain: compressing them costs more than it saves. Web.handle() calls maybe(). */
public class Gzip {
    public static final int MIN = 1024;

    public static byte[] maybe(HttpExchange ex, byte[] body) throws IOException {
        String accept = ex.getRequestHeaders().getFirst("Accept-Encoding");
        if (accept == null || !accept.contains("gzip") || body.length < MIN) return body;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream z = new GZIPOutputStream(out)) { z.write(body); }
        ex.getResponseHeaders().set("Content-Encoding", "gzip");
        ex.getResponseHeaders().set("Vary", "Accept-Encoding");
        return out.toByteArray();
    }
}
