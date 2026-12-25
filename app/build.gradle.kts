plugins {
    application
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("com.fasterxml.jackson.core:jackson-databind:2.15.2")
    implementation("com.fasterxml.jackson.core:jackson-annotations:2.15.2")
    implementation("com.fasterxml.jackson.dataformat:jackson-dataformat-xml:2.15.2")
    implementation("com.fazecast:jSerialComm:2.11.0")
}

application {
    mainClass.set("org.wia32ide.App")
    applicationDefaultJvmArgs = listOf("-Dfile.encoding=UTF-8")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    // Any JDK 17 or newer can build; the output runs on Java 17+.
    options.release.set(17)
}

tasks.processResources {
    // The About dialog shows the license text.
    from(rootProject.file("LICENSE")) {
        into("licenses")
        rename { "AGPL-3.0.txt" }
    }
}

// Self-contained runnable JAR: dist/3osheet.jar
val dist = tasks.register<Jar>("dist") {
    group = "build"
    description = "Builds dist/3osheet.jar with all dependencies."
    destinationDirectory.set(rootProject.layout.projectDirectory.dir("dist"))
    archiveFileName.set("3osheet.jar")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest {
        attributes["Main-Class"] = application.mainClass.get()
        attributes["Multi-Release"] = "true"
    }
    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from({ configurations.runtimeClasspath.get().map { zipTree(it) } }) {
        exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "module-info.class")
    }
}

tasks.assemble {
    dependsOn(dist)
}
