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

class SportNewsFragment : Fragment() {

    companion object {
        private const val ARG_SPORT = "sport_name"
        fun newInstance(sportName : String) = SportNewsFragment().apply {
            arguments = Bundle().apply { putString(ARG_SPORT, sportName) }
        }
    }

    private lateinit var tvContent : TextView
    private lateinit var repository: SportRepository

    override fun onCreateView(
        inflater : LayoutInflater, container : ViewGroup?, savedInstanceState : Bundle?
    ) : View {
        val view = inflater.inflate(R.layout.sport_news, container, false)
        tvContent = view.findViewById(R.id.tvNewsContent)
        repository = SportRepository(requireContext())
        val sportName = arguments?.getString(ARG_SPORT) ?: return view
        fetchSportInfo(sportName)
        return view
    }

    private fun fetchSportInfo(sportName : String) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val info = repository.getSportInfo(sportName)
                if (info != null) {
                    tvContent.text = """
                        ${info.latestNews}
                    
                        Learn more here ${info.news}
                    """.trimIndent()

                    tvContent.autoLinkMask = Linkify.WEB_URLS
                    tvContent.movementMethod = LinkMovementMethod.getInstance()
                } else {
                    tvContent.text = "No news found for $sportName."
                }
            } catch (e : Exception) {
                tvContent.text = "Error fetching news. Ensure you are online. If error persists, contact the SporTriva Support Team"
            }
        }
    }
}

