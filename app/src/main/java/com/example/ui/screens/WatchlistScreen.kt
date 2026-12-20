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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.example.data.local.WatchlistPlateEntity
import com.example.data.local.WatchlistStatus
import com.example.domain.model.IranianPlate
import com.example.ui.components.IranianPlateView
import com.example.ui.theme.PelakYarThemeTokens
import com.example.ui.viewmodel.WatchlistFilter
import com.example.ui.viewmodel.WatchlistSummary

@Composable
fun WatchlistScreen(
  plates: List<WatchlistPlateEntity>,
  summary: WatchlistSummary,
  query: String,
  selectedFilter: WatchlistFilter,
  onQueryChange: (String) -> Unit,
  onFilterChange: (WatchlistFilter) -> Unit,
  onAddClick: () -> Unit,
  onEditClick: (WatchlistPlateEntity) -> Unit,
  onDeleteClick: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  var pendingDelete by remember { mutableStateOf<WatchlistPlateEntity?>(null) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = {
      FloatingActionButton(
        onClick = onAddClick,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("add_watchlist_fab"),
      ) {
        Icon(
          imageVector = Icons.Filled.Add,
          contentDescription = stringResource(R.string.watchlist_add_plate),
        )
      }
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .padding(bottom = innerPadding.calculateBottomPadding()),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxSize().padding(horizontal = 16.dp),
      ) {
        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text = stringResource(R.string.watchlist_title),
          style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(modifier = Modifier.height(12.dp))

        // Summary Stats Row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          WatchlistStatBadge(
            label = "مجاز",
            count = summary.allowedCount,
            accent = PelakYarThemeTokens.colors.allowed,
            modifier = Modifier.weight(1f),
          )
          WatchlistStatBadge(
            label = "ویژه",
            count = summary.vipCount,
            accent = PelakYarThemeTokens.colors.vip,
            modifier = Modifier.weight(1f),
          )
          WatchlistStatBadge(
            label = "هشدار",
            count = summary.alertCount,
            accent = PelakYarThemeTokens.colors.alert,
            modifier = Modifier.weight(1f),
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
          value = query,
          onValueChange = onQueryChange,
          placeholder = { Text(stringResource(R.string.watchlist_search_hint)) },
          leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("watchlist_search_input"),
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(WatchlistFilter.entries) { filter ->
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
                Modifier.heightIn(min = 48.dp).testTag("watchlist_filter_${filter.name}"),
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (plates.isEmpty()) {
          Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(56.dp),
              )
              Text(
                text = stringResource(R.string.watchlist_empty_title),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
              )
              Text(
                text = stringResource(R.string.watchlist_empty_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(plates, key = { it.id }) { item ->
              WatchlistPlateCard(
                entity = item,
                onEdit = { onEditClick(item) },
                onDelete = { pendingDelete = item },
              )
            }
          }
        }
      }
    }
  }

  pendingDelete?.let { item ->
    AlertDialog(
      onDismissRequest = { pendingDelete = null },
      title = { Text("حذف پلاک از لیست") },
      text = { Text("آیا پلاک ${item.toIranianPlate().formattedPersian} از لیست نگهبانی حذف شود؟") },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteClick(item.id)
            pendingDelete = null
          },
          modifier = Modifier.testTag("confirm_delete_watchlist"),
        ) {
          Text(
            text = stringResource(R.string.action_delete),
            color = MaterialTheme.colorScheme.error,
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDelete = null }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }
}

@Composable
private fun WatchlistStatBadge(
  label: String,
  count: Int,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = accent.copy(alpha = 0.12f),
    modifier = modifier.border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
  ) {
    Column(
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp),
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
private fun WatchlistPlateCard(
  entity: WatchlistPlateEntity,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val colors = PelakYarThemeTokens.colors
  val (accent, statusIcon) =
    when (entity.status) {
      WatchlistStatus.ALLOWED -> colors.allowed to Icons.Filled.CheckCircle
      WatchlistStatus.VIP -> colors.vip to Icons.Filled.Star
      WatchlistStatus.ALERT -> colors.alert to Icons.Filled.Warning
    }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
        .testTag("watchlist_card_${entity.id}"),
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
          modifier =
            Modifier.clip(RoundedCornerShape(10.dp))
              .background(accent.copy(alpha = 0.16f))
              .padding(horizontal = 10.dp, vertical = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = statusIcon,
            contentDescription = entity.status.persianLabel,
            tint = accent,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = entity.status.persianLabel,
            style = MaterialTheme.typography.labelLarge,
            color = accent,
          )
        }

        Row {
          IconButton(
            onClick = onEdit,
            modifier = Modifier.testTag("edit_watchlist_${entity.id}"),
          ) {
            Icon(
              imageVector = Icons.Filled.Edit,
              contentDescription = stringResource(R.string.action_edit_plate),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("delete_watchlist_${entity.id}"),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = stringResource(R.string.action_delete),
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }

      IranianPlateView(
        plate = entity.toIranianPlate(),
        compact = true,
        modifier = Modifier.fillMaxWidth(),
      )

      val meta =
        listOfNotNull(
          entity.ownerName.takeIf { it.isNotBlank() },
          entity.unitOrDept.takeIf { it.isNotBlank() },
          entity.vehicleModel.takeIf { it.isNotBlank() },
        ).joinToString(" • ")

      if (meta.isNotBlank()) {
        Text(
          text = meta,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      if (entity.note.isNotBlank()) {
        Text(
          text = entity.note,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
