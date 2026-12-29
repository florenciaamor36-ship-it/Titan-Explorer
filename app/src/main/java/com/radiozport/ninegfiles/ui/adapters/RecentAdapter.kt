package com.radiozport.ninegfiles.ui.adapters

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.radiozport.ninegfiles.R
import com.radiozport.ninegfiles.data.db.RecentFileEntity
import com.radiozport.ninegfiles.data.model.FileType
import com.radiozport.ninegfiles.databinding.ItemRecentFileBinding
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class RecentAdapter(
    private val onClick: (String) -> Unit,
    private val onLongClick: (String) -> Unit = {}
) : ListAdapter<RecentFileEntity, RecentAdapter.ViewHolder>(RecentDiffCallback()) {

    inner class ViewHolder(private val binding: ItemRecentFileBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: RecentFileEntity) {
            binding.tvName.text = item.name

            val parentName = File(item.path).parentFile?.name ?: ""
            binding.tvPath.text = "/$parentName"

            binding.tvDate.text = formatDate(item.accessedAt)

            val (iconRes, colorRes) = iconAndColorForMime(item.mimeType)
            binding.ivIcon.setImageResource(iconRes)
            val color = ContextCompat.getColor(binding.root.context, colorRes)

            // Candy illustrations carry their own highlights and dimensional shading.
            binding.ivIcon.imageTintList = null
            binding.iconContainer.backgroundTintList = ColorStateList.valueOf(
                Color.argb(38, Color.red(color), Color.green(color), Color.blue(color))
            )
            binding.root.setCardBackgroundColor(
                Color.argb(22, Color.red(color), Color.green(color), Color.blue(color))
            )
            binding.root.strokeColor = Color.argb(
                68, Color.red(color), Color.green(color), Color.blue(color)
            )
            binding.root.strokeWidth = (1.25f * binding.root.resources.displayMetrics.density).toInt()
            binding.root.radius = 28f * binding.root.resources.displayMetrics.density
            binding.root.cardElevation = 4f * binding.root.resources.displayMetrics.density

            binding.root.setOnClickListener { onClick(item.path) }
            binding.root.setOnLongClickListener { onLongClick(item.path); true }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemRecentFileBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    class RecentDiffCallback : DiffUtil.ItemCallback<RecentFileEntity>() {
        override fun areItemsTheSame(a: RecentFileEntity, b: RecentFileEntity) = a.path == b.path
        override fun areContentsTheSame(a: RecentFileEntity, b: RecentFileEntity) = a == b
    }

    private fun formatDate(accessedAt: Long): String {
        val now = Calendar.getInstance()
        val accessed = Calendar.getInstance().apply { timeInMillis = accessedAt }
        val sameYear = now.get(Calendar.YEAR) == accessed.get(Calendar.YEAR)
        val hm = String.format("%02d:%02d",
            accessed.get(Calendar.HOUR_OF_DAY), accessed.get(Calendar.MINUTE))
        return when {
            sameYear && now.get(Calendar.DAY_OF_YEAR) == accessed.get(Calendar.DAY_OF_YEAR) ->
                "Today, $hm"
            sameYear && now.get(Calendar.DAY_OF_YEAR) - accessed.get(Calendar.DAY_OF_YEAR) == 1 ->
                "Yesterday"
            else -> {
                val day = SimpleDateFormat("EEE", Locale.getDefault()).format(accessed.time)
                "$day, $hm"
            }
        }
    }

    private fun iconAndColorForMime(mime: String): Pair<Int, Int> = when {
        mime.startsWith("image/")       -> R.drawable.candy_file_image    to R.color.category_image
        mime.startsWith("video/")       -> R.drawable.candy_file_video    to R.color.category_video
        mime.startsWith("audio/")       -> R.drawable.candy_file_audio    to R.color.category_audio
        mime == "application/pdf"       -> R.drawable.candy_file_pdf      to R.color.category_document
        mime.startsWith("text/")        -> R.drawable.candy_file_document to R.color.category_document
        mime.contains("zip") || mime.contains("archive") || mime.contains("compressed") ->
                                           R.drawable.candy_file_archive  to R.color.category_archive
        mime == "application/vnd.android.package-archive" ->
                                           R.drawable.candy_file_apk      to R.color.category_apk
        mime.contains("spreadsheet") || mime.contains("excel") ->
                                           R.drawable.candy_file_spreadsheet to R.color.category_document
        mime.contains("presentation") || mime.contains("powerpoint") ->
                                           R.drawable.candy_file_presentation to R.color.category_archive
        mime.contains("epub") -> R.drawable.candy_file_epub to R.color.category_ebook
        mime.contains("javascript") || mime.contains("json") || mime.contains("xml") ->
                                           R.drawable.candy_file_code to R.color.md_theme_tertiary
        else                            -> R.drawable.candy_file_generic  to R.color.category_archive
    }
}
