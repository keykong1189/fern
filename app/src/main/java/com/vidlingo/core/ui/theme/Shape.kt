package com.vidlingo.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** v1.6.1 温室绿洲：全局更圆润，消除锐利感。 */
object VidLingoShapes {
    val Card = RoundedCornerShape(24.dp)
    val Button = RoundedCornerShape(20.dp)
    val Input = RoundedCornerShape(20.dp)
    val Media = RoundedCornerShape(20.dp)
    val Pill = RoundedCornerShape(50)
}

val VidShapes = Shapes(
    extraSmall = VidLingoShapes.Input,
    small = VidLingoShapes.Input,
    medium = VidLingoShapes.Button,
    large = VidLingoShapes.Card,
    extraLarge = VidLingoShapes.Card,
)
