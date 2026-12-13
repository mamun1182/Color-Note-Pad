package com.example.colornotepad

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.text.HtmlCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var rvNotes: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var adapter: NotesAdapter
    private var notesList = mutableListOf<Note>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        rvNotes = findViewById(R.id.rvNotes)
        tvEmpty = findViewById(R.id.tvEmpty)
        val fabAdd: FloatingActionButton = findViewById(R.id.fabAdd)

        rvNotes.layoutManager = GridLayoutManager(this, 2)
        adapter = NotesAdapter(
            notes = notesList,
            onClick = { note ->
                val intent = Intent(this, NoteEditorActivity::class.java)
                intent.putExtra("NOTE_ID", note.id)
                startActivity(intent)
            },
            onLongClick = { note ->
                AlertDialog.Builder(this)
                    .setTitle("নোট ডিলিট করবেন?")
                    .setMessage("‘${note.title.ifBlank { "শিরোনামহীন নোট" }}’ স্থায়ীভাবে মুছে ফেলা হবে।")
                    .setPositiveButton("ডিলিট") { _, _ ->
                        AlarmHelper.cancelAlarm(this, note.id)
                        NoteStorage.deleteNote(this, note.id)
                        loadNotes()
                    }
                    .setNegativeButton("বাতিল", null)
                    .show()
            }
        )
        rvNotes.adapter = adapter

        fabAdd.setOnClickListener {
            startActivity(Intent(this, NoteEditorActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        loadNotes()
    }

    private fun loadNotes() {
        notesList = NoteStorage.getAllNotes(this)
        adapter.updateData(notesList)
        tvEmpty.visibility = if (notesList.isEmpty()) View.VISIBLE else View.GONE
    }

    class NotesAdapter(
        private var notes: List<Note>,
        private val onClick: (Note) -> Unit,
        private val onLongClick: (Note) -> Unit
    ) : RecyclerView.Adapter<NotesAdapter.NoteViewHolder>() {

        private val dateFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())

        fun updateData(newNotes: List<Note>) {
            notes = newNotes
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NoteViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_note, parent, false)
            return NoteViewHolder(view)
        }

        override fun onBindViewHolder(holder: NoteViewHolder, position: Int) {
            val note = notes[position]
            holder.card.setCardBackgroundColor(note.pageColor)

            val isDarkPage = isColorDark(note.pageColor)
            val fallbackTextColor = if (isDarkPage) Color.WHITE else Color.parseColor("#111111")

            val typeface = FontHelper.getTypeface(note.fontName)
            holder.tvTitle.typeface = typeface
            holder.tvPreview.typeface = typeface

            holder.tvTitle.text = note.title.ifBlank { "শিরোনামহীন" }
            holder.tvTitle.setTextColor(fallbackTextColor)

            holder.tvPreview.setTextColor(fallbackTextColor)
            holder.tvPreview.text = HtmlCompat.fromHtml(
                note.htmlContent,
                HtmlCompat.FROM_HTML_MODE_COMPACT
            ).trim()

            if (note.alarmTimeMillis > System.currentTimeMillis()) {
                holder.tvAlarm.visibility = View.VISIBLE
                holder.tvAlarm.text = "⏰ ${dateFormat.format(Date(note.alarmTimeMillis))}"
                holder.tvAlarm.setTextColor(fallbackTextColor)
            } else {
                holder.tvAlarm.visibility = View.GONE
            }

            holder.itemView.setOnClickListener { onClick(note) }
            holder.itemView.setOnLongClickListener {
                onLongClick(note)
                true
            }
        }

        override fun getItemCount(): Int = notes.size

        private fun isColorDark(color: Int): Boolean {
            val darkness = 1 - (0.299 * Color.red(color) +
                    0.587 * Color.green(color) +
                    0.114 * Color.blue(color)) / 255
            return darkness >= 0.5
        }

        class NoteViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val card: MaterialCardView = view.findViewById(R.id.cardNote)
            val tvTitle: TextView = view.findViewById(R.id.tvNoteTitle)
            val tvPreview: TextView = view.findViewById(R.id.tvNotePreview)
            val tvAlarm: TextView = view.findViewById(R.id.tvNoteAlarm)
        }
    }
}
