
package com.hafezati.clipboard

import android.app.Activity
import android.os.Bundle
import android.content.*
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import android.text.Editable
import android.text.TextWatcher

class MainActivity : Activity() {

    private lateinit var db: NotesDB
    private lateinit var list: LinearLayout
    private lateinit var search: EditText
    private lateinit var clipboard: android.content.ClipboardManager

    private val listener =
        android.content.ClipboardManager.OnPrimaryClipChangedListener {
            saveClipboard()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        db = NotesDB(this)
        clipboard = getSystemService(CLIPBOARD_SERVICE)
                as android.content.ClipboardManager

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 18)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(0xFFF5F5F5.toInt())
        }

        val title = TextView(this).apply {
            text = "حافظتي"
            textSize = 27f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(8, 12, 8, 18)
        }
        root.addView(title)

        search = EditText(this).apply {
            hint = "ابحث في النصوص المحفوظة"
            singleLine = true
            textSize = 16f
        }
        root.addView(search)

        val manual = EditText(this).apply {
            hint = "اكتب نصاً لحفظه..."
            minLines = 2
            textSize = 16f
        }
        root.addView(manual)

        val saveButton = Button(this).apply {
            text = "حفظ النص"
            setOnClickListener {
                db.save(manual.text.toString())
                manual.text.clear()
                refresh()
            }
        }
        root.addView(saveButton)

        val copyButton = Button(this).apply {
            text = "حفظ النص الموجود في الحافظة"
            setOnClickListener {
                saveClipboard()
                refresh()
            }
        }
        root.addView(copyButton)

        val scroll = ScrollView(this)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(list)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                -1, 0, 1f
            )
        )

        setContentView(root)

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) {}

            override fun onTextChanged(
                s: CharSequence?, start: Int, before: Int, count: Int
            ) {
                refresh()
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        refresh()
    }

    override fun onResume() {
        super.onResume()
        clipboard.addPrimaryClipChangedListener(listener)
    }

    override fun onPause() {
        clipboard.removePrimaryClipChangedListener(listener)
        super.onPause()
    }

    private fun saveClipboard() {
        try {
            if (clipboard.hasPrimaryClip()) {
                val clip = clipboard.primaryClip
                val text = clip?.getItemAt(0)?.coerceToText(this)
                if (!text.isNullOrBlank()) {
                    db.save(text.toString())
                    runOnUiThread { refresh() }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun refresh() {
        list.removeAllViews()

        val notes = db.getNotes(search.text.toString())

        for (note in notes) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(12, 12, 12, 12)
                setBackgroundColor(0xFFFFFFFF.toInt())
            }

            val content = TextView(this).apply {
                text = note.second
                textSize = 16f
                setTextIsSelectable(true)
                setPadding(6, 8, 6, 8)
            }
            row.addView(content)

            val actions = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }

            val copy = Button(this).apply {
                text = "نسخ"
                setOnClickListener {
                    clipboard.setPrimaryClip(
                        ClipData.newPlainText("حافظتي", note.second)
                    )
                    Toast.makeText(
                        this@MainActivity,
                        "تم النسخ",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            val pin = Button(this).apply {
                text = if (note.third == 1) "إلغاء التثبيت" else "تثبيت"
                setOnClickListener {
                    db.togglePin(note.first, note.third)
                    refresh()
                }
            }

            val delete = Button(this).apply {
                text = "حذف"
                setOnClickListener {
                    db.delete(note.first)
                    refresh()
                }
            }

            actions.addView(copy)
            actions.addView(pin)
            actions.addView(delete)
            row.addView(actions)

            list.addView(row)

            val divider = View(this).apply {
                setBackgroundColor(0xFFDDDDDD.toInt())
            }
            list.addView(
                divider,
                LinearLayout.LayoutParams(-1, 2)
            )
        }
    }
}

class NotesDB(context: Context) :
    SQLiteOpenHelper(context, "Hafezati.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                content TEXT UNIQUE,
                created INTEGER,
                pinned INTEGER DEFAULT 0
            )
        """.trimIndent())
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {}

    fun save(text: String) {
        if (text.isBlank()) return

        val values = ContentValues().apply {
            put("content", text)
            put("created", System.currentTimeMillis())
        }

        writableDatabase.insertWithOnConflict(
            "notes", null, values,
            SQLiteDatabase.CONFLICT_IGNORE
        )

        val update = ContentValues().apply {
            put("created", System.currentTimeMillis())
        }

        writableDatabase.update(
            "notes", update, "content=?",
            arrayOf(text)
        )
    }

    fun getNotes(query: String): List<Triple<Long, String, Int>> {
        val result = mutableListOf<Triple<Long, String, Int>>()

        val cursor = readableDatabase.rawQuery(
            """
            SELECT id, content, pinned FROM notes
            WHERE content LIKE ?
            ORDER BY pinned DESC, created DESC
            """.trimIndent(),
            arrayOf("%$query%")
        )

        cursor.use {
            while (it.moveToNext()) {
                result.add(
                    Triple(
                        it.getLong(0),
                        it.getString(1),
                        it.getInt(2)
                    )
                )
            }
        }
        return result
    }

    fun togglePin(id: Long, current: Int) {
        val values = ContentValues().apply {
            put("pinned", if (current == 1) 0 else 1)
        }
        writableDatabase.update(
            "notes", values, "id=?",
            arrayOf(id.toString())
        )
    }

    fun delete(id: Long) {
        writableDatabase.delete(
            "notes", "id=?", arrayOf(id.toString())
        )
    }
}
