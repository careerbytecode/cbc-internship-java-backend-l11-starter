import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Runs your partner client (app/Partner.java) against the practice partner (partner/PartnerApi.java) in one program, for the day
 *  scripts: java -cp build Integrate <set> notice|retry|limit|idem|cache. Prints key=value lines. */
public class Integrate {
    static PartnerApi use(String mode) throws Exception {
        PartnerApi p = PartnerApi.start(mode);
        System.setProperty("PARTNER_URL", p.url); System.setProperty("PARTNER_TOKEN", PartnerApi.TOKEN);
        Partner.reset();
        return p;
    }

    public static void main(String[] a) throws Exception {
        int set = Integer.parseInt(a[0]); String cmd = a[1];
        if (cmd.equals("notice")) {
            PartnerApi p = use("ok");
            String id = Partner.sendNotice("Hello from set " + set, null);
            System.setProperty("PARTNER_TOKEN", "wrong");
            String bad = Partner.sendNotice("with a wrong token", null);
            p.stop();
            System.out.println("id=" + id); System.out.println("bad=" + bad); System.out.println("timeout=" + Partner.TIMEOUT.toMillis() / 1000.0);
            System.out.println("retries=" + Partner.retries);
        } else if (cmd.equals("retry") || cmd.equals("limit")) {
            boolean retry = cmd.equals("retry"); PartnerApi p = use(retry ? "flaky" : "limit");
            int n = retry ? 5 : 8, ok = 0;
            for (int i = 0; i < n; i++) if (Partner.sendNotice((retry ? "notice " : "batch ") + i + " for set " + set, null) != null) ok++;
            p.stop();
            System.out.println("sent=" + ok); System.out.println("calls=" + p.calls); System.out.println("delivered=" + p.notices.size());
            System.out.println("retries=" + Partner.retries); System.out.println("waits=" + Partner.waits);
        } else if (cmd.equals("idem")) {
            PartnerApi p = use("ok"); String key = UUID.randomUUID().toString();
            String x = Partner.sendNotice("your order is ready", key), y = Partner.sendNotice("your order is ready", key), z = Partner.sendNotice("your order is ready", null);
            p.stop();
            System.out.println("first=" + x); System.out.println("second=" + y); System.out.println("nokey=" + z); System.out.println("notices=" + p.notices.size());
        } else if (cmd.equals("cache")) {
            use("ok"); Map<String, Object> r1 = Partner.getRates(), r2 = Partner.getRates();
            Map<?, ?> rates = (Map<?, ?>) r2.get("rates");
            System.out.println("from1=" + r1.get("from")); System.out.println("from2=" + r2.get("from"));
            System.out.println("price=" + rates.get("notice")); System.out.println("currency=" + rates.get("currency"));
        }
        System.exit(0);
    }
}
