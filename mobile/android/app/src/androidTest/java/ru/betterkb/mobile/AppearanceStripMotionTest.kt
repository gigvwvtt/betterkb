package ru.betterkb.mobile

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.button.MaterialButton
import com.google.android.material.slider.Slider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import ru.betterkb.mobile.settings.StripMotionSettings
import ru.betterkb.mobile.ui.KeyboardView

@RunWith(AndroidJUnit4::class)
class AppearanceStripMotionTest {
    private val instrumentation
        get() = InstrumentationRegistry.getInstrumentation()

    private fun collectViews(root: View, out: MutableList<View>) {
        out.add(root)
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) collectViews(root.getChildAt(i), out)
        }
    }

    private fun restorePrefs(prefs: SharedPreferences, saved: Map<String, *>) {
        val editor = prefs.edit().clear()
        for ((key, value) in saved) {
            when (value) {
                is Boolean -> editor.putBoolean(key, value)
                is String -> editor.putString(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Float -> editor.putFloat(key, value)
                is Set<*> -> {
                    @Suppress("UNCHECKED_CAST")
                    editor.putStringSet(key, value as Set<String>)
                }
            }
        }
        editor.commit()
    }

    @Test
    fun appearanceSlidersApplyLivePersistAndResetToDefaults() {
        val context = instrumentation.targetContext
        val prefs = context.getSharedPreferences(StripMotionSettings.PREFS, Context.MODE_PRIVATE)
        val saved = prefs.all.toMap()
        prefs.edit()
            .remove(StripMotionSettings.DURATION_KEY)
            .remove(StripMotionSettings.SLIDE_KEY)
            .remove(StripMotionSettings.EASE_KEY)
            .commit()
        val durationTitle = context.getString(R.string.variant_final_strip_duration_title)
        val slideTitle = context.getString(R.string.variant_final_strip_slide_title)
        val easeTitle = context.getString(R.string.variant_final_strip_ease_title)
        val intent = Intent(context, SettingsActivity::class.java)
            .putExtra(SettingsActivity.EXTRA_SCREEN, "APPEARANCE")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val scenario = ActivityScenario.launch<SettingsActivity>(intent)
        try {
            var sliders: Map<String, Slider>? = null
            var preview: KeyboardView? = null
            val deadline = SystemClock.uptimeMillis() + 10_000L
            while (SystemClock.uptimeMillis() < deadline) {
                instrumentation.waitForIdleSync()
                scenario.onActivity { activity ->
                    val views = ArrayList<View>()
                    val content: View = activity.findViewById<View>(android.R.id.content)
                    collectViews(content, views)
                    val found = HashMap<String, Slider>()
                    for (view in views) {
                        if (view is Slider) {
                            val description = view.contentDescription?.toString() ?: continue
                            if (description == durationTitle || description == slideTitle
                                || description == easeTitle) {
                                found[description] = view
                            }
                        }
                    }
                    val keyboard = views.filterIsInstance<KeyboardView>().firstOrNull()
                    if (found.size == 3 && keyboard != null) {
                        sliders = found
                        preview = keyboard
                    }
                }
                if (sliders != null) break
                SystemClock.sleep(100L)
            }
            val found = requireNotNull(sliders) {
                "advanced appearance sliders did not appear on APPEARANCE"
            }
            val keyboard = requireNotNull(preview) { "appearance preview keyboard missing" }
            val durationSlider = requireNotNull(found[durationTitle])
            val slideSlider = requireNotNull(found[slideTitle])
            val easeSlider = requireNotNull(found[easeTitle])
            assertEquals(200f, durationSlider.value, 0.01f)
            assertEquals(6f, slideSlider.value, 0.01f)
            assertEquals(65f, easeSlider.value, 0.01f)
            assertEquals(200, keyboard.stripAnimationDurationMs())
            assertEquals(6, keyboard.stripAnimationSlideDp())
            assertEquals(65, keyboard.stripAnimationEasePercent())

            scenario.onActivity {
                durationSlider.value = 310f
                slideSlider.value = 9f
                easeSlider.value = 40f
            }
            instrumentation.waitForIdleSync()
            assertEquals(310, prefs.getInt(StripMotionSettings.DURATION_KEY, -1))
            assertEquals(9, prefs.getInt(StripMotionSettings.SLIDE_KEY, -1))
            assertEquals(40, prefs.getInt(StripMotionSettings.EASE_KEY, -1))
            scenario.onActivity { activity ->
                assertEquals(310, keyboard.stripAnimationDurationMs())
                assertEquals(9, keyboard.stripAnimationSlideDp())
                assertEquals(40, keyboard.stripAnimationEasePercent())
                val views = ArrayList<View>()
                val content: View = activity.findViewById<View>(android.R.id.content)
                collectViews(content, views)
                val texts = views.filterIsInstance<TextView>().map { it.text.toString() }.toSet()
                assertTrue(context.getString(R.string.variant_final_strip_duration_value, 310)
                    in texts)
                assertTrue(context.getString(R.string.variant_final_strip_slide_value, 9)
                    in texts)
                assertTrue(context.getString(R.string.variant_final_strip_ease_value, 40)
                    in texts)
            }

            var resetButton: MaterialButton? = null
            scenario.onActivity { activity ->
                val views = ArrayList<View>()
                val content: View = activity.findViewById<View>(android.R.id.content)
                collectViews(content, views)
                val label = activity.getString(R.string.variant_final_strip_reset)
                resetButton = views.filterIsInstance<MaterialButton>()
                    .firstOrNull { it.text.toString() == label }
            }
            val reset = requireNotNull(resetButton) { "strip animation reset button missing" }
            scenario.onActivity { reset.performClick() }
            instrumentation.waitForIdleSync()
            assertEquals(StripMotionSettings.DEFAULT_DURATION_MS,
                prefs.getInt(StripMotionSettings.DURATION_KEY, -1))
            assertEquals(StripMotionSettings.DEFAULT_SLIDE_DP,
                prefs.getInt(StripMotionSettings.SLIDE_KEY, -1))
            assertEquals(StripMotionSettings.DEFAULT_EASE_PERCENT,
                prefs.getInt(StripMotionSettings.EASE_KEY, -1))
            scenario.onActivity {
                assertEquals(StripMotionSettings.DEFAULT_DURATION_MS,
                    keyboard.stripAnimationDurationMs())
                assertEquals(StripMotionSettings.DEFAULT_SLIDE_DP,
                    keyboard.stripAnimationSlideDp())
                assertEquals(StripMotionSettings.DEFAULT_EASE_PERCENT,
                    keyboard.stripAnimationEasePercent())
                assertEquals(200f, durationSlider.value, 0.01f)
                assertEquals(6f, slideSlider.value, 0.01f)
                assertEquals(65f, easeSlider.value, 0.01f)
            }
        } finally {
            scenario.close()
            restorePrefs(prefs, saved)
        }
    }
}
