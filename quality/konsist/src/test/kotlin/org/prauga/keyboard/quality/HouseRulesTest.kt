/*
 * SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
 * SPDX-License-Identifier: Apache-2.0
 */

package org.prauga.keyboard.quality

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Test

class HouseRulesTest {
    private val scope =
        Konsist.scopeFromProject().slice { file ->
            CHECKED.any { file.projectPath.removePrefix("/").startsWith(it) }
        }

    @Test
    fun codeNeverSpellsOutAFullyQualifiedName() {
        scope.files.assertFalse { file ->
            file.text
                .lineSequence()
                .filterNot { it.startsWith("package ") || it.startsWith("import ") }
                .map(::code)
                .any(QUALIFIED::containsMatchIn)
        }
    }

    @Test
    fun nothingIsPrintedPastTheLog() {
        scope.files.assertFalse { file ->
            file.text.lineSequence().map(::code).any(PRINTED::containsMatchIn)
        }
    }

    @Test
    fun viewModelsAreNamedSoAndLiveInUi() {
        viewModels().assertTrue { it.name.endsWith(VIEW_MODEL) && it.resideInPackage("..ui") }
    }

    @Test
    fun viewModelsHoldNoContextOrView() {
        viewModels().assertFalse { viewModel ->
            val constructor =
                viewModel.primaryConstructor?.parameters.orEmpty().map { it.type.name }
            val properties = viewModel.properties().mapNotNull { it.type?.name }
            (constructor + properties).any { it.removeSuffix("?") in ANDROID_OWNERS }
        }
    }

    @Test
    fun dataNeverDependsOnUi() {
        scope.files
            .filter { it.packagee?.name.orEmpty().endsWith(".data") }
            .assertFalse { file -> file.hasImport { UI_IMPORT.containsMatchIn(it.name) } }
    }

    @Test
    fun featuresOnlyShareTheSettingsUi() {
        scope.files.assertFalse { file ->
            val feature = FEATURE.find(file.packagee?.name.orEmpty())?.groupValues?.get(1)
            feature != null &&
                file.hasImport { import ->
                    val used = UI_IMPORT.find(import.name)?.groupValues?.get(1)
                    used != null && used != feature && used != SHARED_UI
                }
        }
    }

    private fun viewModels() =
        scope.classes().filter { cls -> cls.parents().any { it.name == VIEW_MODEL } }

    private companion object {
        const val VIEW_MODEL = "ViewModel"
        const val SHARED_UI = "settings"
        val CHECKED = listOf("app/src/", "quality/", "build-logic/")
        val ANDROID_OWNERS = setOf("Context", "Activity", "Application", "Fragment", "View")
        val FEATURE = Regex("""^org\.prauga\.keyboard\.([a-z]+)""")
        val UI_IMPORT = Regex("""^org\.prauga\.keyboard\.([a-z]+)\.ui\.""")
        val PRINTED = Regex("""\bprintln\(|\bprintStackTrace\(|\bSystem\.(out|err)\b""")
        val QUALIFIED =
            Regex(
                """\b(?:org|com|android|androidx|java|javax|kotlinx)""" +
                    """(?:\.[a-z][a-z0-9_]*)+\.[A-Z]"""
            )

        fun code(line: String): String {
            val withoutStrings = line.replace(Regex(""""(?:[^"\\]|\\.)*""""), "\"\"")
            val start = withoutStrings.trimStart()
            return if (start.startsWith("*") || start.startsWith("/*")) ""
            else withoutStrings.substringBefore("//")
        }
    }
}
