package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddModerator
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TrafficDirection
import com.example.data.local.WatchlistPlateEntity
import com.example.data.local.WatchlistStatus
import com.example.domain.model.IranianPlate
import com.example.ui.theme.PelakYarThemeTokens
import com.example.ui.viewmodel.ScanDraft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanResultSheet(
  draft: ScanDraft,
  onPlateChanged: (IranianPlate) -> Unit,
  onNoteChanged: (String) -> Unit,
  onLogTraffic: (TrafficDirection) -> Unit,
  onAddOrEditWatchlist: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "بررسی و تایید پلاک",
            style = MaterialTheme.typography.titleLarge,
          )
          Text(
            text = "منبع: ${draft.scanSource.persianLabel} • لمس هر بخش برای ویرایش سریع",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("close_scan_sheet_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.action_cancel),
          )
        }
      }

      // Cropped ROI photo preview if captured from camera or gallery
      draft.croppedPlateBitmap?.let { bmp ->
        val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLowest,
          modifier =
            Modifier.fillMaxWidth()
              .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(14.dp),
              ),
        ) {
          Image(
            bitmap = imageBitmap,
            contentDescription = "تصویر برش‌خورده پلاک اسکن‌شده",
            contentScale = ContentScale.Fit,
            modifier =
              Modifier.fillMaxWidth()
                .height(82.dp)
                .clip(RoundedCornerShape(14.dp)),
          )
        }
      }

      // Guardhouse Match Status Banner
      GuardhouseMatchBanner(
        isPlateComplete = draft.plate.isComplete,
        match = draft.watchlistMatch,
      )

      // Interactive Iranian Plate + Keypad/Letter Grid
      InteractivePlateEditor(
        plate = draft.plate,
        onPlateChanged = onPlateChanged,
      )

      OutlinedTextField(
        value = draft.note,
        onValueChange = onNoteChanged,
        label = { Text(stringResource(R.string.field_note)) },
        placeholder = { Text("مثلاً: مراجعه به واحد ۴ یا تحویل بار") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("scan_note_input"),
        shape = RoundedCornerShape(14.dp),
      )

      // Entry / Exit Log Buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = { onLogTraffic(TrafficDirection.ENTRY) },
          enabled = draft.plate.isComplete,
          modifier =
            Modifier.weight(1f).height(52.dp).testTag("log_entry_button"),
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = PelakYarThemeTokens.colors.allowed,
              contentColor = MaterialTheme.colorScheme.onSecondary,
            ),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Login,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.action_log_entry),
            fontWeight = FontWeight.Bold,
          )
        }

        FilledTonalButton(
          onClick = { onLogTraffic(TrafficDirection.EXIT) },
          enabled = draft.plate.isComplete,
          modifier =
            Modifier.weight(1f).height(52.dp).testTag("log_exit_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Logout,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.action_log_exit),
            fontWeight = FontWeight.Bold,
          )
        }
      }

      OutlinedButton(
        onClick = onAddOrEditWatchlist,
        enabled = draft.plate.isComplete,
        modifier =
          Modifier.fillMaxWidth().height(48.dp).testTag("add_to_watchlist_from_scan"),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.AddModerator,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text =
            if (draft.watchlistMatch == null) stringResource(R.string.action_add_to_watchlist)
            else "ویرایش اطلاعات این پلاک در لیست",
        )
      }
    }
  }
}

@Composable
private fun GuardhouseMatchBanner(
  isPlateComplete: Boolean,
  match: WatchlistPlateEntity?,
) {
  val colors = PelakYarThemeTokens.colors
  val (bgColor, accentColor, titleText, icon) =
    when {
      !isPlateComplete ->
        Quadruple(
          MaterialTheme.colorScheme.surfaceContainer,
          MaterialTheme.colorScheme.primary,
          "پلاک را تکمیل یا اصلاح کنید",
          Icons.Filled.HelpOutline,
        )
      match == null ->
        Quadruple(
          colors.guestContainer,
          colors.guest,
          "خودرو ناشناس / مهمان (در لیست ثبت نشده)",
          Icons.Filled.HelpOutline,
        )
      match.status == WatchlistStatus.ALLOWED ->
        Quadruple(
          colors.allowedContainer,
          colors.allowed,
          "تردد مجاز • خودرو تاییدشده",
          Icons.Filled.CheckCircle,
        )
      match.status == WatchlistStatus.VIP ->
        Quadruple(
          colors.vipContainer,
          colors.vip,
          "تردد ویژه / تشریفات",
          Icons.Filled.Star,
        )
      else ->
        Quadruple(
          colors.alertContainer,
          colors.alert,
          "هشدار نگهبانی! پلاک مسدود یا نیازمند بررسی",
          Icons.Filled.Warning,
        )
    }

  val animatedBg by animateColorAsState(targetValue = bgColor, label = "bannerBg")

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(animatedBg)
        .border(1.5.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
        .padding(14.dp)
        .testTag("guardhouse_match_banner"),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = titleText,
        tint = accentColor,
        modifier = Modifier.size(22.dp),
      )
      Text(
        text = titleText,
        style = MaterialTheme.typography.titleSmall,
        color = accentColor,
        fontWeight = FontWeight.Bold,
      )
    }

    if (match != null) {
      val details =
        listOfNotNull(
          match.ownerName.takeIf { it.isNotBlank() },
          match.unitOrDept.takeIf { it.isNotBlank() },
          match.vehicleModel.takeIf { it.isNotBlank() },
        ).joinToString(" • ")
      if (details.isNotBlank()) {
        Text(
          text = details,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      if (match.note.isNotBlank()) {
        Text(
          text = "یادداشت: ${match.note}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

private data class Quadruple<A, B, C, D>(
  val first: A,
  val second: B,
  val third: C,
  val fourth: D,
)
