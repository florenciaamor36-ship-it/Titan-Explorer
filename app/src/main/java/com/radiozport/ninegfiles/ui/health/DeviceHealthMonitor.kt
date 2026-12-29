package com.radiozport.ninegfiles.ui.health

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.app.ActivityManager
import android.os.BatteryManager
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.Build
import android.os.SystemClock
import android.util.Log
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/** Values read from public Android APIs and procfs where the device permits access. */
data class DeviceHealthSnapshot(
    val storagePercent: Int?, val storageUsedBytes: Long?, val storageTotalBytes: Long?,
    val ramPercent: Int?, val ramUsedBytes: Long?, val ramTotalBytes: Long?,
    val cpuOverallPercent: Int?, val cpuCores: List<CpuCoreReading>,
    val appRamBytes: Long?, val appCpuPercent: Int?,
    val gpuPercent: Int?, val gpuNote: String,
    val batteryPercent: Int?, val batteryTemperatureC: Float?, val batteryVoltageMv: Int?,
    val batteryHealth: String, val batteryStatus: String, val plugged: Boolean,
    val thermalStatus: String, val sampleTimeMillis: Long
)

data class CpuCoreReading(val core: Int, val percent: Int?)

internal fun corePercentScale(cores: List<CpuCoreReading>): Int =
    maxOf(100, ((cores.mapNotNull { it.percent }.maxOrNull() ?: 100) + 9) / 10 * 10)

class DeviceHealthMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val previousCpu = mutableMapOf<Int, CpuCounters>()
    private var hasPreviousCpuSample = false
    private var previousAppCpu: Pair<Long, Long>? = null

    @Synchronized
    fun sample(): DeviceHealthSnapshot {
        val storage = readStorage()
        val ram = readRam()
        val cpu = readCpu()
        val battery = readBattery()
        val thermal = readThermal()
        return DeviceHealthSnapshot(
            storage.first, storage.second, storage.third,
            ram.first, ram.second, ram.third,
            cpu.first, cpu.second,
            readAppMemory(),
            readAppCpuPercent(),
            null,
            "Android no expone el porcentaje de uso de GPU mediante una API pública general. Se marca como no disponible, no se estima.",
            battery.percent, battery.temperatureC, battery.voltageMv,
            battery.health, battery.status, battery.plugged,
            thermal, SystemClock.elapsedRealtime()
        )
    }

    private fun readStorage(): Triple<Int?, Long?, Long?> = try {
        val stat = StatFs(Environment.getDataDirectory().absolutePath)
        val total = stat.totalBytes
        val free = stat.availableBytes
        val used = (total - free).coerceAtLeast(0L)
        Triple(if (total > 0) ((used * 100.0 / total).roundToInt()).coerceIn(0, 100) else null, used, total)
    } catch (_: Exception) { Triple(null, null, null) }

    private fun readAppCpuPercent(): Int? {
        return try {
            // Sum all of this app's threads; /proc/self/stat alone only describes the main thread.
            val now = File("/proc/self/task").listFiles().orEmpty().sumOf { thread ->
                val stat = File(thread, "stat").takeIf { it.canRead() }?.readText()?.trim() ?: return@sumOf 0L
                val close = stat.lastIndexOf(')')
                if (close < 0 || close + 2 >= stat.length) return@sumOf 0L
                val fields = stat.substring(close + 2).split(Regex("\\s+"))
                (fields.getOrNull(11)?.toLongOrNull() ?: 0L) + (fields.getOrNull(12)?.toLongOrNull() ?: 0L)
            }
            val time = SystemClock.elapsedRealtime()
            val prior = previousAppCpu
            previousAppCpu = now to time
            if (prior == null) null else {
                val cpuDelta = (now - prior.first).coerceAtLeast(0L)
                val timeDelta = (time - prior.second).coerceAtLeast(1L)
                val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
                val hz = try { android.system.Os.sysconf(android.system.OsConstants._SC_CLK_TCK).coerceAtLeast(1L) } catch (_: Exception) { 100L }
                // App's share of total device capacity is normalized to 0..100%.
                ((cpuDelta * 100_000.0 / hz / timeDelta / coreCount).roundToInt()).coerceIn(0, 100)
            }
        } catch (e: Exception) {
            Log.d("DeviceHealthMonitor", "Per-app CPU counters unavailable", e)
            null
        }
    }

    private fun readAppMemory(): Long? = try {
        val manager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        manager.getProcessMemoryInfo(intArrayOf(android.os.Process.myPid())).firstOrNull()?.totalPss?.toLong()?.times(1024L)
    } catch (_: Exception) { null }

    private fun readRam(): Triple<Int?, Long?, Long?> = try {
        val manager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        val total = info.totalMem
        val available = info.availMem.coerceIn(0L, total)
        val used = (total - available).coerceAtLeast(0L)
        Triple(if (total > 0) ((used * 100.0 / total).roundToInt()).coerceIn(0, 100) else null, used, total)
    } catch (_: Exception) { Triple(null, null, null) }

    private data class CpuCounters(val total: Long, val idle: Long)

    private fun readCpu(): Pair<Int?, List<CpuCoreReading>> {
        return try {
            val cores = File("/proc/stat").useLines { lines ->
                lines.mapNotNull { line ->
                    val parts = line.trim().split(Regex("\\s+"))
                    if (parts.size < 5 || !parts[0].matches(Regex("cpu\\d+"))) return@mapNotNull null
                    val core = parts[0].removePrefix("cpu").toIntOrNull() ?: return@mapNotNull null
                    val values = parts.drop(1).mapNotNull { it.toLongOrNull() }
                    if (values.size < 4) return@mapNotNull null
                    val idle = values[3] + (values.getOrNull(4) ?: 0L)
                    CpuReading(core, CpuCounters(values.take(8).sum(), idle))
                }.sortedBy { it.core }.toList()
            }
            if (cores.isEmpty()) return null to emptyList()
            val readings = cores.map { current ->
                val prior = previousCpu.put(current.core, current.counters)
                CpuCoreReading(current.core, prior?.let { usage(it, current.counters) })
            }
            val firstSample = !hasPreviousCpuSample
            hasPreviousCpuSample = true
            val usable = readings.mapNotNull { it.percent }
            val overall = if (usable.isEmpty()) null else usable.average().roundToInt().coerceIn(0, 100)
            val displayCores = if (firstSample) readings.map { it.copy(percent = 0) } else readings
            overall to displayCores
        } catch (e: Exception) {
            Log.d("DeviceHealthMonitor", "Per-core CPU statistics unavailable", e)
            null to emptyList()
        }
    }

    private data class CpuReading(val core: Int, val counters: CpuCounters)

    private fun usage(old: CpuCounters, now: CpuCounters): Int? {
        val totalDelta = now.total - old.total
        val idleDelta = now.idle - old.idle
        if (totalDelta <= 0L || idleDelta < 0L) return null
        return (((totalDelta - idleDelta).coerceAtLeast(0L) * 100.0 / totalDelta).roundToInt()).coerceIn(0, 100)
    }

    private data class BatteryReading(
        val percent: Int?, val temperatureC: Float?, val voltageMv: Int?,
        val health: String, val status: String, val plugged: Boolean
    )

    private fun readBattery(): BatteryReading {
        val intent = try {
            appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) { null }
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val temperatureTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val voltage = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
        val health = when (intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Normal"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Sobrecalentada"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Batería reportada como agotada"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Sobrevoltaje reportado"
            BatteryManager.BATTERY_HEALTH_COLD -> "Temperatura muy baja"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Falla reportada por el sistema"
            else -> "El sistema no informa el estado"
        }
        val status = when (intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Cargando"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Descargando"
            BatteryManager.BATTERY_STATUS_FULL -> "Carga completa"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Sin carga"
            else -> "Estado desconocido"
        }
        val plugged = (intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        return BatteryReading(
            if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else null,
            if (temperatureTenths != Int.MIN_VALUE) temperatureTenths / 10f else null,
            voltage.takeIf { it > 0 }, health, status, plugged
        )
    }

    private fun readThermal(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return "No disponible"
        val manager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return "No disponible"
        return when (manager.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "Sin aviso térmico"
            PowerManager.THERMAL_STATUS_LIGHT -> "Leve"
            PowerManager.THERMAL_STATUS_MODERATE -> "Moderada"
            PowerManager.THERMAL_STATUS_SEVERE -> "Alta"
            PowerManager.THERMAL_STATUS_CRITICAL -> "Crítica"
            PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergencia"
            PowerManager.THERMAL_STATUS_SHUTDOWN -> "Apagado térmico inminente"
            else -> "No disponible"
        }
    }
}

internal fun formatHealthBytes(bytes: Long?): String {
    if (bytes == null || bytes < 0L) return "No disponible"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024.0 && unit < units.lastIndex) { value /= 1024.0; unit++ }
    return String.format(Locale.getDefault(), "%.1f %s", value, units[unit])
}
