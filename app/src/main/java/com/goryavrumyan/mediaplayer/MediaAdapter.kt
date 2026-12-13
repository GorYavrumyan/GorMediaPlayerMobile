package com.goryavrumyan.mediaplayer

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

/** Сетка постеров 2:3 — карточки такие же, как в десктопном и веб-интерфейсе. */
class MediaAdapter(
    private val onItemClick: (MediaItem) -> Unit
) : RecyclerView.Adapter<MediaAdapter.Holder>() {

    private var items: List<MediaItem> = emptyList()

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

        holder.tvBadge.text = "${kindIcon(item.kind)} ${kindLabel(item.kind)}"

        val duration = if (item.kind == KIND_GAME) "" else formatDuration(item.durationSec)
        holder.tvDuration.text = duration
        holder.tvDuration.visibility = if (duration.isEmpty()) View.GONE else View.VISIBLE

        holder.metaDot.backgroundTintList = ColorStateList.valueOf(item.groupColor)
        holder.tvMeta.text = when {
            item.group.isNotBlank() -> item.group
            item.kind == KIND_GAME -> "HTML5-игра"
            else -> "Без группы"
        }

        holder.poster.alpha = if (item.isAvailable) 1f else 0.55f

        holder.tvFallbackIcon.text = kindIcon(item.kind)
        holder.tvFallbackTitle.text = item.title

        if (item.thumbUrl.isNullOrBlank()) {
            holder.ivThumb.tag = null
            holder.ivThumb.setImageDrawable(null)
            holder.llFallback.visibility = View.VISIBLE
        } else {
            holder.llFallback.visibility = View.GONE
            ImageLoader.load(item.thumbUrl, holder.ivThumb) { ok ->
                holder.llFallback.visibility = if (ok) View.GONE else View.VISIBLE
            }
        }

        holder.itemView.setOnClickListener { onItemClick(item) }
    }

    override fun getItemCount(): Int = items.size

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val poster: FrameLayout = view.findViewById(R.id.poster)
        val ivThumb: ImageView = view.findViewById(R.id.ivThumb)
        val llFallback: LinearLayout = view.findViewById(R.id.llFallback)
        val tvFallbackIcon: TextView = view.findViewById(R.id.tvFallbackIcon)
        val tvFallbackTitle: TextView = view.findViewById(R.id.tvFallbackTitle)
        val tvBadge: TextView = view.findViewById(R.id.tvBadge)
        val tvDuration: TextView = view.findViewById(R.id.tvDuration)
        val tvTitle: TextView = view.findViewById(R.id.tvTitle)
        val metaDot: View = view.findViewById(R.id.metaDot)
        val tvMeta: TextView = view.findViewById(R.id.tvMeta)
    }
}
