package com.myankey.ime

import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

enum class KeyboardMode {
    MYANGLISH,
    MYANMAR_UNICODE,
    ENGLISH
}

class BurmeseKeyboardService : InputMethodService() {

    private var mode: KeyboardMode = KeyboardMode.MYANGLISH
    private var isShifted: Boolean = false
    private val composingBuffer = StringBuilder()
    private var lastCommittedWord: String = ""

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var learningRepo: UserLearningRepository

    private lateinit var rootView: View
    private lateinit var candidateContainer: LinearLayout
    private lateinit var modeBadge: TextView

    override fun onCreate() {
        super.onCreate()
        learningRepo = UserLearningRepository(UserLearningDatabase.getInstance(applicationContext))
    }

    override fun onCreateInputView(): View {
        rootView = layoutInflater.inflate(R.layout.keyboard_view, null)
        candidateContainer = rootView.findViewById(R.id.candidate_container)
        modeBadge = rootView.findViewById(R.id.mode_indicator)

        rootView.findViewById<Button>(R.id.btn_globe).setOnClickListener {
            cycleLanguageMode()
        }
        rootView.findViewById<Button>(R.id.btn_backspace).setOnClickListener {
            handleBackspace()
        }
        rootView.findViewById<Button>(R.id.btn_space).setOnClickListener {
            handleSpace()
        }
        rootView.findViewById<Button>(R.id.btn_enter).setOnClickListener {
            handleEnter()
        }

        wireLetterKeys()
        updateModeUi()
        updateCandidates()
        return rootView
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        composingBuffer.clear()
        lastCommittedWord = ""
        updateCandidates()
    }

    private fun cycleLanguageMode() {
        commitComposingIfNeeded()
        mode = when (mode) {
            KeyboardMode.MYANGLISH -> KeyboardMode.MYANMAR_UNICODE
            KeyboardMode.MYANMAR_UNICODE -> KeyboardMode.ENGLISH
            KeyboardMode.ENGLISH -> KeyboardMode.MYANGLISH
        }
        updateModeUi()
        updateCandidates()
    }

    private fun updateModeUi() {
        if (!::modeBadge.isInitialized) return
        modeBadge.text = when (mode) {
            KeyboardMode.MYANGLISH -> "MYANGLISH"
            KeyboardMode.MYANMAR_UNICODE -> "MY (UNICODE)"
            KeyboardMode.ENGLISH -> "EN (QWERTY)"
        }
        refreshKeyLabels()
    }

    fun onCharacterKey(ch: String) {
        val ic = currentInputConnection ?: return
        if (mode == KeyboardMode.MYANGLISH && ch.length == 1 && ch[0].isLetter()) {
            composingBuffer.append(ch.lowercase())
            ic.setComposingText(composingBuffer.toString(), 1)
            updateCandidates()
        } else {
            commitComposingIfNeeded()
            val out = if (isShifted && mode == KeyboardMode.ENGLISH) ch.uppercase() else ch
            ic.commitText(out, 1)
        }
    }

    private fun commitWordWithLearning(word: String, appendSpace: Boolean) {
        val ic = currentInputConnection ?: return
        val out = if (appendSpace) "$word " else word
        ic.commitText(out, 1)

        val prev = lastCommittedWord
        lastCommittedWord = word.trim()
        serviceScope.launch(Dispatchers.IO) {
            learningRepo.recordSelection(prev, lastCommittedWord)
        }
        composingBuffer.clear()
        updateCandidates()
    }

    private fun handleSpace() {
        val ic = currentInputConnection ?: return
        if (mode == KeyboardMode.MYANGLISH && composingBuffer.isNotEmpty()) {
            val ranked = getRankedCandidates(composingBuffer.toString())
            val top = ranked.firstOrNull()?.text ?: composingBuffer.toString()
            commitWordWithLearning(top, appendSpace = true)
        } else {
            ic.commitText(" ", 1)
        }
    }

    private fun handleBackspace() {
        val ic = currentInputConnection ?: return
        if (composingBuffer.isNotEmpty()) {
            composingBuffer.deleteCharAt(composingBuffer.length - 1)
            if (composingBuffer.isEmpty()) {
                ic.setComposingText("", 0)
            } else {
                ic.setComposingText(composingBuffer.toString(), 1)
            }
            updateCandidates()
        } else {
            ic.deleteSurroundingText(1, 0)
        }
    }

    private fun handleEnter() {
        val ic = currentInputConnection ?: return
        commitComposingIfNeeded()
        ic.commitText("\n", 1)
        lastCommittedWord = ""
        updateCandidates()
    }

    private fun commitComposingIfNeeded() {
        if (composingBuffer.isNotEmpty()) {
            val ranked = getRankedCandidates(composingBuffer.toString())
            val top = ranked.firstOrNull()?.text ?: composingBuffer.toString()
            commitWordWithLearning(top, appendSpace = false)
        }
    }

    private fun getRankedCandidates(raw: String): List<PhoneticCandidate> {
        val base = MyanglishTransliterator.transliterate(raw)
        val unigramCounts = learningRepo.cachedUnigrams
        val bigramCounts = learningRepo.cachedBigrams[lastCommittedWord].orEmpty()
        return base.map { cand ->
            val uBoost = (unigramCounts[cand.text] ?: 0) * 3
            val bBoost = (bigramCounts[cand.text] ?: 0) * 5
            cand.copy(score = cand.score + uBoost.coerceAtMost(24) + bBoost.coerceAtMost(20))
        }.sortedByDescending { it.score }
    }

    private fun updateCandidates() {
        if (!::candidateContainer.isInitialized) return
        candidateContainer.removeAllViews()

        if (composingBuffer.isNotEmpty() && mode == KeyboardMode.MYANGLISH) {
            val candidates = getRankedCandidates(composingBuffer.toString())
            for (candidate in candidates) {
                addSuggestionChip(candidate.text) {
                    commitWordWithLearning(candidate.text, appendSpace = true)
                }
            }
        } else {
            val nextWords = BigramPredictor.predictNext(
                prevWord = lastCommittedWord,
                mode = mode,
                learnedBigrams = learningRepo.cachedBigrams,
                learnedUnigrams = learningRepo.cachedUnigrams
            )
            for (word in nextWords) {
                addSuggestionChip(word) {
                    commitWordWithLearning(word, appendSpace = true)
                }
            }
        }
    }

    private fun addSuggestionChip(label: String, onClick: () -> Unit) {
        val chip = TextView(this).apply {
            text = label
            textSize = 15f
            setPadding(28, 12, 28, 12)
            setOnClickListener { onClick() }
        }
        candidateContainer.addView(chip)
    }

    private data class KeyMapping(
        val viewId: Int,
        val en: String,
        val myNormal: String,
        val myShift: String
    )

    private val keyMappings = listOf(
        KeyMapping(R.id.key_q, "q", "ဆ", "ဈ"),
        KeyMapping(R.id.key_w, "w", "တ", "ဝ"),
        KeyMapping(R.id.key_e, "e", "န", "ဣ"),
        KeyMapping(R.id.key_r, "r", "မ", "၎"),
        KeyMapping(R.id.key_t, "t", "အ", "ဤ"),
        KeyMapping(R.id.key_y, "y", "ပ", "၌"),
        KeyMapping(R.id.key_u, "u", "က", "ဥ"),
        KeyMapping(R.id.key_i, "i", "င", "၍"),
        KeyMapping(R.id.key_o, "o", "သ", "ဿ"),
        KeyMapping(R.id.key_p, "p", "စ", "ဏ"),
        KeyMapping(R.id.key_a, "a", "ေ", "ဗ"),
        KeyMapping(R.id.key_s, "s", "ျ", "ှ"),
        KeyMapping(R.id.key_d, "d", "ိ", "ီ"),
        KeyMapping(R.id.key_f, "f", "်", "္"),
        KeyMapping(R.id.key_g, "g", "ါ", "ွ"),
        KeyMapping(R.id.key_h, "h", "့", "ံ"),
        KeyMapping(R.id.key_j, "j", "ြ", "ဲ"),
        KeyMapping(R.id.key_k, "k", "ု", "ဒ"),
        KeyMapping(R.id.key_l, "l", "ူ", "ဓ"),
        KeyMapping(R.id.key_semi, ";", "း", "ဂ"),
        KeyMapping(R.id.key_z, "z", "ဖ", "ဇ"),
        KeyMapping(R.id.key_x, "x", "ထ", "ဌ"),
        KeyMapping(R.id.key_c, "c", "ခ", "ဃ"),
        KeyMapping(R.id.key_v, "v", "လ", "ဠ"),
        KeyMapping(R.id.key_b, "b", "ဘ", "ဦ"),
        KeyMapping(R.id.key_n, "n", "ည", "ဉ"),
        KeyMapping(R.id.key_m, "m", "ာ", "ရ"),
        KeyMapping(R.id.key_dot, ".", "ယ", "၏")
    )

    private fun refreshKeyLabels() {
        for (m in keyMappings) {
            val btn = rootView.findViewById<Button>(m.viewId) ?: continue
            btn.text = when (mode) {
                KeyboardMode.MYANMAR_UNICODE -> if (isShifted) m.myShift else m.myNormal
                KeyboardMode.ENGLISH -> if (isShifted) m.en.uppercase() else m.en
                KeyboardMode.MYANGLISH -> if (isShifted) m.en.uppercase() else m.en
            }
        }
    }

    private fun wireLetterKeys() {
        rootView.findViewById<Button>(R.id.btn_shift)?.setOnClickListener {
            isShifted = !isShifted
            refreshKeyLabels()
        }
        rootView.findViewById<Button>(R.id.btn_period)?.setOnClickListener {
            onCharacterKey(if (mode == KeyboardMode.ENGLISH) "." else "။")
        }
        for (m in keyMappings) {
            rootView.findViewById<Button>(m.viewId)?.setOnClickListener {
                val out = when (mode) {
                    KeyboardMode.MYANMAR_UNICODE -> if (isShifted) m.myShift else m.myNormal
                    KeyboardMode.ENGLISH -> if (isShifted) m.en.uppercase() else m.en
                    KeyboardMode.MYANGLISH -> m.en
                }
                onCharacterKey(out)
                if (isShifted) {
                    isShifted = false
                    refreshKeyLabels()
                }
            }
        }
        refreshKeyLabels()
    }
}
