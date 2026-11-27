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
}

application {
    mainClass = "io.github.berkum.modernizer.Modernizer"
    applicationName = "modernize"
}

tasks.jar {
    manifest {
        attributes("Implementation-Version" to project.version)
    }
}
