/*
 * SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
 * SPDX-License-Identifier: Apache-2.0
 */

package org.prauga.keyboard.benchmark

import java.util.Random

internal data class KeyCenter(val x: Int, val y: Int)

internal class TypingNoise(
    private val random: Random,
    private val sigmaInKeyWidths: Double,
    private val editRate: Double,
) {

    fun mistype(word: String): String {
        if (word.length < MIN_EDIT_LENGTH || random.nextDouble() >= editRate) {
            return word
        }
        val i = 1 + random.nextInt(word.length - 1)
        return when (random.nextInt(EDIT_KINDS)) {
            0 -> word.substring(0, i - 1) + word[i] + word[i - 1] + word.substring(i + 1)
            1 -> word.removeRange(i, i + 1)
            else -> word.substring(0, i) + word[i] + word.substring(i)
        }
    }

    fun tap(center: KeyCenter, keyWidth: Int): KeyCenter =
        KeyCenter(
            center.x + (random.nextGaussian() * sigmaInKeyWidths * keyWidth).toInt(),
            center.y + (random.nextGaussian() * sigmaInKeyWidths * keyWidth).toInt(),
        )

    private companion object {
        const val MIN_EDIT_LENGTH = 3
        const val EDIT_KINDS = 3
    }
}
