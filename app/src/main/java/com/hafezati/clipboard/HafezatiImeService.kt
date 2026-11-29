package com.hafezati.clipboard

import android.inputmethodservice.InputMethodService
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.content.ClipboardManager
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Lightweight Arabic/English keyboard with direct access to saved snippets.
 * User must explicitly enable and select it in Android keyboard settings.
 */
class HafezatiImeService : InputMethodService() {

    private var isArabic = true
    private var isShifted = false
    private lateinit var keyboardRoot: LinearLayout
    private lateinit var snippetsRow: LinearLayout
    private lateinit var languageButton: Button
    private var captureAllowed = true
    private val clipboard by lazy {
        getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
    }
    private val clipboardListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (captureAllowed) {
            runCatching {
                if (clipboard.hasPrimaryClip()) {
                    val text = clipboard.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
                    if (!text.isNullOrBlank()) {
                        NotesDB(this).save(text)
                        Handler(Looper.getMainLooper()).post { refreshSnippets() }
                    }
                }
            }
        }
    }

    override fun onCreateInputView(): View {
        keyboardRoot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(5), dp(5), dp(5), dp(7))
            setBackgroundColor(Color.rgb(232, 235, 240))
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        languageButton = keyButton(if (isArabic) "عربي" else "EN") {
            isArabic = !isArabic
            renderKeys()
        }
        header.addView(languageButton, rowParams(0.8f))

        val brand = TextView(this).apply {
            text = "حافظتي"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.rgb(35, 48, 66))
            gravity = Gravity.CENTER
        }
        header.addView(brand, rowParams(2f))

        val hide = keyButton("⌄") { requestHideSelf(0) }
        header.addView(hide, rowParams(0.7f))
        keyboardRoot.addView(header)

        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        snippetsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        scroll.addView(snippetsRow)
        keyboardRoot.addView(scroll, LinearLayout.LayoutParams(-1, dp(48)))
        refreshSnippets()

        renderKeys()
        return keyboardRoot
    }

    override fun onStartInput(info: EditorInfo, restarting: Boolean) {
        super.onStartInput(info, restarting)
        captureAllowed = !isPasswordField(info.inputType)
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        clipboard.addPrimaryClipChangedListener(clipboardListener)
        if (::keyboardRoot.isInitialized) refreshSnippets()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        runCatching { clipboard.removePrimaryClipChangedListener(clipboardListener) }
        super.onFinishInputView(finishingInput)
    }

    private fun isPasswordField(inputType: Int): Boolean {
        val inputClass = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val textPassword = inputClass == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        )
        val numberPassword = inputClass == InputType.TYPE_CLASS_NUMBER &&
            variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        return textPassword || numberPassword
    }

    private fun renderKeys() {
        if (!::keyboardRoot.isInitialized) return
        while (keyboardRoot.childCount > 2) keyboardRoot.removeViewAt(2)

        val rows = if (isArabic) {
            listOf(
                listOf("ض","ص","ث","ق","ف","غ","ع","ه","خ","ح","ج"),
                listOf("ش","س","ي","ب","ل","ا","ت","ن","م","ك","ط"),
                listOf("ئ","ء","ؤ","ر","لا","ى","ة","و","ز","ظ","د")
            )
        } else {
            listOf(
                listOf("q","w","e","r","t","y","u","i","o","p"),
                listOf("a","s","d","f","g","h","j","k","l"),
                listOf("z","x","c","v","b","n","m")
            )
        }

        rows.forEachIndexed { index, letters ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            if (index == 2) {
                row.addView(keyButton("⇧") { isShifted = !isShifted; renderKeys() }, rowParams(1.15f))
            }
            letters.forEach { letter ->
                val shown = if (!isArabic && isShifted) letter.uppercase() else letter
                row.addView(keyButton(shown) { commit(shown) }, rowParams(1f))
            }
            if (index == 2) {
                row.addView(keyButton("⌫") { currentInputConnection?.deleteSurroundingText(1, 0) }, rowParams(1.15f))
            }
            keyboardRoot.addView(row, LinearLayout.LayoutParams(-1, dp(48)))
        }

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        bottom.addView(keyButton("?123") { commit(if (isArabic) "؟" else "?") }, rowParams(1f))
        bottom.addView(keyButton("،") { commit("،") }, rowParams(0.8f))
        bottom.addView(keyButton("English/عربي") {
            isArabic = !isArabic
            renderKeys()
        }, rowParams(1.4f))
        bottom.addView(keyButton("مسافة") { commit(" ") }, rowParams(2.5f))
        bottom.addView(keyButton(".") { commit(".") }, rowParams(0.8f))
        bottom.addView(keyButton("↵") { currentInputConnection?.sendKeyEvent(
            android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_ENTER)
        ) }, rowParams(1f))
        keyboardRoot.addView(bottom, LinearLayout.LayoutParams(-1, dp(48)))
        languageButton.text = if (isArabic) "عربي" else "EN"
    }

    private fun refreshSnippets() {
        if (!::snippetsRow.isInitialized) return
        snippetsRow.removeAllViews()
        val notes = runCatching { NotesDB(this).getNotes("").take(12) }.getOrDefault(emptyList())
        if (notes.isEmpty()) {
            val empty = TextView(this).apply {
                text = "النصوص المحفوظة ستظهر هنا"
                textSize = 12f
                setTextColor(Color.DKGRAY)
                gravity = Gravity.CENTER
                setPadding(dp(8), 0, dp(8), 0)
            }
            snippetsRow.addView(empty)
        } else {
            notes.forEach { note ->
                val preview = note.second.replace("\n", " ").take(24)
                snippetsRow.addView(keyButton(preview) { commit(note.second) })
            }
        }
    }

    private fun commit(value: String) {
        currentInputConnection?.commitText(value, 1)
        if (isShifted) {
            isShifted = false
            renderKeys()
        }
    }

    private fun keyButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 13f
            isAllCaps = false
            setTextColor(Color.rgb(30, 38, 48))
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(6).toFloat()
                setStroke(dp(1), Color.rgb(210, 215, 222))
            }
            setPadding(dp(2), 0, dp(2), 0)
            setOnClickListener { action() }
        }

    private fun rowParams(weight: Float) =
        LinearLayout.LayoutParams(0, dp(43), weight).apply {
            setMargins(dp(2), dp(2), dp(2), dp(2))
        }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
