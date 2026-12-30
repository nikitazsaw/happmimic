package app.rawline.mobile.happmimic

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.TextView
import androidx.core.view.WindowCompat

data class HappPalette(
    val key: String,
    val label: String,
    val bg: Int,
    val card: Int,
    val cardAlt: Int,
    val text: Int,
    val muted: Int,
    val accent: Int,
    val onAccent: Int,
    val border: Int,
    val danger: Int,
    val warning: Int,
    val success: Int,
    val light: Boolean,
)

object HappTheme {
    const val PREFS = "happmimic_prefs"
    const val KEY_THEME = "theme"
    const val KEY_COMPACT = "compact"
    const val KEY_PROTOCOL = "selected_protocol"

    private fun c(hex: String) = Color.parseColor(hex)

    val midnight = HappPalette(
        "midnight", "Midnight Green",
        c("#06110B"), c("#0E1D15"), c("#14271C"), c("#EAF5EC"), c("#8FA99A"),
        c("#B7F34A"), c("#0B160F"), c("#24402F"), c("#FF5C5C"), c("#FFB020"), c("#45D483"), false,
    )
    val amoled = HappPalette(
        "amoled", "AMOLED Black",
        c("#000000"), c("#0B0B0B"), c("#151515"), c("#F5F5F5"), c("#9A9A9A"),
        c("#B7F34A"), c("#000000"), c("#2A2A2A"), c("#FF5C5C"), c("#FFB020"), c("#45D483"), false,
    )
    val dark = HappPalette(
        "dark", "Dark",
        c("#101214"), c("#1A1D21"), c("#24282E"), c("#F1F3F5"), c("#9AA3AD"),
        c("#7FB8FF"), c("#08101A"), c("#2C323A"), c("#FF5C5C"), c("#FFB020"), c("#45D483"), false,
    )
    val light = HappPalette(
        "light", "Light",
        c("#F4F7F3"), c("#FFFFFF"), c("#E7EFE8"), c("#102016"), c("#5E6F63"),
        c("#3F7D18"), c("#FFFFFF"), c("#C9D7CC"), c("#C62828"), c("#B26A00"), c("#1B7F4B"), true,
    )

    val choices = listOf(
        midnight,
        amoled,
        dark,
        light,
    )

    fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun themeKey(context: Context): String = prefs(context).getString(KEY_THEME, "midnight") ?: "midnight"

    fun palette(context: Context): HappPalette {
        return when (themeKey(context)) {
            "amoled" -> amoled
            "dark" -> dark
            "light" -> light
            "system" -> if ((context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES) dark else light
            else -> midnight
        }
    }

    fun setTheme(context: Context, key: String) {
        prefs(context).edit().putString(KEY_THEME, key).apply()
    }

    fun compact(context: Context): Boolean = prefs(context).getBoolean(KEY_COMPACT, false)

    fun setCompact(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_COMPACT, value).apply()
    }

    fun selectedProtocol(context: Context): String =
        prefs(context).getString(KEY_PROTOCOL, "wdtt") ?: "wdtt"

    fun setSelectedProtocol(context: Context, id: String) {
        prefs(context).edit().putString(KEY_PROTOCOL, id).apply()
    }

    fun dp(context: Context, value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    fun applyWindow(activity: Activity, p: HappPalette) {
        activity.window.statusBarColor = p.bg
        activity.window.navigationBarColor = p.card
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        controller.isAppearanceLightStatusBars = p.light
        controller.isAppearanceLightNavigationBars = p.light
    }

    fun rounded(context: Context, color: Int, radiusDp: Int, strokeColor: Int? = null, strokeDp: Int = 1): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color)
            cornerRadius = dp(context, radiusDp).toFloat()
            if (strokeColor != null) setStroke(dp(context, strokeDp), strokeColor)
        }
    }

    fun text(context: Context, value: String, sp: Float, color: Int, bold: Boolean = false): TextView {
        return TextView(context).apply {
            text = value
            textSize = sp
            setTextColor(color)
            typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
            setLineSpacing(0f, 1.12f)
        }
    }

    fun view(context: Context, color: Int): View = View(context).apply { setBackgroundColor(color) }
}
