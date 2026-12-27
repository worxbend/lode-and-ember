// Rendering, input, UI and audio on top of the core.
dependencies {
    "api"(project(":core"))
    "api"(libs.gdx)
}

// The version on the title and in crash notes comes from the one place that has it.
tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("**/version.txt") { expand("version" to version) }
}
