/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

 package com.hanan_bhatti.cobalt.ui.theme

 import androidx.compose.material3.Typography
 import androidx.compose.ui.text.TextStyle
 import androidx.compose.ui.text.font.FontFamily
 import androidx.compose.ui.text.font.FontWeight
 import androidx.compose.ui.unit.sp

 // Modular UI/UX type scale anchored at 16.sp base reading body.
 // Display & Headlines carry editorial Serif character; UI Titles/Body/Labels use crisp SansSerif rhythm.
 val Typography = Typography(
     displayLarge = TextStyle(
         textDirection = androidx.compose.ui.text.style.TextDirection.Content,
         fontFamily = FontFamily.Serif,
         fontWeight = FontWeight.SemiBold,
         fontSize = 32.sp,
         lineHeight = 38.sp,
         letterSpacing = (-0.25).sp
     ),
     displayMedium = TextStyle(
         textDirection = androidx.compose.ui.text.style.TextDirection.Content,
         fontFamily = FontFamily.Serif,
         fontWeight = FontWeight.Bold,
         fontSize = 28.sp,
         lineHeight = 34.sp,
         letterSpacing = (-0.2).sp
     ),
     displaySmall = TextStyle(
         textDirection = androidx.compose.ui.text.style.TextDirection.Content,
         fontFamily = FontFamily.Serif,
         fontWeight = FontWeight.SemiBold,
         fontSize = 24.sp,
         lineHeight = 30.sp,
         letterSpacing = (-0.15).sp
     ),
     headlineLarge = TextStyle(
         textDirection = androidx.compose.ui.text.style.TextDirection.Content,
         fontFamily = FontFamily.Serif,
         fontWeight = FontWeight.Bold,
         fontSize = 22.sp,
         lineHeight = 28.sp,
         letterSpacing = 0.sp
     ),
     headlineMedium = TextStyle(
         textDirection = androidx.compose.ui.text.style.TextDirection.Content,
         fontFamily = FontFamily.Serif,
         fontWeight = FontWeight.Bold,
         fontSize = 20.sp,
         lineHeight = 26.sp,
         letterSpacing = 0.sp
     ),
     headlineSmall = TextStyle(
         textDirection = androidx.compose.ui.text.style.TextDirection.Content,
         fontFamily = FontFamily.Serif,
         fontWeight = FontWeight.SemiBold,
         fontSize = 18.sp,
         lineHeight = 24.sp,
         letterSpacing = 0.sp
     ),
     titleLarge = TextStyle(
         textDirection = androidx.compose.ui.text.style.TextDirection.Content,
         fontFamily = FontFamily.SansSerif,
         fontWeight = FontWeight.SemiBold,
         fontSize = 17.sp,
         lineHeight = 23.sp,
         letterSpacing = 0.sp
     ),
     titleMedium = TextStyle(
         textDirection = androidx.compose.ui.text.style.TextDirection.Content,
         fontFamily = FontFamily.SansSerif,
         fontWeight = FontWeight.SemiBold,
         fontSize = 15.sp,
         lineHeight = 20.sp,
         letterSpacing = 0.1.sp
     ),
     titleSmall = TextStyle(
         textDirection = androidx.compose.ui.text.style.TextDirection.Content,
         fontFamily = FontFamily.SansSerif,
         fontWeight = FontWeight.SemiBold,
         fontSize = 14.sp,
         lineHeight = 19.sp,
         letterSpacing = 0.1.sp
     ),
     bodyLarge = TextStyle(
         textDirection = androidx.compose.ui.text.style.TextDirection.Content,
         fontFamily = FontFamily.SansSerif,
         fontWeight = FontWeight.Normal,
         fontSize = 16.sp,
         lineHeight = 24.sp,
         letterSpacing = 0.1.sp
     ),
     bodyMedium = TextStyle(
         textDirection = androidx.compose.ui.text.style.TextDirection.Content,
         fontFamily = FontFamily.SansSerif,
         fontWeight = FontWeight.Normal,
         fontSize = 14.sp,
         lineHeight = 20.sp,
         letterSpacing = 0.1.sp
     ),
     bodySmall = TextStyle(
         textDirection = androidx.compose.ui.text.style.TextDirection.Content,
         fontFamily = FontFamily.SansSerif,
         fontWeight = FontWeight.Normal,
         fontSize = 12.5.sp,
         lineHeight = 17.5.sp,
         letterSpacing = 0.15.sp
     ),
     labelLarge = TextStyle(
         textDirection = androidx.compose.ui.text.style.TextDirection.Content,
         fontFamily = FontFamily.SansSerif,
         fontWeight = FontWeight.SemiBold,
         fontSize = 14.sp,
         lineHeight = 18.sp,
         letterSpacing = 0.1.sp
     ),
     labelMedium = TextStyle(
         textDirection = androidx.compose.ui.text.style.TextDirection.Content,
         fontFamily = FontFamily.SansSerif,
         fontWeight = FontWeight.Medium,
         fontSize = 12.sp,
         lineHeight = 16.sp,
         letterSpacing = 0.3.sp
     ),
     labelSmall = TextStyle(
         textDirection = androidx.compose.ui.text.style.TextDirection.Content,
         fontFamily = FontFamily.SansSerif,
         fontWeight = FontWeight.Medium,
         fontSize = 10.5.sp,
         lineHeight = 14.sp,
         letterSpacing = 0.4.sp
     )
 )
