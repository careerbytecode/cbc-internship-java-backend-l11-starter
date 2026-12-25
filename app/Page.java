import java.util.List;
import java.util.Map;

/** A page anyone can use (app/Page.java): a form, the answer and the last 10 answers, readable on a phone.
 *  Everything a user typed goes through esc(), so typed HTML shows as text and never runs. */
public class Page {
    public static String esc(Object o) {
        return String.valueOf(o).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    /** The error list of the no-JavaScript form (GET /check). */
    public static String errors(List<String> errs) {
        StringBuilder b = new StringBuilder("<!doctype html><html lang=\"en\"><meta charset=\"utf-8\"><title>Check the form</title><ul class=\"err\">");
        for (String e : errs) b.append("<li>").append(esc(e)).append("</li>");
        return b.append("</ul><p><a href=\"/\">Back</a></p></html>").toString();
    }

    public static String html(String title, Map<String, Map<String, Object>> fields, List<Map<String, Object>> recent) {
        StringBuilder f = new StringBuilder();
        for (Map.Entry<String, Map<String, Object>> e : fields.entrySet()) {
            String n = esc(e.getKey()); List<?> ch = (List<?>) e.getValue().get("choices");
            if (ch != null) {
                StringBuilder o = new StringBuilder();
                for (Object c : ch) o.append("<option>").append(esc(c)).append("</option>");
                f.append("<label>").append(n).append("<select name=\"").append(n).append("\">").append(o).append("</select></label>");
            } else {
                f.append("<label>").append(n).append("<input name=\"").append(n).append("\" type=\"number\" min=\"").append(esc(e.getValue().get("min")))
                 .append("\" max=\"").append(esc(e.getValue().get("max"))).append("\" required></label>");
            }
        }
        StringBuilder rows = new StringBuilder();
        for (Map<String, Object> r : recent) rows.append("<tr><td>").append(esc(r.get("id"))).append("</td><td>").append(esc(r.get("input")))
            .append("</td><td>").append(esc(r.get("label"))).append("</td></tr>");
        return "<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
            + "<title>" + esc(title) + "</title><style>body{font-family:system-ui,sans-serif;max-width:640px;margin:20px auto;padding:0 12px;background:#F8FAFC}"
            + "form{display:grid;gap:8px;background:#fff;padding:14px;border-radius:12px}label{display:grid;gap:4px;font-size:14px}"
            + "button{padding:10px;border:0;border-radius:8px;background:#EA580C;color:#fff;font-weight:600}table{width:100%;font-size:13px}</style></head><body>"
            + "<h1>" + esc(title) + "</h1><form id=\"f\">" + f + "<label>API key<input name=\"key\" type=\"password\" required></label><button>Check</button></form>"
            + "<p id=\"out\"></p><h2>Last 10 answers</h2><table><tr><th>#</th><th>Input</th><th>Answer</th></tr>" + rows + "</table>"
            + "<script>document.getElementById('f').addEventListener('submit',async e=>{e.preventDefault();const d=Object.fromEntries(new FormData(e.target));"
            + "const k=d.key;delete d.key;const r=await fetch('/api/predict',{method:'POST',headers:{'Content-Type':'application/json','X-API-Key':k},body:JSON.stringify(d)});"
            + "const j=await r.json();document.getElementById('out').textContent=r.ok?(j.label+': '+j.why.join('; ')):(j.error||j.errors.join('; '));});</script></body></html>";
    }
}
