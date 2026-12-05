package com.oldsoul.aichat

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * Installs the Play Integrity App Check provider for release builds.
 */
object AppCheckInstaller {
    private const val TAG = "AIChatAppCheck"

    fun install() {
        Log.i(TAG, "Installing PlayIntegrityAppCheckProviderFactory for release build")
        Firebase.appCheck.installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )
    }
}
