plugins {
    id("org.jetbrains.kotlin.jvm") version "2.3.20"
    id("org.jetbrains.intellij.platform") version "2.18.1"
}

group = "dev.abelenkikh"
version = "0.2.8"

repositories {
    mavenCentral()
    intellijPlatform { defaultRepositories() }
}

// Path to a locally installed IDE to compile against. When present (default on a dev
// machine) nothing has to be downloaded. CI passes -PlocalIde= to fall back to a
// distribution fetched from JetBrains repositories.
val localIde = providers.gradleProperty("localIde").orNull ?: "/Applications/PhpStorm.app"

dependencies {
    intellijPlatform {
        if (localIde.isNotBlank()) {
            local(localIde)
        } else {
            intellijIdea("2025.3")
        }

        // IdeaVim is still resolved as a plugin dependency.
        plugin("IdeaVIM", "2.22.0")
    }
}

kotlin { jvmToolchain(21) }

tasks {
    patchPluginXml {
        sinceBuild.set("253")
        untilBuild.set("261.*")
    }
}


intellijPlatform {
    // The plugin has no searchable settings index to generate.
    // Disabling this avoids starting a target IDE during buildPlugin.
    buildSearchableOptions = false
}
