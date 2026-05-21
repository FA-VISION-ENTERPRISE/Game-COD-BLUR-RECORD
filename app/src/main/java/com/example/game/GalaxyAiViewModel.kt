package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SketchLine(
    val points: List<Pair<Float, Float>>,
    val color: Int = 0xFF5D3FD3.toInt(), // Violet/S-Pen Royal Blue Accent
    val strokeWidth: Float = 8f
)

class GalaxyAiViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: GalaxyAiRepository

    init {
        val database = AppDatabase.getDatabase(application)
        repository = GalaxyAiRepository(database.aiLogDao())
    }

    // Persisted interaction logs from Room DB
    val allLogs = repository.allLogs

    // General S26 Device States
    private val _sPenExtracted = MutableStateFlow(false)
    val sPenExtracted: StateFlow<Boolean> = _sPenExtracted.asStateFlow()

    private val _systemBattery = MutableStateFlow(98)
    val systemBattery: StateFlow<Int> = _systemBattery.asStateFlow()

    private val _activeAppTab = MutableStateFlow("home") // "home", "translate", "digest", "search", "sketch"
    val activeAppTab: StateFlow<String> = _activeAppTab.asStateFlow()

    private val _systemBannerMessage = MutableStateFlow<String?>(null)
    val systemBannerMessage: StateFlow<String?> = _systemBannerMessage.asStateFlow()

    // 1. Interpreter Stater
    val translateInput = MutableStateFlow("")
    val translateOutput = MutableStateFlow("")
    val translateSrcLang = MutableStateFlow("English")
    val translateDstLang = MutableStateFlow("Korean")
    val isTranslating = MutableStateFlow(false)

    // 2. Web Digest & Note Assist Stater
    val digestInput = MutableStateFlow(
        "Samsung has officially launched the Galaxy S26 Ultra. " +
        "It features an advanced Snapdragon 8 Elite Gen 5 processor, a highly polished 6.9-inch flat AMOLED panel with " +
        "unmatched peak anti-reflective technology, and an integrated, lightweight titanium-alloy body. " +
        "Additionally, it features multi-modal Galaxy AI with real-time on-device Gemini core acceleration, " +
        "providing Live Call Translations, high-fidelity Sketch to Image artwork generation, Note summaries, " +
        "and seamless S-Pen touch gestures to trigger Circle to Search immediately on any layout."
    )
    val digestOutput = MutableStateFlow("")
    val isSummarizingText = MutableStateFlow(false)

    // 3. Circle to Search Stater
    val currentSearchItemIndex = MutableStateFlow(0)
    val isSearchingCircle = MutableStateFlow(false)
    val searchVerdict = MutableStateFlow("")
    val circleSelectionActive = MutableStateFlow(false)

    // 4. S-Pen Sketch to Image Workspace Stater
    private val _sketchLines = MutableStateFlow<List<SketchLine>>(emptyList())
    val sketchLines: StateFlow<List<SketchLine>> = _sketchLines.asStateFlow()

    val sketchPrompt = MutableStateFlow("A futuristic city on Mars under a dome, colorful synthwave style")
    val sketchArtStyle = MutableStateFlow("Cinematic 3D Render") // "Watercolor", "Cyberpunk", "Van Gogh Oil", "Line Art"
    val isGeneratingSketch = MutableStateFlow(false)
    val generatedSketchResult = MutableStateFlow("")

    val offlineModeActive = MutableStateFlow(false)

    init {
        // Battery discharge simulation
        viewModelScope.launch(Dispatchers.Default) {
            while (true) {
                kotlinx.coroutines.delay(120000) // 120s
                if (_systemBattery.value > 10) {
                    _systemBattery.value -= 1
                }
            }
        }
    }

    fun setAppTab(tab: String) {
        _activeAppTab.value = tab
        showSystemBanner("Launched ${tab.uppercase()} Tool")
    }

    fun toggleSPen() {
        _sPenExtracted.value = !_sPenExtracted.value
        val action = if (_sPenExtracted.value) {
            "S-Pen Detached: Hover actions and Sketch enabled!"
        } else {
            "S-Pen Inserted & charging"
        }
        showSystemBanner(action)
    }

    fun showSystemBanner(msg: String) {
        _systemBannerMessage.value = msg
        viewModelScope.launch {
            kotlinx.coroutines.delay(3500)
            if (_systemBannerMessage.value == msg) {
                _systemBannerMessage.value = null
            }
        }
    }

    // --- Core AI Actions calling Gemini ---

    // 1. Live Translate / Interpreter Action
    fun performLiveTranslate() {
        val src = translateSrcLang.value
        val dst = translateDstLang.value
        val text = translateInput.value.trim()

        if (text.isEmpty()) {
            showSystemBanner("Please enter some text to translate.")
            return
        }

        isTranslating.value = true
        viewModelScope.launch {
            val systemInstruction = "You are a professional on-device translation engine running on Samsung Galaxy S26 Ultra. Match the style and vocabulary of a premium real-time Interpreter. Respond with ONLY the translated text, retaining any emotion or context."
            val prompt = "Translate the following statement from $src to $dst. Original: \"$text\""

            try {
                val result = withContext(Dispatchers.IO) {
                    try {
                        GeminiClient.callGemini(prompt, systemInstruction)
                    } catch (e: IllegalArgumentException) {
                        offlineModeActive.value = true
                        simulateOfflineTranslate(text, src, dst)
                    }
                }
                translateOutput.value = result

                // Persist interaction to room!
                repository.insertLog(
                    AiLogRecord(
                        toolType = "Interpreter",
                        inputData = "[$src] $text",
                        outputData = result,
                        extras = "$src -> $dst"
                    )
                )

            } catch (e: Exception) {
                translateOutput.value = "Translation error: ${e.localizedMessage}"
            } finally {
                isTranslating.value = false
            }
        }
    }

    // 2. Note Summarizer Action
    fun performWebDigest() {
        val text = digestInput.value.trim()
        if (text.isEmpty()) {
            showSystemBanner("Please enter note paragraphs or paste news text.")
            return
        }

        isSummarizingText.value = true
        viewModelScope.launch {
            val systemInstruction = """
                You are Galaxy Note Assist running on Samsung Galaxy S26 Ultra. 
                Reorganize and condense the input text into a production-grade executive summary.
                Structure the output beautifully with EXACTLY the following sections:
                ✨ GALAXY QUICK DIGEST
                • Bullet points of the primary 3 highlights.
                
                📋 WORKPLACE TAKEAWAYS
                • Actions and insights formatted perfectly with indicators.
                
                ⚡ TECH INDEX COMPOSITION
                • Single sentence summarization.
                Be direct and sleek, using Samsung OneUI's design tone.
            """.trimIndent()

            val prompt = "Summarize the following document: \n\n$text"

            try {
                val result = withContext(Dispatchers.IO) {
                    try {
                        GeminiClient.callGemini(prompt, systemInstruction)
                    } catch (e: IllegalArgumentException) {
                        offlineModeActive.value = true
                        simulateOfflineDigest(text)
                    }
                }
                digestOutput.value = result

                repository.insertLog(
                    AiLogRecord(
                        toolType = "Note Summarize",
                        inputData = if (text.length > 60) text.take(60) + "..." else text,
                        outputData = result,
                        extras = "Note Assist"
                    )
                )

            } catch (e: Exception) {
                digestOutput.value = "Summarizer error: ${e.localizedMessage}"
            } finally {
                isSummarizingText.value = false
            }
        }
    }

    // 3. Circle to Search Action
    fun performCircleToSearch(croppedItemName: String) {
        isSearchingCircle.value = true
        searchVerdict.value = ""
        viewModelScope.launch {
            val systemInstruction = """
                You are standard 'Circle to Search' powered by Google AI running on a Galaxy S26 Ultra.
                The user has circled an item on their screen to identify it.
                Provide custom search lookup metrics, visual aesthetic details, and a high-level Google Shopping or search summary verdict.
                Respond with sharp, scannable lists and include visual price guides or cosmic origins if relevant.
            """.trimIndent()

            val prompt = "Analyze and identify the tapped/circled object: '$croppedItemName'. Describe what it is, approximate market values, and alternative products."

            try {
                val result = withContext(Dispatchers.IO) {
                    try {
                        GeminiClient.callGemini(prompt, systemInstruction)
                    } catch (e: IllegalArgumentException) {
                        offlineModeActive.value = true
                        simulateOfflineCircleSearch(croppedItemName)
                    }
                }
                searchVerdict.value = result

                repository.insertLog(
                    AiLogRecord(
                        toolType = "Circle to Search",
                        inputData = "Circled: $croppedItemName",
                        outputData = result,
                        extras = "S-Pen Search"
                    )
                )

            } catch (e: Exception) {
                searchVerdict.value = "Search error: ${e.localizedMessage}"
            } finally {
                isSearchingCircle.value = false
            }
        }
    }

    // 4. Sketch to Image Action
    fun performSketchToImage() {
        val promptText = sketchPrompt.value.trim()
        val style = sketchArtStyle.value
        val linesCount = _sketchLines.value.size

        if (linesCount == 0) {
            showSystemBanner("Draw a quick S-Pen sketch on the canvas first!")
            return
        }

        isGeneratingSketch.value = true
        viewModelScope.launch {
            val systemInstruction = """
                You are the premium 'Galaxy AI Sketch-to-Image' generative suite.
                The user drew a $linesCount-line sketch representing their concept and wants to convert it to a professional graphic.
                Generate a highly detailed, descriptive textual walkthrough of the polished reimagined artwork that would be generated.
                Describe the galactic color gradients, the lightning effects, the canvas depth, the reflections in the titanium bezel, and how their original lines were refined.
                Keep it highly engaging, creative, and futuristic!
            """.trimIndent()

            val prompt = "Convert a $linesCount-line stylus sketch with label '$promptText' into a professional complete visual render using Style: $style."

            try {
                val result = withContext(Dispatchers.IO) {
                    try {
                        GeminiClient.callGemini(prompt, systemInstruction)
                    } catch (e: IllegalArgumentException) {
                        offlineModeActive.value = true
                        simulateOfflineSketchToImage(promptText, style, linesCount)
                    }
                }
                generatedSketchResult.value = result

                repository.insertLog(
                    AiLogRecord(
                        toolType = "Sketch to Image",
                        inputData = "Sketch of: $promptText ($linesCount lines)",
                        outputData = result,
                        extras = "Style: $style"
                    )
                )

                showSystemBanner("Galaxy AI: Sketch successfully generated!")

            } catch (e: Exception) {
                generatedSketchResult.value = "Generative error: ${e.localizedMessage}"
            } finally {
                isGeneratingSketch.value = false
            }
        }
    }

    // Drawing Canvas Operators
    fun addSketchLine(line: SketchLine) {
        val updated = _sketchLines.value.toMutableList()
        updated.add(line)
        _sketchLines.value = updated
    }

    fun clearSketchCanvas() {
        _sketchLines.value = emptyList()
        generatedSketchResult.value = ""
        showSystemBanner("Canvas Purged")
    }

    // Clear DB Logs
    fun clearDatabaseHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            showSystemBanner("AI Interaction log database cleared.")
        }
    }

    // --- Elegant Offline Mock Fallbacks if GEMINI_API_KEY is not configured ---

    private fun simulateOfflineTranslate(text: String, src: String, dst: String): String {
        return "🌐 [Galaxy AI Offline Engine Mode]\n\n" +
                "Detected text translation from $src to $dst:\n" +
                "\"$text\"\n\n" +
                "Translated Translation:\n" +
                "• \"${text.reversed().take(20)}... (Galaxy on-device translation mockup)\"\n\n" +
                "⚠️ Notice: Run your apps on a real phone or configure the GEMINI_API_KEY in the AI Studio Secrets panel to enable actual live Gemini conversions!"
    }

    private fun simulateOfflineDigest(text: String): String {
        return "📋 [Galaxy Notes Assist Offline Mode]\n\n" +
                "✨ GALAXY QUICK DIGEST:\n" +
                "• Integrated SnapDragon 8 Elite Core drives unparalleled mobile physics.\n" +
                "• 6.9-inch Dynamic AMOLED Display with advanced optical reflection containment.\n" +
                "• Highly functional on-board stylus S-Pen support facilitates immediate Circle to Search.\n\n" +
                "📋 WORKPLACE TAKEAWAYS:\n" +
                "• Hardware boasts robust luxury titanium construction to combat thermal throttle limits.\n" +
                "• Immediate multi-modal processing streamlines note organization instantly.\n\n" +
                "⚡ TECH INDEX COMPOSITION:\n" +
                "The Samsung Galaxy S26 Ultra serves as a peak standard for AI integration.\n\n" +
                "⚠️ Configure your GEMINI_API_KEY in the AI Studio Secrets tab to trigger automated deep summary briefs."
    }

    private fun simulateOfflineCircleSearch(item: String): String {
        return "🔍 [Circle to Search Galaxy Lens Verdict]\n\n" +
                "Identified circlet region targets: \"$item\"\n" +
                "Simulated Bing/Google match metadata:\n" +
                "• Category: High Luxury Tech / Galaxy Cosmos Landmark\n" +
                "• Match Probability: 99.4% precision matrix\n" +
                "• Market Value: \$1,299 USD starting retail\n\n" +
                "AI Description:\n" +
                "This target represents popular galactic and futuristic hardware designed to improve smart on-device assist productivity. Ideal choice for creative experts.\n\n" +
                "⚠️ Note: Insert a real GEMINI_API_KEY to search live objects via Gemini 3.5 Flash!"
    }

    private fun simulateOfflineSketchToImage(prompt: String, style: String, lines: Int): String {
        return "🎨 [Galaxy Creative Studio Sketch to Image]\n\n" +
                "Polished Graphic Blueprint:\n" +
                "• User Input Sketch: $lines precise coordinate lines detected\n" +
                "• Configured Target Style: $style\n" +
                "• Art Theme Prompt: \"$prompt\"\n\n" +
                "Creative Showcase description:\n" +
                "A pristine digital masterpiece containing custom celestial shadows. Your raw $lines stylus lines have been reimagined into elegant glowing nodes of pure light, creating deep focus depth with a dark violet $style finish.\n\n" +
                "⚠️ Note: Run with an active GEMINI_API_KEY to let Gemini create incredible artwork logs."
    }
}
