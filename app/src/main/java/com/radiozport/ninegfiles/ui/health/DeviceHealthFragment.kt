package com.radiozport.ninegfiles.ui.health

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.radiozport.ninegfiles.R
import com.radiozport.ninegfiles.databinding.FragmentDeviceHealthBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import android.os.Process
import java.util.Date
import java.util.Locale

class DeviceHealthFragment : Fragment() {
    private var _binding: FragmentDeviceHealthBinding? = null
    private val binding get() = _binding!!
    private lateinit var monitor: DeviceHealthMonitor

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDeviceHealthBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        monitor = DeviceHealthMonitor(requireContext())
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    val snapshot = withContext(Dispatchers.IO) { monitor.sample() }
                    render(snapshot)
                    delay(1000L)
                }
            }
        }
    }

    private fun render(data: DeviceHealthSnapshot) {
        val storageColor = ContextCompat.getColor(requireContext(), R.color.category_image)
        val ramColor = ContextCompat.getColor(requireContext(), R.color.category_video)
        val cpuColor = ContextCompat.getColor(requireContext(), R.color.category_audio)
        val gpuColor = ContextCompat.getColor(requireContext(), R.color.category_apk)
        val batteryColor = ContextCompat.getColor(requireContext(), R.color.category_archive)

        binding.gaugeStorage.setReading("Almacenamiento", data.storagePercent,
            data.storagePercent?.let { "Ocupado" } ?: "No disponible", storageColor)
        binding.tvStorageDetail.text = if (data.storageUsedBytes != null && data.storageTotalBytes != null) {
            "Espacio usado: ${formatHealthBytes(data.storageUsedBytes)} de ${formatHealthBytes(data.storageTotalBytes)} · libre: ${formatHealthBytes(data.storageTotalBytes - data.storageUsedBytes)}"
        } else getString(R.string.health_not_available)

        binding.gaugeRam.setReading("RAM", data.ramPercent,
            data.ramPercent?.let { "En uso" } ?: "No disponible", ramColor)
        binding.tvRamDetail.text = if (data.ramUsedBytes != null && data.ramTotalBytes != null) {
            "Sistema: en uso ${formatHealthBytes(data.ramUsedBytes)} de ${formatHealthBytes(data.ramTotalBytes)} · libre: ${formatHealthBytes(data.ramTotalBytes - data.ramUsedBytes)}" +
                (data.appRamBytes?.let { "\n${getString(R.string.health_app_ram_used, formatHealthBytes(it))}" } ?: "")
        } else getString(R.string.health_not_available)

        binding.gaugeCpu.setReading("CPU total", data.cpuOverallPercent,
            data.cpuOverallPercent?.let { "Carga medida" } ?: "Primera muestra", cpuColor)
        binding.tvCpuDetail.text = if (data.cpuOverallPercent == null) {
            getString(R.string.health_cpu_first_sample)
        } else "Promedio de ${data.cpuCores.size} núcleos · lectura de /proc/stat"
        binding.tvCpuCores.text = if (data.cpuCores.isEmpty()) getString(R.string.health_not_available) else {
            buildString {
                append("Núcleos detectados: ${data.cpuCores.size}\n")
                data.cpuCores.forEachIndexed { index, reading ->
                    if (index > 0) append("   ·   ")
                    append("CPU${reading.core}: ")
                    append(reading.percent?.let { "$it%" } ?: "midiendo…")
                }
            }
        }
        binding.llCpuCoreGauges.removeAllViews()
        val cpuAccent = ContextCompat.getColor(requireContext(), R.color.category_audio)
        data.cpuCores.forEach { core ->
            val gauge = NeedleGaugeView(requireContext()).apply {
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    (154 * resources.displayMetrics.density).toInt(),
                    (142 * resources.displayMetrics.density).toInt()
                )
                setReading("CPU ${core.core}", core.percent, "Núcleo", cpuAccent, corePercentScale(data.cpuCores))
            }
            binding.llCpuCoreGauges.addView(gauge)
        }

        binding.gaugeCpuApp.setReading("CPU de la app", data.appCpuPercent,
            data.appCpuPercent?.let { "uso del proceso · % agregado por núcleos" } ?: "Primera muestra / contador no disponible", cpuAccent)

        binding.gaugeGpu.setReading("GPU", data.gpuPercent,
            "Sin API pública", gpuColor)
        binding.tvGpuDetail.text = data.gpuNote

        binding.gaugeBattery.setReading("Batería", data.batteryPercent,
            if (data.plugged) "Conectada" else data.batteryStatus, batteryColor)
        val temp = data.batteryTemperatureC?.let { String.format(Locale.getDefault(), "%.1f °C", it) } ?: "No informada"
        val voltage = data.batteryVoltageMv?.let { "${it} mV" } ?: "No informado"
        binding.tvBatteryDetail.text = "${data.batteryStatus} · $temp · $voltage"
        binding.tvBatteryHealth.text = "Batería: ${data.batteryHealth}\nEstado térmico: ${data.thermalStatus}"
        binding.tvHealthUpdated.text = "Actualizado ${SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())}"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
