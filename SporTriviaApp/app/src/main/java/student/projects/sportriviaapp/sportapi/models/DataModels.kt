package student.projects.sportriviaapp.sportapi.models

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class Question(
    val id: Int,
    val category: String,
    val difficulty: String,
    val text: String,
    val correctAnswer: String,
    val options: List<String>
) : Parcelable {

    val optionA: String get() = options.getOrNull(0) ?: ""
    val optionB: String get() = options.getOrNull(1) ?: ""
    val optionC: String get() = options.getOrNull(2) ?: ""
    val optionD: String get() = options.getOrNull(3) ?: ""
}

data class VerifyResponse(
    val isCorrect: Boolean, val correctAnswer: String
)

data class AnswerRequest(
    val questionId: Int, val userAnswer: String
)

data class GameRequest(
    val category: String?,
    val difficulty: String?,
    val numberOfQuestions: Int = 5,
    val answers: List<AnswerRequest>?
)

data class GameResult(
    val score: Int, val totalQuestions: Int, val category: String, val difficulty: String
)

data class SportInfo(
    val sport: String,
    val description: String,
    val latestNews: String,
    val rules: String,
    val news: String,
    val video: String
)