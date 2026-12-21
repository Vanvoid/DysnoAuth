/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package dev.dysnoauth.paper;

import io.papermc.paper.plugin.loader.PluginClasspathBuilder;
import io.papermc.paper.plugin.loader.PluginLoader;
import io.papermc.paper.plugin.loader.library.impl.MavenLibraryResolver;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.repository.RemoteRepository;
import org.jetbrains.annotations.NotNull;

/**
 * Paper PluginLoader that resolves Maven Central runtime libraries into DysnoAuth's isolated
 * plugin classpath on startup, keeping the distributed JAR lightweight.
 */
@SuppressWarnings("UnstableApiUsage")
public final class PaperPluginLoader implements PluginLoader {

    private static final String[] RUNTIME_LIBRARIES = {
            "com.zaxxer:HikariCP:7.0.2",
            "org.xerial:sqlite-jdbc:3.55.0.0",
            "org.mariadb.jdbc:mariadb-java-client:3.5.11",
            "org.postgresql:postgresql:42.7.15",
            "org.spongepowered:configurate-hocon:4.1.2",
            "com.github.ben-manes.caffeine:caffeine:3.3.1",
            "at.favre.lib:bcrypt:0.10.2",
            "dev.samstevens.totp:totp:1.7.1",
            "org.bouncycastle:bcprov-jdk18on:1.87",
            "org.apache.commons:commons-email:1.6.0"
    };

    @Override
    public void classloader(@NotNull PluginClasspathBuilder classpathBuilder) {
        MavenLibraryResolver resolver = new MavenLibraryResolver();
        resolver.addRepository(new RemoteRepository.Builder(
                "central",
                "default",
                MavenLibraryResolver.MAVEN_CENTRAL_DEFAULT_MIRROR
        ).build());

        for (String coords : RUNTIME_LIBRARIES) {
            resolver.addDependency(new Dependency(new DefaultArtifact(coords), null));
        }

        classpathBuilder.addLibrary(resolver);
    }
}
