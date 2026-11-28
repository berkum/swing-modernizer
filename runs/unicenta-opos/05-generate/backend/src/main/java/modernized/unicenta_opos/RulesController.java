package modernized.unicenta_opos;

import io.github.berkum.modernizer.runner.MiniJson;
import io.github.berkum.modernizer.runner.Runner;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The business rules of unicenta-opos as an API. A rule runs the original code, extracted unchanged,
 * through the same runner that recorded the reference outputs: same arguments, same result.
 */
@RestController
@RequestMapping("/api")
public class RulesController {

    /** Time a rule may take before its call is abandoned. */
    static final long TIMEOUT_MS = 5000;

    private final List<Map<String, Object>> rules;
    private final Map<String, Map<String, Object>> byId;
    private final Map<String, Object> application;

    @SuppressWarnings("unchecked")
    public RulesController() {
        this.rules = (List<Map<String, Object>>) Catalog.read("rules.json");
        this.byId = rules.stream().collect(Collectors.toMap(r -> (String) r.get("id"), Function.identity()));
        this.application = (Map<String, Object>) Catalog.read("application.json");
    }

    @GetMapping("/application")
    public Map<String, Object> application() {
        return application;
    }

    @GetMapping("/rules")
    public List<Map<String, Object>> rules() {
        return rules;
    }

    @GetMapping("/rules/{id}")
    public ResponseEntity<Map<String, Object>> rule(@PathVariable String id) {
        Map<String, Object> rule = byId.get(id);
        return rule == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(rule);
    }

    /**
     * Runs a rule. Body: {@code {"args": [...], "caseId": "..."}}; the result holds the value
     * returned or the exception thrown, and the state of the object and arguments after the call.
     */
    @PostMapping("/rules/{id}/invoke")
    public ResponseEntity<Map<String, Object>> invoke(@PathVariable String id, @RequestBody Map<String, Object> body)
        throws InterruptedException {
        Map<String, Object> rule = byId.get(id);
        if (rule == null) {
            return ResponseEntity.notFound().build();
        }
        Map<String, Object> call = new LinkedHashMap<>();
        call.put("id", body.getOrDefault("caseId", id));
        call.put("type", rule.get("type"));
        call.put("method", rule.get("name"));
        call.put("parameters", rule.get("parameters"));
        call.put("args", body.getOrDefault("args", List.of()));
        return ResponseEntity.ok(Runner.run(MiniJson.write(call), TIMEOUT_MS));
    }
}
