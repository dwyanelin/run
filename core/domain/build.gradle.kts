import kotlinx.kover.gradle.plugin.dsl.CoverageUnit

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kover)
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}

kover {
    reports {
        verify {
            rule("Domain 100% Line and Branch Coverage") {
                bound {
                    minValue.set(100)
                    coverageUnits.set(CoverageUnit.LINE)
                }
                bound {
                    minValue.set(100)
                    coverageUnits.set(CoverageUnit.BRANCH)
                }
            }
        }
    }
}
