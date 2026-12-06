
package com.hezemedia.universalconverter

import android.app.Activity
import android.os.Bundle
import android.os.Environment
import android.content.Intent
import android.net.Uri
import android.view.Gravity
import android.widget.*
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Composition
import androidx.media3.transformer.Transformer
import java.io.File

@OptIn(UnstableApi::class)
class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var convertButton: Button
    private var selectedVideo: Uri? = null
    private var transformer: Transformer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 40, 32, 40)
            setBackgroundColor(0xFF101010.toInt())
        }

        val title = TextView(this).apply {
            text = "HEZE MEDIA"
            textSize = 30f
            setTextColor(0xFFD8B56C.toInt())
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "UNIVERSAL VIDEO CONVERTER"
            textSize = 15f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }

        val description = TextView(this).apply {
            text = "\nConvert iPhone videos into compatible MP4 files.\n\nOutput: H.264 Video + AAC Audio"
            textSize = 15f
            setTextColor(0xFFCCCCCC.toInt())
            gravity = Gravity.CENTER
        }

        val selectButton = Button(this).apply {
            text = "SELECT VIDEO"
            setOnClickListener { selectVideo() }
        }

        convertButton = Button(this).apply {
            text = "CONVERT TO MP4"
            isEnabled = false
            setOnClickListener { convertVideo() }
        }

        status = TextView(this).apply {
            text = "\nNo video selected"
            textSize = 14f
            setTextColor(0xFFD8B56C.toInt())
            gravity = Gravity.CENTER
        }

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(description)
        layout.addView(selectButton)
        layout.addView(convertButton)
        layout.addView(status)

        setContentView(layout)
    }

    private fun selectVideo() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "video/*"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        startActivityForResult(intent, 100)
    }

    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 100 &&
            resultCode == RESULT_OK &&
            data?.data != null
        ) {
            selectedVideo = data.data
            convertButton.isEnabled = true
            status.text = "Video selected. Ready to convert."
        }
    }

    private fun convertVideo() {
        val uri = selectedVideo ?: return

        val folder = getExternalFilesDir(
            Environment.DIRECTORY_MOVIES
        )

        if (folder == null) {
            status.text = "Storage unavailable."
            return
        }

        val outputFile = File(
            folder,
            "Heze_Converted_${System.currentTimeMillis()}.mp4"
        )

        status.text = "Converting video. Please wait..."
        convertButton.isEnabled = false

        try {
            val mediaItem = MediaItem.fromUri(uri)
            val editedItem = EditedMediaItem.Builder(mediaItem).build()

            transformer = Transformer.Builder(this)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(object : Transformer.Listener {

                    override fun onCompleted(
                        composition: Composition,
                        result: ExportResult
                    ) {
                        status.text =
                            "CONVERSION COMPLETE!\nSaved: ${outputFile.name}"
                        convertButton.isEnabled = true
                    }

                    override fun onError(
                        composition: Composition,
                        result: ExportResult,
                        exception: ExportException
                    ) {
                        status.text =
                            "Conversion failed: ${exception.message}"
                        convertButton.isEnabled = true
                    }
                })
                .build()

            transformer?.start(editedItem, outputFile.absolutePath)

        } catch (e: Exception) {
            status.text = "Error: ${e.message}"
            convertButton.isEnabled = true
        }
    }
}
