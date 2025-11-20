package student.projects.sportriviaapp

import android.os.Bundle
import android.text.Html
import android.text.method.LinkMovementMethod
import android.text.util.Linkify
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import student.projects.sportriviaapp.sportapi.RetrofitClient
import student.projects.sportriviaapp.sportapi.SportRepository

class SportRulesFragment : Fragment() {

    companion object {
        private const val ARG_SPORT = "sport_name"
        fun newInstance(sportName: String) = SportRulesFragment().apply {
            arguments = Bundle().apply { putString(ARG_SPORT, sportName) }
        }
    }

    private lateinit var tvContent: TextView
    private lateinit var repository: SportRepository

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.sport_rules, container, false)
        tvContent = view.findViewById(R.id.tvRulesContent)
        repository = SportRepository(requireContext())

        val sportName = arguments?.getString(ARG_SPORT) ?: return view

        fetchSportInfo(sportName)
        return view
    }

    private fun fetchSportInfo(sportName: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val info = repository.getSportInfo(sportName)

                if (info != null) {
                    tvContent.text = """
                        ${info.description}
                    
                        The rules of the sport are as follows here ${info.rules}
                        Videography explaining how ${info.sport} works ${info.video}
                    """.trimIndent()
                    tvContent.autoLinkMask = Linkify.WEB_URLS
                    tvContent.movementMethod = LinkMovementMethod.getInstance()


                } else {
                    tvContent.text = "No rules found for $sportName."
                }
            } catch (e: Exception) {
                tvContent.text = "Error fetching rules. Ensure you are online. If error persists, contact the SporTriva Support Team"
            }
        }
    }
}