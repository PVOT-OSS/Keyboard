/*
 * SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
 * SPDX-License-Identifier: Apache-2.0
 */

package org.prauga.keyboard.autocorrect

object DeliberateCase {
    @JvmStatic
    fun hasCapitalAfterFirstLetter(word: CharSequence): Boolean {
        if (word.isEmpty() || Character.isUpperCase(Character.codePointAt(word, 0))) {
            return false
        }
        return word.codePoints().skip(1).anyMatch(Character::isUpperCase)
    }
}
