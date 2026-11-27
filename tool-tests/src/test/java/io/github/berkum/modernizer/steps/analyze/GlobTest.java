package io.github.berkum.modernizer.steps.analyze;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class GlobTest {

    @ParameterizedTest(name = "{0} matches {1}: {2}")
    @CsvSource({
        "lib/**,            lib/vendor/Library.java,      true",
        "lib/**,            app/lib/Library.java,         false",
        "**/test/**,        app/test/OrderTest.java,      true",
        "**/test/**,        test/OrderTest.java,          true",
        "**/test/**,        app/testing/Order.java,       false",
        "app/*.java,        app/Order.java,               true",
        "app/*.java,        app/domain/Order.java,        false",
        "app/Ord?r.java,    app/Order.java,               true",
        "app/Ord?r.java,    app/Ordr.java,                false",
        "net/sf/mpxj/**,    net/sf/mpxj/mpp/MPPReader.java, true",
        "a+b/(c).java,      a+b/(c).java,                 true",
    })
    void matchesRelativePathsWrittenWithSlashes(String glob, String path, boolean expected) {
        assertThat(new Glob(glob).matches(path)).isEqualTo(expected);
    }
}
