package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.WatchlistPlateEntity
import com.example.domain.model.IranianPlate
import com.example.ui.components.ScanResultSheet
import com.example.ui.components.WatchlistEditSheet
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.WatchlistScreen
import com.example.ui.theme.PelakYarTheme
import com.example.ui.viewmodel.GuardhouseViewModel

object Routes {
  const val SCANNER = "scanner"
  const val WATCHLIST = "watchlist"
  const val HISTORY = "history"
}

private data class NavTab(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val GuardhouseTabs =
  listOf(
    NavTab(
      route = Routes.SCANNER,
      labelRes = R.string.nav_scanner,
      selectedIcon = Icons.Filled.QrCodeScanner,
      unselectedIcon = Icons.Outlined.QrCodeScanner,
      testTag = "nav_scanner_tab",
    ),
    NavTab(
      route = Routes.WATCHLIST,
      labelRes = R.string.nav_watchlist,
      selectedIcon = Icons.Filled.Shield,
      unselectedIcon = Icons.Outlined.Shield,
      testTag = "nav_watchlist_tab",
    ),
    NavTab(
      route = Routes.HISTORY,
      labelRes = R.string.nav_history,
      selectedIcon = Icons.Filled.History,
      unselectedIcon = Icons.Outlined.History,
      testTag = "nav_history_tab",
    ),
  )

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
      navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
    )
    setContent {
      PelakYarTheme {
        PelakYarApp()
      }
    }
  }
}

@Composable
fun PelakYarApp(viewModel: GuardhouseViewModel = viewModel()) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val snackbarHostState = remember { SnackbarHostState() }

  val liveCandidate by viewModel.liveCandidate.collectAsStateWithLifecycle()
  val isAnalyzingGallery by viewModel.isAnalyzingGallery.collectAsStateWithLifecycle()
  val activeScanDraft by viewModel.activeScanDraft.collectAsStateWithLifecycle()
  val filteredWatchlist by viewModel.filteredWatchlist.collectAsStateWithLifecycle()
  val watchlistSummary by viewModel.watchlistSummary.collectAsStateWithLifecycle()
  val watchlistQuery by viewModel.watchlistQuery.collectAsStateWithLifecycle()
  val watchlistFilter by viewModel.watchlistFilter.collectAsStateWithLifecycle()
  val filteredHistory by viewModel.filteredTrafficLogs.collectAsStateWithLifecycle()
  val historySummary by viewModel.historySummary.collectAsStateWithLifecycle()
  val historyQuery by viewModel.historyQuery.collectAsStateWithLifecycle()
  val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()

  var watchlistEditorState by remember {
    mutableStateOf<Pair<WatchlistPlateEntity?, IranianPlate>?>(null)
  }

  LaunchedEffect(viewModel) {
    viewModel.snackbarEvents.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  val navigateToTab: (String) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 720.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      snackbarHost = {
        SnackbarHost(
          hostState = snackbarHostState,
          modifier =
            if (useNavRail) Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            else Modifier,
        )
      },
      bottomBar = {
        if (!useNavRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            windowInsets = WindowInsets.navigationBars,
          ) {
            GuardhouseTabs.forEach { tab ->
              val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
              NavigationBarItem(
                selected = selected,
                onClick = { navigateToTab(tab.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.labelRes),
                  )
                },
                label = { Text(stringResource(tab.labelRes)) },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
      ) {
        if (useNavRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            GuardhouseTabs.forEach { tab ->
              val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTab(tab.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.labelRes),
                  )
                },
                label = { Text(stringResource(tab.labelRes)) },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = Routes.SCANNER,
          modifier = Modifier.weight(1f).fillMaxHeight(),
        ) {
          composable(Routes.SCANNER) {
            ScannerScreen(
              liveCandidate = liveCandidate,
              isAnalyzingGallery = isAnalyzingGallery,
              watchlistCount = watchlistSummary.total,
              todayTrafficCount = historySummary.todayTotal,
              onCameraFrame = viewModel::processCameraFrame,
              onRequestCapture = viewModel::requestCameraCapture,
              onLockLiveCandidate = viewModel::lockLiveCandidate,
              onGalleryImagePicked = viewModel::analyzeGalleryImage,
              onOpenManualEntry = { viewModel.openManualCheck() },
            )
          }

          composable(Routes.WATCHLIST) {
            WatchlistScreen(
              plates = filteredWatchlist,
              summary = watchlistSummary,
              query = watchlistQuery,
              selectedFilter = watchlistFilter,
              onQueryChange = viewModel::setWatchlistQuery,
              onFilterChange = viewModel::setWatchlistFilter,
              onAddClick = { watchlistEditorState = null to IranianPlate() },
              onEditClick = { entity -> watchlistEditorState = entity to entity.toIranianPlate() },
              onDeleteClick = viewModel::deleteWatchlistPlate,
            )
          }

          composable(Routes.HISTORY) {
            HistoryScreen(
              logs = filteredHistory,
              summary = historySummary,
              query = historyQuery,
              selectedFilter = historyFilter,
              onQueryChange = viewModel::setHistoryQuery,
              onFilterChange = viewModel::setHistoryFilter,
              onClearAll = viewModel::clearAllTrafficLogs,
            )
          }
        }
      }
    }

    activeScanDraft?.let { draft ->
      ScanResultSheet(
        draft = draft,
        onPlateChanged = viewModel::updateDraftPlate,
        onNoteChanged = viewModel::updateDraftNote,
        onLogTraffic = viewModel::commitTrafficLog,
        onAddOrEditWatchlist = {
          watchlistEditorState = draft.watchlistMatch to draft.plate
        },
        onDismiss = viewModel::dismissScanDraft,
      )
    }

    watchlistEditorState?.let { (existing, initialPlate) ->
      WatchlistEditSheet(
        existingEntity = existing,
        initialPlate = initialPlate,
        onSave = { id, plate, status, owner, unit, model, note ->
          viewModel.saveWatchlistPlate(
            existingId = id,
            plate = plate,
            status = status,
            ownerName = owner,
            unitOrDept = unit,
            vehicleModel = model,
            note = note,
          )
          watchlistEditorState = null
        },
        onDismiss = { watchlistEditorState = null },
      )
    }
  }
}
