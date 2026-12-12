plugins { kotlin("jvm") }

kotlin {
    jvmToolchain(21)
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    sourceSets {
        main { kotlin.srcDirs("common", "detection", "../detectors") }
        test { kotlin.srcDirs("../tests") }
    }
}
java.targetCompatibility = JavaVersion.VERSION_17
dependencies { testImplementation("junit:junit:4.13.2") }
