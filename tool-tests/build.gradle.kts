/*
 * Tests of the tool (unit, integration, regression), kept apart from its code.
 * JaCoCo measures the coverage of the tool's classes by these tests and fails the build below the thresholds.
 */
plugins {
    java
    jacoco
}

dependencies {
    testImplementation(project(":tool"))
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:3.27.7")
    testImplementation("tools.jackson.core:jackson-databind:3.2.4")
    testImplementation("info.picocli:picocli:4.7.7")
    testImplementation("com.anthropic:anthropic-java:3.8.0")
    testImplementation(project(":tool-runner"))
    testImplementation("org.jacoco:org.jacoco.core:0.8.16")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val toolProject = project(":tool")
val toolClasses = files(toolProject.layout.buildDirectory.dir("classes/java/main"),
    project(":tool-runner").layout.buildDirectory.dir("classes/java/main"))

tasks.test {
    useJUnitPlatform()
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    classDirectories.setFrom(toolClasses)
    sourceDirectories.setFrom(toolProject.layout.projectDirectory.dir("src/main/java"),
        project(":tool-runner").layout.projectDirectory.dir("src/main/java"))
    reports {
        xml.required = true
        html.required = true
    }
}

tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    classDirectories.setFrom(toolClasses)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.95".toBigDecimal()
            }
            limit {
                counter = "BRANCH"
                minimum = "0.90".toBigDecimal()
            }
        }
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
}
