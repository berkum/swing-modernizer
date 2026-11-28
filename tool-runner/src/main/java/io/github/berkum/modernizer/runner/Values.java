package io.github.berkum.modernizer.runner;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Converts the JSON arguments of a case into Java values, and the results back into JSON. The JSON of
 * a result is what the characterization compares: it holds no identity hash, no address, no time.
 */
public final class Values {

    /** How deep the fields of an object are followed. */
    public static final int MAX_DEPTH = 3;
    /** Elements of a collection or an array that are written. */
    public static final int MAX_ELEMENTS = 50;

    private Values() {}

    // --- arguments -------------------------------------------------------------------------

    public static Class<?> typeOf(String name, ClassLoader loader) throws ClassNotFoundException {
        switch (name) {
            case "int": return int.class;
            case "long": return long.class;
            case "double": return double.class;
            case "float": return float.class;
            case "boolean": return boolean.class;
            case "char": return char.class;
            case "short": return short.class;
            case "byte": return byte.class;
            default:
                if (name.endsWith("[]")) {
                    return Array.newInstance(typeOf(name.substring(0, name.length() - 2), loader), 0).getClass();
                }
                return Class.forName(name, false, loader);
        }
    }

    /** The Java value of a JSON argument for a parameter of the given type. */
    @SuppressWarnings("unchecked")
    public static Object argument(Object json, Class<?> type) throws ReflectiveOperationException {
        if (json == null) {
            return type.isPrimitive() ? defaultOf(type) : null;
        }
        if (json instanceof Map && ((Map<String, Object>) json).containsKey("new")) {
            return instantiate(typeOf((String) ((Map<String, Object>) json).get("new"), type.getClassLoader()));
        }
        if (type.isArray()) {
            List<Object> items = (List<Object>) json;
            Object array = Array.newInstance(type.getComponentType(), items.size());
            for (int i = 0; i < items.size(); i++) {
                Array.set(array, i, argument(items.get(i), type.getComponentType()));
            }
            return array;
        }
        if (type == int.class || type == Integer.class) return ((Number) json).intValue();
        if (type == long.class || type == Long.class) return ((Number) json).longValue();
        if (type == double.class || type == Double.class) return ((Number) json).doubleValue();
        if (type == float.class || type == Float.class) return ((Number) json).floatValue();
        if (type == short.class || type == Short.class) return ((Number) json).shortValue();
        if (type == byte.class || type == Byte.class) return ((Number) json).byteValue();
        if (type == boolean.class || type == Boolean.class) return json;
        if (type == char.class || type == Character.class) return ((String) json).charAt(0);
        return json;
    }

    private static Object defaultOf(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == char.class) return '\0';
        if (type == long.class) return 0L;
        if (type == double.class) return 0.0;
        if (type == float.class) return 0.0f;
        if (type == short.class) return (short) 0;
        if (type == byte.class) return (byte) 0;
        return 0;
    }

    public static Object instantiate(Class<?> type) throws ReflectiveOperationException {
        Constructor<?> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }

    // --- results ---------------------------------------------------------------------------

    /** The JSON of a value, following the fields of the application's objects. */
    public static Object json(Object value) {
        return json(value, 0, new IdentityHashMap<>());
    }

    @SuppressWarnings("unchecked")
    private static Object json(Object value, int depth, IdentityHashMap<Object, Boolean> path) {
        if (value == null || value instanceof String || value instanceof Boolean) {
            return value;
        }
        if (value instanceof Double || value instanceof Float) {
            return ((Number) value).doubleValue();
        }
        if (value instanceof Number) {
            return value instanceof Long || value instanceof Integer || value instanceof Short || value instanceof Byte
                ? ((Number) value).longValue() : value.toString();
        }
        if (value instanceof Character) {
            return String.valueOf(value);
        }
        if (value instanceof Enum) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("enum", ((Enum<?>) value).getDeclaringClass().getName() + "." + ((Enum<?>) value).name());
            return e;
        }
        if (value instanceof Date) {
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("date", ((Date) value).getTime());
            return d;
        }
        if (value instanceof Class) {
            return "class " + ((Class<?>) value).getName();
        }
        if (path.containsKey(value)) {
            return "<cycle>";
        }
        if (depth >= MAX_DEPTH) {
            return shallow(value);
        }
        path.put(value, Boolean.TRUE);
        try {
            if (value.getClass().isArray()) {
                List<Object> items = new ArrayList<>();
                int length = Array.getLength(value);
                for (int i = 0; i < Math.min(length, MAX_ELEMENTS); i++) {
                    items.add(json(Array.get(value, i), depth + 1, path));
                }
                return sized(items, length);
            }
            if (value instanceof Collection) {
                List<Object> items = new ArrayList<>();
                int n = 0;
                for (Object item : (Collection<Object>) value) {
                    if (n++ >= MAX_ELEMENTS) {
                        break;
                    }
                    items.add(json(item, depth + 1, path));
                }
                return sized(items, ((Collection<?>) value).size());
            }
            if (value instanceof Map) {
                Map<Object, Object> source = (Map<Object, Object>) value;
                Map<String, Object> entries = new LinkedHashMap<>();
                // Hash maps: in key order, so that the JSON does not depend on hashing
                Map<String, Object> keyed = value instanceof SortedMap || value instanceof LinkedHashMap
                    ? new LinkedHashMap<>() : new TreeMap<>();
                for (Map.Entry<Object, Object> entry : source.entrySet()) {
                    keyed.put(String.valueOf(json(entry.getKey(), depth + 1, path)), json(entry.getValue(), depth + 1, path));
                }
                entries.put("map", keyed);
                return entries;
            }
            return fields(value, depth, path);
        } finally {
            path.remove(value);
        }
    }

    private static Object sized(List<Object> items, int size) {
        if (size <= MAX_ELEMENTS) {
            return items;
        }
        Map<String, Object> truncated = new LinkedHashMap<>();
        truncated.put("size", (long) size);
        truncated.put("first", items);
        return truncated;
    }

    /** The class of an object that is not followed, without its identity. */
    private static Object shallow(Object value) {
        Map<String, Object> object = new LinkedHashMap<>();
        object.put("class", className(value));
        return object;
    }

    private static Object fields(Object value, int depth, IdentityHashMap<Object, Boolean> path) {
        Map<String, Object> object = new LinkedHashMap<>();
        Class<?> type = value.getClass();
        object.put("class", className(value));
        if (RUNTIME.stream().anyMatch(r -> r.isInstance(value))) {
            return object;
        }
        if (isPlatform(type) || type.isSynthetic() || className(type).equals("<generated>")) {
            return object;
        }
        Map<String, Object> fields = new TreeMap<>();
        for (Class<?> c = type; c != null && !isPlatform(c); c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                int modifiers = field.getModifiers();
                if (Modifier.isStatic(modifiers) || Modifier.isTransient(modifiers) || field.isSynthetic()) {
                    continue;
                }
                String name = c == type ? field.getName() : c.getSimpleName() + "." + field.getName();
                try {
                    field.setAccessible(true);
                    fields.put(name, json(field.get(value), depth + 1, path));
                } catch (RuntimeException | IllegalAccessException unreadable) {
                    fields.put(name, "<unreadable>");
                }
            }
        }
        object.put("fields", fields);
        return object;
    }

    /** Classes of the platform: their fields are not the application's state, and may not be readable. */
    static boolean isPlatform(Class<?> type) {
        String name = type.getName();
        return name.startsWith("java.") || name.startsWith("javax.") || name.startsWith("jdk.")
            || name.startsWith("sun.") || name.startsWith("com.sun.");
    }

    /**
     * Objects of the runtime that runs the code, not of the code: which class loader or thread
     * depends on how the program is launched (a JAR, a Spring Boot JAR, a test), not on the rules.
     */
    static final List<Class<?>> RUNTIME = List.of(ClassLoader.class, Thread.class, ThreadGroup.class);

    static String className(Object value) {
        for (Class<?> runtime : RUNTIME) {
            if (runtime.isInstance(value)) {
                return "<" + runtime.getName() + ">";
            }
        }
        return className(value.getClass());
    }

    /** Lambdas and proxies have generated names that change between runs. */
    static String className(Class<?> type) {
        if (type.isSynthetic() || type.getName().contains("$$Lambda") || type.getName().contains("$Proxy")) {
            return "<generated>";
        }
        return type.getName();
    }
}
