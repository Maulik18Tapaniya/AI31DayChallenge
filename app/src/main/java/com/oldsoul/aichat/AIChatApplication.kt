package com.oldsoul.aichat

import android.app.Application
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.initialize
import com.oldsoul.aichat.ui.yaad.NotesDb
import com.oldsoul.aichat.ui.yaad.Yaad
import com.oldsoul.aichat.ui.yaad.indexSoon
import com.oldsoul.aichat.ui.yaad.openNotesDb

/**
 * Custom [Application] class that initializes Firebase and installs the
 * appropriate App Check provider before any Firebase AI Logic requests are made.
 */
class AIChatApplication : Application() {

    val notesDb: NotesDb by lazy { openNotesDb(this) }

    override fun onCreate() {
        super.onCreate()
        val app = Firebase.initialize(context = this)
        Log.i(TAG, "Firebase initialized: appName=${app?.name ?: "already initialized"}")
        AppCheckInstaller.install()
        Yaad.init(this)
        indexSoon(this)
    }

    private companion object {
        const val TAG = "AIChatAppCheck"
    }
}
