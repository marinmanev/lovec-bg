package bg.hunter.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import android.graphics.BitmapFactory
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// ---------- Navigation ----------
sealed interface Screen {
    data object Home : Screen
    data object Program : Screen
    data class SectionS(val id: Int) : Screen
    data class TopicS(val sectionId: Int, val idx: Int) : Screen
    data object PracticeMenu : Screen
    data class Quiz(val title: String, val items: List<QuizItem>, val exam: Boolean) : Screen
    data object ExamInfo : Screen
    data object About : Screen
    data object Atlas : Screen
    data object Credits : Screen
}

private val Green = Color(0xFF2E5E3A)
private val GreenLight = Color(0xFF5C8B5F)
private val Orange = Color(0xFFE07B24)
private val OkColor = Color(0xFF2E7D32)
private val BadColor = Color(0xFFC62828)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Content.load(this)
        setContent { App() }
    }
}

@Composable
fun App() {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) darkColorScheme(primary = Color(0xFF9CCB9F), secondary = Orange, primaryContainer = Color(0xFF1F3D27))
    else lightColorScheme(primary = Green, secondary = Orange, primaryContainer = Color(0xFFDCEBDC), surfaceVariant = Color(0xFFE8EFE4), surfaceContainerHighest = Color(0xFFE8EFE4), surfaceContainerHigh = Color(0xFFEEF2EA), surfaceContainer = Color(0xFFF1F4EE), surfaceContainerLow = Color(0xFFF5F7F2), surface = Color(0xFFFBFAF5), background = Color(0xFFFBFAF5))
    MaterialTheme(colorScheme = scheme) {
        val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
        val push: (Screen) -> Unit = { stack.add(it) }
        val pop: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
        val replace: (Screen) -> Unit = { stack[stack.lastIndex] = it }
        val current = stack.last()
        if (current !is Screen.Quiz) BackHandler(enabled = stack.size > 1) { pop() }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when (current) {
                Screen.Home -> HomeScreen(push)
                Screen.Program -> ProgramScreen(push, pop)
                is Screen.SectionS -> SectionScreen(current.id, push, pop)
                is Screen.TopicS -> TopicScreen(current.sectionId, current.idx, replace, pop)
                Screen.PracticeMenu -> PracticeMenu(push, pop)
                is Screen.Quiz -> key(current) { QuizScreen(current, pop) }
                Screen.ExamInfo -> ExamInfoScreen(push, pop)
                Screen.About -> AboutScreen(push, pop)
                Screen.Atlas -> AtlasScreen(push, pop)
                Screen.Credits -> CreditsScreen(pop)
            }
        }
    }
}

// ---------- Common UI ----------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Page(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 2, fontSize = 18.sp) },
                navigationIcon = {
                    if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
        content = content,
    )
}

@Composable
fun MenuCard(title: String, subtitle: String, emoji: String, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                Text(emoji, fontSize = 24.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ---------- Home ----------
@Composable
fun HomeScreen(push: (Screen) -> Unit) {
    val ctx = LocalContext.current
    val progress = remember { Progress(ctx) }
    val read = remember { progress.readTopics() }
    val totalTopics = Content.sections.sumOf { it.topics.size }
    val exams = remember { progress.exams() }
    val wrong = remember { progress.wrong() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(
            Modifier.fillMaxWidth().background(Green).statusBarsPadding().padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            Column {
                Text("🦌 Ловец БГ", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Теоретична подготовка за придобиване право на лов\nпо Приложение № 4 към чл. 12, ал. 2 от ППЗЛОД",
                    color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatBox("Прочетени теми", "${read.size}/$totalTopics", Modifier.weight(1f))
                    StatBox("Верни отговори", if (progress.answered == 0) "–" else "${progress.answeredOk * 100 / progress.answered}%", Modifier.weight(1f))
                    StatBox("Най-добър изпит", exams.maxOrNull()?.let { "$it/${Content.examSize}" } ?: "–", Modifier.weight(1f))
                }
            }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MenuCard("Учебна програма", "8 раздела, 40 учебни часа – уроци по всяка тема", "📖") { push(Screen.Program) }
            MenuCard("Атлас на дивеча", "${Content.allPhotos.size} снимки на ловни и защитени видове, схеми на следите", "🦊") { push(Screen.Atlas) }
            MenuCard("Упражнения", "Тестове по раздели и разпознаване на видове по снимка", "✏️") { push(Screen.PracticeMenu) }
            MenuCard("Изпит-симулация", "${Content.examSize} въпроса, 90 минути, нужни са поне 80 верни", "⏱️") {
                push(Screen.Quiz("Изпит-симулация", Content.buildExam(), exam = true))
            }
            if (wrong.isNotEmpty()) {
                MenuCard("Моите грешки", "${wrong.size} въпроса, на които сте сгрешили", "🎯") {
                    push(Screen.Quiz("Моите грешки", Content.prepare(Content.questions.filter { it.id in wrong }.shuffled()), exam = false))
                }
            }
            MenuCard("Как протича изпитът", "Теоретичен и практически изпит по ППЗЛОД", "📋") { push(Screen.ExamInfo) }
            MenuCard("За приложението", "Източници и важна информация", "ℹ️") { push(Screen.About) }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
fun StatBox(label: String, value: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.15f)).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

// ---------- Program ----------
private val romans = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII")

@Composable
fun ProgramScreen(push: (Screen) -> Unit, pop: () -> Unit) {
    val ctx = LocalContext.current
    val read = remember { Progress(ctx).readTopics() }
    Page("Учебна програма", pop) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(
                    "Програма за теоретично обучение на кандидати за придобиване право на лов – общо ${Content.sections.sumOf { it.hours }} учебни часа.",
                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(Content.sections) { s ->
                val done = s.topics.indices.count { "${s.id}:$it" in read }
                Card(Modifier.fillMaxWidth().clickable { push(Screen.SectionS(s.id)) }, shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("${romans[s.id - 1]}. ${s.title.uppercase()}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text("${s.topics.size} теми · ${s.hours} ч. · ${s.examCount} въпроса на изпита", fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { done.toFloat() / s.topics.size },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        )
                        Text("Прочетени: $done от ${s.topics.size}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun SectionScreen(id: Int, push: (Screen) -> Unit, pop: () -> Unit) {
    val s = Content.section(id)
    val ctx = LocalContext.current
    val read = remember { Progress(ctx).readTopics() }
    Page("${romans[id - 1]}. ${s.title}", pop) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Button(
                    onClick = {
                        push(Screen.Quiz("Тест: ${s.title}", Content.prepare(Content.questions.filter { it.section == id }.shuffled()), exam = false))
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("✏️  Тест по раздела (${Content.questions.count { it.section == id }} въпроса)") }
                Spacer(Modifier.height(6.dp))
            }
            itemsIndexed(s.topics) { i, t ->
                val isRead = "$id:$i" in read
                Card(Modifier.fillMaxWidth().clickable { push(Screen.TopicS(id, i)) }, shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}.", fontWeight = FontWeight.Bold, modifier = Modifier.width(30.dp), color = MaterialTheme.colorScheme.primary)
                        Text(t.title, Modifier.weight(1f))
                        if (isRead) Icon(Icons.Filled.CheckCircle, "Прочетено", tint = OkColor)
                    }
                }
            }
        }
    }
}

@Composable
fun TopicScreen(sectionId: Int, idx: Int, replace: (Screen) -> Unit, pop: () -> Unit) {
    val s = Content.section(sectionId)
    val t = s.topics[idx]
    val ctx = LocalContext.current
    LaunchedEffect(sectionId, idx) { Progress(ctx).markRead("$sectionId:$idx") }
    Page(t.title, pop) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp)) {
                Text("${romans[sectionId - 1]}. ${s.title} · тема ${idx + 1} от ${s.topics.size}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                t.photos.forEach { ph -> PhotoCard(ph) }
                t.illus.forEach { ph ->
                    Column(Modifier.padding(bottom = 14.dp)) {
                        AssetImage(ph.file, Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White), ContentScale.FillWidth)
                        Text("🎨 ${ph.caption}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                var trackShown = false
                t.body.forEach { line ->
                    LessonLine(line)
                    if (!trackShown && (t.track != null || t.trackPhotos.isNotEmpty()) && line.startsWith("Следи")) { Tracks(t); trackShown = true }
                }
                if (!trackShown && (t.track != null || t.trackPhotos.isNotEmpty())) {
                    Text("Следи", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                    Tracks(t)
                }
            }
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { replace(Screen.TopicS(sectionId, idx - 1)) }, enabled = idx > 0, modifier = Modifier.weight(1f)) { Text("‹ Предишна") }
                if (idx < s.topics.size - 1) Button(onClick = { replace(Screen.TopicS(sectionId, idx + 1)) }, modifier = Modifier.weight(1f)) { Text("Следваща ›") }
                else Button(onClick = pop, modifier = Modifier.weight(1f)) { Text("Готово ✓") }
            }
        }
    }
}

@Composable
fun LessonLine(line: String) {
    if (line.startsWith("- ")) {
        Row(Modifier.padding(start = 6.dp, bottom = 6.dp)) {
            Text("•", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, modifier = Modifier.width(16.dp))
            Text(line.removePrefix("- "), fontSize = 16.sp, lineHeight = 23.sp)
        }
    } else {
        val colon = line.indexOf(". ").takeIf { it in 1..30 && line.substring(0, it).none { c -> c == ',' } }
        val isHeading = colon != null && line.substring(0, colon).split(" ").size <= 3 && line.substring(0, colon).first().isUpperCase() && line.substring(0, colon).none { it.isDigit() }
        val warn = line.startsWith("Внимание")
        if (warn) {
            Text(
                line, fontSize = 15.sp, lineHeight = 22.sp,
                modifier = Modifier.padding(vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(Orange.copy(alpha = 0.15f)).padding(12.dp),
            )
        } else if (isHeading) {
            Text(line.substring(0, colon!!), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
            Text(line.substring(colon + 2), fontSize = 16.sp, lineHeight = 23.sp, modifier = Modifier.padding(bottom = 8.dp))
        } else {
            Text(line, fontSize = 16.sp, lineHeight = 23.sp, modifier = Modifier.padding(bottom = 8.dp))
        }
    }
}

// ---------- Practice ----------
@Composable
fun PracticeMenu(push: (Screen) -> Unit, pop: () -> Unit) {
    Page("Упражнения", pop) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                MenuCard("Всички въпроси", "${Content.questions.size} въпроса в случаен ред", "🎲") {
                    push(Screen.Quiz("Всички въпроси", Content.prepare(Content.questions.shuffled()), exam = false))
                }
            }
            if (Content.allPhotos.size >= 4) item {
                MenuCard("Разпознай вида", "20 снимки – кой вид е това?", "📷") {
                    push(Screen.Quiz("Разпознай вида", Content.photoQuiz(20), exam = false))
                }
            }
            item {
                MenuCard("Бърз тест", "20 случайни въпроса", "⚡") {
                    push(Screen.Quiz("Бърз тест", Content.prepare(Content.questions.shuffled().take(20)), exam = false))
                }
            }
            items(Content.sections) { s ->
                val n = Content.questions.count { it.section == s.id }
                MenuCard("${romans[s.id - 1]}. ${s.title}", "$n въпроса", "🌲") {
                    push(Screen.Quiz(s.title, Content.prepare(Content.questions.filter { it.section == s.id }.shuffled()), exam = false))
                }
            }
        }
    }
}

// ---------- Quiz / Exam ----------
@Composable
fun QuizScreen(screen: Screen.Quiz, pop: () -> Unit) {
    val ctx = LocalContext.current
    val progress = remember { Progress(ctx) }
    val items = screen.items
    val chosen = remember { mutableStateListOf<Int?>().apply { repeat(items.size) { add(null) } } }
    var index by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var reviewOnlyWrong by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    val totalSeconds = 90 * 60
    var secondsLeft by remember { mutableIntStateOf(totalSeconds) }

    fun finish() {
        if (finished) return
        finished = true
        if (screen.exam) {
            items.forEachIndexed { i, it -> chosen[i]?.let { c -> progress.recordAnswer(it.q.id, c == it.correct) } }
            progress.addExam(items.indices.count { chosen[it] == items[it].correct })
        }
    }

    if (screen.exam) {
        LaunchedEffect(Unit) {
            while (secondsLeft > 0 && !finished) {
                delay(1000); secondsLeft--
            }
            if (!finished) finish()
        }
    }

    BackHandler {
        if (finished || chosen.all { it == null }) pop() else confirmExit = true
    }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Прекратяване") },
            text = { Text("Сигурни ли сте, че искате да излезете? Отговорите в този тест няма да бъдат запазени като резултат.") },
            confirmButton = { TextButton(onClick = { confirmExit = false; pop() }) { Text("Изход") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Продължи") } },
        )
    }
    if (confirmFinish) {
        val unanswered = chosen.count { it == null }
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text("Предаване на теста") },
            text = { Text(if (unanswered > 0) "Имате $unanswered въпроса без отговор. Да предам ли теста?" else "Да предам ли теста за оценяване?") },
            confirmButton = { TextButton(onClick = { confirmFinish = false; finish() }) { Text("Предай") } },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text("Назад") } },
        )
    }

    if (finished && !reviewOnlyWrong && index >= 0) {
        ResultScreen(screen, items, chosen, onReview = { reviewOnlyWrong = true; index = 0 }, onClose = pop)
        return
    }

    // In review mode we step through the questions answered wrongly (or left blank).
    val visible: List<Int> = if (finished) items.indices.filter { chosen[it] != items[it].correct } else items.indices.toList()
    if (visible.isEmpty()) { LaunchedEffect(Unit) { reviewOnlyWrong = false }; return }
    val pos = index.coerceIn(0, visible.lastIndex)
    val qi = visible[pos]
    val item = items[qi]
    val answered = chosen[qi]
    val showFeedback = finished || (!screen.exam && answered != null)

    val title = when {
        finished -> "Преглед на грешките"
        screen.exam -> "Изпит · %d:%02d".format(secondsLeft / 60, secondsLeft % 60)
        else -> screen.title
    }
    Page(title, onBack = { if (finished) { reviewOnlyWrong = false } else if (chosen.all { it == null }) pop() else confirmExit = true }, actions = {
        if (screen.exam && !finished) TextButton(onClick = { confirmFinish = true }) { Text("Предай", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold) }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            LinearProgressIndicator(
                progress = { (pos + 1f) / visible.size },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.secondary,
            )
            if (screen.exam && !finished) QuestionStrip(items.size, qi, chosen) { index = it }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp)) {
                val sec = Content.section(item.q.section)
                Text("Въпрос ${pos + 1} от ${visible.size}" + if (item.image == null) " · ${romans[sec.id - 1]}. ${sec.title}" else "", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Text(item.q.text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp)
                item.image?.let { img ->
                    Spacer(Modifier.height(10.dp))
                    AssetImage(img, Modifier.fillMaxWidth().heightIn(max = 300.dp).clip(RoundedCornerShape(12.dp)), ContentScale.Crop)
                }
                Spacer(Modifier.height(16.dp))
                item.options.forEachIndexed { oi, opt ->
                    val isChosen = answered == oi
                    val bg = when {
                        showFeedback && oi == item.correct -> OkColor.copy(alpha = 0.15f)
                        showFeedback && isChosen -> BadColor.copy(alpha = 0.15f)
                        isChosen -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val border = when {
                        showFeedback && oi == item.correct -> OkColor
                        showFeedback && isChosen -> BadColor
                        isChosen -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(12.dp)).background(bg)
                            .border(1.5.dp, border, RoundedCornerShape(12.dp))
                            .clickable(enabled = !finished && (screen.exam || answered == null)) {
                                chosen[qi] = oi
                                if (!screen.exam) progress.recordAnswer(item.q.id, oi == item.correct)
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${"АБВГ"[oi]}", fontWeight = FontWeight.Bold, color = border, modifier = Modifier.width(26.dp))
                        Text(opt, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        if (showFeedback && oi == item.correct) Text("✓", color = OkColor, fontWeight = FontWeight.Bold)
                        if (showFeedback && isChosen && oi != item.correct) Text("✗", color = BadColor, fontWeight = FontWeight.Bold)
                    }
                }
                if (showFeedback) {
                    val ok = answered == item.correct
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background((if (ok) OkColor else BadColor).copy(alpha = 0.08f)).padding(14.dp)
                    ) {
                        Text(
                            when { answered == null -> "Без отговор"; ok -> "Вярно!"; else -> "Грешно" },
                            fontWeight = FontWeight.Bold, color = if (ok) OkColor else BadColor,
                        )
                        if (item.q.explanation.isNotBlank()) Text(item.q.explanation, fontSize = 15.sp, lineHeight = 21.sp, fontStyle = if (item.image != null) FontStyle.Italic else FontStyle.Normal)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { index = pos - 1 }, enabled = pos > 0, modifier = Modifier.weight(1f)) { Text("‹ Назад") }
                if (pos < visible.lastIndex) {
                    Button(onClick = { index = pos + 1 }, modifier = Modifier.weight(1f)) { Text("Напред ›") }
                } else if (finished) {
                    Button(onClick = { reviewOnlyWrong = false }, modifier = Modifier.weight(1f)) { Text("Към резултата") }
                } else {
                    Button(onClick = { if (screen.exam) confirmFinish = true else finish() }, modifier = Modifier.weight(1f)) { Text("Завърши") }
                }
            }
        }
    }
}

@Composable
fun QuestionStrip(count: Int, current: Int, chosen: List<Int?>, onPick: (Int) -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(current) { state.animateScrollToItem((current - 3).coerceAtLeast(0)) }
    LazyRow(state = state, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(count) { i ->
            val bg = when {
                i == current -> MaterialTheme.colorScheme.secondary
                chosen[i] != null -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val fg = if (i == current || chosen[i] != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            Box(Modifier.size(34.dp).clip(CircleShape).background(bg).clickable { onPick(i) }, contentAlignment = Alignment.Center) {
                Text("${i + 1}", color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun ResultScreen(screen: Screen.Quiz, items: List<QuizItem>, chosen: List<Int?>, onReview: () -> Unit, onClose: () -> Unit) {
    val correct = items.indices.count { chosen[it] == items[it].correct }
    val total = items.size
    val passMark = if (screen.exam) 80 else (total * 0.77).toInt().coerceAtLeast(1)
    val passed = correct >= passMark
    Page("Резултат", onClose) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (passed) "🏆" else "📚", fontSize = 56.sp)
                    Text("$correct / $total", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = if (passed) OkColor else BadColor)
                    Text(
                        if (screen.exam) (if (passed) "Издържан тест! (необходими са поне 80 верни отговора)" else "Неиздържан тест – необходими са поне 80 верни отговора.")
                        else "${correct * 100 / total.coerceAtLeast(1)}% верни отговори",
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (screen.exam) {
                item { Text("По раздели", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
                items(Content.sections) { s ->
                    val idx = items.indices.filter { items[it].q.section == s.id }
                    if (idx.isNotEmpty()) {
                        val ok = idx.count { chosen[it] == items[it].correct }
                        Row(Modifier.fillMaxWidth()) {
                            Text("${romans[s.id - 1]}. ${s.title}", Modifier.weight(1f), fontSize = 14.sp)
                            Text("$ok/${idx.size}", fontWeight = FontWeight.Bold, color = if (ok * 100 >= idx.size * 77) OkColor else BadColor)
                        }
                    }
                }
            }
            item {
                if (correct < total) Button(onClick = onReview, modifier = Modifier.fillMaxWidth()) { Text("Прегледай грешките (${total - correct})") }
                OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Към началото") }
            }
        }
    }
}

// ---------- Info ----------
@Composable
fun InfoText(vararg lines: String) {
    lines.forEach { LessonLine(it) }
}

@Composable
fun ExamInfoScreen(push: (Screen) -> Unit, pop: () -> Unit) {
    Page("Как протича изпитът", pop) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(18.dp)) {
            InfoText(
                "Кандидатстване. Заявление за курс се подава до 20 януари в ловното сдружение. Курсовете се провеждат от 15 февруари до 30 май (чл. 12 ППЗЛОД).",
                "Сесии. Редовна изпитна сесия от 1 юни до 30 юли и поправителна от 1 до 31 октомври. На една изпитна дата се допускат до 25 лица. Теоретичният и практическият изпит са в различни дни (чл. 15).",
                "Теоретичен изпит. Има три нива и за всяко следващо трябва да е издържано предходното (чл. 16):",
                "- Електронен тест – 104 въпроса за 90 минути. Издържал е кандидатът с поне 80 верни отговора (чл. 16а).",
                "- Писмен изпит – билет с 2 въпроса от програмата, 90 минути. Нужна е оценка поне добър 4 (чл. 16б).",
                "- Устен изпит – уточняващи въпроси по писмената работа, оценка „издържал“ или „неиздържал“ (чл. 16в).",
                "Разпределение на 104-те въпроса по раздели:",
                *Content.sections.map { "- ${romans[it.id - 1]}. ${it.title} – ${it.examCount} въпроса" }.toTypedArray(),
                "Практически изпит (чл. 17):",
                "- Стрелба по силует на дива свиня от 35 м – 10 изстрела с куршуми, нужни са поне 6 попадения.",
                "- Стрелба по асфалтови панички (скийт) от 7 позиции – 25 панички със сачми № 9 (2 мм), нужни са поне 12 попадения.",
                "Внимание: изпитната симулация в приложението следва структурата на истинския тест, но въпросите не са официалните изпитни въпроси на ИАГ.",
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = { push(Screen.Quiz("Изпит-симулация", Content.buildExam(), exam = true)) }, modifier = Modifier.fillMaxWidth()) {
                Text("Започни изпит-симулация")
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
fun AboutScreen(push: (Screen) -> Unit, pop: () -> Unit) {
    val ctx = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Изчистване на напредъка") },
            text = { Text("Ще бъдат изтрити прочетените теми, грешките и резултатите от изпитите.") },
            confirmButton = { TextButton(onClick = { Progress(ctx).reset(); confirm = false; pop() }) { Text("Изчисти") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Отказ") } },
        )
    }
    Page("За приложението", pop) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(18.dp)) {
            InfoText(
                "Предназначение. „Ловец БГ“ помага на кандидатите за придобиване право на лов да се подготвят за теоретичния изпит. Съдържанието следва Програмата за теоретично обучение по Приложение № 4 към чл. 12, ал. 2 от Правилника за прилагане на Закона за лова и опазване на дивеча (ППЗЛОД).",
                "Източници. Закон за лова и опазване на дивеча (ЗЛОД) и ППЗЛОД в сила към 2023 г. (последно изменение на правилника – ДВ, бр. 18 от 24.02.2023 г.), както и общоприета ловна литература.",
                "Внимание: приложението е помагало и не замества задължителния курс. Сроковете, нормите и санкциите могат да бъдат променени – проверявайте актуалните текстове на закона и указанията на ИАГ и вашето ловно сдружение.",
                "Снимки. Снимките и илюстрациите са от Wikimedia Commons, iNaturalist и Flickr под отворени лицензи (авторите са посочени в списъка по-долу). Схемите на следите са опростени и не са в мащаб.",
                "Работи изцяло офлайн. Напредъкът се пази само на това устройство.",
            )
            Spacer(Modifier.height(16.dp))
            if (Content.credits.isNotEmpty()) {
                OutlinedButton(onClick = { push(Screen.Credits) }, modifier = Modifier.fillMaxWidth()) { Text("Автори и лицензи на снимките") }
                Spacer(Modifier.height(8.dp))
            }
            OutlinedButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) { Text("Изчисти напредъка") }
            Spacer(Modifier.height(8.dp))
            Text("Версия 1.3", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}


// ---------- Images ----------
private val bitmapCache = HashMap<String, ImageBitmap?>()

@Composable
fun AssetImage(file: String, modifier: Modifier, scale: ContentScale = ContentScale.Fit) {
    val ctx = LocalContext.current
    val bmp = remember(file) {
        bitmapCache.getOrPut(file) {
            runCatching { ctx.assets.open("img/$file").use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
        }
    }
    if (bmp != null) Image(bmp, contentDescription = null, modifier = modifier, contentScale = scale)
}

@Composable
fun PhotoCard(ph: Photo) {
    Column(Modifier.padding(bottom = 14.dp)) {
        AssetImage(ph.file, Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(14.dp)), ContentScale.Crop)
        Row(Modifier.padding(top = 4.dp)) {
            Text(ph.caption, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("  ${ph.sci}", fontStyle = FontStyle.Italic, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun Tracks(t: Topic) {
    t.trackPhotos.forEach { ph ->
        Column(Modifier.padding(vertical = 8.dp)) {
            AssetImage(ph.file, Modifier.fillMaxWidth().heightIn(max = 340.dp).clip(RoundedCornerShape(12.dp)), ContentScale.Crop)
            Text("📷 ${ph.caption}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    t.track?.let { TrackImage(it) }
}

@Composable
fun TrackImage(file: String) {
    Column(Modifier.padding(vertical = 8.dp)) {
        AssetImage(file, Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)), ContentScale.FillWidth)
        Text("Схема на отпечатъка и следовата пътека (опростена, не е в мащаб)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun AtlasScreen(push: (Screen) -> Unit, pop: () -> Unit) {
    val list = Content.allPhotos
    Page("Атлас на дивеча", pop) { pad ->
        LazyVerticalGrid(
            GridCells.Fixed(2), Modifier.padding(pad),
            contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            gridItems(list) { (ph, topicIdx) ->
                val protected = topicIdx >= Content.section(1).topics.indexOfFirst { it.title == "Мечка" }
                Card(Modifier.clickable { push(Screen.TopicS(1, topicIdx)) }, shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Box {
                        AssetImage(ph.file, Modifier.fillMaxWidth().aspectRatio(1f), ContentScale.Crop)
                        if (protected) Text(
                            "защитен", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(6.dp).clip(RoundedCornerShape(6.dp)).background(BadColor).padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Column(Modifier.padding(8.dp)) {
                        Text(ph.caption, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                        Text(ph.sci, fontStyle = FontStyle.Italic, fontSize = 12.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun CreditsScreen(pop: () -> Unit) {
    Page("Автори на снимките", pop) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Text("Снимките и илюстрациите са от Wikimedia Commons, iNaturalist и Flickr под отворени лицензи (Creative Commons или обществено достояние). Те са намалени по размер.", fontSize = 13.sp) }
            items(Content.credits) { c ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AssetImage(c.file, Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)), ContentScale.Crop)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("${c.caption} (${c.sci})", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Автор: ${c.author.ifBlank { "неизвестен" }} · ${c.license}", fontSize = 12.sp)
                        Text(c.page, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
