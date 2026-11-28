package modernized.unicenta_opos;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * The use cases of unicenta-opos: a file is sent, the scenario's driver runs it on the extracted code
 * and its JSON result comes back. A driver takes part when it has {@code static String run(String path)}.
 */
@RestController
@RequestMapping("/api/scenarios")
public class ScenariosController {

    private final List<Map<String, Object>> scenarios;

    @SuppressWarnings("unchecked")
    public ScenariosController() {
        this.scenarios = (List<Map<String, Object>>) Catalog.read("scenarios.json");
    }

    @GetMapping
    public List<Map<String, Object>> scenarios() {
        return scenarios;
    }

    @PostMapping(path = "/{name}", produces = MediaType.APPLICATION_JSON_VALUE)
    public synchronized ResponseEntity<String> run(@PathVariable String name, @RequestParam("file") MultipartFile file)
        throws Exception {
        Map<String, Object> scenario = scenarios.stream().filter(s -> name.equals(s.get("name"))).findFirst().orElse(null);
        if (scenario == null) {
            return ResponseEntity.notFound().build();
        }
        Method run;
        try {
            run = Class.forName((String) scenario.get("mainClass")).getMethod("run", String.class);
        } catch (NoSuchMethodException none) {
            return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED)
                .body("{\"error\": \"the driver of this scenario has no static String run(String path)\"}");
        }
        String original = file.getOriginalFilename() == null ? "input" : Path.of(file.getOriginalFilename()).getFileName().toString();
        Path directory = Files.createTempDirectory("scenario");
        Path input = directory.resolve(original);
        file.transferTo(input);
        try {
            return ResponseEntity.ok((String) run.invoke(null, input.toString()));
        } finally {
            Files.deleteIfExists(input);
            Files.deleteIfExists(directory);
        }
    }
}
