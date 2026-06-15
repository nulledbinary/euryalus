plugins {
    `java-library`
}

group = project.property("group") as String
version = project.property("version") as String

val paperApiVersion = project.property("paperApiVersion") as String
val mysqlConnectorVersion = project.property("mysqlConnectorVersion") as String

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/") {
        name = "papermc"
    }
}

dependencies {
    // Paper bundles the API, Adventure (text), MiniMessage and the JetBrains annotations
    // at runtime, so everything here is compile-only: we never ship these classes.
    compileOnly("io.papermc.paper:paper-api:$paperApiVersion")
    compileOnly("org.jetbrains:annotations:26.0.1")
}

java {
    // Paper 1.21.x runs on Java 21. We compile to the 21 release so the jar loads
    // on any compliant server, regardless of which JDK built it.
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
    withJavadocJar()
    withSourcesJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
    options.compilerArgs.add("-parameters")
}

tasks.withType<Javadoc>().configureEach {
    (options as StandardJavadocDocletOptions).apply {
        encoding = "UTF-8"
        addStringOption("Xdoclint:none", "-quiet")
    }
}

tasks.named<ProcessResources>("processResources") {
    val props = mapOf(
        "version" to version,
        "apiVersion" to paperApiVersion.substringBefore("-").substringBeforeLast("."),
        "mysqlConnectorVersion" to mysqlConnectorVersion,
    )
    inputs.properties(props)
    filesMatching("plugin.yml") {
        expand(props)
    }
}

tasks.named<org.gradle.jvm.tasks.Jar>("jar") {
    archiveClassifier.set("")
}
