package com.example.ui

import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.example.R
import com.example.model.CardType
import com.example.model.HomeCardItem

class HomeCardAdapter(
    private val onClick: (HomeCardItem) -> Unit,
    private val onLongClick: (HomeCardItem) -> Unit,
    private val onFocused: (HomeCardItem, Int) -> Unit
) : RecyclerView.Adapter<HomeCardAdapter.CardViewHolder>() {

    private val items = mutableListOf<HomeCardItem>()
    var isLargeText: Boolean = false
        private set

    fun submitItems(newItems: List<HomeCardItem>, largeText: Boolean) {
        val textChanged = isLargeText != largeText
        val sameVisual = !textChanged &&
            items.size == newItems.size &&
            items.indices.all { i ->
                items[i].id == newItems[i].id &&
                    items[i].title == newItems[i].title &&
                    items[i].subtitle == newItems[i].subtitle &&
                    items[i].badge == newItems[i].badge
            }
        if (sameVisual) return

        val oldItems = items.toList()
        isLargeText = largeText
        items.clear()
        items.addAll(newItems)

        if (textChanged || oldItems.isEmpty()) {
            notifyDataSetChanged()
            return
        }

        val diffResult = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize(): Int = oldItems.size
            override fun getNewListSize(): Int = newItems.size
            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                return oldItems[oldItemPosition].id == newItems[newItemPosition].id
            }
            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                val o = oldItems[oldItemPosition]
                val n = newItems[newItemPosition]
                return o.id == n.id && o.title == n.title && o.subtitle == n.subtitle && o.badge == n.badge
            }
        })
        diffResult.dispatchUpdatesTo(this)
    }

    fun setLargeText(largeText: Boolean) {
        if (isLargeText != largeText) {
            isLargeText = largeText
            notifyDataSetChanged()
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CardViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_home_card, parent, false)
        return CardViewHolder(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: CardViewHolder, position: Int) {
        holder.bind(items[position], position)
    }

    inner class CardViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val cardRoot: View = itemView.findViewById(R.id.cardRoot)
        private val ivIcon: ImageView = itemView.findViewById(R.id.ivCardIcon)
        private val tvBadge: TextView = itemView.findViewById(R.id.tvCardBadge)
        private val tvTitle: TextView = itemView.findViewById(R.id.tvCardTitle)
        private val tvSubtitle: TextView = itemView.findViewById(R.id.tvCardSubtitle)

        fun bind(item: HomeCardItem, position: Int) {
            val density = itemView.resources.displayMetrics.density
            val widthDp = if (isLargeText) 228 else 188
            val heightDp = if (isLargeText) 144 else 118
            val lp = cardRoot.layoutParams as ViewGroup.MarginLayoutParams
            if (lp.width != (widthDp * density).toInt() || lp.height != (heightDp * density).toInt()) {
                lp.width = (widthDp * density).toInt()
                lp.height = (heightDp * density).toInt()
                cardRoot.layoutParams = lp
            }

            tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isLargeText) 21f else 17f)
            tvSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isLargeText) 15f else 12f)

            val baseIconDp = when (item.type) {
                CardType.TGDIZIFILM, CardType.TV_SERIES -> if (isLargeText) 52 else 44
                else -> if (isLargeText) 42 else 36
            }
            val iconSize = (baseIconDp * density).toInt()
            if (ivIcon.layoutParams.width != iconSize || ivIcon.layoutParams.height != iconSize) {
                ivIcon.layoutParams = ivIcon.layoutParams.apply {
                    width = iconSize
                    height = iconSize
                }
            }

            tvTitle.text = item.title
            tvSubtitle.text = item.subtitle

            if (item.badge.isNullOrBlank()) {
                tvBadge.visibility = View.GONE
            } else {
                tvBadge.visibility = View.VISIBLE
                tvBadge.text = item.badge
            }

            if (item.appIcon != null) {
                ivIcon.setImageDrawable(item.appIcon)
            } else if (item.iconRes != 0) {
                ivIcon.setImageResource(item.iconRes)
            } else {
                ivIcon.setImageResource(R.drawable.ic_apps_grid)
            }

            val initialScale = if (cardRoot.isFocused) 1.06f else 1.0f
            cardRoot.scaleX = initialScale
            cardRoot.scaleY = initialScale

            cardRoot.setOnClickListener { onClick(item) }
            cardRoot.setOnLongClickListener {
                onLongClick(item)
                true
            }
            cardRoot.setOnFocusChangeListener { v, hasFocus ->
                val targetScale = if (hasFocus) 1.06f else 1.0f
                v.animate()
                    .scaleX(targetScale)
                    .scaleY(targetScale)
                    .setDuration(130L)
                    .start()
                if (hasFocus) {
                    onFocused(item, bindingAdapterPosition.takeIf { it != RecyclerView.NO_POSITION } ?: position)
                }
            }
        }
    }
}
