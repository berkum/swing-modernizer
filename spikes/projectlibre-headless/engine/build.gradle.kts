import org.apache.tools.ant.filters.ReplaceTokens

/*
 * Compiles the original ProjectLibre 1.9.8 code the way projectlibre_build/build.xml does
 * (target "compile" with build_contrib=false), without writing anything into the submodule.
 */
plugins {
    `java-library`
}

val original = rootDir.resolve("corpus/projectlibre")
val originalVersion = "1.9.8"
val originalSourceDirectories = listOf(
    "projectlibre_core/src",
    "projectlibre_ui/src",
    "projectlibre_reports/src",
    "projectlibre_exchange/src",
    "projectlibre_contrib/src",
).map { original.resolve(it) }

sourceSets {
    main {
        java {
            setSrcDirs(originalSourceDirectories)
            exclude("test/**")
        }
        resources {
            // Ant copies the non-Java files of every source directory except contrib's
            setSrcDirs(originalSourceDirectories.dropLast(1) + original.resolve("projectlibre_build/src"))
            exclude("**/*.java", "test/**", "*.tar.gz")
        }
    }
}

dependencies {
    api(fileTree(original.resolve("projectlibre_contrib/lib")) { include("**/*.jar") })
}

tasks.compileJava {
    // Same as the original build: the code relies on deprecated and unchecked APIs
    options.isWarnings = false
    options.isDeprecation = false
}

tasks.processResources {
    // version.properties exists in projectlibre_ui and projectlibre_build: Ant keeps the build one, filtered
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    filesMatching("com/projectlibre1/version/version.properties") {
        filter<ReplaceTokens>("tokens" to mapOf("version" to originalVersion))
    }
}

tasks.jar {
    manifest {
        attributes("Main-Class" to "com.projectlibre1.main.Main")
    }
}
