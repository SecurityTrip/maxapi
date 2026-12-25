// Tests of whole applications built on the library: a Spring Boot application with the starter (on
// Spring MVC or WebFlux, with Actuator), a fake Max server, and PostgreSQL and Redis in Docker.
// Exercise every supported Spring Boot minor with its own enforced BOM. Nothing here is published.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

// Enforced, as the dependency management plugin of Spring Boot applications does: libraries get
// exactly the versions of the BOM, older ones included, so a library that needs a newer version fails here.
fun DependencyHandler.application(configuration: String, bom: Provider<MinimalExternalModuleDependency>) {
    add(configuration, enforcedPlatform(bom))
    for (module in listOf(":maxapi-spring-boot-starter", ":maxapi-jdbc", ":maxapi-redis")) {
        add(configuration, project(module))
    }
    for (library in listOf(
        libs.spring.boot.starter.web, libs.spring.boot.starter.jdbc, libs.spring.boot.starter.webflux,
        libs.spring.boot.starter.actuator, libs.postgresql, libs.okhttp.mockwebserver, libs.testcontainers,
        libs.testcontainers.postgresql,
    )) {
        add(configuration, library)
    }
    add(configuration, kotlin("test-junit5"))
    add(configuration.replace("Implementation", "RuntimeOnly"), "org.junit.platform:junit-platform-launcher")
}

dependencies {
    application("testImplementation", libs.spring.boot.dependencies.latest)
}

// Testcontainers is a tool of the tests: the version Spring Boot 3 manages cannot talk to current Docker engines.
configurations.matching { it.name.startsWith("test") }.configureEach {
    resolutionStrategy.force("org.testcontainers:testcontainers:${libs.versions.testcontainers.get()}")
}

kotlin {
    jvmToolchain(17)
    // The Kotlin library of Spring Boot comes from the BOM: 1.9 in Spring Boot 3.
    compilerOptions {
        apiVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_0)
        languageVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_0)
    }
}

// Preserve the existing testBoot3 task for 3.5. Run the Docker-backed suites sequentially.
var previous = tasks.test
for ((name, bom) in mapOf(
    "testBoot3" to libs.spring.boot3.dependencies.latest,
    "testBoot34" to libs.spring.boot3.dependencies.asProvider(),
    "testBoot40" to libs.spring.boot.dependencies.asProvider(),
    "testBoot41" to libs.spring.boot41.dependencies,
)) {
    val suite = sourceSets.create(name)
    kotlin.sourceSets.named(name) { kotlin.srcDir("src/test/kotlin") }
    dependencies { application(suite.implementationConfigurationName, bom) }
    val before = previous
    val task = tasks.register<Test>(name) {
        description = "Runs the application tests on Spring Boot ${bom.get().version}."
        group = LifecycleBasePlugin.VERIFICATION_GROUP
        testClassesDirs = suite.output.classesDirs
        classpath = suite.runtimeClasspath
        shouldRunAfter(before)
    }
    tasks.check { dependsOn(task) }
    previous = task
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
