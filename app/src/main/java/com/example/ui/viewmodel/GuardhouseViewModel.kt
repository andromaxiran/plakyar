package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.camera.core.ImageProxy
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.GuardhouseRepository
import com.example.data.local.MatchStatus
import com.example.data.local.PelakYarDatabase
import com.example.data.local.ScanSource
import com.example.data.local.TrafficDirection
import com.example.data.local.TrafficLogEntity
import com.example.data.local.WatchlistPlateEntity
import com.example.data.local.WatchlistStatus
import com.example.domain.model.IranianPlate
import com.example.domain.util.PersianDateUtils
import com.example.vision.OfflinePlateAnalyzer
import com.example.vision.ParsedPlateCandidate
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class WatchlistFilter(val label: String) {
  ALL("همه"),
  ALLOWED("مجاز"),
  VIP("ویژه"),
  ALERT("هشدار"),
}

enum class HistoryFilter(val label: String) {
  ALL("همه"),
  ENTRY("ورود"),
  EXIT("خروج"),
  ALERT("هشدارها"),
}

data class ScanDraft(
  val plate: IranianPlate,
  val scanSource: ScanSource,
  val croppedPlateBitmap: Bitmap? = null,
  val confidence: Float? = null,
  val rawOcrText: String = "",
  val watchlistMatch: WatchlistPlateEntity? = null,
  val note: String = "",
)

data class WatchlistSummary(
  val total: Int = 0,
  val allowedCount: Int = 0,
  val vipCount: Int = 0,
  val alertCount: Int = 0,
)

data class HistorySummary(
  val todayTotal: Int = 0,
  val todayEntries: Int = 0,
  val todayExits: Int = 0,
  val alertEvents: Int = 0,
)

class GuardhouseViewModel(application: Application) : AndroidViewModel(application) {

  private val repository: GuardhouseRepository by lazy {
    val db = PelakYarDatabase.getInstance(application)
    GuardhouseRepository(db.guardhouseDao())
  }

  private val plateAnalyzer = OfflinePlateAnalyzer(application)

  init {
    viewModelScope.launch(kotlinx.coroutines.Dispatchers.Default) {
      plateAnalyzer.warmUp()
    }
  }

  private val _liveCandidate = MutableStateFlow<ParsedPlateCandidate?>(null)
  val liveCandidate: StateFlow<ParsedPlateCandidate?> = _liveCandidate.asStateFlow()

  private val _isAnalyzingGallery = MutableStateFlow(false)
  val isAnalyzingGallery: StateFlow<Boolean> = _isAnalyzingGallery.asStateFlow()

  private val _activeScanDraft = MutableStateFlow<ScanDraft?>(null)
  val activeScanDraft: StateFlow<ScanDraft?> = _activeScanDraft.asStateFlow()

  private val _watchlistQuery = MutableStateFlow("")
  val watchlistQuery: StateFlow<String> = _watchlistQuery.asStateFlow()

  private val _watchlistFilter = MutableStateFlow(WatchlistFilter.ALL)
  val watchlistFilter: StateFlow<WatchlistFilter> = _watchlistFilter.asStateFlow()

  private val _historyQuery = MutableStateFlow("")
  val historyQuery: StateFlow<String> = _historyQuery.asStateFlow()

  private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
  val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

  private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

  private var lastAnalyzedTimestampMs: Long = 0L
  @Volatile private var pendingCaptureSnapshot: Boolean = false

  val allWatchlist: StateFlow<List<WatchlistPlateEntity>> =
    repository.watchlistPlates.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val filteredWatchlist: StateFlow<List<WatchlistPlateEntity>> =
    combine(allWatchlist, _watchlistQuery, _watchlistFilter) { list, query, filter ->
      val q = IranianPlate.toAsciiDigits(query.trim())
      list.filter { item ->
        val matchesFilter =
          when (filter) {
            WatchlistFilter.ALL -> true
            WatchlistFilter.ALLOWED -> item.status == WatchlistStatus.ALLOWED
            WatchlistFilter.VIP -> item.status == WatchlistStatus.VIP
            WatchlistFilter.ALERT -> item.status == WatchlistStatus.ALERT
          }
        val matchesQuery =
          q.isEmpty() ||
            item.plateKey.contains(q, ignoreCase = true) ||
            item.ownerName.contains(query.trim(), ignoreCase = true) ||
            item.unitOrDept.contains(query.trim(), ignoreCase = true) ||
            item.vehicleModel.contains(query.trim(), ignoreCase = true) ||
            item.note.contains(query.trim(), ignoreCase = true)
        matchesFilter && matchesQuery
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val watchlistSummary: StateFlow<WatchlistSummary> =
    allWatchlist
      .combine(MutableStateFlow(Unit)) { list, _ ->
        WatchlistSummary(
          total = list.size,
          allowedCount = list.count { it.status == WatchlistStatus.ALLOWED },
          vipCount = list.count { it.status == WatchlistStatus.VIP },
          alertCount = list.count { it.status == WatchlistStatus.ALERT },
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WatchlistSummary(),
      )

  val allTrafficLogs: StateFlow<List<TrafficLogEntity>> =
    repository.trafficLogs.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val filteredTrafficLogs: StateFlow<List<TrafficLogEntity>> =
    combine(allTrafficLogs, _historyQuery, _historyFilter) { logs, query, filter ->
      val q = IranianPlate.toAsciiDigits(query.trim())
      logs.filter { log ->
        val matchesFilter =
          when (filter) {
            HistoryFilter.ALL -> true
            HistoryFilter.ENTRY -> log.direction == TrafficDirection.ENTRY
            HistoryFilter.EXIT -> log.direction == TrafficDirection.EXIT
            HistoryFilter.ALERT -> log.matchStatus == MatchStatus.ALERT
          }
        val matchesQuery =
          q.isEmpty() ||
            log.plateKey.contains(q, ignoreCase = true) ||
            log.ownerNameSnapshot.contains(query.trim(), ignoreCase = true) ||
            log.note.contains(query.trim(), ignoreCase = true)
        matchesFilter && matchesQuery
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val historySummary: StateFlow<HistorySummary> =
    allTrafficLogs
      .combine(MutableStateFlow(Unit)) { logs, _ ->
        val todayLogs = logs.filter { PersianDateUtils.isToday(it.timestamp) }
        HistorySummary(
          todayTotal = todayLogs.size,
          todayEntries = todayLogs.count { it.direction == TrafficDirection.ENTRY },
          todayExits = todayLogs.count { it.direction == TrafficDirection.EXIT },
          alertEvents = todayLogs.count { it.matchStatus == MatchStatus.ALERT },
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HistorySummary(),
      )

  fun requestCameraCapture() {
    pendingCaptureSnapshot = true
  }

  fun processCameraFrame(imageProxy: ImageProxy) {
    val now = System.currentTimeMillis()
    val captureRequested = pendingCaptureSnapshot
    if (!captureRequested && (_activeScanDraft.value != null || now - lastAnalyzedTimestampMs < 240L)) {
      imageProxy.close()
      return
    }
    if (captureRequested) {
      pendingCaptureSnapshot = false
    }
    lastAnalyzedTimestampMs = now

    val output = plateAnalyzer.analyzeImageProxySync(imageProxy, captureCropBitmap = captureRequested)
    if (output.candidate != null) {
      _liveCandidate.value = output.candidate
    }
    if (captureRequested) {
      val initialPlate = output.candidate?.plate ?: _liveCandidate.value?.plate ?: IranianPlate()
      viewModelScope.launch {
        openScanDraft(
          plate = initialPlate,
          source = ScanSource.CAMERA,
          croppedBitmap = output.croppedPlateBitmap,
          confidence = output.candidate?.confidence,
          rawText = output.candidate?.rawText.orEmpty(),
        )
      }
    }
  }

  fun analyzeGalleryImage(uri: Uri) {
    viewModelScope.launch {
      _isAnalyzingGallery.value = true
      try {
        val output = plateAnalyzer.analyzeGalleryUri(getApplication(), uri)
        openScanDraft(
          plate = output.candidate?.plate ?: IranianPlate(),
          source = ScanSource.GALLERY,
          croppedBitmap = output.croppedPlateBitmap,
          confidence = output.candidate?.confidence,
          rawText = output.candidate?.rawText.orEmpty(),
        )
      } finally {
        _isAnalyzingGallery.value = false
      }
    }
  }

  fun openManualCheck(initialPlate: IranianPlate = IranianPlate()) {
    openScanDraft(
      plate = initialPlate,
      source = ScanSource.MANUAL,
      croppedBitmap = null,
      confidence = null,
      rawText = "",
    )
  }

  fun lockLiveCandidate() {
    val candidate = _liveCandidate.value ?: return
    openScanDraft(
      plate = candidate.plate,
      source = ScanSource.CAMERA,
      croppedBitmap = null,
      confidence = candidate.confidence,
      rawText = candidate.rawText,
    )
  }

  private fun openScanDraft(
    plate: IranianPlate,
    source: ScanSource,
    croppedBitmap: Bitmap?,
    confidence: Float?,
    rawText: String,
  ) {
    viewModelScope.launch {
      val match = repository.findWatchlistMatch(plate)
      if (match?.status == WatchlistStatus.ALERT) {
        triggerAlertHaptic()
      }
      _activeScanDraft.value =
        ScanDraft(
          plate = plate,
          scanSource = source,
          croppedPlateBitmap = croppedBitmap,
          confidence = confidence,
          rawOcrText = rawText,
          watchlistMatch = match,
        )
    }
  }

  fun updateDraftPlate(updatedPlate: IranianPlate) {
    val current = _activeScanDraft.value ?: return
    viewModelScope.launch {
      val previousStatus = current.watchlistMatch?.status
      val match = repository.findWatchlistMatch(updatedPlate)
      if (match?.status == WatchlistStatus.ALERT && previousStatus != WatchlistStatus.ALERT) {
        triggerAlertHaptic()
      }
      _activeScanDraft.value = current.copy(plate = updatedPlate, watchlistMatch = match)
    }
  }

  fun updateDraftNote(note: String) {
    val current = _activeScanDraft.value ?: return
    _activeScanDraft.value = current.copy(note = note)
  }

  fun dismissScanDraft() {
    _activeScanDraft.value?.croppedPlateBitmap?.recycle()
    _activeScanDraft.value = null
  }

  fun commitTrafficLog(direction: TrafficDirection) {
    val draft = _activeScanDraft.value ?: return
    if (!draft.plate.isComplete) {
      _snackbarEvents.tryEmit("لطفاً تمام ارقام پلاک را کامل کنید")
      return
    }
    viewModelScope.launch {
      repository.logTraffic(
        plate = draft.plate,
        direction = direction,
        scanSource = draft.scanSource,
        watchlistMatch = draft.watchlistMatch,
        note = draft.note,
      )
      draft.croppedPlateBitmap?.recycle()
      _activeScanDraft.value = null
      _liveCandidate.value = null
      _snackbarEvents.tryEmit("${direction.persianLabel} خودرو با موفقیت ثبت شد")
    }
  }

  fun saveWatchlistPlate(
    existingId: Long? = null,
    plate: IranianPlate,
    status: WatchlistStatus,
    ownerName: String,
    unitOrDept: String,
    vehicleModel: String,
    note: String,
  ) {
    if (!plate.isComplete) {
      _snackbarEvents.tryEmit("شماره پلاک کامل نیست")
      return
    }
    viewModelScope.launch {
      repository.saveWatchlistPlate(
        existingId = existingId,
        plate = plate,
        status = status,
        ownerName = ownerName,
        unitOrDept = unitOrDept,
        vehicleModel = vehicleModel,
        note = note,
      )
      // Refresh active draft match if open
      _activeScanDraft.value?.let { draft ->
        if (draft.plate.canonicalKey == plate.canonicalKey) {
          val refreshed = repository.findWatchlistMatch(draft.plate)
          _activeScanDraft.value = draft.copy(watchlistMatch = refreshed)
        }
      }
      _snackbarEvents.tryEmit("پلاک در لیست ${status.persianLabel} ذخیره شد")
    }
  }

  fun deleteWatchlistPlate(id: Long) {
    viewModelScope.launch {
      repository.deleteWatchlistPlate(id)
      _snackbarEvents.tryEmit("پلاک از لیست حذف شد")
    }
  }

  fun deleteTrafficLog(id: Long) {
    viewModelScope.launch {
      repository.deleteTrafficLog(id)
    }
  }

  fun clearAllTrafficLogs() {
    viewModelScope.launch {
      repository.clearAllTrafficLogs()
      _snackbarEvents.tryEmit("تاریخچه تردد پاک‌سازی شد")
    }
  }

  fun setWatchlistQuery(query: String) {
    _watchlistQuery.value = query
  }

  fun setWatchlistFilter(filter: WatchlistFilter) {
    _watchlistFilter.value = filter
  }

  fun setHistoryQuery(query: String) {
    _historyQuery.value = query
  }

  fun setHistoryFilter(filter: HistoryFilter) {
    _historyFilter.value = filter
  }

  private fun triggerAlertHaptic() {
    val context = getApplication<Application>()
    val vibrator =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        mgr?.defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
      } ?: return

    if (!vibrator.hasVibrator()) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      vibrator.vibrate(
        VibrationEffect.createWaveform(longArrayOf(0, 180, 100, 260), -1)
      )
    } else {
      @Suppress("DEPRECATION")
      vibrator.vibrate(longArrayOf(0, 180, 100, 260), -1)
    }
  }

  override fun onCleared() {
    super.onCleared()
    _activeScanDraft.value?.croppedPlateBitmap?.recycle()
    plateAnalyzer.close()
  }
}
