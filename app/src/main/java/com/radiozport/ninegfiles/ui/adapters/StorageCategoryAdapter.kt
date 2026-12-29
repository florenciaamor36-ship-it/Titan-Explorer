package com.radiozport.ninegfiles.ui.adapters

import android.content.res.ColorStateList
import android.graphics.Color
import com.google.android.material.color.MaterialColors
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.radiozport.ninegfiles.databinding.ItemCategoryBinding
import com.radiozport.ninegfiles.ui.home.HomeFragment

class StorageCategoryAdapter(
    private val items: List<HomeFragment.CategoryItem>,
    private val onClick: (HomeFragment.CategoryItem) -> Unit
) : RecyclerView.Adapter<StorageCategoryAdapter.ViewHolder>() {

    inner class ViewHolder(private val binding: ItemCategoryBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(item: HomeFragment.CategoryItem) {
            binding.ivIcon.setImageResource(item.iconRes)
            binding.tvLabel.text = item.label
            binding.tvCount.text = item.count

            val color = ContextCompat.getColor(binding.root.context, item.colorRes)

            // Icon tint — always full category color so icons stay identifiable
            binding.ivIcon.imageTintList = ColorStateList.valueOf(color)

            // Let the candy palette stay vivid in both light and dark modes.
            val surface = MaterialColors.getColor(binding.root, com.google.android.material.R.attr.colorSurfaceVariant)
            val stroke = MaterialColors.getColor(binding.root, com.google.android.material.R.attr.colorOutlineVariant)
            binding.iconContainer.backgroundTintList = ColorStateList.valueOf(
                Color.argb(78, Color.red(color), Color.green(color), Color.blue(color))
            )
            binding.root.setCardBackgroundColor(surface)
            binding.root.strokeColor = stroke
            binding.root.strokeWidth = (1.5f * binding.root.resources.displayMetrics.density).toInt()

            binding.root.setOnClickListener { onClick(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemCategoryBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(items[position])
    override fun getItemCount() = items.size
}
