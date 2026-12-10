buildscript {
    // Pin patched transitive build tools rather than AGP's older defaults.
    configurations.classpath {
        resolutionStrategy.activateDependencyLocking()
        resolutionStrategy.eachDependency {
            when (requested.group) {
                "io.netty" -> if (!requested.name.startsWith("netty-tcnative")) useVersion("4.1.142.Final")
                "com.google.protobuf" -> useVersion("3.25.8")
                "io.opentelemetry" -> useVersion("1.68.0")
            }
        }
        resolutionStrategy.force(
            "org.jdom:jdom2:2.0.6.1",
            "org.apache.commons:commons-compress:1.28.0",
            "org.apache.httpcomponents:httpclient:4.5.14",
            "org.bitbucket.b_c:jose4j:0.9.6",
            "org.bouncycastle:bcprov-jdk18on:1.85",
            "org.bouncycastle:bcpkix-jdk18on:1.85",
            "org.bouncycastle:bcutil-jdk18on:1.85",
            "com.google.guava:guava:33.8.0-jre"
        )
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.aboutlibraries.android) apply false
}

allprojects {
    dependencyLocking { lockAllConfigurations() }
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            val patched = when {
                requested.group == "org.bouncycastle" && requested.name.endsWith("-jdk18on") -> "1.85"
                requested.group == "com.google.guava" && requested.name == "guava" -> "33.7.2-jre"
                requested.group == "io.netty" && !requested.name.startsWith("netty-tcnative") -> "4.1.142.Final"
                requested.group == "com.google.protobuf" -> "3.25.8"
                requested.group == "io.opentelemetry" -> "1.68.0"
                else -> null
            }
            patched?.let { useVersion(it); because("Use patched test/build dependencies; these do not enter the app runtime.") }
        }
    }
}
