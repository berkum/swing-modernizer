package io.github.berkum.modernizer.steps.analyze;

import java.util.regex.Pattern;

/**
 * A glob on relative paths written with {@code /}, the same on every platform:
 * {@code **} matches any number of directories, {@code *} and {@code ?} stay within one.
 */
public final class Glob {

    private final Pattern pattern;

    public Glob(String glob) {
        this.pattern = Pattern.compile(toRegex(glob));
    }

    public boolean matches(String relativePath) {
        return pattern.matcher(relativePath).matches();
    }

    static String toRegex(String glob) {
        StringBuilder regex = new StringBuilder();
        int i = 0;
        while (i < glob.length()) {
            char c = glob.charAt(i);
            if (glob.startsWith("**/", i)) {
                regex.append("(?:.*/)?");
                i += 3;
            } else if (glob.startsWith("**", i)) {
                regex.append(".*");
                i += 2;
            } else {
                regex.append(switch (c) {
                    case '*' -> "[^/]*";
                    case '?' -> "[^/]";
                    default -> Pattern.quote(String.valueOf(c));
                });
                i++;
            }
        }
        return regex.toString();
    }
}
