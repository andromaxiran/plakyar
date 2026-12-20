package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MatchStatus
import com.example.data.local.TrafficDirection
import com.example.data.local.TrafficLogEntity
import com.example.domain.model.IranianPlate
import com.example.domain.util.PersianDateUtils
import com.example.ui.components.IranianPlateView
import com.example.ui.theme.PelakYarThemeTokens
import com.example.ui.viewmodel.HistoryFilter
import com.example.ui.viewmodel.HistorySummary

@Composable
fun HistoryScreen(
  logs: List<TrafficLogEntity>,
  summary: HistorySummary,
  query: String,
  selectedFilter: HistoryFilter,
  onQueryChange: (String) -> Unit,
  onFilterChange: (HistoryFilter) -> Unit,
  onClearAll: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showClearDialog by remember { mutableStateOf(false) }

  Column(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxSize().padding(horizontal = 16.dp),
    ) {
      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.history_title),
          style = MaterialTheme.typography.headlineSmall,
        )
        if (logs.isNotEmpty()) {
          IconButton(
            onClick = { showClearDialog = true },
            modifier = Modifier.testTag("clear_history_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteSweep,
              contentDescription = stringResource(R.string.history_clear_all),
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Daily Summary Strip
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        HistoryStatCard(
          label = "ورود امروز",
          count = summary.todayEntries,
          accent = PelakYarThemeTokens.colors.allowed,
          modifier = Modifier.weight(1f),
        )
        HistoryStatCard(
          label = "خروج امروز",
          count = summary.todayExits,
          accent = MaterialTheme.colorScheme.primary,
          modifier = Modifier.weight(1f),
        )
        HistoryStatCard(
          label = "کل هشدارها",
          count = summary.alertEvents,
          accent = PelakYarThemeTokens.colors.alert,
          modifier = Modifier.weight(1f),
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.history_search_hint)) },
        leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("history_search_input"),
      )

      Spacer(modifier = Modifier.height(10.dp))

      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(HistoryFilter.entries) { filter ->
          val selected = filter == selectedFilter
          FilterChip(
            selected = selected,
            onClick = { onFilterChange(filter) },
            label = { Text(filter.label) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
            modifier =
              Modifier.heightIn(min = 48.dp).testTag("history_filter_${filter.name}"),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      if (logs.isEmpty()) {
        Box(
          modifier = Modifier.fillMaxSize().padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.History,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
              modifier = Modifier.size(56.dp),
            )
            Text(
              text = stringResource(R.string.history_empty_title),
              style = MaterialTheme.typography.titleMedium,
              textAlign = TextAlign.Center,
            )
            Text(
              text = stringResource(R.string.history_empty_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(logs, key = { it.id }) { log ->
            TrafficLogCard(log = log)
          }
        }
      }
    }
  }

  if (showClearDialog) {
    AlertDialog(
      onDismissRequest = { showClearDialog = false },
      title = { Text(stringResource(R.string.history_clear_all)) },
      text = { Text("تمام سوابق ورود و خروج ثبت‌شده از حافظه گوشی پاک شوند؟") },
      confirmButton = {
        TextButton(
          onClick = {
            onClearAll()
            showClearDialog = false
          },
          modifier = Modifier.testTag("confirm_clear_history"),
        ) {
          Text(
            text = stringResource(R.string.action_delete),
            color = MaterialTheme.colorScheme.error,
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearDialog = false }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }
}

@Composable
private fun HistoryStatCard(
  label: String,
  count: Int,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = modifier.border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
  ) {
    Column(
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = IranianPlate.toPersianDigits(count.toString()),
        style = MaterialTheme.typography.titleLarge,
        color = accent,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun TrafficLogCard(log: TrafficLogEntity) {
  val colors = PelakYarThemeTokens.colors
  val statusColor =
    when (log.matchStatus) {
      MatchStatus.ALLOWED -> colors.allowed
      MatchStatus.VIP -> colors.vip
      MatchStatus.ALERT -> colors.alert
      MatchStatus.GUEST -> colors.guest
    }

  val isEntry = log.direction == TrafficDirection.ENTRY

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
        .testTag("traffic_log_${log.id}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .background(
                  if (isEntry) colors.allowedContainer
                  else MaterialTheme.colorScheme.primaryContainer
                )
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector =
                if (isEntry) Icons.AutoMirrored.Filled.Login
                else Icons.AutoMirrored.Filled.Logout,
              contentDescription = log.direction.persianLabel,
              tint =
                if (isEntry) colors.allowed
                else MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = log.direction.persianLabel,
              style = MaterialTheme.typography.labelMedium,
              color =
                if (isEntry) colors.allowed
                else MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }

          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .background(statusColor.copy(alpha = 0.16f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
          ) {
            Text(
              text = log.matchStatus.persianLabel,
              style = MaterialTheme.typography.labelMedium,
              color = statusColor,
            )
          }
        }

        Text(
          text = PersianDateUtils.formatJalaliDateTime(log.timestamp),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      IranianPlateView(
        plate = log.toIranianPlate(),
        compact = true,
        modifier = Modifier.fillMaxWidth(),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        val subtitle =
          listOfNotNull(
            log.ownerNameSnapshot.takeIf { it.isNotBlank() },
            log.note.takeIf { it.isNotBlank() },
          ).joinToString(" • ")

        Text(
          text = subtitle.ifBlank { "بدون یادداشت" },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = log.scanSource.persianLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
