package com.itcast.healthy

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.itcast.healthy.databinding.ItemChatLeftBinding
import com.itcast.healthy.databinding.ItemChatRightBinding

class ChatAdapter(private val list: List<ChatMessage>) :
    RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        const val LEFT = 0
        const val RIGHT = 1
    }

    override fun getItemViewType(position: Int): Int {
        return if (list[position].isUser) RIGHT else LEFT
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == LEFT) {
            val binding = ItemChatLeftBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
            LeftHolder(binding)
        } else {
            val binding = ItemChatRightBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
            RightHolder(binding)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val msg = list[position]
        if (holder is LeftHolder) {
            holder.binding.tvMsg.text = msg.content
        } else if (holder is RightHolder) {
            holder.binding.tvMsg.text = msg.content
        }
    }

    override fun getItemCount() = list.size

    inner class LeftHolder(val binding: ItemChatLeftBinding) : RecyclerView.ViewHolder(binding.root)
    inner class RightHolder(val binding: ItemChatRightBinding) : RecyclerView.ViewHolder(binding.root)
}