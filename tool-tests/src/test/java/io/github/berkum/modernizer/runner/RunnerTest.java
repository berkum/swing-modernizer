package io.github.berkum.modernizer.runner;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The runner's pieces, in the test JVM on classes of the tests (never on an application's). */
class RunnerTest {

    /** A class to call, standing for an application's. */
    public static final class Sample {
        private int calls;
        private final List<String> names = new ArrayList<>();
        private Sample self;

        public int add(int a, long b) {
            calls++;
            return (int) (a + b);
        }

        public static String join(String[] parts, char separator) {
            return String.join(String.valueOf(separator), parts);
        }

        void fail(String message) {
            throw new IllegalStateException(message);
        }

        void loop() {
            self = this;
            names.add("x");
        }

        void sleep() throws InterruptedException {
            Thread.sleep(5_000);
        }

        double half(Double value) {
            return value / 2;
        }

        String describe(Sample other) {
            return other == null ? "none" : "sample";
        }

        static void fetch(String url) throws java.io.IOException {
            new java.net.URL(url).openStream().close();
        }
    }

    enum Color { RED }

    private static Map<String, Object> run(String method, List<String> parameters, List<Object> args) throws Exception {
        Map<String, Object> testCase = new LinkedHashMap<>();
        testCase.put("id", "c1");
        testCase.put("type", Sample.class.getName());
        testCase.put("method", method);
        testCase.put("parameters", parameters);
        testCase.put("args", args);
        return Runner.run(MiniJson.write(testCase), 1_000);
    }

    @Test
    void threadIdsInMessages_areLeftOut() {
        assertThat(Runner.environmentFree("a, current thread = Thread[#1866,characterization-case,5,main], x"))
            .isEqualTo("a, current thread = Thread[#*,characterization-case,5,main], x");
        assertThat(Runner.environmentFree("Thread[main,5,main]")).isEqualTo("Thread[main,5,main]");
        assertThat(Runner.environmentFree(null)).isNull();
    }

    @Test
    void caseThatCallsARemoteHost_failsWithoutReachingIt_andIsMarked() throws Exception {
        NetworkIsolation.install();

        Map<String, Object> remote = run("fetch", List.of("java.lang.String"), List.of("http://example.com/"));
        assertThat(remote.get("outcome")).isEqualTo("threw");
        assertThat(remote.get("network")).isEqualTo(true);

        // The local machine stays reachable (an embedded database server): refused here, but not marked
        Map<String, Object> local = run("fetch", List.of("java.lang.String"), List.of("http://127.0.0.1:9/"));
        assertThat(local.get("outcome")).isEqualTo("threw");
        assertThat(local).doesNotContainKey("network");
    }

    @Test
    void instanceMethod_returnsItsValue_andTheStateOfItsObjectAfterTheCall() throws Exception {
        Map<String, Object> result = run("add", List.of("int", "long"), List.of(2L, 3L));

        assertThat(result.get("outcome")).isEqualTo("returned");
        assertThat(result.get("value")).isEqualTo(5L);
        assertThat(MiniJson.write(result.get("receiver")))
            .isEqualTo("{\"class\":\"" + Sample.class.getName() + "\",\"fields\":{\"calls\":1,\"names\":[],\"self\":null}}");
    }

    @Test
    void staticMethod_takesArraysAndCharacters() throws Exception {
        Map<String, Object> result = run("join", List.of("java.lang.String[]", "char"), List.of(List.of("a", "b"), "-"));

        assertThat(result.get("value")).isEqualTo("a-b");
        assertThat(result).doesNotContainKey("receiver");
    }

    @Test
    void exceptionThrownByTheMethod_isItsResult() throws Exception {
        Map<String, Object> result = run("fail", List.of("java.lang.String"), List.of("bad"));

        assertThat(result.get("outcome")).isEqualTo("threw");
        assertThat(MiniJson.write(result.get("exception"))).isEqualTo("{\"type\":\"java.lang.IllegalStateException\",\"message\":\"bad\"}");
    }

    @Test
    void cyclesAndVoidMethods_areWrittenWithoutLooping() throws Exception {
        Map<String, Object> result = run("loop", List.of(), List.of());

        assertThat(result.get("value")).isNull();
        assertThat(MiniJson.write(result.get("receiver"))).contains("\"self\":\"<cycle>\"").contains("\"names\":[\"x\"]");
    }

    @Test
    void methodThatNeverReturns_isAbandonedAsATimeout() throws Exception {
        assertThat(run("sleep", List.of(), List.of()).get("outcome")).isEqualTo("timeout");
    }

    @Test
    void caseThatCannotRun_isUnsupported() throws Exception {
        assertThat(run("missing", List.of(), List.of()).get("outcome")).isEqualTo("unsupported");
    }

    @Test
    void nullForAPrimitive_isItsDefault_andObjectsAreCreatedWithTheirConstructor() throws Exception {
        assertThat(run("add", List.of("int", "long"), Arrays.asList(null, null)).get("value")).isEqualTo(0L);
        assertThat(run("half", List.of("java.lang.Double"), List.of(3L)).get("value")).isEqualTo(1.5);
        Map<String, Object> created = new HashMap<>();
        created.put("new", Sample.class.getName());
        assertThat(run("describe", List.of(Sample.class.getName()), List.of(created)).get("value")).isEqualTo("sample");
        assertThat(run("describe", List.of(Sample.class.getName()), Arrays.asList((Object) null)).get("value")).isEqualTo("none");
    }

    @Test
    void runAll_writesOneResultPerCase_fromTheGivenPosition_andStopsAtATimeout(@org.junit.jupiter.api.io.TempDir java.nio.file.Path tmp)
        throws Exception {
        java.nio.file.Path cases = tmp.resolve("cases.jsonl");
        java.nio.file.Path results = tmp.resolve("results.jsonl");
        String add = "{\"id\":\"a\",\"type\":\"" + Sample.class.getName() + "\",\"method\":\"add\",\"parameters\":[\"int\",\"long\"],\"args\":[1,1]}";
        String sleep = "{\"id\":\"s\",\"type\":\"" + Sample.class.getName() + "\",\"method\":\"sleep\",\"parameters\":[],\"args\":[]}";
        java.nio.file.Files.write(cases, List.of(add, "", add, sleep, add));

        int ended = Runner.runAll(cases, results, 1, 500);

        assertThat(ended).isEqualTo(Runner.EXIT_TIMEOUT);
        assertThat(java.nio.file.Files.readAllLines(results)).hasSize(2).last().asString().contains("timeout");
        java.nio.file.Files.write(cases, List.of(add, add));
        assertThat(Runner.runAll(cases, tmp.resolve("all.jsonl"), 0, 500)).isZero();
        assertThat(java.nio.file.Files.readAllLines(tmp.resolve("all.jsonl"))).hasSize(2);
    }

    @Test
    void valuesOfEveryKind_haveAStableJson() {
        Map<Object, Object> hash = new HashMap<>();
        hash.put("b", 2);
        hash.put("a", 1);
        assertThat(MiniJson.write(Values.json(hash))).isEqualTo("{\"map\":{\"a\":1,\"b\":2}}");
        assertThat(MiniJson.write(Values.json(new TreeMap<>(Map.of("z", 'c'))))).isEqualTo("{\"map\":{\"z\":\"c\"}}");
        assertThat(MiniJson.write(Values.json(Color.RED))).isEqualTo("{\"enum\":\"" + Color.class.getName() + ".RED\"}");
        assertThat(MiniJson.write(Values.json(new Date(5)))).isEqualTo("{\"date\":5}");
        assertThat(MiniJson.write(Values.json(new int[] {1, 2}))).isEqualTo("[1,2]");
        assertThat(MiniJson.write(Values.json(1.5f))).isEqualTo("1.5");
        assertThat(MiniJson.write(Values.json(Double.NaN))).isEqualTo("\"NaN\"");
        assertThat(MiniJson.write(Values.json(new java.math.BigDecimal("1.20")))).isEqualTo("\"1.20\"");
        assertThat(MiniJson.write(Values.json(String.class))).isEqualTo("\"class java.lang.String\"");
        assertThat(MiniJson.write(Values.json(new StringBuilder("x")))).isEqualTo("{\"class\":\"java.lang.StringBuilder\"}");
        Runnable lambda = () -> {};
        assertThat(MiniJson.write(Values.json(lambda))).isEqualTo("{\"class\":\"<generated>\"}");
        List<Integer> many = new ArrayList<>();
        for (int i = 0; i < Values.MAX_ELEMENTS + 5; i++) {
            many.add(i);
        }
        assertThat(MiniJson.write(Values.json(many))).startsWith("{\"size\":" + (Values.MAX_ELEMENTS + 5) + ",\"first\":[0,");
        Object[] deep = {new Object[] {new Object[] {new Object[] {new Sample()}}}};
        assertThat(MiniJson.write(Values.json(deep))).isEqualTo("[[[{\"class\":\"[Ljava.lang.Object;\"}]]]");
    }

    @Test
    void argumentsOfEveryPrimitiveType_areConverted() throws Exception {
        ClassLoader loader = getClass().getClassLoader();
        assertThat(Values.argument(1L, Values.typeOf("short", loader))).isEqualTo((short) 1);
        assertThat(Values.argument(1L, Values.typeOf("byte", loader))).isEqualTo((byte) 1);
        assertThat(Values.argument(1L, Values.typeOf("float", loader))).isEqualTo(1.0f);
        assertThat(Values.argument(true, Values.typeOf("boolean", loader))).isEqualTo(true);
        assertThat(Values.argument(null, Values.typeOf("boolean", loader))).isEqualTo(false);
        assertThat(Values.argument(null, Values.typeOf("char", loader))).isEqualTo('\0');
        assertThat(Values.argument(null, Values.typeOf("double", loader))).isEqualTo(0.0);
        assertThat(Values.argument(null, Values.typeOf("float", loader))).isEqualTo(0.0f);
        assertThat(Values.argument(null, Values.typeOf("short", loader))).isEqualTo((short) 0);
        assertThat(Values.argument(null, Values.typeOf("byte", loader))).isEqualTo((byte) 0);
        assertThat(Values.argument(List.of(1L), Values.typeOf("long[]", loader))).isEqualTo(new long[] {1L});
        assertThat(Values.isPlatform(String.class)).isTrue();
        assertThat(Values.argument(2L, Values.typeOf("java.lang.Integer", loader))).isEqualTo(2);
        assertThat(Values.argument(2L, Values.typeOf("java.lang.Long", loader))).isEqualTo(2L);
        assertThat(Values.argument("x", Values.typeOf("java.lang.Character", loader))).isEqualTo('x');
        assertThat(Values.argument("x", Values.typeOf("java.lang.Object", loader))).isEqualTo("x");
        assertThat(Values.argument(null, Values.typeOf("java.lang.String", loader))).isNull();
        assertThat(MiniJson.write(Values.json(new java.util.LinkedHashMap<>(Map.of("k", List.of()))))).isEqualTo("{\"map\":{\"k\":[]}}");
        assertThat(MiniJson.write(Values.json((short) 3))).isEqualTo("3");
        assertThat(MiniJson.write(Values.json((byte) 3))).isEqualTo("3");
        assertThat(MiniJson.write(Values.json(true))).isEqualTo("true");
        assertThat(Values.className(java.lang.reflect.Proxy.getProxyClass(loader, Runnable.class))).isEqualTo("<generated>");
        int[] big = new int[Values.MAX_ELEMENTS + 1];
        assertThat(MiniJson.write(Values.json(big))).startsWith("{\"size\":" + (Values.MAX_ELEMENTS + 1));
    }

    @Test
    void json_isReadAndWrittenBack() {
        String json = "{\"a\":[1,2.5,true,false,null,\"x\\n\\\"y\\u0041\\t\\r\\b\\f\\\\\"],\"b\":{},\"c\":[],\"d\":-3e2}";
        Object value = MiniJson.parse(" " + json + " ");

        assertThat(MiniJson.write(value)).isEqualTo("{\"a\":[1,2.5,true,false,null,\"x\\n\\\"yA\\t\\r\\u0008\\u000c\\\\\"],\"b\":{},\"c\":[],\"d\":-300.0}");
        assertThat(MiniJson.write(Map.of("k", 1))).isEqualTo("{\"k\":1}");
        assertThatThrownBy(() -> MiniJson.parse("{\"a\":1} x")).hasMessageContaining("unexpected text");
        assertThatThrownBy(() -> MiniJson.parse("")).hasMessageContaining("value expected");
        assertThatThrownBy(() -> MiniJson.parse("tru")).hasMessageContaining("'true' expected");
        assertThatThrownBy(() -> MiniJson.parse("\"open")).hasMessageContaining("unterminated");
        assertThatThrownBy(() -> MiniJson.parse("[1 2]")).hasMessageContaining("']' expected");
        assertThatThrownBy(() -> MiniJson.parse("@")).hasMessageContaining("value expected");
        assertThatThrownBy(() -> MiniJson.write(new Object())).hasMessageContaining("Not a JSON value");
    }
}
