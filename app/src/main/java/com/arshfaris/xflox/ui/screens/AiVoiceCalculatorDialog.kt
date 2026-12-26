package com.arshfaris.xflox.ui.screens

import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.arshfaris.xflox.ai.AiCalculationResult
import com.arshfaris.xflox.ai.XaiSupportService
import com.arshfaris.xflox.ui.theme.CosmicBgBottom
import com.arshfaris.xflox.ui.theme.CosmicBgMid
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurface
import com.arshfaris.xflox.ui.theme.GlassSurfaceElevated
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonDanger
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Pure Kotlin deterministic arithmetic + English/Hindi/Hinglish voice math normalizer.
 * Used for instant offline touch keypad calculations and as a reliable fallback when offline.
 */
object SmartMathEvaluator {

    data class OfflineSolution(
        val expression: String,
        val numericValue: Double,
        val formattedResult: String,
        val spokenSummary: String,
        val explanation: String
    )

    private val numberWords = mapOf(
        "zero" to 0.0, "shunya" to 0.0, "sunya" to 0.0,
        "one" to 1.0, "ek" to 1.0,
        "two" to 2.0, "do" to 2.0,
        "three" to 3.0, "teen" to 3.0,
        "four" to 4.0, "char" to 4.0, "chaar" to 4.0,
        "five" to 5.0, "paanch" to 5.0, "panch" to 5.0,
        "six" to 6.0, "chhah" to 6.0, "chhe" to 6.0, "che" to 6.0,
        "seven" to 7.0, "saat" to 7.0, "sat" to 7.0,
        "eight" to 8.0, "aath" to 8.0, "ath" to 8.0,
        "nine" to 9.0, "nau" to 9.0,
        "ten" to 10.0, "das" to 10.0,
        "eleven" to 11.0, "gyarah" to 11.0,
        "twelve" to 12.0, "barah" to 12.0,
        "fifteen" to 15.0, "pandrah" to 15.0,
        "twenty" to 20.0, "bees" to 20.0,
        "twenty five" to 25.0, "pachis" to 25.0, "pachchis" to 25.0,
        "thirty" to 30.0, "tees" to 30.0,
        "forty" to 40.0, "chalis" to 40.0,
        "fifty" to 50.0, "pachas" to 50.0, "pachaas" to 50.0,
        "sixty" to 60.0, "saath" to 60.0,
        "seventy" to 70.0, "sattar" to 70.0,
        "eighty" to 80.0, "assi" to 80.0,
        "ninety" to 90.0, "nabbe" to 90.0
    )

    private val scaleWords = mapOf(
        "hundred" to 100.0, "sau" to 100.0, "so" to 100.0,
        "thousand" to 1000.0, "hazar" to 1000.0, "hazaar" to 1000.0,
        "lakh" to 100000.0, "lac" to 100000.0,
        "crore" to 10000000.0
    )

    private val complexPromptKeywords = listOf(
        "kilo", "kg", "gram", "litre", "liter", "dozen", "darjan", "rupaye", "rupees", "rs",
        "gst", "tax", "discount", "emi", "interest", "byaj", "profit", "loss", "average",
        "chawal", "doodh", "petrol", "diesel", "bill", "salary", "rent", "hisab", "hisaab"
    )

    fun isComplexWordProblem(rawQuery: String): Boolean {
        val lower = rawQuery.lowercase(Locale.US)
        return complexPromptKeywords.any { keyword ->
            Regex("\\b${Regex.escape(keyword)}\\b").containsMatchIn(lower)
        }
    }

    fun formatNumber(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "Error"
        val bd = BigDecimal.valueOf(value).setScale(8, RoundingMode.HALF_UP).stripTrailingZeros()
        val clean = if (bd.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else bd
        return if (clean.scale() <= 0) {
            DecimalFormat("#,##0").format(clean)
        } else {
            DecimalFormat("#,##0.########").format(clean)
        }
    }

    /**
     * Converts pure arithmetic expressions or straightforward spoken math ("250 plus 18 percent",
     * "25 guna 4", "1000 ka 15 percent") into a normalized mathematical formula string.
     * Returns null if the string cannot be cleanly reduced to a pure numeric expression.
     */
    fun normalizeSpokenMathToExpression(raw: String): String? {
        var text = raw.trim()
            .replace(",", "")
            .replace("₹", "")
            .replace("$", "")
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
        if (text.isBlank()) return null

        // Handle explicit "X ka Y%" / "Y% of X"
        val kaMatch = Regex(
            "^(.+?)\\s+(?:ka|ke|ki|का)\\s+([0-9]+(?:\\.[0-9]+)?)\\s*(?:%|percent|pratishat|प्रतिशत)$",
            RegexOption.IGNORE_CASE
        ).find(text)
        if (kaMatch != null) {
            val baseExpr = normalizeSpokenMathToExpression(kaMatch.groupValues[1]) ?: return null
            val pct = kaMatch.groupValues[2]
            return "($baseExpr)*($pct/100)"
        }

        val ofMatch = Regex(
            "^([0-9]+(?:\\.[0-9]+)?)\\s*(?:%|percent|pratishat|प्रतिशत)\\s+(?:of)\\s+(.+?)$",
            RegexOption.IGNORE_CASE
        ).find(text)
        if (ofMatch != null) {
            val pct = ofMatch.groupValues[1]
            val baseExpr = normalizeSpokenMathToExpression(ofMatch.groupValues[2]) ?: return null
            return "($baseExpr)*($pct/100)"
        }

        text = text.lowercase(Locale.US)
            .replace("divided by", " / ")
            .replace("multiplied by", " * ")
            .replace("multiply by", " * ")
            .replace("times", " * ")
            .replace("into", " * ")
            .replace("guna", " * ")
            .replace("गुणा", " * ")
            .replace("divide", " / ")
            .replace("bhag", " / ")
            .replace("bata", " / ")
            .replace("भाग", " / ")
            .replace("plus", " + ")
            .replace("jodo", " + ")
            .replace("jod", " + ")
            .replace("aur", " + ")
            .replace("add", " + ")
            .replace("जोड़ो", " + ")
            .replace("जोड़", " + ")
            .replace("minus", " - ")
            .replace("ghatao", " - ")
            .replace("ghatana", " - ")
            .replace("subtract", " - ")
            .replace("kam", " - ")
            .replace("घटाओ", " - ")
            .replace("pratishat", "%")
            .replace("percentage", "%")
            .replace("percent", "%")
            .replace("प्रतिशत", "%")
            .replace("point", ".")
            .replace("dashamlav", ".")
            .replace("equals", "")
            .replace("kitna hua", "")
            .replace("kitna hoga", "")
            .replace("total", "")
            .replace("calculate", "")
            .replace("=", "")

        // Handle "25 x 4" when x is isolated between digits/parens
        text = text.replace(Regex("(?<=[0-9)])\\s*x\\s*(?=[0-9(])"), " * ")

        // Replace basic Hindi/English number words + scale words
        val tokens = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null
        val rebuilt = StringBuilder()
        var i = 0
        while (i < tokens.size) {
            val t = tokens[i]
            val twoWord = if (i + 1 < tokens.size) "$t ${tokens[i + 1]}" else ""
            val wordNum = numberWords[twoWord]?.also { i++ } ?: numberWords[t]
            if (wordNum != null) {
                var value = wordNum
                while (i + 1 < tokens.size && scaleWords.containsKey(tokens[i + 1])) {
                    value *= scaleWords.getValue(tokens[i + 1])
                    i++
                }
                rebuilt.append(
                    if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
                )
            } else {
                val scaleOnly = scaleWords[t]
                if (scaleOnly != null && rebuilt.isNotEmpty() && rebuilt.last().isDigit()) {
                    // e.g. "2 sau" -> multiply trailing number? Easier: rewrite "* 100"
                    rebuilt.append("*").append(scaleOnly.toLong())
                } else {
                    rebuilt.append(t)
                }
            }
            i++
        }

        val compact = rebuilt.toString().replace(Regex("\\s+"), "")
        if (compact.isBlank()) return null
        // Validate allowed math characters only
        if (!compact.all { it.isDigit() || it in charArrayOf('+', '-', '*', '/', '%', '(', ')', '.') }) {
            return null
        }
        return compact
    }

    /**
     * Evaluates a clean math formula strictly. Returns null on syntax errors or division by zero.
     */
    fun evaluateExpression(rawExpression: String): Double? {
        val expr = normalizeSpokenMathToExpression(rawExpression) ?: return null
        return runCatching { Parser(expr).parse() }.getOrNull()
            ?.takeIf { !it.isNaN() && !it.isInfinite() }
    }

    fun trySolveOffline(rawQuery: String): OfflineSolution? {
        val clean = rawQuery.trim()
        if (clean.isBlank()) return null
        val normalized = normalizeSpokenMathToExpression(clean) ?: return null
        val value = runCatching { Parser(normalized).parse() }.getOrNull()
            ?.takeIf { !it.isNaN() && !it.isInfinite() }
            ?: return null
        val formatted = formatNumber(value)
        val prettyExpr = normalized
            .replace("*", " × ")
            .replace("/", " ÷ ")
            .replace("+", " + ")
            .replace("-", " - ")
            .replace("  ", " ")
            .trim()
        return OfflineSolution(
            expression = prettyExpr,
            numericValue = value,
            formattedResult = formatted,
            spokenSummary = "Total $formatted",
            explanation = "$prettyExpr = $formatted"
        )
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parse(): Double {
            val result = parseAddSub()
            require(pos == src.length) { "Unexpected token at index $pos" }
            return result
        }

        private fun parseAddSub(): Double {
            var left = parseMulDiv()
            while (pos < src.length) {
                val op = src[pos]
                if (op != '+' && op != '-') break
                pos++
                val rightStart = pos
                val rhsTerm = parseMulDivPercentRaw()
                left = if (rhsTerm.hadTrailingPercent) {
                    val delta = left * (rhsTerm.rawPercentBase / 100.0)
                    if (op == '+') left + delta else left - delta
                } else {
                    if (op == '+') left + rhsTerm.value else left - rhsTerm.value
                }
                if (pos == rightStart) throw IllegalArgumentException("Expected operand")
            }
            return left
        }

        private data class TermEval(val value: Double, val hadTrailingPercent: Boolean, val rawPercentBase: Double)

        private fun parseMulDivPercentRaw(): TermEval {
            // Check simple "number%" before mul/div so 2500 + 18% computes 2500 + 450,
            // while 2500 + 18% * 2 still evaluates left-to-right cleanly.
            var left = parseUnaryWithPercentFlag()
            if (pos >= src.length || (src[pos] != '*' && src[pos] != '/')) {
                return left
            }
            var acc = left.value
            while (pos < src.length && (src[pos] == '*' || src[pos] == '/')) {
                val op = src[pos++]
                val rhs = parseUnary()
                acc = if (op == '*') acc * rhs else {
                    require(rhs != 0.0) { "Division by zero" }
                    acc / rhs
                }
            }
            return TermEval(acc, hadTrailingPercent = false, rawPercentBase = 0.0)
        }

        private fun parseMulDiv(): Double {
            var left = parseUnary()
            while (pos < src.length && (src[pos] == '*' || src[pos] == '/')) {
                val op = src[pos++]
                val rhs = parseUnary()
                left = if (op == '*') left * rhs else {
                    require(rhs != 0.0) { "Division by zero" }
                    left / rhs
                }
            }
            return left
        }

        private fun parseUnary(): Double = parseUnaryWithPercentFlag().value

        private fun parseUnaryWithPercentFlag(): TermEval {
            var sign = 1.0
            while (pos < src.length && (src[pos] == '+' || src[pos] == '-')) {
                if (src[pos] == '-') sign = -sign
                pos++
            }
            val base = parsePrimary()
            var value = sign * base
            if (pos < src.length && src[pos] == '%') {
                pos++
                val pctBase = value
                value /= 100.0
                return TermEval(value, hadTrailingPercent = true, rawPercentBase = pctBase)
            }
            return TermEval(value, hadTrailingPercent = false, rawPercentBase = 0.0)
        }

        private fun parsePrimary(): Double {
            if (pos < src.length && src[pos] == '(') {
                pos++
                val inner = parseAddSub()
                require(pos < src.length && src[pos] == ')') { "Missing closing parenthesis" }
                pos++
                return inner
            }
            val start = pos
            var dotSeen = false
            while (pos < src.length) {
                val ch = src[pos]
                if (ch.isDigit()) {
                    pos++
                } else if (ch == '.' && !dotSeen) {
                    dotSeen = true
                    pos++
                } else {
                    break
                }
            }
            require(pos > start) { "Expected number at index $start" }
            return src.substring(start, pos).toDouble()
        }
    }
}

private data class CalcHistoryEntry(
    val id: Long,
    val expression: String,
    val resultText: String,
    val spokenSummary: String,
    val explanation: String
)

@Composable
fun AiVoiceCalculatorDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val xaiService = remember { XaiSupportService() }

    var expressionInput by remember { mutableStateOf("") }
    var displayedResult by remember { mutableStateOf("0") }
    var displayedBreakdown by remember {
        mutableStateOf("Type numbers, tap keys, or press the Mic button to speak your calculation.")
    }
    var lastSpokenText by remember { mutableStateOf("") }
    var isSolving by remember { mutableStateOf(false) }
    var voiceReplyEnabled by remember { mutableStateOf(true) }
    var isTtsReady by remember { mutableStateOf(false) }
    var ttsInstance by remember { mutableStateOf<TextToSpeech?>(null) }
    val history = remember { mutableStateListOf<CalcHistoryEntry>() }

    DisposableEffect(context) {
        var localTts: TextToSpeech? = null
        localTts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val tts = localTts
                if (tts != null) {
                    val indianLocale = Locale.forLanguageTag("en-IN")
                    val res = tts.setLanguage(indianLocale)
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts.setLanguage(Locale.US)
                    }
                    tts.setSpeechRate(1.02f)
                    isTtsReady = true
                }
            }
        }
        ttsInstance = localTts
        onDispose {
            runCatching { localTts?.stop() }
            runCatching { localTts?.shutdown() }
            ttsInstance = null
        }
    }

    val speakOut: (String) -> Unit = { textToSpeak ->
        val clean = textToSpeak.trim()
        if (clean.isNotBlank() && voiceReplyEnabled && isTtsReady) {
            runCatching {
                ttsInstance?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "xflox_calc_${System.currentTimeMillis()}")
            }
        }
    }

    val recordAndPresentResult: (AiCalculationResult) -> Unit = { res ->
        displayedResult = res.resultText.ifBlank { "0" }
        displayedBreakdown = res.explanation.ifBlank { "${res.expression} = ${res.resultText}" }
        lastSpokenText = res.spokenSummary.ifBlank { "Total ${res.resultText}" }
        history.add(
            0,
            CalcHistoryEntry(
                id = System.nanoTime(),
                expression = res.expression,
                resultText = displayedResult,
                spokenSummary = lastSpokenText,
                explanation = displayedBreakdown
            )
        )
        if (history.size > 15) {
            history.removeAt(history.lastIndex)
        }
        speakOut(lastSpokenText)
    }

    val solveQuery: (String, Boolean) -> Unit = { rawQuery, preferAiForWords ->
        val query = rawQuery.trim()
        if (query.isNotBlank() && !isSolving) {
            val shouldTryOfflineFirst = !preferAiForWords && !SmartMathEvaluator.isComplexWordProblem(query)
            val offlineResult = if (shouldTryOfflineFirst) SmartMathEvaluator.trySolveOffline(query) else null

            if (offlineResult != null) {
                expressionInput = offlineResult.expression
                recordAndPresentResult(
                    AiCalculationResult(
                        expression = offlineResult.expression,
                        resultText = offlineResult.formattedResult,
                        spokenSummary = offlineResult.spokenSummary,
                        explanation = offlineResult.explanation
                    )
                )
            } else {
                isSolving = true
                displayedBreakdown = "Calculating with XAI..."
                scope.launch {
                    val aiResult = xaiService.solveCalculatorQuery(query)
                    isSolving = false
                    aiResult.onSuccess { solved ->
                        expressionInput = solved.expression.ifBlank { query }
                        recordAndPresentResult(solved)
                    }.onFailure { err ->
                        val fallback = SmartMathEvaluator.trySolveOffline(query)
                        if (fallback != null) {
                            expressionInput = fallback.expression
                            recordAndPresentResult(
                                AiCalculationResult(
                                    expression = fallback.expression,
                                    resultText = fallback.formattedResult,
                                    spokenSummary = fallback.spokenSummary,
                                    explanation = "${fallback.explanation} (Offline mode)"
                                )
                            )
                        } else {
                            displayedBreakdown = err.message ?: "Unable to solve that expression."
                        }
                    }
                }
            }
        }
    }

    val voiceInputLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val spoken = matches?.firstOrNull()?.trim().orEmpty()
        if (spoken.isNotBlank()) {
            expressionInput = spoken
            val offlineDirect = if (!SmartMathEvaluator.isComplexWordProblem(spoken)) {
                SmartMathEvaluator.trySolveOffline(spoken)
            } else {
                null
            }
            if (offlineDirect != null) {
                expressionInput = offlineDirect.expression
                recordAndPresentResult(
                    AiCalculationResult(
                        expression = offlineDirect.expression,
                        resultText = offlineDirect.formattedResult,
                        spokenSummary = offlineDirect.spokenSummary,
                        explanation = offlineDirect.explanation
                    )
                )
            } else {
                solveQuery(spoken, true)
            }
        }
    }

    val launchVoiceRecognizer: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your calculation (e.g. 2500 plus 18 percent)")
        }
        runCatching {
            voiceInputLauncher.launch(intent)
        }.onFailure {
            Toast.makeText(context, "Voice recognition not available on this device", Toast.LENGTH_SHORT).show()
        }
    }

    val appendKey: (String) -> Unit = { token ->
        when (token) {
            "C" -> {
                expressionInput = ""
                displayedResult = "0"
                displayedBreakdown = "Cleared. Type or speak a calculation."
                lastSpokenText = ""
                runCatching { ttsInstance?.stop() }
            }
            "⌫" -> {
                if (expressionInput.isNotEmpty()) {
                    expressionInput = expressionInput.dropLast(1)
                }
            }
            "( )" -> {
                val opens = expressionInput.count { it == '(' }
                val closes = expressionInput.count { it == ')' }
                val lastChar = expressionInput.trimEnd().lastOrNull()
                expressionInput += if (opens > closes && (lastChar?.isDigit() == true || lastChar == ')' || lastChar == '%')) {
                    ")"
                } else {
                    "("
                }
            }
            "=" -> {
                solveQuery(expressionInput, false)
            }
            else -> {
                expressionInput += token
                val live = SmartMathEvaluator.trySolveOffline(expressionInput)
                if (live != null) {
                    displayedResult = live.formattedResult
                    displayedBreakdown = live.explanation
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF050814), CosmicBgMid, Color(0xFF0D0820))
                    )
                )
                .safeDrawingPadding()
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(NeonCyan.copy(alpha = 0.25f), NeonMagenta.copy(alpha = 0.22f))))
                            .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Calculate,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI Voice Calculator",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Speak or tap • Writes steps & speaks answer",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            voiceReplyEnabled = !voiceReplyEnabled
                            if (!voiceReplyEnabled) {
                                runCatching { ttsInstance?.stop() }
                            }
                        },
                        modifier = Modifier.testTag("calc_tts_toggle")
                    ) {
                        Icon(
                            imageVector = if (voiceReplyEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = if (voiceReplyEnabled) "Mute spoken answers" else "Enable spoken answers",
                            tint = if (voiceReplyEnabled) NeonMint else TextSecondary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("calc_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close calculator",
                            tint = TextPrimary
                        )
                    }
                }

                // Result & Step-by-Step Breakdown Screen
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = GlassSurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.55f), NeonMagenta.copy(alpha = 0.45f)))
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = expressionInput.ifBlank { "Ready" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (lastSpokenText.isNotBlank()) {
                                Surface(
                                    onClick = {
                                        if (!voiceReplyEnabled) voiceReplyEnabled = true
                                        speakOut(lastSpokenText)
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    color = NeonMint.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("calc_speak_answer_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Speak answer aloud",
                                            tint = NeonMint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Speak",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = NeonMint
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End
                        ) {
                            if (isSolving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.5.dp,
                                    color = NeonCyan
                                )
                            } else {
                                Text(
                                    text = "= $displayedResult",
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 34.sp
                                    ),
                                    color = NeonCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("calc_result_text")
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 88.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = displayedBreakdown,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary.copy(alpha = 0.88f),
                                modifier = Modifier.testTag("calc_explanation_text")
                            )
                        }
                    }
                }

                // Voice + Natural Math Query Input Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = expressionInput,
                        onValueChange = { expressionInput = it },
                        placeholder = {
                            Text(
                                text = "Speak or type (e.g. 2500 + 18%)",
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { solveQuery(expressionInput, true) }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = GlassBorderLight,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = NeonCyan
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("calc_query_input")
                    )

                    Surface(
                        onClick = launchVoiceRecognizer,
                        shape = CircleShape,
                        color = NeonMagenta.copy(alpha = 0.22f),
                        border = BorderStroke(1.2.dp, NeonMagenta),
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("calc_mic_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Speak calculation by voice",
                                tint = NeonMagenta,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Button(
                        onClick = { solveQuery(expressionInput, true) },
                        enabled = expressionInput.isNotBlank() && !isSolving,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyan,
                            contentColor = CosmicBgBottom
                        ),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("calc_ai_solve_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Solve with AI",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Recent History Strip
                if (history.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(history, key = { it.id }) { item ->
                            Surface(
                                onClick = {
                                    expressionInput = item.expression
                                    displayedResult = item.resultText
                                    displayedBreakdown = item.explanation
                                    lastSpokenText = item.spokenSummary
                                    speakOut(item.spokenSummary)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = GlassSurface,
                                border = BorderStroke(1.dp, GlassBorderLight),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = "${item.expression} = ${item.resultText}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Touch Calculator Keypad (5 rows x 4 columns)
                val keypadRows = listOf(
                    listOf("C", "( )", "%", "÷"),
                    listOf("7", "8", "9", "×"),
                    listOf("4", "5", "6", "-"),
                    listOf("1", "2", "3", "+"),
                    listOf("0", ".", "⌫", "=")
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    keypadRows.forEach { rowKeys ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowKeys.forEach { key ->
                                CalculatorKeypadButton(
                                    label = key,
                                    onClick = { appendKey(key) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalculatorKeypadButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isEquals = label == "="
    val isClear = label == "C"
    val isBackspace = label == "⌫"
    val isOperator = label in listOf("÷", "×", "-", "+", "%", "( )")

    val bgColor = when {
        isEquals -> NeonCyan
        isClear -> NeonDanger.copy(alpha = 0.22f)
        isOperator -> Color(0xFF13223D)
        isBackspace -> NeonOrange.copy(alpha = 0.16f)
        else -> GlassSurface
    }
    val borderColor = when {
        isEquals -> NeonCyan
        isClear -> NeonDanger.copy(alpha = 0.55f)
        isOperator -> NeonCyan.copy(alpha = 0.45f)
        isBackspace -> NeonOrange.copy(alpha = 0.45f)
        else -> GlassBorderLight
    }
    val textColor = when {
        isEquals -> CosmicBgBottom
        isClear -> NeonDanger
        isBackspace -> NeonOrange
        isOperator -> NeonCyan
        else -> TextPrimary
    }

    val safeTag = when (label) {
        "( )" -> "parens"
        "⌫" -> "backspace"
        "÷" -> "div"
        "×" -> "mul"
        "+" -> "plus"
        "-" -> "minus"
        "%" -> "percent"
        "=" -> "equals"
        "." -> "dot"
        else -> label.lowercase(Locale.US)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 54.dp)
            .testTag("calc_key_$safeTag")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 12.dp)
        ) {
            if (isBackspace) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = "Backspace",
                    tint = textColor,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = if (isEquals || isOperator || isClear) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = textColor
                )
            }
        }
    }
}
