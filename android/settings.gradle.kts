pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Hosted runner Maven Central shared-egress 429 for this exact Robolectric native test
        // dependency. Google's documented Central mirror; same pinned module, test-only.
        exclusiveContent {
            forRepository {
                maven {
                    name = "GoogleMavenCentralMirrorRobolectric"
                    url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
                }
            }
            filter { includeModule("org.robolectric", "nativeruntime-dist-compat") }
        }
        mavenCentral()
    }
}
rootProject.name = "tokifonts"
include(":app")
