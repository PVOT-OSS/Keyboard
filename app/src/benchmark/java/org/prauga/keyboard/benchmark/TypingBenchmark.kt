/*
 * SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
 * SPDX-License-Identifier: Apache-2.0
 */

package org.prauga.keyboard.benchmark

import android.content.Context
import android.text.InputType
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.inputmethod.EditorInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale
import java.util.Random
import java.util.concurrent.TimeUnit
import org.junit.Test
import org.junit.runner.RunWith
import org.prauga.keyboard.DictionaryFacilitator
import org.prauga.keyboard.DictionaryFacilitatorProvider
import org.prauga.keyboard.LatinIME
import org.prauga.keyboard.NgramContext
import org.prauga.keyboard.R
import org.prauga.keyboard.RichInputMethodManager
import org.prauga.keyboard.Suggest
import org.prauga.keyboard.SuggestedWords
import org.prauga.keyboard.WordComposer
import org.prauga.keyboard.keyboard.Key
import org.prauga.keyboard.keyboard.Keyboard
import org.prauga.keyboard.keyboard.KeyboardId
import org.prauga.keyboard.keyboard.KeyboardLayoutSet
import org.prauga.keyboard.keyboard.KeyboardTheme
import org.prauga.keyboard.settings.SettingsValuesForSuggestion
import org.prauga.keyboard.utils.ResourceUtils
import org.prauga.keyboard.utils.SubtypeLocaleUtils

@RunWith(AndroidJUnit4::class)
class TypingBenchmark {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val arguments = InstrumentationRegistry.getArguments()

    @Test
    fun english() {
        val context = instrumentation.targetContext
        val facilitator = loadDictionaries(context, Locale.US)
        val keyboard = buildKeyboard(context)
        val suggest = Suggest(facilitator).apply { setAutoCorrectionThreshold(threshold(context)) }
        val engine = Engine(keyboard, suggest)
        val noise =
            TypingNoise(
                Random(arguments.getString("seed", "42").toLong()),
                arguments.getString("sigma", "0.3").toDouble(),
                arguments.getString("editRate", "0.15").toDouble(),
            )
        val report = BenchmarkReport(arguments.getString("label", "baseline"))
        for (sentence in readLines("sentences.txt")) {
            runSentence(engine, noise, sentence.split(' ').filter { it.isNotEmpty() }, report)
        }
        for (token in readLines("protected.txt")) {
            val output = engine.correct(engine.exactTaps(token), NgramContext.BEGINNING_OF_SENTENCE)
            report.protectedChanged.add(output.corrected != token)
            if (output.corrected != token) detail("protected $token -> ${output.corrected}")
        }
        facilitator.closeDictionaries()
        Log.i(TAG, "RESULT " + report.toJson())
    }

    private fun runSentence(
        engine: Engine,
        noise: TypingNoise,
        words: List<String>,
        report: BenchmarkReport,
    ) {
        words.forEachIndexed { index, word ->
            val context =
                if (index == 0) NgramContext.BEGINNING_OF_SENTENCE
                else NgramContext(NgramContext.WordInfo(words[index - 1]))
            val noisy = engine.correct(engine.noisyTaps(noise.mistype(word), noise), context)
            report.noisyTop1.add(noisy.corrected.equals(word, ignoreCase = true))
            report.noisyTop3.add(
                noisy.suggestions.take(TOP_N).any { it.equals(word, ignoreCase = true) }
            )
            report.latenciesMs.add(noisy.latencyMs)
            val clean = engine.correct(engine.exactTaps(word), context).corrected
            val kept = clean.equals(word, ignoreCase = true)
            report.cleanKept.add(kept)
            if (!kept) detail("clean $word -> $clean")
            if (index > 0) {
                report.predictionTop3.add(word in engine.predict(context).take(TOP_N))
            }
        }
    }

    private fun detail(line: String) {
        if (arguments.getString("details") == "true") Log.i(TAG, "DETAIL $line")
    }

    private fun readLines(name: String): List<String> =
        instrumentation.context.assets.open("benchmark/en/$name").bufferedReader().useLines { lines
            ->
            lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
        }

    private fun loadDictionaries(context: Context, locale: Locale): DictionaryFacilitator {
        val facilitator = DictionaryFacilitatorProvider.getDictionaryFacilitator(false)
        facilitator.resetDictionaries(context, locale, false, false, true, null, PREFIX, null)
        facilitator.waitForLoadingMainDictionaries(DICTIONARY_TIMEOUT_S, TimeUnit.SECONDS)
        return facilitator
    }

    private fun buildKeyboard(context: Context): Keyboard {
        RichInputMethodManager.init(context)
        SubtypeLocaleUtils.init(context)
        val themed =
            ContextThemeWrapper(
                context,
                KeyboardTheme.getStyleId(
                    context,
                    arguments.getString("theme", KeyboardTheme.THEME_ID_PVOT.toString()).toInt(),
                ),
            )
        val editorInfo = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }
        return KeyboardLayoutSet.Builder(themed, editorInfo)
            .setKeyboardGeometry(
                ResourceUtils.getDefaultKeyboardWidth(themed),
                ResourceUtils.getDefaultKeyboardHeight(themed.resources),
            )
            .setSubtype(RichInputMethodManager.getInstance().currentSubtype)
            .build()
            .getKeyboard(KeyboardId.ELEMENT_ALPHABET)
    }

    private fun threshold(context: Context): Float {
        val values = context.resources.getStringArray(R.array.auto_correction_threshold_values)
        return values[arguments.getString("strength", "1").toInt()].toFloat()
    }

    private class Result(
        val corrected: String,
        val suggestions: List<String>,
        val latencyMs: Double,
    )

    private class Engine(private val keyboard: Keyboard, private val suggest: Suggest) {
        private val letters: Map<Char, Key> =
            keyboard.sortedKeys
                .filter { Character.isLetter(it.code) }
                .associateBy {
                    it.code.toChar()
                }
        private val keyWidth = keyboard.mMostCommonKeyWidth
        private var sequence = 0

        fun exactTaps(word: String): List<Pair<Int, KeyCenter>> = word.mapNotNull { char ->
            centerOf(char)?.let { char.code to it }
        }

        fun noisyTaps(word: String, noise: TypingNoise): List<Pair<Int, KeyCenter>> =
            word.mapNotNull { char ->
                centerOf(char)?.let { center ->
                    val tap = noise.tap(center, keyWidth)
                    val hit = keyAt(tap) ?: return@mapNotNull null
                    val code =
                        if (Character.isUpperCase(char)) Character.toUpperCase(hit.code)
                        else hit.code
                    code to tap
                }
            }

        fun correct(taps: List<Pair<Int, KeyCenter>>, context: NgramContext): Result {
            val composer = WordComposer()
            for ((code, tap) in taps) {
                val event = LatinIME.createSoftwareKeypressEvent(code, tap.x, tap.y, false)
                composer.applyProcessedEvent(composer.processEvent(event))
            }
            val typed = composer.typedWord.toString()
            val start = System.nanoTime()
            val words = query(composer, context, SuggestedWords.INPUT_STYLE_TYPING)
            val latencyMs = (System.nanoTime() - start) / NANOS_PER_MS
            val list = (0 until words.size()).map { words.getWord(it) }
            val corrected =
                if (
                    words.mWillAutoCorrect && words.size() > SuggestedWords.INDEX_OF_AUTO_CORRECTION
                ) {
                    words.getWord(SuggestedWords.INDEX_OF_AUTO_CORRECTION)
                } else {
                    typed
                }
            return Result(corrected, list, latencyMs)
        }

        fun predict(context: NgramContext): List<String> {
            val words = query(WordComposer(), context, SuggestedWords.INPUT_STYLE_PREDICTION)
            return (0 until words.size()).map { words.getWord(it) }
        }

        private fun query(
            composer: WordComposer,
            context: NgramContext,
            style: Int,
        ): SuggestedWords {
            var result: SuggestedWords = SuggestedWords.getEmptyInstance()
            suggest.getSuggestedWords(
                composer,
                context,
                keyboard,
                SettingsValuesForSuggestion(true),
                true,
                style,
                ++sequence,
            ) {
                result = it
            }
            return result
        }

        private fun centerOf(char: Char): KeyCenter? =
            letters[char.lowercaseChar()]?.let {
                KeyCenter(it.x + it.width / 2, it.y + it.height / 2)
            }

        private fun keyAt(tap: KeyCenter): Key? =
            letters.values.firstOrNull { it.isOnKey(tap.x, tap.y) }
                ?: letters.values.minByOrNull {
                    val dx = it.x + it.width / 2 - tap.x
                    val dy = it.y + it.height / 2 - tap.y
                    dx * dx + dy * dy
                }
    }

    private companion object {
        const val TAG = "TypingBenchmark"
        const val PREFIX = "benchmark"
        const val TOP_N = 3
        const val DICTIONARY_TIMEOUT_S = 30L
        const val NANOS_PER_MS = 1_000_000.0
    }
}
