import java.util.Map;

/** F3 Stats, fast (app/FStatsFast.java, Level 10 Optimizer): the same answer as FStats, from the index's running totals,
 *  so no stored row is read or parsed. tools/optimize.py puts it in V2.FEATURES in place of FStats. */
public class FStatsFast implements Feature {
    public String method() { return "GET"; }
    public String path() { return "/api/stats"; }
    public boolean needKey() { return false; }
    public String does() { return "How many answers, how many of each label, the average score"; }

    public Web.Reply handle(Store store, Map<String, String> query, byte[] body) throws Exception {
        return Web.json(200, store.index().stats());
    }
}
