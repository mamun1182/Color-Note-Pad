package com.example.colornotepad

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.Spannable
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.text.HtmlCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class NoteEditorActivity : AppCompatActivity() {

    private lateinit var editorRoot: LinearLayout
    private lateinit var etTitle: EditText
    private lateinit var etContent: EditText
    private lateinit var tvStatusInfo: TextView
    private lateinit var llPageColors: LinearLayout
    private lateinit var llTextColors: LinearLayout

    private var noteId: Long = -1L
    private var currentPageColor: Int = Color.parseColor("#FFF9C4")
    private var currentFontName: String = "Normal"
    private var currentAlarmMillis: Long = 0L

    private var activeTypingColor: Int? = null
    private var isRainbowMode: Boolean = false
    private var rainbowIndex: Int = 0

    private var isUpdatingText = false
    private var lastInsertStart = 0
    private var lastInsertCount = 0

    private val pagePalette = listOf(
        "#FFFFFF", // সাদা
        "#FFF9C4", // হালকা হলুদ
        "#FCE4EC", // গোলাপি
        "#E8F5E9", // মিন্ট সবুজ
        "#E3F2FD", // আকাশী নীল
        "#F3E5F5", // ল্যাভেন্ডার
        "#FFE0B2", // পিচ
        "#FFCDD2", // কোরাল
        "#263238"  // ডার্ক স্লেট
    )

    private val textPalette = listOf(
        "#111111", // কালো
        "#FFFFFF", // সাদা
        "#D32F2F", // লাল
        "#1976D2", // নীল
        "#388E3C", // সবুজ
        "#7B1FA2", // বেগুনি
        "#F57C00", // কমলা
        "#C2185B", // ম্যাজেন্টা
        "#00796B", // টিল
        "#FBC02D"  // হলুদ
    )

    private val rainbowColors = listOf(
        Color.parseColor("#E53935"),
        Color.parseColor("#8E24AA"),
        Color.parseColor("#1E88E5"),
        Color.parseColor("#00897B"),
        Color.parseColor("#43A047"),
        Color.parseColor("#FB8C00"),
        Color.parseColor("#D81B60")
    )

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pickDateAndTime()
        } else {
            Toast.makeText(this, "এলার্মের জন্য নোটিফিকেশন পারমিশন প্রয়োজন", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editor)

        editorRoot = findViewById(R.id.editorRoot)
        etTitle = findViewById(R.id.etTitle)
        etContent = findViewById(R.id.etContent)
        tvStatusInfo = findViewById(R.id.tvStatusInfo)
        llPageColors = findViewById(R.id.llPageColors)
        llTextColors = findViewById(R.id.llTextColors)

        val btnBack: Button = findViewById(R.id.btnBack)
        val btnFont: Button = findViewById(R.id.btnFont)
        val btnAlarm: Button = findViewById(R.id.btnAlarm)
        val btnSave: Button = findViewById(R.id.btnSave)

        noteId = intent.getLongExtra("NOTE_ID", -1L)
        if (noteId != -1L) {
            val existing = NoteStorage.getNoteById(this, noteId)
            if (existing != null) {
                etTitle.setText(existing.title)
                etContent.setText(
                    HtmlCompat.fromHtml(existing.htmlContent, HtmlCompat.FROM_HTML_MODE_COMPACT)
                )
                currentPageColor = existing.pageColor
                currentFontName = existing.fontName
                currentAlarmMillis = existing.alarmTimeMillis
            }
        } else {
            noteId = System.currentTimeMillis()
        }

        applyPageColor(currentPageColor)
        applyFont(currentFontName)
        setupColorPickers()
        setupTextWatcher()
        updateStatusBanner()

        btnBack.setOnClickListener { saveAndExit() }
        btnSave.setOnClickListener {
            saveCurrentNote(showToast = true)
            finish()
        }
        btnFont.setOnClickListener { showFontPickerDialog() }
        btnAlarm.setOnClickListener { handleAlarmClick() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                saveAndExit()
            }
        })
    }

    private fun setupColorPickers() {
        val density = resources.displayMetrics.density
        val size = (34 * density).toInt()
        val margin = (6 * density).toInt()

        for (hex in pagePalette) {
            val color = Color.parseColor(hex)
            val swatch = createCircleSwatch(color, size, margin)
            swatch.setOnClickListener {
                currentPageColor = color
                applyPageColor(color)
            }
            llPageColors.addView(swatch)
        }

        // Rainbow Multi-Color Button
        val btnMulti = Button(this).apply {
            text = "🌈 Multi"
            textSize = 12f
            setPadding(16, 0, 16, 0)
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#6200EE"))
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                (34 * density).toInt()
            )
            params.setMargins(margin, 0, margin, 0)
            layoutParams = params
            setOnClickListener { onMultiColorClicked() }
        }
        llTextColors.addView(btnMulti)

        for (hex in textPalette) {
            val color = Color.parseColor(hex)
            val swatch = createCircleSwatch(color, size, margin)
            swatch.setOnClickListener { onTextColorClicked(color) }
            llTextColors.addView(swatch)
        }
    }

    private fun createCircleSwatch(color: Int, size: Int, margin: Int): View {
        return View(this).apply {
            val params = LinearLayout.LayoutParams(size, size)
            params.setMargins(margin, 0, margin, 0)
            layoutParams = params
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                setStroke(3, Color.parseColor("#55000000"))
            }
        }
    }

    private fun onTextColorClicked(color: Int) {
        val start = etContent.selectionStart
        val end = etContent.selectionEnd
        if (start >= 0 && end > start) {
            val spannable = etContent.text as Spannable
            val oldSpans = spannable.getSpans(start, end, ForegroundColorSpan::class.java)
            for (span in oldSpans) {
                spannable.removeSpan(span)
            }
            spannable.setSpan(
                ForegroundColorSpan(color),
                start,
                end,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            Toast.makeText(this, "সিলেক্ট করা লেখার রঙ পরিবর্তন হয়েছে", Toast.LENGTH_SHORT).show()
        } else {
            isRainbowMode = false
            activeTypingColor = color
            updateStatusBanner()
            Toast.makeText(this, "এখন থেকে নতুন লেখা এই রঙে টাইপ হবে", Toast.LENGTH_SHORT).show()
        }
    }

    private fun onMultiColorClicked() {
        val start = etContent.selectionStart
        val end = etContent.selectionEnd
        if (start >= 0 && end > start) {
            // Apply different color to each word in selection (keeps Bengali letters intact)
            val spannable = etContent.text as Spannable
            val selectedText = spannable.subSequence(start, end).toString()
            var wordStart = -1
            var colorIdx = 0

            for (i in selectedText.indices) {
                val ch = selectedText[i]
                if (!ch.isWhitespace()) {
                    if (wordStart == -1) wordStart = i
                } else {
                    if (wordStart != -1) {
                        applyWordColor(spannable, start + wordStart, start + i, colorIdx++)
                        wordStart = -1
                    }
                }
            }
            if (wordStart != -1) {
                applyWordColor(spannable, start + wordStart, end, colorIdx)
            }
            Toast.makeText(this, "🌈 সিলেক্ট করা লেখায় মাল্টি-কালার দেওয়া হয়েছে", Toast.LENGTH_SHORT).show()
        } else {
            isRainbowMode = !isRainbowMode
            if (isRainbowMode) activeTypingColor = null
            updateStatusBanner()
            val msg = if (isRainbowMode) {
                "🌈 মাল্টি-কালার টাইপিং চালু হয়েছে!"
            } else {
                "মাল্টি-কালার মোড বন্ধ করা হয়েছে"
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun applyWordColor(spannable: Spannable, start: Int, end: Int, colorIdx: Int) {
        val oldSpans = spannable.getSpans(start, end, ForegroundColorSpan::class.java)
        for (span in oldSpans) spannable.removeSpan(span)
        val color = rainbowColors[colorIdx % rainbowColors.size]
        spannable.setSpan(
            ForegroundColorSpan(color),
            start,
            end,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }

    private fun setupTextWatcher() {
        etContent.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!isUpdatingText && count > 0) {
                    lastInsertStart = start
                    lastInsertCount = count
                } else if (!isUpdatingText) {
                    lastInsertCount = 0
                }
            }

            override fun afterTextChanged(s: Editable?) {
                if (isUpdatingText || s == null || lastInsertCount <= 0) return

                isUpdatingText = true
                try {
                    val end = (lastInsertStart + lastInsertCount).coerceAtMost(s.length)
                    if (isRainbowMode) {
                        var wordStart = lastInsertStart
                        while (wordStart > 0 && !s[wordStart - 1].isWhitespace()) {
                            wordStart--
                        }
                        var idx = lastInsertStart
                        while (idx < end) {
                            if (s[idx].isWhitespace()) {
                                rainbowIndex++
                                wordStart = idx + 1
                            } else {
                                var wordEnd = idx + 1
                                while (wordEnd < s.length && !s[wordEnd].isWhitespace()) {
                                    wordEnd++
                                }
                                applyWordColor(s, wordStart, wordEnd, rainbowIndex)
                            }
                            idx++
                        }
                    } else if (activeTypingColor != null) {
                        s.setSpan(
                            ForegroundColorSpan(activeTypingColor!!),
                            lastInsertStart,
                            end,
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                    }
                } finally {
                    lastInsertCount = 0
                    isUpdatingText = false
                }
            }
        })
    }

    private fun applyPageColor(color: Int) {
        editorRoot.setBackgroundColor(color)
        val darkness = 1 - (0.299 * Color.red(color) +
                0.587 * Color.green(color) +
                0.114 * Color.blue(color)) / 255
        val textColor = if (darkness >= 0.5) Color.WHITE else Color.parseColor("#111111")
        val hintColor = if (darkness >= 0.5) Color.parseColor("#BBBBBB") else Color.parseColor("#777777")

        etTitle.setTextColor(textColor)
        etTitle.setHintTextColor(hintColor)
        etContent.setTextColor(textColor)
        etContent.setHintTextColor(hintColor)
    }

    private fun applyFont(fontName: String) {
        val tf = FontHelper.getTypeface(fontName)
        etTitle.typeface = tf
        etContent.typeface = tf
        updateStatusBanner()
    }

    private fun showFontPickerDialog() {
        val fonts = FontHelper.fontNames.toTypedArray()
        val checkedIndex = fonts.indexOf(currentFontName).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("ফন্ট নির্বাচন করুন")
            .setSingleChoiceItems(fonts, checkedIndex) { dialog, which ->
                currentFontName = fonts[which]
                applyFont(currentFontName)
                dialog.dismiss()
            }
            .setNegativeButton("বাতিল", null)
            .show()
    }

    private fun handleAlarmClick() {
        if (currentAlarmMillis > System.currentTimeMillis()) {
            AlertDialog.Builder(this)
                .setTitle("এলার্ম অপশন")
                .setMessage("এই নোটে আগে থেকেই এলার্ম সেট করা আছে।")
                .setPositiveButton("নতুন সময় সেট করুন") { _, _ -> checkPermissionAndPickDate() }
                .setNegativeButton("এলার্ম বন্ধ করুন") { _, _ ->
                    currentAlarmMillis = 0L
                    AlarmHelper.cancelAlarm(this, noteId)
                    updateStatusBanner()
                    Toast.makeText(this, "এলার্ম বাতিল করা হয়েছে", Toast.LENGTH_SHORT).show()
                }
                .setNeutralButton("ঠিক আছে", null)
                .show()
        } else {
            checkPermissionAndPickDate()
        }
    }

    private fun checkPermissionAndPickDate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        pickDateAndTime()
    }

    private fun pickDateAndTime() {
        val cal = Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                TimePickerDialog(
                    this,
                    { _, hourOfDay, minute ->
                        val selectedCal = Calendar.getInstance().apply {
                            set(year, month, dayOfMonth, hourOfDay, minute, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        if (selectedCal.timeInMillis <= System.currentTimeMillis()) {
                            Toast.makeText(this, "অনুগ্রহ করে ভবিষ্যতের সময় নির্বাচন করুন", Toast.LENGTH_SHORT).show()
                        } else {
                            currentAlarmMillis = selectedCal.timeInMillis
                            updateStatusBanner()
                            Toast.makeText(this, "এলার্ম সময় নির্বাচিত হয়েছে! সেভ করুন।", Toast.LENGTH_SHORT).show()
                        }
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    false
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).apply {
            datePicker.minDate = System.currentTimeMillis() - 1000
        }.show()
    }

    private fun updateStatusBanner() {
        val colorModeText = when {
            isRainbowMode -> "🌈 মাল্টি-কালার মোড চালু"
            activeTypingColor != null -> "🎨 কাস্টম কালার চালু"
            else -> "সাধারণ কালার"
        }
        val alarmText = if (currentAlarmMillis > System.currentTimeMillis()) {
            val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
            " | ⏰ ${fmt.format(Date(currentAlarmMillis))}"
        } else {
            ""
        }
        tvStatusInfo.text = "$colorModeText | ফন্ট: $currentFontName$alarmText"
    }

    private fun saveCurrentNote(showToast: Boolean) {
        val title = etTitle.text.toString().trim()
        val bodyHtml = HtmlCompat.toHtml(
            etContent.text,
            HtmlCompat.TO_HTML_PARAGRAPH_LINES_CONSECUTIVE
        )
        val plainBody = etContent.text.toString().trim()

        if (title.isEmpty() && plainBody.isEmpty()) {
            return
        }

        val note = Note(
            id = noteId,
            title = title,
            htmlContent = bodyHtml,
            pageColor = currentPageColor,
            fontName = currentFontName,
            alarmTimeMillis = currentAlarmMillis,
            updatedAt = System.currentTimeMillis()
        )
        NoteStorage.saveNote(this, note)

        if (currentAlarmMillis > System.currentTimeMillis()) {
            AlarmHelper.scheduleAlarm(
                this,
                noteId,
                title.ifBlank { "নোট রিমাইন্ডার" },
                currentAlarmMillis
            )
        } else {
            AlarmHelper.cancelAlarm(this, noteId)
        }

        if (showToast) {
            Toast.makeText(this, "নোট সেভ করা হয়েছে!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveAndExit() {
        saveCurrentNote(showToast = false)
        finish()
    }
}
