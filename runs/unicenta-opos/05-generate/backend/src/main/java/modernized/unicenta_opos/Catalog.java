package modernized.unicenta_opos;

import io.github.berkum.modernizer.runner.MiniJson;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** The JSON resources written by the generator: the rules, the scenarios, the application. */
final class Catalog {

    private Catalog() {}

    static Object read(String resource) {
        try (InputStream in = new ClassPathResource("modernizer/" + resource).getInputStream()) {
            return MiniJson.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
