package com.oldsoul.aichat

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Installs the Debug App Check provider for debug builds so physical devices
 * and emulators can authenticate using a registered debug token from Logcat.
 */
object AppCheckInstaller {
    private const val TAG = "AIChatAppCheck"

    fun install() {
        Log.i(TAG, "Installing DebugAppCheckProviderFactory for debug build")
        Firebase.appCheck.installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance()
        )
        Log.i(
            TAG,
            "DebugAppCheckProviderFactory installed. Filter Logcat for 'DebugAppCheckProvider' to copy your debug secret."
        )
    }
}
