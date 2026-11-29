package com.vidlingo.core.ui

import androidx.compose.ui.graphics.Color

/** CEFR 高亮色；深色模式下调亮以满足对比度。 */
object CefrColors {
    val B2Light = Color(0xFFE65100)
    val B2Dark = Color(0xFFFFB74D)
    val C1Light = Color(0xFFC62828)
    val C1Dark = Color(0xFFEF5350)

    fun b2(darkTheme: Boolean) = if (darkTheme) B2Dark else B2Light
    fun c1(darkTheme: Boolean) = if (darkTheme) C1Dark else C1Light
}
