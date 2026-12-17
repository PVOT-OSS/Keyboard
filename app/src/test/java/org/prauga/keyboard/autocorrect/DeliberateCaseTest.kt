/*
 * SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
 * SPDX-License-Identifier: Apache-2.0
 */

package org.prauga.keyboard.autocorrect

import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import org.junit.Test

class DeliberateCaseTest {

    @Test
    fun aCapitalInsideTheWordIsDeliberate() {
        assertThat(DeliberateCase.hasCapitalAfterFirstLetter("viewModel")).isTrue()
        assertThat(DeliberateCase.hasCapitalAfterFirstLetter("iPhone")).isTrue()
    }

    @Test
    fun ordinaryWordsCanStillBeCorrected() {
        assertThat(DeliberateCase.hasCapitalAfterFirstLetter("hello")).isFalse()
        assertThat(DeliberateCase.hasCapitalAfterFirstLetter("Hello")).isFalse()
        assertThat(DeliberateCase.hasCapitalAfterFirstLetter("HELLO")).isFalse()
        assertThat(DeliberateCase.hasCapitalAfterFirstLetter("")).isFalse()
    }
}
