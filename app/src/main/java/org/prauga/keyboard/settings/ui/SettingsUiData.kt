/*
 * SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
 * SPDX-License-Identifier: Apache-2.0
 */

package org.prauga.keyboard.settings.ui

import org.prauga.keyboard.settings.data.SettingsSnapshot
import org.prauga.keyboard.settings.data.StyleChoices

internal data class SettingsUiData(
    val snapshot: SettingsSnapshot,
    val styleChoices: StyleChoices? = null,
)
