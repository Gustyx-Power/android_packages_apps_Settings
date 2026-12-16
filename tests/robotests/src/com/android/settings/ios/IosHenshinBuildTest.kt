/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class IosHenshinBuildTest {
    private val approved =
        listOf("marble|Gustyx & Pavel|aa", "garnet|Friend|bb", "marble|Second|cc", "broken|Nobody")

    private fun build(device: String, key: String, maintainer: String = "") =
        IosHenshinBuild(device, maintainer, approved) { it == key }

    @Test
    fun listedDevice_signedWithItsKey_isOfficial() {
        val build = build("marble", "aa")
        assertThat(build.isOfficial).isTrue()
        assertThat(build.maintainer).isEqualTo("Gustyx & Pavel")
    }

    @Test
    fun anotherKey_isCommunity() {
        assertThat(build("marble", "test-keys").isOfficial).isFalse()
    }

    @Test
    fun approvedKey_countsOnlyForItsOwnDevice() {
        assertThat(build("garnet", "bb").maintainer).isEqualTo("Friend")
        assertThat(build("marble", "bb").isOfficial).isFalse()
        assertThat(build("unknown", "aa").isOfficial).isFalse()
    }

    @Test
    fun twoMaintainersOfOneDevice_areToldApartByTheKey() {
        assertThat(build("marble", "cc").maintainer).isEqualTo("Second")
    }

    @Test
    fun incompleteEntry_approvesNothing() {
        assertThat(build("broken", "").isOfficial).isFalse()
    }

    @Test
    fun officialBuild_keepsTheApprovedMaintainer() {
        assertThat(build("marble", "aa", "Somebody").maintainer).isEqualTo("Gustyx & Pavel")
    }

    @Test
    fun communityBuild_namesItsOwnMaintainerOrNobody() {
        assertThat(build("marble", "other", "Somebody").maintainer).isEqualTo("Somebody")
        assertThat(build("marble", "other").maintainer).isNull()
    }
}
