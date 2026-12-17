/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.kyant.backdrop.effects

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import com.kyant.backdrop.RoundedRectRefractionShaderString

/** The same as [lens] for a View or a RenderNode, which have no [BackdropEffectScope]. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class LensEffect {
    private val shader = RuntimeShader(RoundedRectRefractionShaderString)

    /** The effect for a surface of this size in pixels, whose corners all have the same radius. */
    fun of(
        width: Float,
        height: Float,
        radius: Float,
        refractionHeight: Float,
        refractionAmount: Float,
    ): RenderEffect {
        val corner = radius.coerceAtMost(minOf(width, height) / 2f)
        shader.setFloatUniform("size", width, height)
        shader.setFloatUniform("offset", 0f, 0f)
        shader.setFloatUniform("cornerRadii", corner, corner, corner, corner)
        shader.setFloatUniform("refractionHeight", refractionHeight)
        shader.setFloatUniform("refractionAmount", -refractionAmount)
        shader.setFloatUniform("depthEffect", 0f)
        return RenderEffect.createRuntimeShaderEffect(shader, "content")
    }
}
