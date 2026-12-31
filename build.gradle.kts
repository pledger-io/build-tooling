plugins {
    id("io.micronaut.application")
}

java {
    sourceCompatibility = JavaVersion.toVersion("25")
    targetCompatibility = JavaVersion.toVersion("25")
}

micronaut {
    version = "5.2.11"
    enableNativeImage = true
    runtime("jetty")
}

application {
    mainClass = "com.jongsoft.finance.Pledger"
}

dependencies {
    implementation(pledger.api)
    implementation(pledger.ux)
    implementation("org.bouncycastle:bcpkix-jdk18on:1.87")

    testImplementation("org.junit.jupiter:junit-jupiter-api")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

// Micronaut Flyway discovers migrations while building the image.
val nativeDatabase = providers.gradleProperty("nativeDatabase").orElse("h2")
graalvmNative {
    binaries.named("main") {
        buildArgs.add("--initialize-at-build-time=com.jongsoft.finance.NativeConfiguration")
        buildArgs.add(nativeDatabase.map { "-Dpledger.native.database=$it" })
        buildArgs.add(nativeDatabase.map { database ->
            val locations = when (database) {
                "h2" -> "classpath:db/migration/h2,classpath:db/migration/mysql"
                "mysql", "psql" -> "classpath:db/camunda/$database,classpath:db/migration/$database"
                else -> error("nativeDatabase must be h2, mysql or psql")
            }
            "-Dflyway.locations=$locations"
        })

        resources.bundles.add("opencsv")

        // The application and UI resources live in dependency JARs.
        resources.includedPatterns.addAll(
            "application(-.*)?\\.properties", "logback\\.xml", "micronaut-banner\\.txt",
            "(public|views|i18n|docs|META-INF/swagger)/.*",
            "all-minilm-l6-v2.*", "native/lib/tokenizers\\.properties"
        )

        // Bundle only the local embedding model libraries for the build platform.
        val os = when {
            System.getProperty("os.name").startsWith("Windows") -> "win"
            System.getProperty("os.name").startsWith("Mac") -> "osx"
            else -> "linux"
        }
        val arm = System.getProperty("os.arch") == "aarch64"
        resources.includedPatterns.addAll(
            "ai/onnxruntime/native/$os-${if (arm) "aarch64" else "x64"}/.*\\.(dll|so|dylib)",
            "native/lib/$os-${if (arm) "aarch64" else "x86_64"}/.*"
        )
    }
}
