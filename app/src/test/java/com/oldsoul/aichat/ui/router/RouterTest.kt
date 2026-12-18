package com.oldsoul.aichat.ui.router

import android.os.PowerManager
import org.junit.Assert.assertTrue
import org.junit.Test

class RouterTest {
    private val rules = RoutingRules()
    private val good = Conditions(
        deviceReady = true,
        online = true,
        metered = false,
        powerSave = false,
        thermal = 0,
        cloudPolicy = CloudPolicy.ALLOWED,
    )

    @Test
    fun privateNeverGoesToCloud() {
        val longText = "x".repeat(10_000) // too long for the device
        val r = route(AiRequest(Kind.SUMMARY, longText, private = true), good, rules)
        assertTrue(r is Route.Blocked)
    }

    @Test
    fun privateShortStaysOnDevice() {
        val r = route(AiRequest(Kind.SUMMARY, "hello", private = true), good, rules)
        assertTrue(r is Route.Device)
    }

    @Test
    fun offlineUsesDevice() {
        val r = route(AiRequest(Kind.SUMMARY, "hello"), good.copy(online = false), rules)
        assertTrue(r is Route.Device)
    }

    @Test
    fun notDownloadedUsesCloud() {
        val r = route(AiRequest(Kind.SHORT, "hello"), good.copy(deviceReady = false), rules)
        assertTrue(r is Route.Cloud)
    }

    @Test
    fun wifiOnlyOnMobileDataUsesDevice() {
        val c = good.copy(metered = true, cloudPolicy = CloudPolicy.WIFI_ONLY)
        assertTrue(route(AiRequest(Kind.SUMMARY, "hello"), c, rules) is Route.Device)
    }

    @Test
    fun thermalSevereUsesCloud() {
        val c = good.copy(thermal = PowerManager.THERMAL_STATUS_SEVERE)
        assertTrue(route(AiRequest(Kind.SHORT, "hello"), c, rules) is Route.Cloud)
    }

    @Test
    fun powerSaveUsesCloud() {
        val c = good.copy(powerSave = true)
        assertTrue(route(AiRequest(Kind.SHORT, "hello"), c, rules) is Route.Cloud)
    }

    @Test
    fun deviceWinsForShortAndJson() {
        assertTrue(route(AiRequest(Kind.SHORT, "hello"), good, rules) is Route.Device)
        assertTrue(route(AiRequest(Kind.JSON, "hello"), good, rules) is Route.Device)
    }

    @Test
    fun cloudWinsForSummary() {
        assertTrue(route(AiRequest(Kind.SUMMARY, "hello"), good, rules) is Route.Cloud)
    }
}
