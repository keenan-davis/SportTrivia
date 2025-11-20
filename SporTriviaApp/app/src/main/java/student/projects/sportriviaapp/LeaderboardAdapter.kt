package student.projects.sportriviaapp

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class LeaderboardAdapter(private val players: List<LeaderboardPlayer>) :
    RecyclerView.Adapter<LeaderboardAdapter.LeaderboardViewHolder>() {

    class LeaderboardViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val playerName: TextView = itemView.findViewById(R.id.txtPlayerName)
        val playerScore: TextView = itemView.findViewById(R.id.txtPlayerScore)
        val playerRank: TextView = itemView.findViewById(R.id.txtPlayerRank)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LeaderboardViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_leaderboard_player, parent, false)
        return LeaderboardViewHolder(view)
    }

    override fun onBindViewHolder(holder: LeaderboardViewHolder, position: Int) {
        val player = players[position]
        holder.playerName.text = player.name
        holder.playerScore.text = player.points.toString()
        (player.points / 500 + 1).toString().also { holder.playerRank.text = it }

    }

    override fun getItemCount(): Int = players.size
}