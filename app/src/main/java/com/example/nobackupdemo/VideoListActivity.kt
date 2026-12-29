package com.example.nobackupdemo

import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.util.Locale

class VideoListActivity : AppCompatActivity() {

    private lateinit var videoList: ListView
    private lateinit var emptyText: TextView
    private lateinit var deleteVideoButton: Button

    private var videos: List<File> = emptyList()

    private val videoExtensions = setOf(
        "mp4", "m4v", "mkv", "webm", "avi", "mov",
        "3gp", "3g2", "ts", "m2ts", "mts", "flv", "wmv"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_video_list)

        videoList = findViewById(R.id.videoList)
        emptyText = findViewById(R.id.emptyText)
        deleteVideoButton = findViewById(R.id.deleteVideoButton)

        deleteVideoButton.setOnClickListener {
            showDeletePicker()
        }

        loadVideos()
    }

    override fun onResume() {
        super.onResume()
        loadVideos()
    }

    private fun loadVideos() {
        videos = noBackupFilesDir
            .listFiles()
            ?.filter { it.isFile && it.extension.lowercase(Locale.ROOT) in videoExtensions }
            ?.sortedBy { it.name.lowercase(Locale.ROOT) }
            ?: emptyList()

        if (videos.isEmpty()) {
            videoList.visibility = ListView.GONE
            emptyText.visibility = TextView.VISIBLE
            deleteVideoButton.isEnabled = false
            return
        }

        videoList.visibility = ListView.VISIBLE
        emptyText.visibility = TextView.GONE
        deleteVideoButton.isEnabled = true

        val names = videos.map { "${it.name}\n${formatSize(it.length())}" }

        videoList.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            names
        )

        videoList.setOnItemClickListener { _, _, position, _ ->
            openPlayer(videos[position])
        }
    }

    private fun openPlayer(file: File) {
        if (!file.exists() || !file.canRead()) {
            Toast.makeText(this, "Cannot read ${file.name}", Toast.LENGTH_SHORT).show()
            return
        }

        val intent = Intent(this, PlayerActivity::class.java).apply {
            putExtra(PlayerActivity.EXTRA_VIDEO_PATH, file.absolutePath)
        }
        startActivity(intent)
    }

    private fun showDeletePicker() {
        if (videos.isEmpty()) {
            Toast.makeText(this, "No videos to delete", Toast.LENGTH_SHORT).show()
            return
        }

        val names = videos.map { it.name }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Select a video to delete")
            .setItems(names) { _, which ->
                confirmDelete(videos[which])
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmDelete(file: File) {
        AlertDialog.Builder(this)
            .setTitle("Delete video?")
            .setMessage("${file.name}\n\nThis cannot be undone.")
            .setPositiveButton("Delete") { _, _ ->
                deleteVideo(file)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteVideo(file: File) {
        val deleted = runCatching { file.delete() }.getOrDefault(false)

        if (deleted) {
            Toast.makeText(this, "Deleted ${file.name}", Toast.LENGTH_SHORT).show()
            loadVideos()
        } else {
            Toast.makeText(
                this,
                "Could not delete ${file.name}. It may be in use.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }
}
