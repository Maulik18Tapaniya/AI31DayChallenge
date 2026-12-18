package com.oldsoul.aichat.ui.router

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import com.oldsoul.aichat.ui.ondevice.InferenceEngine
import com.oldsoul.aichat.ui.ondevice.Where
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

enum class Kind(val label: String) {
    SHORT("Short answer"),
    SUMMARY("Summary"),
    JSON("JSON")
}

enum class CloudPolicy(val label: String) {
    NEVER("Never"),
    WIFI_ONLY("Wi-Fi only"),
    ALLOWED("Allowed")
}

data class AiRequest(
    val kind: Kind,
    val prompt: String,
    val private: Boolean = false
)

data class Conditions(
    val deviceReady: Boolean,
    val online: Boolean,
    val metered: Boolean,
    val powerSave: Boolean,
    val thermal: Int,
    val cloudPolicy: CloudPolicy,
)

fun readConditions(context: Context, deviceReady: Boolean, policy: CloudPolicy): Conditions {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
    val pm = context.getSystemService(PowerManager::class.java)
    return Conditions(
        deviceReady = deviceReady,
        online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
        metered = cm?.isActiveNetworkMetered ?: false,
        powerSave = pm?.isPowerSaveMode ?: false,
        thermal = pm?.currentThermalStatus ?: 0,
        cloudPolicy = policy,
    )
}

data class RoutingRules(
    val deviceMaxInputTokens: Int = 900,
    val deviceWins: Set<Kind> = setOf(Kind.SHORT, Kind.JSON),
)

fun cloudOk(req: AiRequest, c: Conditions): Boolean =
    !req.private && c.online && when (c.cloudPolicy) {
        CloudPolicy.NEVER -> false
        CloudPolicy.WIFI_ONLY -> !c.metered
        CloudPolicy.ALLOWED -> true
    }

fun deviceOk(req: AiRequest, c: Conditions, rules: RoutingRules): Boolean =
    c.deviceReady && req.prompt.length / 4 <= rules.deviceMaxInputTokens

sealed interface Route {
    val why: String
    data class Device(override val why: String) : Route
    data class Cloud(override val why: String) : Route
    data class Blocked(override val why: String) : Route
}

fun route(req: AiRequest, c: Conditions, rules: RoutingRules): Route {
    val cloud = cloudOk(req, c)
    val device = deviceOk(req, c, rules)
    return when {
        !device && !cloud -> Route.Blocked(
            if (!c.deviceReady) "The on-device model isn't downloaded yet, and the cloud isn't available."
            else "Too long for the on-device model, and the cloud isn't available."
        )
        !cloud -> Route.Device(
            when {
                req.private -> "private, stays on this phone"
                !c.online -> "offline"
                else -> "cloud is off in settings"
            }
        )
        !device -> Route.Cloud(if (!c.deviceReady) "on-device model not ready" else "too long for on-device")
        c.thermal >= PowerManager.THERMAL_STATUS_SEVERE -> Route.Cloud("phone is hot")
        c.powerSave -> Route.Cloud("battery saver is on")
        req.kind in rules.deviceWins -> Route.Device("faster here for this task")
        else -> Route.Cloud("better in the cloud for this task")
    }
}

sealed interface Event {
    data class Source(val label: String) : Event
    data class Piece(val text: String) : Event
    data object Reset : Event
    data class Blocked(val why: String) : Event
}

data class Decision(
    val kind: Kind,
    val route: String,
    val why: String,
    val fellBack: Boolean,
    val totalMs: Long
)

fun label(engine: InferenceEngine, why: String) =
    (if (engine.where == Where.DEVICE) "On this phone" else "Cloud") + " · " + why

fun answer(
    req: AiRequest,
    c: Conditions,
    rules: RoutingRules,
    device: InferenceEngine,
    cloud: InferenceEngine,
    onDecision: (Decision) -> Unit,
): Flow<Event> = flow {
    val start = SystemClock.elapsedRealtime()
    val route = route(req, c, rules)
    if (route is Route.Blocked) {
        emit(Event.Blocked(route.why))
        return@flow
    }
    val (first, backup) =
        if (route is Route.Device) device to cloud.takeIf { cloudOk(req, c) }
        else cloud to device.takeIf { deviceOk(req, c, rules) }
    var fellBack = false
    var fallbackError: String? = null
    emit(Event.Source(label(first, route.why)))
    try {
        first.generate(req.prompt).collect { emit(Event.Piece(it)) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("Router", "Primary engine ${first.name} failed: ${e.message}", e)
        if (backup == null) throw e
        fellBack = true
        fallbackError = "${e.javaClass.simpleName}: ${e.localizedMessage ?: "unknown"}"
        emit(Event.Reset)
        val failed = if (first.where == Where.DEVICE) "on-device failed" else "cloud failed"
        emit(Event.Source(label(backup, failed)))
        backup.generate(req.prompt).collect { emit(Event.Piece(it)) }
    }
    onDecision(
        Decision(
            kind = req.kind,
            route = first.where.name,
            why = if (fallbackError != null) "${route.why} ($fallbackError)" else route.why,
            fellBack = fellBack,
            totalMs = SystemClock.elapsedRealtime() - start
        )
    )
}
