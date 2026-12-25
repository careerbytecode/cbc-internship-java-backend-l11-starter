import java.util.Map;

/** One v2.0 feature (app/F*.java): its route, whether it needs the API key, what it does, and the code that answers.
 *  V2.java lists the 6 features; Web.java asks V2 first, so every v1 route keeps working. */
public interface Feature {
    String method();
    String path();
    boolean needKey();
    String does();
    Web.Reply handle(Store store, Map<String, String> query, byte[] body) throws Exception;

    /** Features that need the request headers (a webhook signature) override this one; the rest use handle() above. */
    default Web.Reply handle(Store store, Map<String, String> query, Map<String, String> headers, byte[] body) throws Exception {
        return handle(store, query, body);
    }
}
