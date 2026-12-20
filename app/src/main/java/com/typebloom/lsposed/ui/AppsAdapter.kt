package com.typebloom.lsposed.ui

import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.materialswitch.MaterialSwitch
import com.typebloom.lsposed.R

data class AppEntry(
    val label: String,
    val packageName: String,
    val icon: Drawable,
    val isSystem: Boolean,
    var enabled: Boolean
)

class AppsAdapter(
    private val onToggle: (AppEntry, Boolean) -> Unit
) : RecyclerView.Adapter<AppsAdapter.Holder>() {

    private var items: List<AppEntry> = emptyList()

    fun submitList(list: List<AppEntry>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
        return Holder(v)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        holder.icon.setImageDrawable(item.icon)
        holder.name.text = item.label
        holder.pkg.text = item.packageName

        holder.switchEnabled.setOnCheckedChangeListener(null)
        holder.switchEnabled.isChecked = item.enabled
        holder.switchEnabled.setOnCheckedChangeListener { _, checked ->
            item.enabled = checked
            onToggle(item, checked)
        }
        holder.itemView.setOnClickListener {
            holder.switchEnabled.isChecked = !holder.switchEnabled.isChecked
        }
    }

    override fun getItemCount(): Int = items.size

    class Holder(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.iv_app_icon)
        val name: TextView = v.findViewById(R.id.tv_app_name)
        val pkg: TextView = v.findViewById(R.id.tv_app_package)
        val switchEnabled: MaterialSwitch = v.findViewById(R.id.switch_app_enabled)
    }
}
