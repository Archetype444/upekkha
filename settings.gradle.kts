import org.gradle.api.artifacts.CacheableRule
import org.gradle.api.artifacts.ComponentMetadataContext
import org.gradle.api.artifacts.ComponentMetadataRule

pluginManagement {
    repositories {
        google()
        maven { url = uri("https://repo1.maven.org/maven2") }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven { url = uri("https://repo1.maven.org/maven2") }
        mavenCentral()
    }
    // Lint creates detached configurations, which do not inherit project
    // resolutionStrategy rules. Patch their transitive edges at metadata level.
    components { all<PatchedBuildLibraries>() }
}

@CacheableRule
abstract class PatchedBuildLibraries : ComponentMetadataRule {
    override fun execute(context: ComponentMetadataContext) {
        context.details.allVariants {
            withDependencies {
                forEach { dependency ->
                    val patched = when {
                        dependency.group == "org.bouncycastle" && dependency.name.endsWith("-jdk18on") -> "1.85"
                        dependency.group == "com.google.guava" && dependency.name == "guava" -> "33.7.2-jre"
                        dependency.group == "org.apache.commons" && dependency.name == "commons-compress" -> "1.28.0"
                        dependency.group == "org.apache.httpcomponents" && dependency.name == "httpclient" -> "4.5.14"
                        dependency.group == "org.jdom" && dependency.name == "jdom2" -> "2.0.6.1"
                        dependency.group == "org.bitbucket.b_c" && dependency.name == "jose4j" -> "0.9.6"
                        dependency.group == "io.netty" && !dependency.name.startsWith("netty-tcnative") -> "4.1.142.Final"
                        dependency.group == "com.google.protobuf" -> "3.25.8"
                        dependency.group == "io.opentelemetry" -> "1.68.0"
                        else -> null
                    }
                    patched?.let { dependency.version { require(it) } }
                }
            }
        }
    }
}

rootProject.name = "Upekkha"
include(":app")
