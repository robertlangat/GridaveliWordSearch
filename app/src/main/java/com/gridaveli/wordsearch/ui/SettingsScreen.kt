package com.gridaveli.wordsearch.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gridaveli.wordsearch.R
import com.gridaveli.wordsearch.core.Language
import com.gridaveli.wordsearch.data.ThemeMode
import com.gridaveli.wordsearch.ads.AdsManager
import com.gridaveli.wordsearch.games.PlayGamesManager

const val PRIVACY_POLICY_URL = "https://github.com/robertlangat/GridaveliWordSearch/blob/main/PRIVACY.md"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: GameViewModel, games: PlayGamesManager, ads: AdsManager, onBack: () -> Unit, onSignIn: () -> Unit) {
    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            val rowMod = Modifier.widthIn(max = 600.dp).fillMaxWidth()

            item { Header(stringResource(R.string.puzzle_language), rowMod) }
            item {
                Text(
                    stringResource(R.string.puzzle_language_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = rowMod.padding(horizontal = 16.dp),
                )
            }
            items(Language.entries, key = { it.code }) { lang ->
                val selected = lang == vm.language
                Row(
                    rowMod
                        .selectable(selected = selected, role = Role.RadioButton) { vm.setPuzzleLanguage(lang) }
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(lang.nativeName, style = MaterialTheme.typography.bodyLarge)
                        Text(lang.englishName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(stringResource(R.string.level_n, vm.progressFor(lang).level), style = MaterialTheme.typography.bodySmall)
                }
            }

            item { HorizontalDivider(rowMod.padding(vertical = 8.dp)); Header(stringResource(R.string.theme), rowMod) }
            items(ThemeMode.entries) { mode ->
                val label = when (mode) {
                    ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                    ThemeMode.DARK -> stringResource(R.string.theme_dark)
                }
                Row(
                    rowMod.selectable(selected = vm.settings.theme == mode, role = Role.RadioButton) { vm.setTheme(mode) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = vm.settings.theme == mode, onClick = null)
                    Text(label, Modifier.padding(start = 12.dp))
                }
            }

            item {
                HorizontalDivider(rowMod.padding(vertical = 8.dp))
                SwitchRow(stringResource(R.string.sound), vm.settings.sound, rowMod) { vm.setSound(it) }
                SwitchRow(stringResource(R.string.haptics), vm.settings.haptics, rowMod) { vm.setHaptics(it) }
            }

            item {
                HorizontalDivider(rowMod.padding(vertical = 8.dp))
                Header(stringResource(R.string.app_language), rowMod)
                Column(rowMod.padding(horizontal = 16.dp)) {
                    Text(stringResource(R.string.app_language_summary), style = MaterialTheme.typography.bodySmall)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        OutlinedButton(onClick = {
                            val intent = Intent(AndroidSettings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            runCatching { context.startActivity(intent) }
                        }) { Text(stringResource(R.string.app_language_open)) }
                    }
                }
            }

            item {
                HorizontalDivider(rowMod.padding(vertical = 8.dp))
                Header(stringResource(R.string.play_games), rowMod)
                Column(rowMod.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    PlayGamesStatus(games, vm.profile.scorePending || vm.profile.pendingAchievements.isNotEmpty(), onSignIn)
                    games.lastError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            }
            item {
                HorizontalDivider(rowMod.padding(vertical = 8.dp))
                OutlinedButton(
                    onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL))) }
                    },
                    modifier = rowMod.padding(horizontal = 16.dp),
                ) { Text(stringResource(R.string.privacy_policy)) }
            }
            if (ads.privacyOptionsRequired) {
                item {
                    HorizontalDivider(rowMod.padding(vertical = 8.dp))
                    Header(stringResource(R.string.ads_section), rowMod)
                    OutlinedButton(onClick = ads::showPrivacyOptions, modifier = rowMod.padding(horizontal = 16.dp)) {
                        Text(stringResource(R.string.privacy_options))
                    }
                }
            }
            item { androidx.compose.foundation.layout.Spacer(Modifier.padding(16.dp)) }
        }
    }
}

@Composable
private fun Header(text: String, modifier: Modifier) {
    Text(
        text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, modifier: Modifier, onChange: (Boolean) -> Unit) {
    Row(
        modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

