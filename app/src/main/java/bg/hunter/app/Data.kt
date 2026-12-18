package bg.hunter.app

import android.content.Context
import org.json.JSONObject

data class Photo(val file: String, val caption: String, val sci: String)
data class Credit(val file: String, val caption: String, val sci: String, val author: String, val license: String, val page: String)

data class Topic(val title: String, val body: List<String>, val photos: List<Photo> = emptyList(), val track: String? = null, val trackPhotos: List<Photo> = emptyList(), val illus: List<Photo> = emptyList())

data class Section(
    val id: Int,
    val title: String,
    val hours: Int,
    val examCount: Int,
    val topics: List<Topic>,
)

data class Question(
    val id: Int,
    val section: Int,
    val text: String,
    /** answers[0] is the correct one in the source data */
    val answers: List<String>,
    val explanation: String,
)

/** A question prepared for one quiz run: answers shuffled, correct index remembered. */
data class QuizItem(val q: Question, val options: List<String>, val correct: Int, val image: String? = null)

object Content {
    lateinit var sections: List<Section>
    lateinit var questions: List<Question>
    var credits: List<Credit> = emptyList()

    /** All photos of section I with the index of the topic they belong to. */
    val allPhotos: List<Pair<Photo, Int>> get() = section(1).topics.flatMapIndexed { i, t -> t.photos.map { it to i } }

    /** "Which species is this?" questions built from the photos. Uses negative ids so they don't mix with the text bank. */
    fun photoQuiz(n: Int = 20): List<QuizItem> {
        val all = allPhotos.map { it.first }
        return all.shuffled().take(n).mapIndexed { i, p ->
            val wrong = all.filter { it.caption != p.caption }.map { it.caption }.distinct().shuffled().take(3)
            val opts = (wrong + p.caption).shuffled()
            QuizItem(Question(-1 - i, 1, "Кой вид е на снимката?", listOf(p.caption) + wrong, "${p.caption} (${p.sci})"), opts, opts.indexOf(p.caption), image = p.file)
        }
    }

    fun load(ctx: Context) {
        if (::sections.isInitialized) return
        val json = ctx.assets.open("content.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(json)
        val sArr = root.getJSONArray("sections")
        sections = (0 until sArr.length()).map { i ->
            val s = sArr.getJSONObject(i)
            val tArr = s.getJSONArray("topics")
            Section(
                id = s.getInt("id"),
                title = s.getString("title"),
                hours = s.getInt("hours"),
                examCount = s.getInt("exam"),
                topics = (0 until tArr.length()).map { j ->
                    val t = tArr.getJSONObject(j)
                    val b = t.getJSONArray("body")
                    val ph = t.optJSONArray("photos")
                    Topic(
                        t.getString("title"),
                        (0 until b.length()).map { b.getString(it) },
                        if (ph == null) emptyList() else (0 until ph.length()).map {
                            val o = ph.getJSONObject(it); Photo(o.getString("f"), o.getString("cap"), o.getString("sci"))
                        },
                        t.optString("track").ifBlank { null },
                        t.optJSONArray("trackPhotos")?.let { tp ->
                            (0 until tp.length()).map { val o = tp.getJSONObject(it); Photo(o.getString("f"), o.getString("cap"), o.getString("sci")) }
                        } ?: emptyList(),
                        t.optJSONArray("illus")?.let { tp ->
                            (0 until tp.length()).map { val o = tp.getJSONObject(it); Photo(o.getString("f"), o.getString("cap"), o.getString("sci")) }
                        } ?: emptyList(),
                    )
                },
            )
        }
        val cArr = root.optJSONArray("credits")
        credits = if (cArr == null) emptyList() else (0 until cArr.length()).map {
            val o = cArr.getJSONObject(it)
            Credit(o.getString("f"), o.getString("cap"), o.getString("sci"), o.optString("author"), o.optString("license"), o.optString("page"))
        }
        val qArr = root.getJSONArray("questions")
        questions = (0 until qArr.length()).map { i ->
            val q = qArr.getJSONObject(i)
            val a = q.getJSONArray("a")
            Question(
                id = q.getInt("id"),
                section = q.getInt("s"),
                text = q.getString("q"),
                answers = (0 until a.length()).map { a.getString(it) },
                explanation = q.optString("e"),
            )
        }
    }

    fun section(id: Int) = sections.first { it.id == id }

    fun prepare(list: List<Question>): List<QuizItem> = list.map { q ->
        val order = q.answers.indices.shuffled()
        QuizItem(q, order.map { q.answers[it] }, order.indexOf(0))
    }

    /** Exam built as in чл. 16а ППЗЛОД: fixed number of questions per section, 104 in total. */
    fun buildExam(): List<QuizItem> = prepare(
        sections.flatMap { s -> questions.filter { it.section == s.id }.shuffled().take(s.examCount) }
    )

    val examSize get() = sections.sumOf { it.examCount }
}

/** Local progress: read topics, wrongly answered questions, exam history. */
class Progress(ctx: Context) {
    private val p = ctx.getSharedPreferences("progress", Context.MODE_PRIVATE)

    fun topicKey(sectionId: Int, idx: Int) = "$sectionId:$idx"

    fun readTopics(): Set<String> = p.getStringSet("read", emptySet())!!.toSet()
    fun markRead(key: String) {
        p.edit().putStringSet("read", readTopics() + key).apply()
    }

    fun wrong(): Set<Int> = p.getStringSet("wrong", emptySet())!!.map { it.toInt() }.toSet()
    fun recordAnswer(qid: Int, correct: Boolean) {
        if (qid < 0) return
        val w = wrong()
        val nw = if (correct) w - qid else w + qid
        p.edit().putStringSet("wrong", nw.map { it.toString() }.toSet())
            .putInt("answered", p.getInt("answered", 0) + 1)
            .putInt("answeredOk", p.getInt("answeredOk", 0) + if (correct) 1 else 0)
            .apply()
    }

    val answered get() = p.getInt("answered", 0)
    val answeredOk get() = p.getInt("answeredOk", 0)

    fun exams(): List<Int> = p.getString("exams", "")!!.split(",").filter { it.isNotBlank() }.map { it.toInt() }
    fun addExam(score: Int) {
        p.edit().putString("exams", (exams() + score).takeLast(20).joinToString(",")).apply()
    }

    fun reset() = p.edit().clear().apply()
}
