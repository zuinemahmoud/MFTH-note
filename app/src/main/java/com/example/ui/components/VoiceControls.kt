package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.example.data.prefs.UserPrefs
import com.example.util.NativeSttController

/**
 * Gère la permission RECORD_AUDIO, la dictée native SpeechRecognizer
 * et le repli automatique vers l'écran système RecognizerIntent si besoin.
 */
@Composable
fun rememberVoiceMicTrigger(
    sttController: NativeSttController,
    prefs: UserPrefs,
    onResult: (String) -> Unit,
    onNotice: (String) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val latestPrefs by rememberUpdatedState(prefs)
    val latestOnResult by rememberUpdatedState(onResult)
    val latestOnNotice by rememberUpdatedState(onNotice)

    val fallbackIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
                .trim()
            if (spoken.isNotEmpty()) {
                latestOnResult(spoken)
            }
        }
    }

    val startDictationNow = remember(sttController, fallbackIntentLauncher) {
        {
            val p = latestPrefs
            val started = sttController.startListening(
                languageTag = p.sttLanguageTag,
                preferOffline = p.sttPreferOffline,
                onFinalResult = { text -> latestOnResult(text) },
                onError = { err -> latestOnNotice(err) },
            )
            if (!started) {
                runCatching {
                    fallbackIntentLauncher.launch(
                        sttController.buildRecognizerIntent(
                            languageTag = p.sttLanguageTag,
                            preferOffline = p.sttPreferOffline,
                        )
                    )
                }.onFailure {
                    latestOnNotice("Aucun service de reconnaissance vocale disponible sur cet appareil.")
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startDictationNow()
        } else {
            latestOnNotice("Permission micro refusée. Autorisez-la dans les réglages Android pour dicter.")
        }
    }

    DisposableEffect(sttController) {
        onDispose { sttController.stopListening() }
    }

    return remember(context, sttController, startDictationNow, permissionLauncher) {
        {
            if (sttController.isListening.value) {
                sttController.stopListening()
            } else {
                val hasPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPermission) {
                    startDictationNow()
                } else {
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }
    }
}
