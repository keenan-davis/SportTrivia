package student.projects.sportriviaapp

import android.icu.text.SimpleDateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.Date
import java.util.Locale

class NotificationAdapter(private val items: MutableList<NotificationItem>) :
    RecyclerView.Adapter<NotificationAdapter.NotificationViewHolder>() {

    data class NotificationItem(val title: String, val body: String, val timestamp: Long)

    class NotificationViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val textView: TextView = itemView.findViewById(R.id.tvNotification)
        val timeView: TextView = itemView.findViewById(R.id.tvTimestamp)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NotificationViewHolder {
        val view =
            LayoutInflater.from(parent.context).inflate(R.layout.item_notifications, parent, false)
        return NotificationViewHolder(view)
    }

    override fun onBindViewHolder(holder: NotificationViewHolder, position: Int) {
        val item = items[position]
        holder.textView.text = "${item.title}\n${item.body}"

        holder.timeView.text = convertTimestamp(item.timestamp)
    }

    private fun convertTimestamp(ts: Long): String {
        val date = Date(ts * 1000)
        val sdf = SimpleDateFormat("hh:mm a • dd MMM", Locale.getDefault())
        return sdf.format(date)
    }


    override fun getItemCount(): Int = items.size

    fun addAtTop(item: NotificationItem) {
        items.add(0, item)
        notifyItemInserted(0)
    }

    fun setAll(newItems: List<NotificationItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }
}