package org.skink.browser.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens

@Composable
fun OnboardingScreen(
    onRequestPermissions: (Array<String>) -> Unit,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val needsNotifications = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    val needsStorage = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

    Surface(
        modifier = Modifier.fillMaxSize().systemBarsPadding().imePadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(SkinkSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(SkinkSpacing.lg)
        ) {
            Spacer(Modifier.height(SkinkSpacing.lg))
            Text("Welcome to Skink", style = MaterialTheme.typography.titleLarge)
            Text(
                "A lightweight browser with strict tracking protection and a built-in download manager. Configure permissions below or start browsing right away.",
                style = MaterialTheme.typography.bodyMedium,
                color = SkinkThemeTokens.semantic.mutedText
            )

            HorizontalDivider(color = SkinkThemeTokens.semantic.divider)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                OnboardingPermissionRow(
                    icon = Icons.Rounded.Notifications,
                    title = "Notifications",
                    description = "Show download progress and site notifications.",
                    granted = !needsNotifications,
                    actionLabel = "Allow",
                    onAction = { onRequestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) }
                )
            }

            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                OnboardingPermissionRow(
                    icon = Icons.Rounded.Download,
                    title = "Storage access",
                    description = "Save downloaded files to your device Downloads folder.",
                    granted = !needsStorage,
                    actionLabel = "Allow",
                    onAction = { onRequestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE)) }
                )
            }

            OnboardingPermissionRow(
                icon = Icons.Rounded.Language,
                title = "Default browser",
                description = "Optional: open web links from other apps in Skink.",
                granted = false,
                actionLabel = "Open settings",
                onAction = { context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
            )

            Spacer(Modifier.weight(1f))

            Button(
                onClick = onFinish,
                modifier = Modifier.fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
            ) {
                Text("Start browsing")
            }
        }
    }
}

@Composable
private fun OnboardingPermissionRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.md)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = SkinkThemeTokens.semantic.mutedText)
        }
        if (granted) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = "Allowed",
                tint = SkinkThemeTokens.semantic.secure
            )
        } else {
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
            ) {
                Text(actionLabel)
            }
        }
    }
}
