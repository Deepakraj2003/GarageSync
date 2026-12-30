@file:OptIn(ExperimentalTextApi::class)

package com.garagesync.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.garagesync.app.R

private fun anek(width: Float) = FontFamily(
    listOf(400, 500, 600, 700).map { weight ->
        Font(
            R.font.anek_latin,
            FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
        )
    },
)

val Anek = anek(100f)

/** Slightly condensed cut for the large figures. */
val AnekNumbers = anek(90f)

val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = Anek),
        headlineLarge = headlineLarge.copy(fontFamily = Anek),
        headlineMedium = headlineMedium.copy(fontFamily = Anek),
        headlineSmall = headlineSmall.copy(fontFamily = Anek, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontFamily = Anek),
        titleMedium = titleMedium.copy(fontFamily = Anek),
        titleSmall = titleSmall.copy(fontFamily = Anek),
        bodyLarge = bodyLarge.copy(fontFamily = Anek),
        bodyMedium = bodyMedium.copy(fontFamily = Anek),
        bodySmall = bodySmall.copy(fontFamily = Anek),
        labelLarge = labelLarge.copy(fontFamily = Anek, fontWeight = FontWeight.SemiBold),
        labelMedium = labelMedium.copy(fontFamily = Anek),
        labelSmall = labelSmall.copy(fontFamily = Anek),
    )
}
