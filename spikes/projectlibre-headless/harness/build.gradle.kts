/*
 * Headless harness: opens a project file with the original ProjectLibre engine, recalculates
 * its schedule and writes the results as neutral JSON (the golden master of phase 2).
 */
plugins {
    application
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":spikes:projectlibre-headless:engine"))
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// Fixed time zone and locale: the golden master must not depend on the machine that produced it
val engineJvmArgs = listOf(
    "-Djava.awt.headless=true",
    "-Duser.timezone=UTC",
    "-Duser.language=en",
    "-Duser.country=US",
)

// The sources are the scenario driver of ProjectLibre, kept with its configuration in corpus/drivers
sourceSets {
    main {
        java.setSrcDirs(listOf(rootDir.resolve("corpus/drivers/projectlibre")))
    }
}

application {
    mainClass = "migration.drivers.projectlibre.RecalculateSchedule"
    applicationDefaultJvmArgs = engineJvmArgs
}

tasks.test {
    useJUnitPlatform()
    jvmArgs(engineJvmArgs)
    systemProperty("projectlibre.samples",
        rootDir.resolve("corpus/projectlibre/projectlibre_build/resources/samples").absolutePath)
}

tasks.named<JavaExec>("run") {
    workingDir = rootDir
}
