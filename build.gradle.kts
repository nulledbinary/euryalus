import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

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
    // The build timestamp is captured at configuration time (UTC, ISO-8601 to the second) and
    // expanded into build-info.properties — never hardcoded in source. /version reads it at runtime
    // to show the dev-build tag. Because the value changes every build, this task is not cached on
    // the timestamp; that is intentional and cheap (it only re-copies resources).
    val buildTimestamp = DateTimeFormatter.ISO_INSTANT
        .format(Instant.now().truncatedTo(ChronoUnit.SECONDS))

    val props = mapOf(
        "version" to version,
        "apiVersion" to paperApiVersion.substringBefore("-").substringBeforeLast("."),
        "mysqlConnectorVersion" to mysqlConnectorVersion,
    )
    // plugin.yml must NOT see buildTimestamp (Paper validates its schema); the build-info resource
    // gets version + timestamp. Keep the two expansions on disjoint property sets.
    val buildInfoProps = mapOf(
        "version" to version,
        "buildTimestamp" to buildTimestamp,
    )
    inputs.properties(props)
    inputs.property("buildTimestamp", buildTimestamp)
    filesMatching("plugin.yml") {
        expand(props)
    }
    filesMatching("build-info.properties") {
        expand(buildInfoProps)
    }
}

tasks.named<org.gradle.jvm.tasks.Jar>("jar") {
    archiveClassifier.set("")
}
