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
import com.example.model.YouTubeVideoItem
import com.example.util.TvImageLoader
import kotlinx.coroutines.CoroutineScope

class YouTubeVideoAdapter(
    private val scope: CoroutineScope,
    private val onVideoClick: (YouTubeVideoItem) -> Unit,
    private val onVideoLongClick: () -> Unit
) : RecyclerView.Adapter<YouTubeVideoAdapter.VideoViewHolder>() {

    private val items = mutableListOf<YouTubeVideoItem>()
    var isLargeText: Boolean = false
        private set

    fun submitVideos(videos: List<YouTubeVideoItem>, largeText: Boolean) {
        val textChanged = isLargeText != largeText
        val sameVisual = !textChanged &&
            items.size == videos.size &&
            items.indices.all { i ->
                items[i].videoId == videos[i].videoId &&
                    items[i].title == videos[i].title &&
                    items[i].thumbnailUrl == videos[i].thumbnailUrl
            }
        if (sameVisual) return

        val oldItems = items.toList()
        isLargeText = largeText
        items.clear()
        items.addAll(videos)

        if (textChanged || oldItems.isEmpty()) {
            notifyDataSetChanged()
            return
        }

        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize(): Int = oldItems.size
            override fun getNewListSize(): Int = videos.size
            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                return oldItems[oldItemPosition].videoId == videos[newItemPosition].videoId
            }

            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                val o = oldItems[oldItemPosition]
                val n = videos[newItemPosition]
                return o.videoId == n.videoId && o.title == n.title && o.thumbnailUrl == n.thumbnailUrl
            }
        })
        diff.dispatchUpdatesTo(this)
    }

    fun setLargeText(largeText: Boolean) {
        if (isLargeText != largeText) {
            isLargeText = largeText
            notifyDataSetChanged()
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VideoViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_youtube_video, parent, false)
        return VideoViewHolder(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VideoViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun onViewRecycled(holder: VideoViewHolder) {
        holder.clearThumbnail()
        super.onViewRecycled(holder)
    }

    inner class VideoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val root: View = itemView.findViewById(R.id.videoCardRoot)
        private val ivThumb: ImageView = itemView.findViewById(R.id.ivVideoThumb)
        private val tvTitle: TextView = itemView.findViewById(R.id.tvVideoTitle)
        private val tvChannel: TextView = itemView.findViewById(R.id.tvVideoChannel)

        fun bind(video: YouTubeVideoItem) {
            val density = itemView.resources.displayMetrics.density
            val cardWidthPx = ((if (isLargeText) 248 else 212) * density).toInt()
            val thumbHeightPx = ((if (isLargeText) 128 else 110) * density).toInt()

            val rootLp = root.layoutParams as ViewGroup.MarginLayoutParams
            if (rootLp.width != cardWidthPx) {
                rootLp.width = cardWidthPx
                root.layoutParams = rootLp
            }
            if (ivThumb.layoutParams.height != thumbHeightPx) {
                ivThumb.layoutParams = ivThumb.layoutParams.apply {
                    height = thumbHeightPx
                }
            }

            tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isLargeText) 16f else 13f)
            tvChannel.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isLargeText) 13f else 11f)

            tvTitle.text = video.title
            tvChannel.text = video.channelTitle

            TvImageLoader.loadInto(
                imageView = ivThumb,
                url = video.thumbnailUrl,
                targetWidth = 240,
                targetHeight = 135,
                scope = scope
            )

            val scale = if (root.isFocused) 1.04f else 1.0f
            root.scaleX = scale
            root.scaleY = scale

            root.setOnClickListener { onVideoClick(video) }
            root.setOnLongClickListener {
                onVideoLongClick()
                true
            }
            root.setOnFocusChangeListener { v, hasFocus ->
                val target = if (hasFocus) 1.04f else 1.0f
                v.animate().scaleX(target).scaleY(target).setDuration(120L).start()
            }
        }

        fun clearThumbnail() {
            ivThumb.tag = null
            ivThumb.setImageDrawable(null)
        }
    }
}
