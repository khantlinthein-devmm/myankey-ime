package com.myankey.ime

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable

data class KeyboardThemeColors(
    val background: Int,
    val letterFace: Int,
    val letterPressed: Int,
    val letterShadow: Int,
    val letterText: Int,
    val numberText: Int,
    val modifierFace: Int,
    val modifierPressed: Int,
    val modifierShadow: Int,
    val modifierText: Int,
    val actionFace: Int,
    val actionPressed: Int,
    val actionShadow: Int,
    val actionText: Int,
    val chipBg: Int,
    val chipPressed: Int,
    val chipBorder: Int,
    val chipText: Int,
    val badgeBg: Int,
    val badgeText: Int,
    val popupBg: Int,
    val popupBorder: Int,
    val popupText: Int,
    val subText: Int
)

object ThemePalette {

    fun resolve(context: Context, themeKey: String): KeyboardThemeColors {
        val effective = if (themeKey == "auto") {
            val nightMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            if (nightMode == Configuration.UI_MODE_NIGHT_YES) "dark" else "light"
        } else {
            themeKey
        }

        return when (effective) {
            "dark" -> KeyboardThemeColors(
                background = Color.parseColor("#181C22"),
                letterFace = Color.parseColor("#2B313B"),
                letterPressed = Color.parseColor("#3B4250"),
                letterShadow = Color.parseColor("#101318"),
                letterText = Color.parseColor("#F1F5F9"),
                numberText = Color.parseColor("#CBD5E1"),
                modifierFace = Color.parseColor("#21262F"),
                modifierPressed = Color.parseColor("#323946"),
                modifierShadow = Color.parseColor("#0D1014"),
                modifierText = Color.parseColor("#E2E8F0"),
                actionFace = Color.parseColor("#0D9488"),
                actionPressed = Color.parseColor("#0F766E"),
                actionShadow = Color.parseColor("#064E47"),
                actionText = Color.WHITE,
                chipBg = Color.parseColor("#252B34"),
                chipPressed = Color.parseColor("#353D4A"),
                chipBorder = Color.parseColor("#343C49"),
                chipText = Color.parseColor("#F1F5F9"),
                badgeBg = Color.parseColor("#134E4A"),
                badgeText = Color.parseColor("#5EEAD4"),
                popupBg = Color.parseColor("#374151"),
                popupBorder = Color.parseColor("#4B5563"),
                popupText = Color.WHITE,
                subText = Color.parseColor("#94A3B8")
            )
            "amoled" -> KeyboardThemeColors(
                background = Color.parseColor("#000000"),
                letterFace = Color.parseColor("#1A1A1A"),
                letterPressed = Color.parseColor("#2E2E2E"),
                letterShadow = Color.parseColor("#050505"),
                letterText = Color.parseColor("#FFFFFF"),
                numberText = Color.parseColor("#D4D4D8"),
                modifierFace = Color.parseColor("#111111"),
                modifierPressed = Color.parseColor("#262626"),
                modifierShadow = Color.parseColor("#000000"),
                modifierText = Color.parseColor("#E4E4E7"),
                actionFace = Color.parseColor("#0F766E"),
                actionPressed = Color.parseColor("#0A5C55"),
                actionShadow = Color.parseColor("#042F2C"),
                actionText = Color.WHITE,
                chipBg = Color.parseColor("#161616"),
                chipPressed = Color.parseColor("#282828"),
                chipBorder = Color.parseColor("#27272A"),
                chipText = Color.parseColor("#FAFAFA"),
                badgeBg = Color.parseColor("#0F3D38"),
                badgeText = Color.parseColor("#5EEAD4"),
                popupBg = Color.parseColor("#27272A"),
                popupBorder = Color.parseColor("#3F3F46"),
                popupText = Color.WHITE,
                subText = Color.parseColor("#A1A1AA")
            )
            "teal" -> KeyboardThemeColors(
                background = Color.parseColor("#0D2426"),
                letterFace = Color.parseColor("#15383B"),
                letterPressed = Color.parseColor("#1F4F53"),
                letterShadow = Color.parseColor("#071718"),
                letterText = Color.parseColor("#ECFDF5"),
                numberText = Color.parseColor("#99F6E4"),
                modifierFace = Color.parseColor("#102E31"),
                modifierPressed = Color.parseColor("#1A4347"),
                modifierShadow = Color.parseColor("#051213"),
                modifierText = Color.parseColor("#CCFBF1"),
                actionFace = Color.parseColor("#14B8A6"),
                actionPressed = Color.parseColor("#0D9488"),
                actionShadow = Color.parseColor("#0A5C55"),
                actionText = Color.parseColor("#042F2E"),
                chipBg = Color.parseColor("#143336"),
                chipPressed = Color.parseColor("#1D474B"),
                chipBorder = Color.parseColor("#1E4E52"),
                chipText = Color.parseColor("#F0FDFA"),
                badgeBg = Color.parseColor("#115E59"),
                badgeText = Color.parseColor("#99F6E4"),
                popupBg = Color.parseColor("#134E4A"),
                popupBorder = Color.parseColor("#2DD4BF"),
                popupText = Color.WHITE,
                subText = Color.parseColor("#5EEAD4")
            )
            else -> KeyboardThemeColors(
                background = Color.parseColor("#ECEFF4"),
                letterFace = Color.parseColor("#FFFFFF"),
                letterPressed = Color.parseColor("#D5DCE4"),
                letterShadow = Color.parseColor("#B8C0CC"),
                letterText = Color.parseColor("#1E293B"),
                numberText = Color.parseColor("#334155"),
                modifierFace = Color.parseColor("#D4DBE4"),
                modifierPressed = Color.parseColor("#B7C0CC"),
                modifierShadow = Color.parseColor("#AEB7C4"),
                modifierText = Color.parseColor("#1E293B"),
                actionFace = Color.parseColor("#0F766E"),
                actionPressed = Color.parseColor("#0A5C55"),
                actionShadow = Color.parseColor("#094D47"),
                actionText = Color.WHITE,
                chipBg = Color.parseColor("#FFFFFF"),
                chipPressed = Color.parseColor("#DCE3EC"),
                chipBorder = Color.parseColor("#DCE2EA"),
                chipText = Color.parseColor("#1E293B"),
                badgeBg = Color.parseColor("#D9F2EE"),
                badgeText = Color.parseColor("#0F766E"),
                popupBg = Color.parseColor("#FFFFFF"),
                popupBorder = Color.parseColor("#CBD5E1"),
                popupText = Color.parseColor("#0F172A"),
                subText = Color.parseColor("#64748B")
            )
        }
    }

    fun makeKeyDrawable(face: Int, shadow: Int, pressed: Int, radiusPx: Float): Drawable {
        val normalShadow = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(shadow)
        }
        val normalFace = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(face)
        }
        val normalLayer = LayerDrawable(arrayOf(normalShadow, normalFace)).apply {
            setLayerInset(0, 0, 2, 0, 0)
            setLayerInset(1, 0, 0, 0, 3)
        }

        val pressedDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(pressed)
        }
        val pressedLayer = LayerDrawable(arrayOf(pressedDrawable)).apply {
            setLayerInset(0, 0, 2, 0, 0)
        }

        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressedLayer)
            addState(intArrayOf(), normalLayer)
        }
    }

    fun makePillDrawable(bg: Int, pressed: Int, border: Int, radiusPx: Float): Drawable {
        val normal = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(bg)
            setStroke(2, border)
        }
        val active = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(pressed)
            setStroke(2, border)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), active)
            addState(intArrayOf(), normal)
        }
    }
}
