package org.prairieserver.prairie.tv.ui.screens.settings.diagnostics

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import org.prairieserver.prairie.common.diagnostics.DiagnosticsPrompt
import org.prairieserver.prairie.common.diagnostics.diagnosticsReportsReadyText
import org.prairieserver.prairie.common.R as CommonR
import org.prairieserver.prairie.tv.ui.focus.TvModalRestoreMaxAttempts
import org.prairieserver.prairie.tv.ui.focus.requestFocusUntilObserved
import org.prairieserver.prairie.tv.ui.focus.tvModalFocusBoundary

@Composable
fun TvDiagnosticsPromptScreen(
    prompt: DiagnosticsPrompt,
    onReview: () -> Unit,
    onSend: () -> Unit,
    onAlwaysSend: () -> Unit,
    onDontSend: () -> Unit,
    allowAlwaysSend: Boolean = true,
    canManageConsent: Boolean = true,
) {
    var confirmAlways by remember { mutableStateOf(false) }
    val safeFocus = remember(prompt.reportId, confirmAlways) { FocusRequester() }
    var modalHasFocus by remember(prompt.reportId, confirmAlways) {
        mutableStateOf(false)
    }

    // This is a separate window, but it is still composed while the crashed
    // route is settling. Retry until focus acquisition is observed: an accepted
    // request is not evidence that the safe default actually received focus.
    LaunchedEffect(prompt.reportId, confirmAlways) {
        requestFocusUntilObserved(
            maxAttempts = TvModalRestoreMaxAttempts,
            awaitAttempt = { delay(60L) },
            requestFocus = {
                safeFocus.requestFocus()
                true
            },
            isFocused = { modalHasFocus },
        )
    }

    Dialog(
        onDismissRequest = onDontSend,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .onFocusChanged { modalHasFocus = it.hasFocus }
                    .tvModalFocusBoundary(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier.width(560.dp).padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (confirmAlways && allowAlwaysSend && canManageConsent) {
                        Text(
                            stringResource(CommonR.string.diagnostics_alwaysSend_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(stringResource(CommonR.string.diagnostics_alwaysSend_tvBody))
                        TvDiagnosticsAction(
                            stringResource(CommonR.string.diagnostics_alwaysSend_action),
                            icon = Icons.AutoMirrored.Filled.Send,
                            onClick = onAlwaysSend,
                        )
                        TvDiagnosticsAction(
                            stringResource(CommonR.string.common_cancel),
                            icon = Icons.Filled.Close,
                            onClick = { confirmAlways = false },
                            modifier = Modifier.focusRequester(safeFocus),
                        )
                    } else {
                        Text(
                            stringResource(CommonR.string.diagnostics_prompt_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(diagnosticsReportsReadyText(prompt))
                        if (!allowAlwaysSend) {
                            Text(
                                stringResource(CommonR.string.diagnostics_prompt_privacyNotice),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TvDiagnosticsAction(stringResource(CommonR.string.diagnostics_prompt_review), icon = Icons.Filled.Visibility, onClick = onReview)
                        TvDiagnosticsAction(stringResource(CommonR.string.diagnostics_consent_confirm), icon = Icons.AutoMirrored.Filled.Send, onClick = onSend)
                        if (allowAlwaysSend && canManageConsent) {
                            TvDiagnosticsAction(
                                stringResource(CommonR.string.diagnostics_alwaysSend_action),
                                icon = Icons.AutoMirrored.Filled.Send,
                                onClick = { confirmAlways = true },
                            )
                        }
                        TvDiagnosticsAction(
                            stringResource(CommonR.string.diagnostics_prompt_dontSend),
                            icon = Icons.Filled.Block,
                            onClick = onDontSend,
                            modifier = Modifier.focusRequester(safeFocus),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TvDiagnosticsConfirmation(
    title: String,
    message: String,
    confirmLabel: String,
    confirmIcon: ImageVector,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cancelFocus = remember { FocusRequester() }
    var confirmationHasFocus by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        requestFocusUntilObserved(
            maxAttempts = TvModalRestoreMaxAttempts,
            awaitAttempt = { withFrameNanos { } },
            requestFocus = cancelFocus::requestFocus,
            isFocused = { confirmationHasFocus },
        )
    }
    BackHandler(onBack = onDismiss)
    Surface(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .onFocusChanged { confirmationHasFocus = it.hasFocus }
                .background(Color.Black.copy(alpha = 0.9f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.width(520.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(message)
                TvDiagnosticsAction(confirmLabel, icon = confirmIcon, onClick = onConfirm)
                TvDiagnosticsAction(
                    stringResource(CommonR.string.common_cancel),
                    icon = Icons.Filled.Close,
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(cancelFocus),
                )
            }
        }
    }
}
