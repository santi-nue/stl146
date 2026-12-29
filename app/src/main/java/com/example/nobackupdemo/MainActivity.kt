package com.example.nobackupdemo

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.result.contract.ActivityResultContracts



class MainActivity : android.app.Activity() {

    private lateinit var sourcePathInput: EditText
    private lateinit var statusText: TextView
    private lateinit var fileListText: TextView

    private val ioExecutor = Executors.newSingleThreadExecutor()


private val pickFileLauncher = registerForActivityResult(
    ActivityResultContracts.OpenDocument()
) { uri ->
    if (uri != null) {
        copyUriToNoBackupDir(uri)
    } else {
        statusText.text = "No file selected."
    }
}


    
    private val readStorageRequestCode = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        sourcePathInput = findViewById(R.id.sourcePathInput)
        statusText = findViewById(R.id.statusText)
        fileListText = findViewById(R.id.fileListText)

        findViewById<Button>(R.id.copyButton).setOnClickListener {
            requestPermissionIfNeededThenCopy()
        }

        findViewById<Button>(R.id.listButton).setOnClickListener {
            refreshFileList()
        }

findViewById<Button>(R.id.playVideoButton).setOnClickListener {
    startActivity(Intent(this, VideoListActivity::class.java))
}   

findViewById<Button>(R.id.selectFileButton).setOnClickListener {
    pickFileLauncher.launch(arrayOf("video/*"))
}

        // Show existing files on launch
        refreshFileList()
    }

    private fun requestPermissionIfNeededThenCopy() {
        val needsPermission =
            Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ) != PackageManager.PERMISSION_GRANTED

        if (needsPermission) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE),
                readStorageRequestCode
            )
        } else {
            copyFileToNoBackupDir()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == readStorageRequestCode) {
            if (grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            ) {
                copyFileToNoBackupDir()
            } else {
                statusText.text = "Permission denied. Cannot read that path."
            }
        }
    }

    private fun copyFileToNoBackupDir() {
        val rawPath = sourcePathInput.text.toString().trim()

        if (rawPath.isEmpty()) {
            statusText.text = "Enter a source file path first."
            return
        }

        statusText.text = "Copying…"

        ioExecutor.execute {
            try {
                val source = File(rawPath)

                if (!source.exists()) {
                    throw IOException("Source does not exist: $rawPath")
                }
                if (!source.isFile) {
                    throw IOException("Source is not a file: $rawPath")
                }
                if (!source.canRead()) {
                    throw IOException("No read permission for: $rawPath")
                }

                val destination = File(noBackupFilesDir, source.name)

                // Prevent copying a file onto itself (would truncate it)
                if (source.canonicalPath == destination.canonicalPath) {
                    throw IOException("Source and destination are the same file.")
                }

                destination.parentFile?.mkdirs()

                source.inputStream().use { input ->
                    destination.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                val bytes = destination.length()

                runOnUiThread {
                    statusText.text =
                        "Saved ${destination.name} ($bytes bytes)\n${destination.absolutePath}"
                    refreshFileList()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    statusText.text = "Copy failed: ${e.message}"
                }
            }
        }
    }

    private fun refreshFileList() {
        ioExecutor.execute {
            val files = noBackupFilesDir
                .listFiles()
                ?.filter { it.isFile }
                ?.sortedBy { it.name.lowercase() }
                ?: emptyList()

            val listing = if (files.isEmpty()) {
                "(no files in noBackupFilesDir)"
            } else {
                buildString {
                    appendLine("Directory: ${noBackupFilesDir.absolutePath}")
                    appendLine("Files: ${files.size}")
                    appendLine()
                    files.forEach { file ->
                        appendLine("${file.name}  —  ${file.length()} bytes")
                    }
                }
            }

            runOnUiThread {
                fileListText.text = listing
            }
        }
    }

    override fun onDestroy() {
        ioExecutor.shutdown()
        super.onDestroy()
    }






private fun copyUriToNoBackupDir(uri: Uri) {
    statusText.text = "Copying selected file…"

    ioExecutor.execute {
        try {
            val displayName = queryDisplayName(uri)
                ?: "selected_file_${System.currentTimeMillis()}"

            val safeName = sanitizeFileName(displayName)
            val destination = uniqueDestination(safeName)

            contentResolver.openInputStream(uri)?.use { input ->
                destination.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: throw IOException("Could not open the selected file")

            val bytes = destination.length()

            runOnUiThread {
                statusText.text =
                    "Saved ${destination.name} ($bytes bytes)\n${destination.absolutePath}"
                refreshFileList()
            }
        } catch (e: Exception) {
            runOnUiThread {
                statusText.text = "Copy failed: ${e.message}"
            }
        }
    }
}

private fun queryDisplayName(uri: Uri): String? {
    val projection = arrayOf(OpenableColumns.DISPLAY_NAME)

    return contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) cursor.getString(index) else null
        } else {
            null
        }
    }
}

private fun sanitizeFileName(name: String): String {
    val cleaned = name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim()
    return cleaned.ifBlank { "selected_file" }
}

private fun uniqueDestination(fileName: String): File {
    val base = fileName.substringBeforeLast('.', fileName)
    val extension = fileName.substringAfterLast('.', "")

    var candidate = File(noBackupFilesDir, fileName)
    var counter = 1

    while (candidate.exists()) {
        val newName = if (extension.isEmpty()) {
            "$base ($counter)"
        } else {
            "$base ($counter).$extension"
        }
        candidate = File(noBackupFilesDir, newName)
        counter++
    }

    return candidate
}




    
}
