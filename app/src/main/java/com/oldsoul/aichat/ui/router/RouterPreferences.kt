package com.oldsoul.aichat.ui.router

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.routerDataStore by preferencesDataStore(name = "router_settings")
private val CLOUD_POLICY_KEY = stringPreferencesKey("cloud_policy")

fun cloudPolicyFlow(context: Context): Flow<CloudPolicy> =
    context.routerDataStore.data.map { prefs ->
        val raw = prefs[CLOUD_POLICY_KEY]
        CloudPolicy.entries.firstOrNull { it.name == raw } ?: CloudPolicy.WIFI_ONLY
    }

suspend fun saveCloudPolicy(context: Context, policy: CloudPolicy) {
    context.routerDataStore.edit { prefs ->
        prefs[CLOUD_POLICY_KEY] = policy.name
    }
}
