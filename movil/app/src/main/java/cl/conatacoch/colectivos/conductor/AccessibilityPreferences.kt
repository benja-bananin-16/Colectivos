package cl.conatacoch.colectivos.conductor

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import cl.conatacoch.colectivos.R

enum class TextScale(val preferenceValue: String, val multiplier: Float, val label: String) {
    NORMAL("normal", 1.0f, "Normal"),
    LARGE("large", 1.25f, "Grande"),
    EXTRA_LARGE("extra_large", 1.5f, "Muy grande");

    companion object {
        fun fromPreference(value: String?): TextScale =
            entries.firstOrNull { it.preferenceValue == value } ?: NORMAL
    }
}

class AccessibilityPreferences(context: Context) {
    private val preferences = context.getSharedPreferences(
        "colectivos_accessibility",
        Context.MODE_PRIVATE
    )

    fun getTextScale(): TextScale =
        TextScale.fromPreference(preferences.getString(KEY_TEXT_SCALE, TextScale.NORMAL.preferenceValue))

    fun setTextScale(scale: TextScale) {
        preferences.edit().putString(KEY_TEXT_SCALE, scale.preferenceValue).apply()
    }

    companion object {
        private const val KEY_TEXT_SCALE = "text_scale"

        fun applyTo(activity: Activity) {
            val scale = AccessibilityPreferences(activity).getTextScale().multiplier
            val rootView = activity.findViewById<View>(android.R.id.content)
            if (rootView != null) {
                applyToView(rootView, scale)
            }
        }

        private fun applyToView(view: View, scale: Float) {
            if (view is TextView) {
                val baseSize = view.getTag(R.id.accessibility_base_text_size) as? Float
                    ?: view.textSize.also {
                        view.setTag(R.id.accessibility_base_text_size, it)
                    }
                view.setTextSize(TypedValue.COMPLEX_UNIT_PX, baseSize * scale)
            }
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) {
                    applyToView(view.getChildAt(index), scale)
                }
            }
        }

        fun showAccessibilityDialog(activity: Activity, onApplied: (() -> Unit)? = null) {
            val preferences = AccessibilityPreferences(activity)
            val scales = TextScale.entries
            val options = scales.map { scale ->
                when (scale) {
                    TextScale.NORMAL -> "Texto Normal (100%)"
                    TextScale.LARGE -> "Texto Grande (125%) · Lectura cómoda"
                    TextScale.EXTRA_LARGE -> "Texto Muy Grande (150%) · Adultos Mayores"
                }
            }.toTypedArray()

            val currentScale = preferences.getTextScale()
            val currentIndex = scales.indexOf(currentScale).let { if (it >= 0) it else 0 }

            AlertDialog.Builder(activity)
                .setTitle("♿ Accesibilidad: Tamaño de Letra")
                .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                    val selected = scales[which]
                    preferences.setTextScale(selected)
                    applyTo(activity)
                    dialog.dismiss()
                    onApplied?.invoke()
                    Toast.makeText(activity, "Tamaño de letra: ${selected.label}", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Cerrar", null)
                .show()
        }
    }
}
