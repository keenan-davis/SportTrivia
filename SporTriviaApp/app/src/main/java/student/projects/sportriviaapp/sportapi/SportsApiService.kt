package student.projects.sportriviaapp.sportapi

import retrofit2.Response
import retrofit2.http.*
import student.projects.sportriviaapp.sportapi.models.AnswerRequest
import student.projects.sportriviaapp.sportapi.models.GameRequest
import student.projects.sportriviaapp.sportapi.models.GameResult
import student.projects.sportriviaapp.sportapi.models.Question
import student.projects.sportriviaapp.sportapi.models.SportInfo
import student.projects.sportriviaapp.sportapi.models.VerifyResponse

interface SportsApiService {

    // Get all sports
    @GET("api/sports")
    suspend fun getAllSports(): List<SportResponse>

    // Get all questions
    @GET("api/questions")
    suspend fun getAllQuestions(): List<Question>

    // Get question by ID
    @GET("api/questions/{id}")
    suspend fun getQuestionById(@Path("id") id: Int): Question

    // Get filtered questions
    @GET("api/questions/filter")
    suspend fun getFilteredQuestions(
        @Query("category") category: String?,
        @Query("difficulty") difficulty: String?,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 3000
    ): FilteredQuestionsResponse

    // Verify answer
    @POST("api/questions/verify")
    suspend fun verifyAnswer(@Body answerRequest: AnswerRequest): VerifyResponse

    // Play game
    @POST("api/questions/game")
    suspend fun playGame(@Body request: GameRequest): GameResult

    // Get news for a sport
    @GET("api/news/{sport}")
    suspend fun getSportInfo(@Path("sport") sport: String): Response<SportInfo>
}

data class SportResponse(
    val name: String,
    val newsEndpoint: String,
    val rulesEndpoint: String,
    val questionsEndpoint: String
)

data class FilteredQuestionsResponse(
    val totalAvailable: Int,
    val page: Int,
    val pageSize: Int,
    val questions: List<Question>
)

