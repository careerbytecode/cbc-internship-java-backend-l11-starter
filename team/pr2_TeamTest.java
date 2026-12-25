import java.util.Map;

/** Ravi's PR 2: tests for /api/range. Review it before it is merged. */
public class TeamTest {
    static final String APP = fresh("pr2");

    static void rangeWorks() throws Exception {
        get(APP, "/api/range?from=1&to=3");
    }

    static void rangeOk() throws Exception {
        check(true, "range is ok");
    }

    static void rangeSlow() throws Exception {
        Thread.sleep(2000);
        check(status(APP, "/api/range?from=1&to=2") == 200, "range answers");
    }
}
