package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.update.UpdateInfo

/**
 * The one pop-up Nchord shows when a newer release is on GitHub: a single line of what is
 * waiting, then Install now or Later. Nothing is installed without the system sheet asking.
 */
@Composable
fun UpdateAvailableDialog(
    info: UpdateInfo,
    installing: Boolean,
    message: String?,
    onInstallNow: () -> Unit,
    onLater: () -> Unit
) {
    Dialog(onDismissRequest = { if (!installing) onLater() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF121318))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                .padding(24.dp)
                .testTag("update_dialog_card"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "UPDATE AVAILABLE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.2.sp
            )
            Text(
                text = "Nchord v${info.version}",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White
            )
            Text(
                text = message ?: "A newer version is ready to install.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.68f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Later",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = if (installing) 0.3f else 0.68f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = !installing) { onLater() }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("update_dialog_later")
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (installing) Color.White.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.primary
                        )
                        .clickable(enabled = !installing) { onInstallNow() }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .testTag("update_dialog_install"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (installing) "Installing…" else "Install now",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (installing) Color.White.copy(alpha = 0.6f) else Color.White
                    )
                }
            }
        }
    }
}
