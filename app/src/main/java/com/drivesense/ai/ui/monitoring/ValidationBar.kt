package com.drivesense.ai.ui.monitoring

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.drivesense.ai.domain.model.ValidationLabel
import com.drivesense.ai.ui.theme.DriveColors

/** Validation mode: tell the app what you are doing, so its detections can be checked against the truth afterwards. */
@Composable
fun LabelBar(active: ValidationLabel?, onSelect: (ValidationLabel) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(DriveColors.Raised).padding(3.dp)) {
            ValidationLabel.entries.forEach { label ->
                val on = label == active
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (on) DriveColors.ElectricBlue else Color.Transparent)
                        .clickable { onSelect(label) }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (on) Color.White else DriveColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                }
            }
        }
        Text(
            if (active == null) "Validation mode: do a behaviour for a few seconds, then tap its label. Tap again to stop."
            else "Labelling: ${active.title}. Tap again to stop.",
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = DriveColors.TextTertiary,
        )
    }
}
