/*
 * The modernization tool: a CLI whose commands are the steps of the pipeline.
 * Generic: everything specific to an application comes from its configuration file.
 */
plugins {
    application
}

dependencies {
    implementation("info.picocli:picocli:4.7.7")
    implementation("tools.jackson.core:jackson-databind:3.2.4")
    implementation("tools.jackson.dataformat:jackson-dataformat-yaml:3.2.4")
    implementation("com.anthropic:anthropic-java:3.8.0")
    implementation("fr.inria.gforge.spoon:spoon-core:11.5.0")
    // Spoon logs through SLF4J: silence it, the tool reports through its own output and metrics
    runtimeOnly("org.slf4j:slf4j-nop:2.0.17")
    // The runner, put on the class path of the sandbox JVM that runs the original code
    implementation(project(":tool-runner"))
    // Which methods of the original code the characterization executed
    implementation("org.jacoco:org.jacoco.core:0.8.16")
    runtimeOnly("org.jacoco:org.jacoco.agent:0.8.16:runtime")
}

application {
    mainClass = "io.github.berkum.modernizer.Modernizer"
    applicationName = "modernize"
    // The model of a large application (hundreds of thousands of lines) is kept in memory
    // and never opens a window (interface classes may be loaded to resolve the JDK supertypes)
    applicationDefaultJvmArgs = listOf("-Xmx8g", "-Djava.awt.headless=true")
}

tasks.register("printRuntimeClasspath") {
    val runtime = configurations.runtimeClasspath
    doLast { runtime.get().files.forEach { println(it) } }
}

// The Gradle wrapper of this repository, given to the generated back-ends
tasks.processResources {
    from(rootDir) {
        include("gradlew", "gradlew.bat", "gradle/wrapper/**")
        into("templates/gradle-wrapper")
    }
}

tasks.jar {
    manifest {
        attributes("Implementation-Version" to project.version)
    }
}
