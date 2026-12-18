package com.oldsoul.aichat.ui.ondevice

import android.content.Context
import java.io.File

data class ModelSpec(
    val url: String,
    val sha256: String,
    val sizeBytes: Long,
    val fileName: String,
    val authToken: String = ""
)

val MODEL = ModelSpec(
    url = "https://github.com/Maulik18Tapaniya/AI31DayChallenge/releases/download/v1.0/gemma3-1b-it-int4.litertlm",
    sha256 = "1325ae366d31950f137c9c357b9fa89448b176d76998180c08ceaca78bba98be",
    sizeBytes = 584_417_280L, // Or exact size from your file
    fileName = "gemma3-1b-it-int4.litertlm"
)

fun modelFile(context: Context): File = File(context.noBackupFilesDir, MODEL.fileName)
