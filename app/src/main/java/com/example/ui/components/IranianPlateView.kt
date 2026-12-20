package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessible
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.IranianPlate
import com.example.domain.model.PlateCategory
import com.example.domain.model.PlateLetter
import com.example.ui.theme.PelakYarThemeTokens
import com.example.ui.theme.VazirmatnFontFamily

enum class PlateSegment {
  LEFT_2,
  LETTER,
  MIDDLE_3,
  IRAN_2,
}

@Composable
fun IranianPlateView(
  plate: IranianPlate,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
  selectedSegment: PlateSegment? = null,
  onSegmentClick: ((PlateSegment) -> Unit)? = null,
) {
  val category = plate.letter.category
  val guardColors = PelakYarThemeTokens.colors
  val plateHeight: Dp = if (compact) 46.dp else 72.dp
  val cornerRadius: Dp = if (compact) 8.dp else 12.dp
  val mainFontSize: TextUnit = if (compact) 18.sp else 28.sp
  val iranNumSize: TextUnit = if (compact) 15.sp else 22.sp

  // Iranian license plates always follow physical Left-to-Right layout
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Row(
      modifier =
        modifier
          .height(plateHeight)
          .clip(RoundedCornerShape(cornerRadius))
          .background(category.backgroundColor)
          .border(
            width = if (compact) 1.5.dp else 2.dp,
            color = guardColors.plateBorder,
            shape = RoundedCornerShape(cornerRadius),
          ),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Left blue Iran flag strip
      Column(
        modifier =
          Modifier.fillMaxHeight()
            .width(if (compact) 22.dp else 32.dp)
            .background(guardColors.iranFlagBlue)
            .padding(vertical = if (compact) 4.dp else 6.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(1.dp)),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(if (compact) 3.dp else 4.dp)
                .background(guardColors.iranFlagGreen)
          )
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(if (compact) 3.dp else 4.dp)
                .background(Color.White)
          )
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(if (compact) 3.dp else 4.dp)
                .background(guardColors.iranFlagRed)
          )
        }
        Text(
          text = if (compact) "IR" else "I.R.\nIRAN",
          color = Color.White,
          fontSize = if (compact) 6.sp else 7.sp,
          lineHeight = if (compact) 7.sp else 8.sp,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
        )
      }

      // 2 Left Digits
      PlateSegmentBox(
        selected = selectedSegment == PlateSegment.LEFT_2,
        enabled = onSegmentClick != null,
        onClick = { onSegmentClick?.invoke(PlateSegment.LEFT_2) },
        modifier =
          Modifier.weight(1f).fillMaxHeight().testTag("plate_segment_left_2"),
      ) {
        Text(
          text = IranianPlate.toPersianDigits(plate.leftTwoDigits.ifEmpty { "··" }),
          color =
            if (plate.leftTwoDigits.isEmpty()) category.contentColor.copy(alpha = 0.35f)
            else category.contentColor,
          fontFamily = VazirmatnFontFamily,
          fontWeight = FontWeight.ExtraBold,
          fontSize = mainFontSize,
        )
      }

      // Middle Letter (or Disabled symbol)
      PlateSegmentBox(
        selected = selectedSegment == PlateSegment.LETTER,
        enabled = onSegmentClick != null,
        onClick = { onSegmentClick?.invoke(PlateSegment.LETTER) },
        modifier =
          Modifier.weight(0.95f).fillMaxHeight().testTag("plate_segment_letter"),
      ) {
        if (plate.letter == PlateLetter.ZHE || category == PlateCategory.DISABLED) {
          Icon(
            imageVector = Icons.Filled.Accessible,
            contentDescription = plate.letter.displayLabel,
            tint = category.contentColor,
            modifier = Modifier.size(if (compact) 20.dp else 30.dp),
          )
        } else {
          Text(
            text = plate.letter.symbol,
            color = category.contentColor,
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (compact) 16.sp else 25.sp,
          )
        }
      }

      // 3 Middle Digits
      PlateSegmentBox(
        selected = selectedSegment == PlateSegment.MIDDLE_3,
        enabled = onSegmentClick != null,
        onClick = { onSegmentClick?.invoke(PlateSegment.MIDDLE_3) },
        modifier =
          Modifier.weight(1.45f).fillMaxHeight().testTag("plate_segment_middle_3"),
      ) {
        Text(
          text = IranianPlate.toPersianDigits(plate.middleThreeDigits.ifEmpty { "···" }),
          color =
            if (plate.middleThreeDigits.isEmpty()) category.contentColor.copy(alpha = 0.35f)
            else category.contentColor,
          fontFamily = VazirmatnFontFamily,
          fontWeight = FontWeight.ExtraBold,
          fontSize = mainFontSize,
        )
      }

      // Vertical separator before Iran province code
      Box(
        modifier =
          Modifier.width(if (compact) 1.dp else 1.5.dp)
            .fillMaxHeight()
            .background(category.contentColor.copy(alpha = 0.35f))
      )

      // Right 2-Digit Iran Code Box
      PlateSegmentBox(
        selected = selectedSegment == PlateSegment.IRAN_2,
        enabled = onSegmentClick != null,
        onClick = { onSegmentClick?.invoke(PlateSegment.IRAN_2) },
        modifier =
          Modifier.width(if (compact) 42.dp else 64.dp)
            .fillMaxHeight()
            .testTag("plate_segment_iran_2"),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Text(
            text = stringResource(R.string.plate_iran_header),
            color = category.contentColor.copy(alpha = 0.85f),
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 8.sp else 11.sp,
            lineHeight = if (compact) 9.sp else 12.sp,
          )
          Spacer(modifier = Modifier.height(if (compact) 0.dp else 1.dp))
          Text(
            text = IranianPlate.toPersianDigits(plate.iranCode.ifEmpty { "··" }),
            color =
              if (plate.iranCode.isEmpty()) category.contentColor.copy(alpha = 0.35f)
              else category.contentColor,
            fontFamily = VazirmatnFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = iranNumSize,
            lineHeight = if (compact) 17.sp else 24.sp,
          )
        }
      }
    }
  }
}

@Composable
private fun PlateSegmentBox(
  selected: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val highlightColor = MaterialTheme.colorScheme.primary
  Box(
    modifier =
      modifier
        .then(
          if (selected) {
            Modifier.padding(2.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(highlightColor.copy(alpha = 0.16f))
              .border(2.dp, highlightColor, RoundedCornerShape(6.dp))
          } else {
            Modifier
          }
        )
        .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
    contentAlignment = Alignment.Center,
  ) {
    content()
  }
}
