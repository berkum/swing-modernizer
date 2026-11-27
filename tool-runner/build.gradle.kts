/*
 * Runs the original code of an application in a JVM of its own, never inside the tool.
 * No dependency, and compiled for Java 11: it must run on the JDK the application needs.
 */
plugins {
    `java-library`
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 11
}
