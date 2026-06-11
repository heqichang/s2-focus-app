package io.github.heqichang.focus.ui.history

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import io.github.heqichang.focus.R
import io.github.heqichang.focus.databinding.ItemFocusSessionBinding
import io.github.heqichang.focus.model.FocusSession
import io.github.heqichang.focus.util.TimeFormatUtils

class FocusSessionAdapter : ListAdapter<FocusSession, FocusSessionAdapter.ViewHolder>(DIFF_CALLBACK) {

    var onLongClickDelete: ((Long) -> Unit)? = null

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<FocusSession>() {
            override fun areItemsTheSame(oldItem: FocusSession, newItem: FocusSession): Boolean {
                return oldItem.id == newItem.id
            }

            override fun areContentsTheSame(oldItem: FocusSession, newItem: FocusSession): Boolean {
                return oldItem == newItem
            }
        }
    }

    inner class ViewHolder(private val binding: ItemFocusSessionBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: FocusSession) {
            val context = binding.root.context
            val successColor = context.resources.getColor(R.color.success, context.theme)
            val warningColor = context.resources.getColor(R.color.warning, context.theme)

            if (item.isCompleted) {
                binding.iconStatus.text = "✓"
                binding.iconStatus.setTextColor(successColor)
                binding.tvDurationStatus.setTextColor(successColor)
            } else {
                binding.iconStatus.text = "✗"
                binding.iconStatus.setTextColor(warningColor)
                binding.tvDurationStatus.setTextColor(warningColor)
            }

            binding.tvDateTime.text = TimeFormatUtils.formatDateTime(item.startTime)

            val actualMinutes = if (item.isCompleted) {
                item.durationMinutes
            } else {
                val ms = ((item.endTime ?: item.startTime) - item.startTime) / 60000
                ms.toInt().coerceAtMost(item.durationMinutes)
            }

            binding.tvDurationStatus.text = if (item.isCompleted) {
                context.getString(R.string.history_session_completed_format, item.durationMinutes)
            } else {
                context.getString(R.string.history_session_failed_format, actualMinutes, item.durationMinutes)
            }

            binding.root.setOnLongClickListener {
                onLongClickDelete?.invoke(item.id)
                true
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemFocusSessionBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
}
