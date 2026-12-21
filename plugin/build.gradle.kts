import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins {
    id("java-library")
    id("com.gradleup.shadow") version "9.4.1"
}

dependencies {
    implementation(project(":api"))

    // Paper 26.x
    compileOnly("io.papermc.paper:paper-api:26.4.1.build.81-alpha")
    compileOnly("org.jetbrains:annotations:26.0.2")

    // Optional integrations
    compileOnly("org.geysermc.floodgate:api:2.2.5-SNAPSHOT")
    compileOnly("net.luckperms:api:5.4")
    compileOnly("me.clip:placeholderapi:2.12.3")
    compileOnly("org.apache.logging.log4j:log4j-core:2.24.3")
    compileOnly("io.netty:netty-all:4.1.118.Final")

    // PacketEvents (Netty is provided by Paper at runtime; Paper omits adventure-nbt)
    implementation("com.github.retrooper:packetevents-spigot:2.15.1") {
        exclude(group = "net.kyori")
        exclude(group = "io.netty")
    }
    implementation("net.kyori:adventure-nbt:4.20.0")

    // Commands (ACF Paper)
    implementation("com.github.kyngs.commands:acf-paper:7d5bf7cac0") {
        exclude(group = "net.kyori")
    }

    // Database drivers & HikariCP
    implementation("com.zaxxer:HikariCP:7.0.2")
    implementation("org.xerial:sqlite-jdbc:3.55.0.0")
    implementation("org.mariadb.jdbc:mariadb-java-client:3.5.11")
    implementation("org.postgresql:postgresql:42.7.15")

    // Config, Cache, Crypto, TOTP, Email, Metrics
    implementation("org.spongepowered:configurate-hocon:4.1.2")
    implementation("com.github.ben-manes.caffeine:caffeine:3.3.1")
    implementation("at.favre.lib:bcrypt:0.10.2")
    implementation("dev.samstevens.totp:totp:1.7.1")
    implementation("org.bouncycastle:bcprov-jdk18on:1.87")
    implementation("org.apache.commons:commons-email:1.6.0")
    implementation("com.github.kyngs:LegacyMessage:0.2.0")
    implementation("org.bstats:bstats-bukkit:3.2.1")

    // Testing
    testImplementation("io.papermc.paper:paper-api:26.4.1.build.81-alpha")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-parameters")
}

tasks.withType<ProcessResources>().configureEach {
    outputs.upToDateWhen { false }
    val props = mapOf("version" to project.version.toString())
    inputs.properties(props)
    filesMatching(listOf("plugin.yml", "paper-plugin.yml")) {
        expand(props)
    }
}

tasks.withType<Jar>().configureEach {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

tasks.named<Jar>("jar") {
    archiveClassifier.set("thin")
}

tasks.withType<Test>().configureEach {
    testLogging {
        events("passed", "skipped", "failed")
        showStandardStreams = true
    }
}

tasks.withType<ShadowJar>().configureEach {
    archiveBaseName.set("DysnoAuth")
    archiveClassifier.set("")
    archiveVersion.set("")
    archiveFileName.set("DysnoAuth.jar")

    dependencies {
        exclude(dependency("org.slf4j:.*:.*"))
        exclude(dependency("org.checkerframework:.*:.*"))
        exclude(dependency("com.google.errorprone:.*:.*"))
        exclude(dependency("com.google.protobuf:.*:.*"))
        exclude(dependency("net.kyori:(?!adventure-nbt|examination-api|examination-string).*:.*"))
        exclude(dependency("io.netty:.*:.*"))
    }

    relocate("co.aikar", "dev.dysnoauth.lib.aikar")
    relocate("com.github.benmanes.caffeine", "dev.dysnoauth.lib.caffeine")
    relocate("com.typesafe.config", "dev.dysnoauth.lib.hocon")
    relocate("com.zaxxer.hikari", "dev.dysnoauth.lib.hikari")
    relocate("org.mariadb.jdbc", "dev.dysnoauth.lib.mariadb")
    relocate("org.bstats", "dev.dysnoauth.lib.bstats")
    relocate("io.leangen.geantyref", "dev.dysnoauth.lib.reflect")
    relocate("org.spongepowered.configurate", "dev.dysnoauth.lib.configurate")
    relocate("org.postgresql", "dev.dysnoauth.lib.postgresql")
    relocate("com.github.retrooper.packetevents", "dev.dysnoauth.lib.packetevents.api")
    relocate("io.github.retrooper.packetevents", "dev.dysnoauth.lib.packetevents.platform")
    relocate("net.kyori.adventure.nbt", "dev.dysnoauth.lib.adventure.nbt") {
        exclude("net.kyori.adventure.nbt.api.*")
    }
    relocate("net.kyori.examination", "dev.dysnoauth.lib.examination")
    relocate("dev.samstevens.totp", "dev.dysnoauth.lib.totp")
    relocate("at.favre.lib", "dev.dysnoauth.lib.bcrypt")
    relocate("org.bouncycastle", "dev.dysnoauth.lib.bouncycastle")
    relocate("xyz.kyngs.utils.legacymessage", "dev.dysnoauth.lib.legacymessage")
}

tasks.named("build") {
    dependsOn(tasks.shadowJar)
}
