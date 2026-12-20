package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.IranianPlate
import com.example.domain.model.PlateLetter
import com.example.ui.theme.VazirmatnFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractivePlateEditor(
  plate: IranianPlate,
  onPlateChanged: (IranianPlate) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedSegment by remember {
    mutableStateOf(
      when {
        plate.leftTwoDigits.length < 2 -> PlateSegment.LEFT_2
        plate.middleThreeDigits.length < 3 -> PlateSegment.MIDDLE_3
        plate.iranCode.length < 2 -> PlateSegment.IRAN_2
        else -> PlateSegment.LEFT_2
      }
    )
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    IranianPlateView(
      plate = plate,
      compact = false,
      selectedSegment = selectedSegment,
      onSegmentClick = { selectedSegment = it },
      modifier = Modifier.fillMaxWidth(),
    )

    // Segment indicator tabs for 1-tap clarity
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      SegmentChip(
        label = "۲ رقم چپ",
        selected = selectedSegment == PlateSegment.LEFT_2,
        onClick = { selectedSegment = PlateSegment.LEFT_2 },
        modifier = Modifier.weight(1f),
      )
      SegmentChip(
        label = "حرف (${plate.letter.category.persianLabel})",
        selected = selectedSegment == PlateSegment.LETTER,
        onClick = { selectedSegment = PlateSegment.LETTER },
        modifier = Modifier.weight(1.3f),
      )
      SegmentChip(
        label = "۳ رقم وسط",
        selected = selectedSegment == PlateSegment.MIDDLE_3,
        onClick = { selectedSegment = PlateSegment.MIDDLE_3 },
        modifier = Modifier.weight(1f),
      )
      SegmentChip(
        label = "ایران",
        selected = selectedSegment == PlateSegment.IRAN_2,
        onClick = { selectedSegment = PlateSegment.IRAN_2 },
        modifier = Modifier.weight(0.85f),
      )
    }

    if (selectedSegment == PlateSegment.LETTER) {
      FlowRow(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        PlateLetter.entries.forEach { letter ->
          val isSelected = plate.letter == letter
          val cat = letter.category
          Surface(
            onClick = {
              onPlateChanged(plate.copy(letter = letter))
              selectedSegment = PlateSegment.MIDDLE_3
            },
            shape = RoundedCornerShape(10.dp),
            color =
              if (isSelected) MaterialTheme.colorScheme.primary
              else cat.backgroundColor.copy(alpha = 0.14f),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .heightIn(min = 48.dp)
                .border(
                  width = if (isSelected) 2.dp else 1.dp,
                  color =
                    if (isSelected) MaterialTheme.colorScheme.primary
                    else cat.backgroundColor.copy(alpha = 0.5f),
                  shape = RoundedCornerShape(10.dp),
                )
                .testTag("letter_chip_${letter.name}"),
          ) {
            Box(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = letter.displayLabel,
                fontFamily = VazirmatnFontFamily,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 13.sp,
                color =
                  if (isSelected) MaterialTheme.colorScheme.onPrimary
                  else MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }
    } else {
      PersianDigitKeypad(
        onDigit = { digit ->
          when (selectedSegment) {
            PlateSegment.LEFT_2 -> {
              val next =
                if (plate.leftTwoDigits.length >= 2) digit else plate.leftTwoDigits + digit
              onPlateChanged(plate.copy(leftTwoDigits = next))
              if (next.length == 2) selectedSegment = PlateSegment.LETTER
            }
            PlateSegment.MIDDLE_3 -> {
              val next =
                if (plate.middleThreeDigits.length >= 3) digit
                else plate.middleThreeDigits + digit
              onPlateChanged(plate.copy(middleThreeDigits = next))
              if (next.length == 3) selectedSegment = PlateSegment.IRAN_2
            }
            PlateSegment.IRAN_2 -> {
              val next = if (plate.iranCode.length >= 2) digit else plate.iranCode + digit
              onPlateChanged(plate.copy(iranCode = next))
            }
            PlateSegment.LETTER -> Unit
          }
        },
        onBackspace = {
          when (selectedSegment) {
            PlateSegment.LEFT_2 -> {
              onPlateChanged(plate.copy(leftTwoDigits = plate.leftTwoDigits.dropLast(1)))
            }
            PlateSegment.MIDDLE_3 -> {
              if (plate.middleThreeDigits.isNotEmpty()) {
                onPlateChanged(
                  plate.copy(middleThreeDigits = plate.middleThreeDigits.dropLast(1))
                )
              } else {
                selectedSegment = PlateSegment.LEFT_2
              }
            }
            PlateSegment.IRAN_2 -> {
              if (plate.iranCode.isNotEmpty()) {
                onPlateChanged(plate.copy(iranCode = plate.iranCode.dropLast(1)))
              } else {
                selectedSegment = PlateSegment.MIDDLE_3
              }
            }
            PlateSegment.LETTER -> Unit
          }
        },
        onClearAll = {
          onPlateChanged(IranianPlate(letter = plate.letter))
          selectedSegment = PlateSegment.LEFT_2
        },
      )
    }
  }
}

@Composable
private fun SegmentChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(10.dp),
    color =
      if (selected) MaterialTheme.colorScheme.primaryContainer
      else MaterialTheme.colorScheme.surfaceContainer,
    modifier = modifier.heightIn(min = 48.dp),
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        fontFamily = VazirmatnFontFamily,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        fontSize = 11.sp,
        color =
          if (selected) MaterialTheme.colorScheme.onPrimaryContainer
          else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun PersianDigitKeypad(
  onDigit: (String) -> Unit,
  onBackspace: () -> Unit,
  onClearAll: () -> Unit,
) {
  val rows =
    listOf(
      listOf("1", "2", "3", "4", "5"),
      listOf("6", "7", "8", "9", "0"),
    )

  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(MaterialTheme.colorScheme.surfaceContainer)
          .padding(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      rows.forEach { rowDigits ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          rowDigits.forEach { digit ->
            Surface(
              onClick = { onDigit(digit) },
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              modifier =
                Modifier.weight(1f)
                  .height(48.dp)
                  .testTag("keypad_digit_$digit"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = IranianPlate.toPersianDigits(digit),
                  fontFamily = VazirmatnFontFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 20.sp,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          onClick = onClearAll,
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
          modifier = Modifier.weight(1f).height(48.dp).testTag("keypad_clear"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Clear,
              contentDescription = "پاک کردن کامل پلاک",
              tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "پاک کردن",
              fontFamily = VazirmatnFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 13.sp,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
        }

        Surface(
          onClick = onBackspace,
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.weight(1f).height(48.dp).testTag("keypad_backspace"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Backspace,
              contentDescription = "حذف آخرین رقم",
              tint = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "اصلاح",
              fontFamily = VazirmatnFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 13.sp,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }
  }
}
