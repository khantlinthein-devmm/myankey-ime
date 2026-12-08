package com.myankey.ime

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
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
    val subText: Int,
    val swipeTrail: Int
)

object ThemePalette {

    fun resolve(context: Context, themeKey: String, translucentForWallpaper: Boolean = false): KeyboardThemeColors {
        val effective = if (themeKey == "auto") {
            val nightMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            if (nightMode == Configuration.UI_MODE_NIGHT_YES) "dark" else "light"
        } else {
            themeKey
        }

        val base = when (effective) {
            "dark" -> KeyboardThemeColors(
                background = Color.parseColor("#0A1628"),
                letterFace = Color.parseColor("#162640"),
                letterPressed = Color.parseColor("#22385C"),
                letterShadow = Color.parseColor("#060E1A"),
                letterText = Color.parseColor("#F1F6FF"),
                numberText = Color.parseColor("#B8CEEC"),
                modifierFace = Color.parseColor("#101D32"),
                modifierPressed = Color.parseColor("#1C3050"),
                modifierShadow = Color.parseColor("#050B16"),
                modifierText = Color.parseColor("#DCE9FA"),
                actionFace = Color.parseColor("#007BFF"),
                actionPressed = Color.parseColor("#005EEB"),
                actionShadow = Color.parseColor("#0043A8"),
                actionText = Color.WHITE,
                chipBg = Color.parseColor("#132238"),
                chipPressed = Color.parseColor("#1D3354"),
                chipBorder = Color.parseColor("#233B5E"),
                chipText = Color.parseColor("#F1F6FF"),
                badgeBg = Color.parseColor("#103261"),
                badgeText = Color.parseColor("#5EB5FF"),
                popupBg = Color.parseColor("#1B3152"),
                popupBorder = Color.parseColor("#2F5284"),
                popupText = Color.WHITE,
                subText = Color.parseColor("#8BAAD2"),
                swipeTrail = Color.parseColor("#38A3FF")
            )
            "amoled" -> KeyboardThemeColors(
                background = Color.parseColor("#000000"),
                letterFace = Color.parseColor("#141923"),
                letterPressed = Color.parseColor("#232C3D"),
                letterShadow = Color.parseColor("#05070A"),
                letterText = Color.parseColor("#FFFFFF"),
                numberText = Color.parseColor("#B4C6E0"),
                modifierFace = Color.parseColor("#0D1118"),
                modifierPressed = Color.parseColor("#1C2433"),
                modifierShadow = Color.parseColor("#000000"),
                modifierText = Color.parseColor("#E2ECFA"),
                actionFace = Color.parseColor("#006BFF"),
                actionPressed = Color.parseColor("#0052CC"),
                actionShadow = Color.parseColor("#00388F"),
                actionText = Color.WHITE,
                chipBg = Color.parseColor("#111620"),
                chipPressed = Color.parseColor("#1D2638"),
                chipBorder = Color.parseColor("#222D42"),
                chipText = Color.parseColor("#FFFFFF"),
                badgeBg = Color.parseColor("#0A254D"),
                badgeText = Color.parseColor("#5EB5FF"),
                popupBg = Color.parseColor("#1A2232"),
                popupBorder = Color.parseColor("#2E3D59"),
                popupText = Color.WHITE,
                subText = Color.parseColor("#8CA3C7"),
                swipeTrail = Color.parseColor("#38A3FF")
            )
            "blue" -> KeyboardThemeColors(
                background = Color.parseColor("#0052D4"),
                letterFace = Color.parseColor("#EBF3FF"),
                letterPressed = Color.parseColor("#CFE2FF"),
                letterShadow = Color.parseColor("#003894"),
                letterText = Color.parseColor("#0B1F3A"),
                numberText = Color.parseColor("#14396B"),
                modifierFace = Color.parseColor("#0041AA"),
                modifierPressed = Color.parseColor("#00348A"),
                modifierShadow = Color.parseColor("#00296E"),
                modifierText = Color.parseColor("#EBF3FF"),
                actionFace = Color.parseColor("#00A8FF"),
                actionPressed = Color.parseColor("#008CD6"),
                actionShadow = Color.parseColor("#006BA3"),
                actionText = Color.WHITE,
                chipBg = Color.parseColor("#0043B0"),
                chipPressed = Color.parseColor("#00358C"),
                chipBorder = Color.parseColor("#1E6BE0"),
                chipText = Color.parseColor("#FFFFFF"),
                badgeBg = Color.parseColor("#00358C"),
                badgeText = Color.parseColor("#99D5FF"),
                popupBg = Color.parseColor("#FFFFFF"),
                popupBorder = Color.parseColor("#99C4FF"),
                popupText = Color.parseColor("#0B1F3A"),
                subText = Color.parseColor("#BFE0FF"),
                swipeTrail = Color.parseColor("#7DD3FC")
            )
            else -> KeyboardThemeColors(
                // Logo-matched Light theme: Ice-White + Deep Navy (#0B1F3A) + Electric Blue (#0066FF)
                background = Color.parseColor("#EDF3FA"),
                letterFace = Color.parseColor("#FFFFFF"),
                letterPressed = Color.parseColor("#DCE8F7"),
                letterShadow = Color.parseColor("#B6C7DC"),
                letterText = Color.parseColor("#0B1F3A"),
                numberText = Color.parseColor("#274770"),
                modifierFace = Color.parseColor("#D7E4F5"),
                modifierPressed = Color.parseColor("#BED2EC"),
                modifierShadow = Color.parseColor("#A7BDD9"),
                modifierText = Color.parseColor("#0F294A"),
                actionFace = Color.parseColor("#0066FF"),
                actionPressed = Color.parseColor("#0052CC"),
                actionShadow = Color.parseColor("#0040A3"),
                actionText = Color.WHITE,
                chipBg = Color.parseColor("#FFFFFF"),
                chipPressed = Color.parseColor("#DFECFC"),
                chipBorder = Color.parseColor("#CFE0F5"),
                chipText = Color.parseColor("#0B1F3A"),
                badgeBg = Color.parseColor("#DCEBFF"),
                badgeText = Color.parseColor("#005EEB"),
                popupBg = Color.parseColor("#FFFFFF"),
                popupBorder = Color.parseColor("#BDD4F2"),
                popupText = Color.parseColor("#0B1F3A"),
                subText = Color.parseColor("#4B668C"),
                swipeTrail = Color.parseColor("#007BFF")
            )
        }

        if (!translucentForWallpaper) return base
        return base.copy(
            background = Color.argb(120, Color.red(base.background), Color.green(base.background), Color.blue(base.background)),
            letterFace = Color.argb(215, Color.red(base.letterFace), Color.green(base.letterFace), Color.blue(base.letterFace)),
            modifierFace = Color.argb(205, Color.red(base.modifierFace), Color.green(base.modifierFace), Color.blue(base.modifierFace)),
            chipBg = Color.argb(215, Color.red(base.chipBg), Color.green(base.chipBg), Color.blue(base.chipBg))
        )
    }

    fun makeKeyDrawable(
        face: Int,
        shadow: Int,
        pressed: Int,
        radiusPx: Float,
        horizontalInsetPx: Int
    ): Drawable {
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

        val background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressedLayer)
            addState(intArrayOf(), normalLayer)
        }
        return InsetDrawable(background, horizontalInsetPx, 0, horizontalInsetPx, 0)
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
