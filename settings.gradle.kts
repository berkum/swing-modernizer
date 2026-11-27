rootProject.name = "projectlibre-migration"

// The original ProjectLibre code (git submodule, never modified) compiled by Gradle
include(":legacy:engine")
project(":legacy:engine").projectDir = File(settingsDir, "legacy/engine")

// Runs the original engine without its Swing interface and captures its results
include(":legacy:harness")
project(":legacy:harness").projectDir = File(settingsDir, "legacy/harness")
