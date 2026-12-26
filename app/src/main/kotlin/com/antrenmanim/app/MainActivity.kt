package com.antrenmanim.app

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.antrenmanim.app.ai.GeminiCloudAnalyzer
import com.antrenmanim.app.ai.GeminiNanoAnalyzer
import com.antrenmanim.app.ai.SecureApiKeyStore
import com.antrenmanim.app.mineru.MinerULocalClient
import com.antrenmanim.app.pdf.PdfDocumentExtractor
import com.antrenmanim.app.widget.WidgetStateStore
import com.antrenmanim.data.engine.ProgressionSuggestion
import com.antrenmanim.data.engine.StreakCalculator
import com.antrenmanim.data.local.AntrenmanimDatabase
import com.antrenmanim.data.repository.DayWithExercises
import com.antrenmanim.data.repository.ExercisePerformanceSummary
import com.antrenmanim.data.repository.ExerciseProgressPoint
import com.antrenmanim.data.repository.WorkoutRepository
import com.antrenmanim.data.settings.AppSettings
import com.antrenmanim.data.settings.SettingsDataStore
import com.antrenmanim.parser.MinerUOutputParser
import com.antrenmanim.parser.WorkoutPdfParser
import com.antrenmanim.parser.ai.AnalysisDiscrepancy
import com.antrenmanim.parser.ai.AnalysisSourceLabel
import com.antrenmanim.parser.ai.HybridWorkoutAnalyzer
import com.antrenmanim.parser.model.ConfidenceLevel
import com.antrenmanim.parser.model.ParsedDay
import com.antrenmanim.parser.model.ParsedExercise
import com.antrenmanim.parser.model.ParsedProgram
import com.antrenmanim.timer.WorkoutTimerEngine
import com.antrenmanim.ui.AntrenmanimRootApp
import com.antrenmanim.ui.screens.WorkoutSummaryData
import com.antrenmanim.ui.theme.AntrenmanimTheme
import com.antrenmanim.ui.theme.GymColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        val db = AntrenmanimDatabase.getInstance(applicationContext)
        val repository = WorkoutRepository(db)
        val settingsStore = SettingsDataStore(applicationContext)
        val pdfExtractor = PdfDocumentExtractor(applicationContext)
        val secureKeyStore = SecureApiKeyStore(applicationContext)
        val nanoAnalyzer = GeminiNanoAnalyzer()
        val hybridAnalyzer = HybridWorkoutAnalyzer()
        val minerUParser = MinerUOutputParser()

        setContent {
            AntrenmanimTheme {
                val scope = rememberCoroutineScope()

                val programs by repository.observePrograms().collectAsStateWithLifecycle(initialValue = emptyList())
                val todayWorkout by repository.observeTodayWorkout(settingsStore.selectedDayIdFlow).collectAsStateWithLifecycle(initialValue = null)
                val streakSummary by repository.observeStreakSummary().collectAsStateWithLifecycle(
                    initialValue = StreakCalculator.calculate(emptyList())
                )
                val completedWeekdays by repository.observeCompletedWeekdays().collectAsStateWithLifecycle(initialValue = emptySet())
                val sessions by repository.observeAllSessions().collectAsStateWithLifecycle(initialValue = emptyList())
                val loggedExerciseNames by repository.observeLoggedExerciseNames().collectAsStateWithLifecycle(initialValue = emptyList())
                val settings by settingsStore.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
                val timerState by WorkoutTimerEngine.state.collectAsStateWithLifecycle()

                var isExtractingPdf by remember { mutableStateOf(false) }
                var draftProgram by remember { mutableStateOf<ParsedProgram?>(null) }
                var draftFileName by remember { mutableStateOf<String?>(null) }
                var duplicateProgramName by remember { mutableStateOf<String?>(null) }
                var isManualDraft by remember { mutableStateOf(false) }
                var editingProgramId by remember { mutableStateOf<Long?>(null) }
                var draftInitialDayIndex by remember { mutableIntStateOf(0) }
                var draftAnalysisSource by remember { mutableStateOf(AnalysisSourceLabel.RULE_BASED) }
                var draftStatusNotice by remember { mutableStateOf<String?>(null) }
                var draftDiscrepancies by remember { mutableStateOf<List<AnalysisDiscrepancy>>(emptyList()) }
                var nanoStatusText by remember { mutableStateOf("Kontrol ediliyor...") }
                var hasCloudKey by remember { mutableStateOf(secureKeyStore.hasApiKey()) }
                var maskedCloudKey by remember { mutableStateOf(secureKeyStore.maskedKeyPreview()) }
                var mineruTestStatus by remember { mutableStateOf<String?>(null) }
                var importToken by remember { mutableIntStateOf(0) }

                LaunchedEffect(Unit) {
                    nanoStatusText = nanoAnalyzer.checkNanoStatusLabel()
                }

                var selectedProgramDays by remember { mutableStateOf<List<DayWithExercises>>(emptyList()) }
                var lastPerformances by remember { mutableStateOf<Map<String, ExercisePerformanceSummary>>(emptyMap()) }
                var daySuggestions by remember { mutableStateOf<Map<Long, ProgressionSuggestion>>(emptyMap()) }
                var selectedExerciseSeries by remember { mutableStateOf<List<ExerciseProgressPoint>>(emptyList()) }
                var lastSummary by remember { mutableStateOf<WorkoutSummaryData?>(null) }

                // Android 13+ bildirim izni (arka plan zamanlayıcısı için)
                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { _ -> }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                // Widget verisini canlı güncel tut
                LaunchedEffect(todayWorkout, streakSummary.currentStreakDays) {
                    WidgetStateStore.pushUpdate(
                        context = applicationContext,
                        dayTitle = todayWorkout?.dayTitle ?: "Program ekle",
                        programName = todayWorkout?.programName ?: "Antrenmanım",
                        exerciseCount = todayWorkout?.exerciseCount ?: 0,
                        streakDays = streakSummary.currentStreakDays
                    )
                }

                // PDF Seçici (SAF)
                val pdfPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    scope.launch {
                        isExtractingPdf = true
                        try {
                            val currentSettings = settingsStore.settingsFlow.first()
                            var mineruFallbackNotice: String? = null

                            // Opsiyonel: Ayarlar'da yerel Wi-Fi MinerU sunucusu açıksa önce onu dene
                            if (currentSettings.mineruServerEnabled && currentSettings.mineruServerUrl.isNotBlank()) {
                                val (pdfFileName, pdfBytes) = withContext(Dispatchers.IO) {
                                    val resolved = contentResolver.query(
                                        uri,
                                        arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                                        null, null, null
                                    )?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "program.pdf"
                                    val rawBytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                    resolved to rawBytes
                                }
                                if (pdfBytes != null) {
                                    val serverResult = MinerULocalClient.parsePdf(
                                        baseUrl = currentSettings.mineruServerUrl,
                                        pdfBytes = pdfBytes,
                                        fileName = pdfFileName
                                    )
                                    val parsedResp = serverResult.getOrNull()
                                    if (parsedResp != null) {
                                        val hash = WorkoutPdfParser.sha256Hex(pdfBytes)
                                        val parsed = minerUParser.parseAuto(
                                            rawText = parsedResp.rawEnvelopeJson,
                                            fileName = parsedResp.fileName,
                                            sourceHash = hash
                                        )
                                        val duplicate = repository.findProgramByHash(hash)
                                        draftProgram = parsed
                                        draftFileName = parsedResp.fileName
                                        duplicateProgramName = duplicate?.name
                                        draftAnalysisSource = AnalysisSourceLabel.MINERU_SERVER
                                        draftStatusNotice = "Yerel MinerU sunucusuyla ayrıştırıldı (${parsed.days.size} gün, ${parsed.days.sumOf { it.exercises.size }} hareket)."
                                        draftDiscrepancies = emptyList()
                                        isManualDraft = false
                                        editingProgramId = null
                                        draftInitialDayIndex = 0
                                        importToken++
                                        return@launch
                                    } else {
                                        mineruFallbackNotice = "Yerel MinerU sunucusuna ulaşılamadı; cihaz içi analiz kullanıldı."
                                    }
                                }
                            }

                            val extractedDoc = pdfExtractor.extractPages(uri)
                            val cloudAnalyzer = GeminiCloudAnalyzer(
                                keyStore = secureKeyStore,
                                isEnabled = { currentSettings.cloudAiEnabled },
                                hasConsent = { currentSettings.cloudAiConsentAccepted }
                            )
                            val hybridResult = hybridAnalyzer.analyze(
                                pages = extractedDoc.pages,
                                fileName = extractedDoc.fileName,
                                sourceHash = extractedDoc.sourceHash,
                                usedOcr = extractedDoc.usedOcr,
                                nanoProvider = nanoAnalyzer,
                                cloudProvider = cloudAnalyzer
                            )
                            val duplicate = repository.findProgramByHash(extractedDoc.sourceHash)
                            draftProgram = hybridResult.program
                            draftFileName = extractedDoc.fileName
                            duplicateProgramName = duplicate?.name
                            draftAnalysisSource = hybridResult.sourceLabel
                            draftStatusNotice = listOfNotNull(mineruFallbackNotice, hybridResult.statusNotice).joinToString(" • ").ifBlank { null }
                            draftDiscrepancies = hybridResult.discrepancies
                            isManualDraft = false
                            editingProgramId = null
                            draftInitialDayIndex = 0
                            importToken++
                        } catch (t: Throwable) {
                            Toast.makeText(
                                this@MainActivity,
                                "PDF okunamadı: ${t.message ?: "Bilinmeyen hata"}",
                                Toast.LENGTH_LONG
                            ).show()
                        } finally {
                            isExtractingPdf = false
                        }
                    }
                }

                // MinerU çıktısı (.md / .json) Seçici (SAF)
                val mineruPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    scope.launch {
                        isExtractingPdf = true
                        try {
                            val (fileName, bytes) = withContext(Dispatchers.IO) {
                                val resolved = contentResolver.query(
                                    uri,
                                    arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                                    null, null, null
                                )?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "mineru_output.md"
                                val rawBytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                    ?: error("Dosya okunamadı.")
                                resolved to rawBytes
                            }
                            val text = bytes.toString(Charsets.UTF_8)
                            val hash = WorkoutPdfParser.sha256Hex(bytes)
                            val parsed = minerUParser.parseAuto(
                                rawText = text,
                                fileName = fileName,
                                sourceHash = hash
                            )
                            val duplicate = repository.findProgramByHash(hash)
                            draftProgram = parsed
                            draftFileName = fileName
                            duplicateProgramName = duplicate?.name
                            draftAnalysisSource = AnalysisSourceLabel.MINERU_IMPORT
                            draftStatusNotice = "MinerU çıktısı ayrıştırıldı (${parsed.days.size} gün, ${parsed.days.sumOf { it.exercises.size }} hareket)."
                            draftDiscrepancies = emptyList()
                            isManualDraft = false
                            editingProgramId = null
                            draftInitialDayIndex = 0
                            importToken++
                        } catch (t: Throwable) {
                            Toast.makeText(
                                this@MainActivity,
                                "MinerU dosyası okunamadı: ${t.message ?: "Bilinmeyen hata"}",
                                Toast.LENGTH_LONG
                            ).show()
                        } finally {
                            isExtractingPdf = false
                        }
                    }
                }

                // JSON Dışa Aktar (SAF)
                val exportJsonLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("application/json")
                ) { uri: Uri? ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    scope.launch {
                        try {
                            val currentSettings = settingsStore.settingsFlow.first()
                            val jsonText = withContext(Dispatchers.IO) {
                                repository.exportBackupJson(currentSettings)
                            }
                            withContext(Dispatchers.IO) {
                                contentResolver.openOutputStream(uri)?.use { out ->
                                    out.write(jsonText.toByteArray(Charsets.UTF_8))
                                }
                            }
                            Toast.makeText(this@MainActivity, "Yedek başarıyla dışa aktarıldı.", Toast.LENGTH_SHORT).show()
                        } catch (t: Throwable) {
                            Toast.makeText(this@MainActivity, "Dışa aktarma hatası: ${t.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }

                // JSON İçe Aktar (SAF)
                val importJsonLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    scope.launch {
                        try {
                            val raw = withContext(Dispatchers.IO) {
                                contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                                    ?: error("Dosya okunamadı.")
                            }
                            val restoredSettings = withContext(Dispatchers.IO) {
                                repository.importBackupJson(raw)
                            }
                            settingsStore.update(restoredSettings)
                            Toast.makeText(this@MainActivity, "Yedek başarıyla geri yüklendi.", Toast.LENGTH_SHORT).show()
                        } catch (t: Throwable) {
                            Toast.makeText(this@MainActivity, "İçe aktarma hatası: ${t.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    AntrenmanimRootApp(
                        programs = programs,
                        todayWorkout = todayWorkout,
                        streakSummary = streakSummary,
                        completedWeekdays = completedWeekdays,
                        sessions = sessions,
                        loggedExerciseNames = loggedExerciseNames,
                        selectedExerciseSeries = selectedExerciseSeries,
                        settings = settings,
                        timerState = timerState,
                        draftProgram = draftProgram,
                        duplicateProgramName = duplicateProgramName,
                        isManualDraft = isManualDraft,
                        isEditExistingDraft = editingProgramId != null,
                        draftInitialDayIndex = draftInitialDayIndex,
                        draftAnalysisSource = draftAnalysisSource,
                        draftStatusNotice = draftStatusNotice,
                        draftDiscrepancies = draftDiscrepancies,
                        nanoStatusText = nanoStatusText,
                        hasCloudApiKey = hasCloudKey,
                        maskedApiKey = maskedCloudKey,
                        mineruTestStatus = mineruTestStatus,
                        onTestMinerUServer = { url ->
                            scope.launch {
                                mineruTestStatus = "Bağlantı test ediliyor..."
                                val res = MinerULocalClient.checkHealth(url)
                                mineruTestStatus = res.getOrElse { it.message ?: "Bağlantı hatası" }
                            }
                        },
                        onSaveCloudApiKey = { rawKey ->
                            secureKeyStore.saveApiKey(rawKey)
                            hasCloudKey = secureKeyStore.hasApiKey()
                            maskedCloudKey = secureKeyStore.maskedKeyPreview()
                            Toast.makeText(this@MainActivity, "API anahtarı şifreli olarak kaydedildi.", Toast.LENGTH_SHORT).show()
                        },
                        onClearCloudApiKey = {
                            secureKeyStore.clearApiKey()
                            hasCloudKey = false
                            maskedCloudKey = ""
                            Toast.makeText(this@MainActivity, "API anahtarı silindi.", Toast.LENGTH_SHORT).show()
                        },
                        onResolveDiscrepancy = { disc, resolution ->
                            val current = draftProgram ?: return@AntrenmanimRootApp
                            draftProgram = hybridAnalyzer.applyResolution(current, disc, resolution)
                            draftDiscrepancies = draftDiscrepancies.filterNot { it.id == disc.id }
                        },
                        lastSummary = lastSummary,
                        selectedProgramDays = selectedProgramDays,
                        lastPerformances = lastPerformances,
                        daySuggestions = daySuggestions,
                        autoNavigateToImportToken = importToken,
                        onPickPdf = {
                            pdfPickerLauncher.launch(arrayOf("application/pdf"))
                        },
                        onImportMinerU = {
                            mineruPickerLauncher.launch(arrayOf("application/json", "text/markdown", "text/plain", "*/*"))
                        },
                        onCreateManualDraft = {
                            draftProgram = ParsedProgram(
                                suggestedName = "Yeni Antrenman Programı",
                                days = listOf(
                                    ParsedDay(
                                        title = "Gün 1",
                                        dayIndex = 0,
                                        exercises = listOf(
                                            ParsedExercise(
                                                name = "Bench Press",
                                                sets = 3,
                                                reps = "10",
                                                restSeconds = settings.defaultRestSeconds,
                                                confidence = 1f,
                                                confidenceLevel = ConfidenceLevel.HIGH,
                                                rawLine = "Elle oluşturuldu"
                                            )
                                        )
                                    )
                                ),
                                unparsedLines = emptyList(),
                                sourceHash = "",
                                usedOcr = false
                            )
                            draftFileName = null
                            duplicateProgramName = null
                            draftAnalysisSource = AnalysisSourceLabel.RULE_BASED
                            draftStatusNotice = null
                            draftDiscrepancies = emptyList()
                            isManualDraft = true
                            editingProgramId = null
                            draftInitialDayIndex = 0
                            importToken++
                        },
                        onEditProgram = { programId, initialDayIdx ->
                            scope.launch {
                                val loaded = repository.loadProgramAsDraft(programId)
                                if (loaded != null) {
                                    editingProgramId = programId
                                    draftInitialDayIndex = initialDayIdx.coerceIn(0, (loaded.days.size - 1).coerceAtLeast(0))
                                    draftProgram = loaded
                                    draftFileName = null
                                    duplicateProgramName = null
                                    draftAnalysisSource = AnalysisSourceLabel.RULE_BASED
                                    draftStatusNotice = null
                                    draftDiscrepancies = emptyList()
                                    isManualDraft = false
                                    importToken++
                                } else {
                                    Toast.makeText(this@MainActivity, "Program yüklenemedi.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onUpdateDraft = { updated -> draftProgram = updated },
                        onSaveDraft = { finalized, onSaved ->
                            scope.launch {
                                val editId = editingProgramId
                                if (editId != null) {
                                    repository.updateExistingProgram(editId, finalized)
                                    settingsStore.setSelectedDayId(null)
                                    val refreshed = repository.getProgramWithDetails(editId)
                                    selectedProgramDays = refreshed?.days.orEmpty()
                                    editingProgramId = null
                                    draftInitialDayIndex = 0
                                    draftProgram = null
                                    Toast.makeText(this@MainActivity, "Program güncellendi.", Toast.LENGTH_SHORT).show()
                                } else {
                                    repository.saveParsedProgram(
                                        parsed = finalized,
                                        fileName = draftFileName,
                                        makeActive = true
                                    )
                                    settingsStore.setSelectedDayId(null)
                                    draftProgram = null
                                    Toast.makeText(this@MainActivity, "Program kütüphaneye kaydedildi.", Toast.LENGTH_SHORT).show()
                                }
                                onSaved()
                            }
                        },
                        onLoadProgramDetail = { programId ->
                            scope.launch {
                                val details = repository.getProgramWithDetails(programId)
                                val days = details?.days.orEmpty()
                                selectedProgramDays = days

                                val perfMap = mutableMapOf<String, ExercisePerformanceSummary>()
                                val suggMap = mutableMapOf<Long, ProgressionSuggestion>()
                                for (d in days) {
                                    for (ex in d.exercises) {
                                        repository.getLastExercisePerformance(ex.name)?.let {
                                            perfMap[ex.name.lowercase()] = it
                                        }
                                    }
                                    repository.getProgressionSuggestionsForDay(d.day.id).forEach {
                                        suggMap[it.exerciseId] = it
                                    }
                                }
                                lastPerformances = perfMap
                                daySuggestions = suggMap
                            }
                        },
                        onSelectTodayDay = { dayId ->
                            scope.launch { settingsStore.setSelectedDayId(dayId) }
                        },
                        onSetActiveProgram = { programId ->
                            scope.launch {
                                repository.setActiveProgram(programId)
                                settingsStore.setSelectedDayId(null)
                            }
                        },
                        onDeleteProgram = { programId ->
                            scope.launch { repository.deleteProgram(programId) }
                        },
                        onSelectStatsExercise = { exerciseName ->
                            scope.launch {
                                selectedExerciseSeries = repository.getExerciseProgressSeries(exerciseName)
                            }
                        },
                        onUpdateSettings = { updated ->
                            scope.launch { settingsStore.update(updated) }
                        },
                        onApplyProgression = { suggestion ->
                            scope.launch {
                                repository.applyProgression(suggestion)
                                Toast.makeText(
                                    this@MainActivity,
                                    "${suggestion.exerciseName} güncellendi: ${suggestion.suggestedDisplay}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onFinishWorkout = { programId, programName, dayId, dayTitle, startedAt, finishedAt, sets, onReady ->
                            scope.launch {
                                val res = repository.saveCompletedWorkout(
                                    programId = programId,
                                    dayId = dayId,
                                    programName = programName,
                                    dayTitle = dayTitle,
                                    startedAt = startedAt,
                                    finishedAt = finishedAt,
                                    completedSets = sets
                                )
                                settingsStore.setSelectedDayId(null)
                                lastSummary = WorkoutSummaryData(
                                    dayTitle = dayTitle,
                                    durationSeconds = ((finishedAt - startedAt) / 1000L).toInt().coerceAtLeast(1),
                                    totalSets = res.totalSets,
                                    totalReps = res.totalReps,
                                    totalVolumeKg = res.totalVolumeKg,
                                    prExerciseNames = res.prExerciseNames,
                                    suggestions = res.suggestions
                                )
                                onReady()
                            }
                        },
                        onExportJson = {
                            exportJsonLauncher.launch("antrenmanim_yedek.json")
                        },
                        onImportJson = {
                            importJsonLauncher.launch(arrayOf("application/json", "*/*"))
                        }
                    )

                    if (isExtractingPdf) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = GymColors.NeonLime)
                        }
                    }
                }
            }
        }
    }
}
