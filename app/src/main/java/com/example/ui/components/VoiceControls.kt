package com.example.ui.components

import android.app.Activity
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.example.data.model.AppLanguage
import com.example.data.prefs.UserPrefs
import com.example.util.NativeSttController

/**
 * Lance la dictée vocale native Android via l'activité système RecognizerIntent
 * sans demander la permission sensible RECORD_AUDIO.
 */
@Composable
fun rememberVoiceMicTrigger(
    sttController: NativeSttController,
    prefs: UserPrefs,
    onResult: (String) -> Unit,
    onNotice: (String) -> Unit,
): () -> Unit {
    val latestPrefs by rememberUpdatedState(prefs)
    val latestOnResult by rememberUpdatedState(onResult)
    val latestOnNotice by rememberUpdatedState(onNotice)

    val speechActivityLauncher = rememberLauncherForActivityResult(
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

    DisposableEffect(sttController) {
        onDispose { sttController.stopListening() }
    }

    return remember(sttController, speechActivityLauncher) {
        {
            if (sttController.isListening.value) {
                sttController.stopListening()
            } else {
                val p = latestPrefs
                runCatching {
                    speechActivityLauncher.launch(
                        sttController.buildRecognizerIntent(
                            languageTag = p.sttLanguageTag,
                            preferOffline = p.sttPreferOffline,
                            appLanguage = p.appLanguage,
                        )
                    )
                }.onFailure {
                    latestOnNotice(
                        when (p.appLanguage.resolve()) {
                            AppLanguage.EN -> "No speech recognition service available on this device."
                            AppLanguage.AR -> "لا توجد خدمة تعرّف صوتي متاحة على هذا الجهاز."
                            else -> "Aucun service de reconnaissance vocale disponible sur cet appareil."
                        }
                    )
                }
            }
        }
    }
}
