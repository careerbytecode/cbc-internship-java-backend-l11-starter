import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/** API keys and a rate limit (app/Auth.java). The app keeps only the SHA-256 hash of the key, compares in constant time
 *  (MessageDigest.isEqual) and lets one key make 30 calls a minute. */
public class Auth {
    public static String hash(String key) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder();
            for (byte x : d) b.append(String.format("%02x", x));
            return b.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static boolean ok(String given, String storedHash) {
        if (storedHash.isEmpty()) return false;   // no APP_KEY set = nobody gets in (fail closed)
        if (given == null || given.isEmpty()) return false;
        return MessageDigest.isEqual(hash(given).getBytes(StandardCharsets.UTF_8), storedHash.getBytes(StandardCharsets.UTF_8));
    }

    /** At most limit calls per window for each key (a sliding window of call times). */
    public static class RateLimit {
        private final int limit; private final long windowMs;
        private final Map<String, Deque<Long>> calls = new HashMap<>();

        public RateLimit(int limit, long windowMs) { this.limit = limit; this.windowMs = windowMs; }
        public int limit() { return limit; }

        public synchronized boolean allow(String who, long now) {
            Deque<Long> d = calls.computeIfAbsent(who, k -> new ArrayDeque<>());
            while (!d.isEmpty() && now - d.peekFirst() >= windowMs) d.pollFirst();
            if (d.size() >= limit) return false;
            d.addLast(now);
            return true;
        }
    }
}
