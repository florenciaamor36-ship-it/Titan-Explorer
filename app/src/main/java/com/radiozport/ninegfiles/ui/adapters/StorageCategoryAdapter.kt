package com.radiozport.ninegfiles.ui.adapters

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.radiozport.ninegfiles.R
import com.radiozport.ninegfiles.data.model.FileType
import com.radiozport.ninegfiles.databinding.ItemCategoryBinding
import com.radiozport.ninegfiles.ui.home.HomeFragment

class StorageCategoryAdapter(
    private val items: List<HomeFragment.CategoryItem>,
    private val onClick: (HomeFragment.CategoryItem) -> Unit
) : RecyclerView.Adapter<StorageCategoryAdapter.ViewHolder>() {

    inner class ViewHolder(private val binding: ItemCategoryBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(item: HomeFragment.CategoryItem) {
            val candyIcon = when (item.fileType) {
                FileType.IMAGE -> R.drawable.candy_category_image
                FileType.VIDEO -> R.drawable.candy_category_video
                FileType.AUDIO -> R.drawable.candy_category_audio
                FileType.DOCUMENT -> R.drawable.candy_category_documents
                FileType.ARCHIVE -> R.drawable.candy_category_archive
                FileType.APK -> R.drawable.candy_category_apk
                else -> R.drawable.candy_category_documents
            }
            binding.ivIcon.setImageResource(candyIcon)
            binding.tvLabel.text = item.label
            binding.tvCount.text = item.count

            val color = ContextCompat.getColor(binding.root.context, item.colorRes)

            // Keep the original shaded candy art; tinting would flatten its gradients.
            binding.ivIcon.imageTintList = null

            // Soft per-category candy-colored card and raised outline.
            binding.iconContainer.backgroundTintList = ColorStateList.valueOf(
                Color.argb(34, Color.red(color), Color.green(color), Color.blue(color))
            )
            binding.root.setCardBackgroundColor(
                Color.argb(25, Color.red(color), Color.green(color), Color.blue(color))
            )
            binding.root.strokeColor = Color.argb(
                72, Color.red(color), Color.green(color), Color.blue(color)
            )
            binding.root.strokeWidth = (1.5f * binding.root.resources.displayMetrics.density).toInt()
            binding.root.radius = 28f * binding.root.resources.displayMetrics.density
            binding.root.cardElevation = 4f * binding.root.resources.displayMetrics.density

            binding.root.setOnClickListener { onClick(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemCategoryBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(items[position])
    override fun getItemCount() = items.size
}
