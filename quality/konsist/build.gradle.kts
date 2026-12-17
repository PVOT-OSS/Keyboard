// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

plugins { alias(libs.plugins.pvot.jvm.library) }

dependencies { testImplementation(libs.konsist) }

// Konsist reads the sources itself, so Gradle only knows to run the rules again if told of them.
tasks.test {
    inputs
        .files(
            rootProject.fileTree(rootProject.rootDir) {
                include("app/src/**/*.kt", "quality/**/*.kt", "build-logic/**/*.kt")
                exclude("**/build/**")
            }
        )
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
