import java.util.Properties

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

// Mapbox SDK downloads token (secret, scope DOWNLOADS:READ). Read from local.properties,
// gradle.properties or the MAPBOX_DOWNLOADS_TOKEN environment variable.
val localProps = Properties().apply {
    val f = File(rootDir, "local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val mapboxDownloadsToken: String? =
    localProps.getProperty("MAPBOX_DOWNLOADS_TOKEN")?.takeIf { it.isNotBlank() && !it.startsWith("YOUR_") }
        ?: providers.gradleProperty("MAPBOX_DOWNLOADS_TOKEN").orNull?.takeIf { it.isNotBlank() }
        ?: System.getenv("MAPBOX_DOWNLOADS_TOKEN")?.takeIf { it.isNotBlank() }

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven {
            url = uri("https://api.mapbox.com/downloads/v2/releases/maven")
            if (mapboxDownloadsToken != null) {
                authentication { create<BasicAuthentication>("basic") }
                credentials {
                    username = "mapbox"
                    password = mapboxDownloadsToken
                }
            }
        }
    }
}

rootProject.name = "Mpora"
include(":app")
