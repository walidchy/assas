package ma.assas.app.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ma.assas.core.questions.QuestionBank
import ma.assas.core.questions.QuestionPicker

/** Loads the bundled question bank once and hands out a picker for the quiz. */
class QuestionRepository(private val context: Context) {

    private val lock = Mutex()
    private var picker: QuestionPicker? = null

    suspend fun picker(): QuestionPicker = lock.withLock {
        picker ?: QuestionPicker(loadBank()).also { picker = it }
    }

    private suspend fun loadBank(): QuestionBank = withContext(Dispatchers.IO) {
        try {
            val assets = context.assets
            val texts = assets.list(DIR).orEmpty()
                .filter { it.endsWith(".json") }
                .map { name -> assets.open("$DIR/$name").bufferedReader().use { it.readText() } }
            QuestionBank.of(texts)
        } catch (e: Exception) {
            // Arithmetic is generated in code, so the guard still works without the bank.
            Log.e(TAG, "Question bank could not be read", e)
            QuestionBank.EMPTY
        }
    }

    private companion object {
        const val DIR = "questions"
        const val TAG = "Assas"
    }
}
