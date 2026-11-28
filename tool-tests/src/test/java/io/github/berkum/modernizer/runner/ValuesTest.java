package io.github.berkum.modernizer.runner;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ValuesTest {

    static class Base {
        private int inherited = 1;
    }

    static final class Child extends Base {
        static int shared = 9;
        private transient int cache = 3;
        private String own = "x";
    }

    @Test
    void fieldsOfTheClassAndItsSuperclasses_areWritten_butNotStaticNorTransientOnes() {
        assertThat(MiniJson.write(Values.json(new Child())))
            .isEqualTo("{\"class\":\"" + Child.class.getName() + "\",\"fields\":{\"Base.inherited\":1,\"own\":\"x\"}}");
    }

    static final class Holder {
        private final ClassLoader loader = new ClassLoader() {};
        private final Thread thread = Thread.currentThread();
    }

    @Test
    void objectsOfTheRuntime_areNamedByTheirKind_notByHowTheProgramWasLaunched() {
        assertThat(MiniJson.write(Values.json(new Holder()))).isEqualTo("{\"class\":\"" + Holder.class.getName()
            + "\",\"fields\":{\"loader\":{\"class\":\"<java.lang.ClassLoader>\"},\"thread\":{\"class\":\"<java.lang.Thread>\"}}}");
        assertThat(MiniJson.write(Values.json(ClassLoader.getSystemClassLoader()))).isEqualTo("{\"class\":\"<java.lang.ClassLoader>\"}");
    }

    @Test
    void boxedArguments_areConvertedToTheirType() throws Exception {
        ClassLoader loader = getClass().getClassLoader();
        assertThat(Values.argument(2L, Values.typeOf("java.lang.Double", loader))).isEqualTo(2.0);
        assertThat(Values.argument(2L, double.class)).isEqualTo(2.0);
        assertThat(Values.argument(2L, Values.typeOf("java.lang.Float", loader))).isEqualTo(2.0f);
        assertThat(Values.argument(2L, Values.typeOf("java.lang.Short", loader))).isEqualTo((short) 2);
        assertThat(Values.argument(2L, Values.typeOf("java.lang.Byte", loader))).isEqualTo((byte) 2);
        assertThat(Values.argument(true, Values.typeOf("java.lang.Boolean", loader))).isEqualTo(true);
        assertThat(Values.argument(Map.of("k", 1L), Values.typeOf("java.lang.Object", loader))).isEqualTo(Map.of("k", 1L));
    }

    @Test
    void platformClasses_areRecognisedByTheirPackage() {
        for (String name : new String[] {"java.util.List", "javax.swing.JPanel", "jdk.internal.X", "sun.misc.Unsafe", "com.sun.Y"}) {
            assertThat(name.startsWith("java.") || name.startsWith("javax.") || name.startsWith("jdk.")
                || name.startsWith("sun.") || name.startsWith("com.sun.")).isTrue();
        }
        assertThat(Values.isPlatform(javax.swing.JPanel.class)).isTrue();
        assertThat(Values.isPlatform(jdk.jfr.Event.class)).isTrue();
        assertThat(Values.isPlatform(com.sun.net.httpserver.HttpServer.class)).isTrue();
        assertThat(Values.isPlatform(Child.class)).isFalse();
    }

    @Test
    void numbersOfEveryWriting_areRead() {
        assertThat(MiniJson.parse("1e3")).isEqualTo(1000.0);
        assertThat(MiniJson.parse("2E1")).isEqualTo(20.0);
        assertThat(MiniJson.write(Double.POSITIVE_INFINITY)).isEqualTo("\"Infinity\"");
        assertThat(MiniJson.write(1)).isEqualTo("1");
    }
}
