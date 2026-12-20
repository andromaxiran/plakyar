package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.WatchlistPlateEntity
import com.example.data.local.WatchlistStatus
import com.example.domain.model.IranianPlate
import com.example.ui.theme.PelakYarThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchlistEditSheet(
  existingEntity: WatchlistPlateEntity?,
  initialPlate: IranianPlate,
  onSave: (
    existingId: Long?,
    plate: IranianPlate,
    status: WatchlistStatus,
    ownerName: String,
    unitOrDept: String,
    vehicleModel: String,
    note: String,
  ) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var plate by remember(existingEntity, initialPlate) {
    mutableStateOf(existingEntity?.toIranianPlate() ?: initialPlate)
  }
  var status by remember(existingEntity) {
    mutableStateOf(existingEntity?.status ?: WatchlistStatus.ALLOWED)
  }
  var ownerName by remember(existingEntity) {
    mutableStateOf(existingEntity?.ownerName.orEmpty())
  }
  var unitOrDept by remember(existingEntity) {
    mutableStateOf(existingEntity?.unitOrDept.orEmpty())
  }
  var vehicleModel by remember(existingEntity) {
    mutableStateOf(existingEntity?.vehicleModel.orEmpty())
  }
  var note by remember(existingEntity) {
    mutableStateOf(existingEntity?.note.orEmpty())
  }

  val colors = PelakYarThemeTokens.colors

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text =
            if (existingEntity == null) stringResource(R.string.watchlist_add_plate)
            else "ویرایش پلاک نگهبانی",
          style = MaterialTheme.typography.titleLarge,
        )
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("close_watchlist_edit_sheet"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.action_cancel),
          )
        }
      }

      InteractivePlateEditor(
        plate = plate,
        onPlateChanged = { plate = it },
      )

      Text(
        text = stringResource(R.string.field_plate_status),
        style = MaterialTheme.typography.labelLarge,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        WatchlistStatus.entries.forEach { option ->
          val selected = status == option
          val accent =
            when (option) {
              WatchlistStatus.ALLOWED -> colors.allowed
              WatchlistStatus.VIP -> colors.vip
              WatchlistStatus.ALERT -> colors.alert
            }
          FilterChip(
            selected = selected,
            onClick = { status = option },
            label = {
              Text(
                text = option.persianLabel,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              )
            },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = accent.copy(alpha = 0.22f),
                selectedLabelColor = accent,
              ),
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .testTag("status_chip_${option.name}"),
          )
        }
      }

      OutlinedTextField(
        value = ownerName,
        onValueChange = { ownerName = it },
        label = { Text(stringResource(R.string.field_owner_name)) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("watchlist_owner_input"),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = unitOrDept,
          onValueChange = { unitOrDept = it },
          label = { Text(stringResource(R.string.field_unit_dept)) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).testTag("watchlist_unit_input"),
        )
        OutlinedTextField(
          value = vehicleModel,
          onValueChange = { vehicleModel = it },
          label = { Text(stringResource(R.string.field_vehicle_model)) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).testTag("watchlist_vehicle_input"),
        )
      }

      OutlinedTextField(
        value = note,
        onValueChange = { note = it },
        label = { Text(stringResource(R.string.field_note)) },
        singleLine = false,
        maxLines = 2,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("watchlist_note_input"),
      )

      Spacer(modifier = Modifier.height(4.dp))

      Button(
        onClick = {
          onSave(existingEntity?.id, plate, status, ownerName, unitOrDept, vehicleModel, note)
        },
        enabled = plate.isComplete,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_watchlist_button"),
      ) {
        Text(
          text = stringResource(R.string.action_save),
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}
