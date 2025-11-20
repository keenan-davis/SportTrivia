package student.projects.sportriviaapp.sportapi

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import student.projects.sportriviaapp.sportapi.models.SportInfo

class SportRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("sport_info_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    private fun getCachedSportInfo(sport: String): SportInfo? {
        val json = prefs.getString(sport, null)
        return if (json != null) gson.fromJson(json, SportInfo::class.java) else null
    }

    private fun cacheSportInfo(info: SportInfo) {
        prefs.edit().putString(info.sport, gson.toJson(info)).apply()
    }

    suspend fun getSportInfo(sportName: String): SportInfo? {
        val cached = getCachedSportInfo(sportName)

        return try {
            val response = RetrofitClient.apiService.getSportInfo(sportName)

            if (response.isSuccessful) {
                response.body()?.let { info ->
                    val entity = SportInfo(
                        sport = info.sport,
                        description = info.description,
                        latestNews = info.latestNews,
                        news = info.news,
                        rules = info.rules,
                        video = info.video
                    )
                    cacheSportInfo(entity)
                    return entity
                }
            }
            cached
        } catch (e: Exception) {
            cached
        }
    }
}