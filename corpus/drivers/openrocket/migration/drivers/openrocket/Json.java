package migration.drivers.openrocket;

/** Minimal, dependency-free JSON writer: the harness must not add libraries to the original classpath. */
final class Json {

    private final StringBuilder out = new StringBuilder();
    private boolean first = true;
    private int depth;
    private boolean afterKey;

    Json open(char bracket) {
        if (afterKey) {
            afterKey = false;
        } else if (depth > 0) {
            separator();
        }
        out.append(bracket);
        depth++;
        first = true;
        return this;
    }

    Json close(char bracket) {
        depth--;
        newLine();
        out.append(bracket);
        first = false;
        return this;
    }

    Json key(String name) {
        separator();
        string(name);
        out.append(": ");
        afterKey = true;
        return this;
    }

    void field(String name, Object value) {
        key(name);
        afterKey = false;
        scalar(value);
        first = false;
    }

    /** An element of the array being written. */
    void value(Object value) {
        separator();
        scalar(value);
        first = false;
    }

    private void scalar(Object value) {
        if (value == null) {
            out.append("null");
        } else if (value instanceof Double d && (d.isNaN() || d.isInfinite())) {
            // Not representable as a JSON number: written as a string, "NaN", "Infinity" or "-Infinity"
            string(d.toString());
        } else if (value instanceof Number || value instanceof Boolean) {
            out.append(value);
        } else {
            string(value.toString());
        }
    }

    private void separator() {
        if (!first) {
            out.append(',');
        }
        newLine();
    }

    private void newLine() {
        out.append('\n').append("  ".repeat(Math.max(depth, 0)));
    }

    private void string(String value) {
        out.append('"');
        for (char c : value.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
    }

    @Override
    public String toString() {
        return out.toString();
    }
}
