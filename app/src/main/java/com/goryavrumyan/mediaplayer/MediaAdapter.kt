package com.goryavrumyan.mediaplayer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

class MediaAdapter(
    private val onItemClick: (MediaItem) -> Unit
) : RecyclerView.Adapter<MediaAdapter.Holder>() {

    private var items: List<MediaItem> = emptyList()
    private val imageCache = ConcurrentHashMap<String, Bitmap>()
    private val executor = Executors.newFixedThreadPool(4)

    fun submitList(newItems: List<MediaItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_media_card, parent, false)
        return Holder(view)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        holder.tvTitle.text = item.title

        val badge = when (item.kind) {
            "audio" -> "АУДИО"
            "game" -> "ИГРА"
            else -> "ВИДЕО"
        }
        holder.tvBadge.text = badge

        val metaParts = listOfNotNull(
            item.group.takeIf { it.isNotBlank() },
            item.duration.takeIf { it.isNotBlank() }
        )
        holder.tvMeta.text = if (metaParts.isNotEmpty()) metaParts.joinToString(" • ") else item.desc

        holder.ivThumb.setImageBitmap(null)
        val thumb = item.thumbUrl
        if (!thumb.isNullOrBlank()) {
            val cached = imageCache[thumb]
            if (cached != null) {
                holder.ivThumb.setImageBitmap(cached)
            } else {
                holder.ivThumb.tag = thumb
                executor.execute {
                    try {
                        val conn = (URL(thumb).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 3000
                            readTimeout = 3000
                        }
                        conn.inputStream.use { input ->
                            val bmp = BitmapFactory.decodeStream(input)
                            if (bmp != null) {
                                imageCache[thumb] = bmp
                                holder.ivThumb.post {
                                    if (holder.ivThumb.tag == thumb) {
                                        holder.ivThumb.setImageBitmap(bmp)
                                    }
                                }
                            }
                        }
                        conn.disconnect()
                    } catch (_: Exception) {
                    }
                }
            }
        } else {
            holder.ivThumb.tag = null
            holder.ivThumb.setImageResource(android.R.drawable.ic_media_play)
        }

        holder.itemView.setOnClickListener { onItemClick(item) }
    }

    override fun getItemCount(): Int = items.size

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val ivThumb: ImageView = view.findViewById(R.id.ivThumb)
        val tvBadge: TextView = view.findViewById(R.id.tvBadge)
        val tvTitle: TextView = view.findViewById(R.id.tvTitle)
        val tvMeta: TextView = view.findViewById(R.id.tvMeta)
    }
}
