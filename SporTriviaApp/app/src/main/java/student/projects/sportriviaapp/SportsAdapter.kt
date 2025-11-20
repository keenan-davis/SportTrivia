package student.projects.sportriviaapp

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

data class SportModel(
    val name: String,
    val category: String,
)

class SportsAdapter(
    private var sportsList: List<SportModel>,
    private val onItemClick: (SportModel) -> Unit
) : RecyclerView.Adapter<SportsAdapter.SportsViewHolder>() {

    inner class SportsViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val sportName: TextView = itemView.findViewById(R.id.tvSportName)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SportsViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_sport, parent, false)
        return SportsViewHolder(view)
    }

    override fun onBindViewHolder(holder: SportsViewHolder, position: Int) {
        val sport = sportsList[position]

        holder.sportName.text = sport.name

        holder.itemView.setOnClickListener {
            onItemClick(sport)
        }
    }

    override fun getItemCount(): Int = sportsList.size

    fun updateList(newList: List<SportModel>) {
        sportsList = newList
        notifyDataSetChanged()
    }
}