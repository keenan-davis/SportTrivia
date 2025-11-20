package student.projects.sportriviaapp

import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter

class SportPagerAdapter(activity: AppCompatActivity, private val sportName: String) :
    FragmentStateAdapter(activity) {

    override fun getItemCount(): Int = 2

    override fun createFragment(position: Int): Fragment {
        return when (position) {
            0 -> SportNewsFragment.newInstance(sportName)
            1 -> SportRulesFragment.newInstance(sportName)
            else -> throw IllegalStateException("Invalid position $position")
        }
    }
}
