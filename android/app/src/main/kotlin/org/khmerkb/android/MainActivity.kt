package org.khmerkb.android

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.khmerkb.android.data.SettingsStore
import org.khmerkb.android.keyboard.ThemePalette
import org.khmerkb.core.cluster.ShifterPosition
import org.khmerkb.core.compose.BackspaceMode
import org.khmerkb.core.layout.DigitStyle
import org.khmerkb.core.layout.RowMode
import org.khmerkb.core.settings.KeyboardSettings
import org.khmerkb.core.theme.Appearance
import org.khmerkb.core.theme.BackgroundType
import org.khmerkb.core.theme.ContrastChecker
import org.khmerkb.core.theme.Theme
import org.khmerkb.core.theme.ThemeMode
import java.util.Locale

/** Container app: setup guide, settings, theme gallery, typing test. Khmer and English UI (res/values-km). */
class MainActivity : ComponentActivity() {
    private lateinit var store: SettingsStore
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = SettingsStore(this)
        setContent {
            val dark = isSystemInDarkTheme()
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                App(store, resumeTick)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++ // re-check whether the keyboard is enabled/selected after returning from system settings
    }
}

private enum class Tab { SETUP, SETTINGS, THEMES, TEST, ABOUT }

@Composable
private fun App(store: SettingsStore, resumeTick: Int) {
    var tab by remember { mutableStateOf(Tab.SETUP) }
    var showWords by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(store.load()) }
    val update: (KeyboardSettings) -> Unit = { settings = it.sanitized(); store.save(settings) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                listOf(
                    Tab.SETUP to ("⚙︎" to R.string.tab_setup),
                    Tab.SETTINGS to ("☰" to R.string.tab_settings),
                    Tab.THEMES to ("🎨" to R.string.tab_themes),
                    Tab.TEST to ("⌨" to R.string.tab_test),
                    Tab.ABOUT to ("ℹ︎" to R.string.tab_about),
                ).forEach { (t, v) ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Text(v.first, fontSize = 18.sp) },
                        label = { Text(stringResource(v.second)) },
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                Tab.SETUP -> SetupScreen(resumeTick)
                Tab.SETTINGS ->
                    if (showWords) LearnedWordsScreen(store, onBack = { showWords = false })
                    else SettingsScreen(settings, update, onClearWords = store::clearLearnedWords, onShowWords = { showWords = true })
                Tab.THEMES -> ThemesScreen(store, settings, update)
                Tab.TEST -> TestScreen()
                Tab.ABOUT -> AboutScreen()
            }
        }
    }
}

// ---------------------------------------------------------------------------------------- setup

@Composable
private fun SetupScreen(resumeTick: Int) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val (enabled, selected) = remember(resumeTick) { keyboardStatus(ctx) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Image(
            painter = painterResource(R.drawable.logo_wordmark),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.fillMaxWidth(0.8f).widthIn(max = 380.dp).align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.setup_step1))
        if (enabled) Text(stringResource(R.string.setup_done), color = MaterialTheme.colorScheme.primary)
        else Button(onClick = { ctx.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) {
            Text(stringResource(R.string.setup_step1_button))
        }
        Text(stringResource(R.string.setup_step2))
        if (selected) Text(stringResource(R.string.setup_done), color = MaterialTheme.colorScheme.primary)
        else Button(enabled = enabled, onClick = {
            (ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        }) { Text(stringResource(R.string.setup_step2_button)) }
        Text(stringResource(R.string.setup_tips), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.setup_privacy), style = MaterialTheme.typography.bodySmall)
    }
}

// ---------------------------------------------------------------------------------------- about & support

/**
 * Donation QR image. Not in the source code: put the bank's QR (e.g. KHQR) at
 * android/app/src/main/assets/donate_qr.png and rebuild. Until then a placeholder is shown.
 */
private const val DONATE_QR_ASSET = "donate_qr.png"

private fun loadDonationQr(ctx: Context): android.graphics.Bitmap? =
    runCatching { ctx.assets.open(DONATE_QR_ASSET).use { android.graphics.BitmapFactory.decodeStream(it) } }.getOrNull()

/** Copies the QR to the shared cache folder and opens the share sheet (banking app, gallery, …). */
private fun shareDonationQr(ctx: Context, title: String) {
    runCatching {
        val dir = java.io.File(ctx.cacheDir, "share").apply { mkdirs() }
        val file = java.io.File(dir, DONATE_QR_ASSET)
        ctx.assets.open(DONATE_QR_ASSET).use { input -> file.outputStream().use { input.copyTo(it) } }
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
private fun AboutScreen() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val qr = remember { loadDonationQr(ctx)?.asImageBitmap() }
    val account = stringResource(R.string.donate_account)
    val link = stringResource(R.string.donate_link)
    val shareTitle = stringResource(R.string.support_share)
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Image(
            painter = painterResource(R.drawable.logo_wordmark),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.fillMaxWidth(0.8f).widthIn(max = 380.dp).align(Alignment.CenterHorizontally),
        )

        Text(stringResource(R.string.about_purpose_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.about_purpose))

        Text(stringResource(R.string.about_goals_title), style = MaterialTheme.typography.titleMedium)
        for (goal in listOf(R.string.about_goal_1, R.string.about_goal_2, R.string.about_goal_3)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("•")
                Text(stringResource(goal))
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.support_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.support_body))
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .then(
                    // the image keeps its own shape (a plain square QR or a taller bank card like KHQR)
                    if (qr != null) Modifier.widthIn(max = 300.dp).fillMaxWidth(0.8f).aspectRatio(qr.width.toFloat() / qr.height)
                    else Modifier.size(240.dp)
                )
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (qr != null) {
                Image(
                    bitmap = qr,
                    contentDescription = stringResource(R.string.support_qr_description),
                    // smooth down-scaling keeps the QR squares clean on a large image
                    filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    stringResource(R.string.support_qr_missing),
                    color = Color(0xFF5F6368),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (account.isNotBlank()) {
            Text(account, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        if (qr != null) {
            OutlinedButton(onClick = { shareDonationQr(ctx, shareTitle) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(shareTitle)
            }
            Text(stringResource(R.string.support_same_phone), style = MaterialTheme.typography.bodySmall)
        }
        if (link.isNotBlank()) {
            OutlinedButton(
                onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(link))) } },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) { Text(stringResource(R.string.support_open_link)) }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(
                painter = painterResource(R.drawable.logo_icon),
                contentDescription = null, // the app name is read out next to it
                modifier = Modifier.size(48.dp),
            )
            Column {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleSmall)
                Text("Version ${BuildConfigCompat.versionName(ctx)}", style = MaterialTheme.typography.bodySmall)
            }
        }
        Text(stringResource(R.string.setup_privacy), style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.about_dictionary), style = MaterialTheme.typography.bodySmall)
    }
}

private fun keyboardStatus(ctx: Context): Pair<Boolean, Boolean> {
    val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    val ours = imm.enabledInputMethodList.firstOrNull { it.packageName == ctx.packageName }
    val current = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
    return (ours != null) to (ours != null && current == ours.id)
}

private object BuildConfigCompat {
    fun versionName(ctx: Context): String =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
}

// ---------------------------------------------------------------------------------------- settings

@Composable
private fun SettingsScreen(
    s: KeyboardSettings,
    update: (KeyboardSettings) -> Unit,
    onClearWords: () -> Unit,
    onShowWords: () -> Unit,
) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.settings_rows), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(s.rowMode == RowMode.FOUR_ROW, { update(s.copy(rowMode = RowMode.FOUR_ROW)) }, { Text(stringResource(R.string.settings_rows4)) })
            FilterChip(s.rowMode == RowMode.FIVE_ROW, { update(s.copy(rowMode = RowMode.FIVE_ROW)) }, { Text(stringResource(R.string.settings_rows5)) })
        }
        Text(stringResource(R.string.settings_swipe, s.swipeThreshold.toInt()))
        Slider(
            value = s.swipeThreshold,
            onValueChange = { update(s.copy(swipeThreshold = it)) },
            valueRange = KeyboardSettings.MIN_SWIPE..KeyboardSettings.MAX_SWIPE,
        )
        Text(stringResource(R.string.settings_longpress, s.longPressMs))
        Slider(
            value = s.longPressMs.toFloat(),
            onValueChange = { update(s.copy(longPressMs = it.toInt())) },
            valueRange = 200f..1000f,
        )
        Toggle(R.string.settings_backspace_cluster, s.backspaceMode == BackspaceMode.CLUSTER) {
            update(s.copy(backspaceMode = if (it) BackspaceMode.CLUSTER else BackspaceMode.CODE_POINT))
        }
        Toggle(R.string.settings_arabic_digits, s.digits == DigitStyle.ARABIC) {
            update(s.copy(digits = if (it) DigitStyle.ARABIC else null))
        }
        Toggle(R.string.settings_haptics, s.haptics) { update(s.copy(haptics = it)) }
        Toggle(R.string.settings_sounds, s.sounds) { update(s.copy(sounds = it)) }
        Toggle(R.string.settings_space_swipe, s.spacebarLanguageSwipe) { update(s.copy(spacebarLanguageSwipe = it)) }
        Toggle(R.string.settings_space_cursor, s.spacebarCursor) { update(s.copy(spacebarCursor = it)) }
        Toggle(R.string.settings_two_finger, s.twoFingerRowSwitch) { update(s.copy(twoFingerRowSwitch = it)) }
        Toggle(R.string.settings_shifter_after, s.shifterPosition == ShifterPosition.AFTER_SUBSCRIPT) {
            update(s.copy(shifterPosition = if (it) ShifterPosition.AFTER_SUBSCRIPT else ShifterPosition.BEFORE_SUBSCRIPT))
        }

        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.settings_suggestions), style = MaterialTheme.typography.titleMedium)
        Toggle(R.string.settings_suggest_emoji, s.suggestEmoji) { update(s.copy(suggestEmoji = it)) }
        Toggle(R.string.settings_learn_words, s.learnWords) { update(s.copy(learnWords = it)) }
        Text(stringResource(R.string.settings_learn_words_hint), style = MaterialTheme.typography.bodySmall)

        var confirm by remember { mutableStateOf(false) }
        var cleared by remember { mutableStateOf(false) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onShowWords) { Text(stringResource(R.string.settings_show_words)) }
            OutlinedButton(onClick = { confirm = true }) { Text(stringResource(R.string.settings_clear_words)) }
        }
        if (cleared) Text(stringResource(R.string.settings_clear_words_done), color = MaterialTheme.colorScheme.primary)
        if (confirm) AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.settings_clear_words)) },
            text = { Text(stringResource(R.string.settings_clear_words_confirm)) },
            confirmButton = {
                TextButton(onClick = { onClearWords(); confirm = false; cleared = true }) {
                    Text(stringResource(R.string.settings_clear_words_yes), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Learned words, most used first, with search and per-word remove. */
@Composable
private fun LearnedWordsScreen(store: SettingsStore, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var words by remember { mutableStateOf(store.loadLearnedWords().entries()) }
    var query by remember { mutableStateOf("") }
    val shown = remember(words, query) {
        val q = query.trim()
        if (q.isEmpty()) words else words.filter { it.first.contains(q, ignoreCase = true) }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ " + stringResource(R.string.back)) }
            Text(
                stringResource(R.string.words_title, words.size),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text(stringResource(R.string.words_search)) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (shown.isEmpty()) {
            Text(
                stringResource(if (words.isEmpty()) R.string.words_empty else R.string.words_no_match),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(shown, key = { it.first }) { (word, count) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(word, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    Text(
                        stringResource(R.string.words_count, count),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    TextButton(onClick = {
                        store.forgetLearnedWord(word)
                        words = words.filter { it.first != word }
                    }) { Text(stringResource(R.string.words_remove), color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@Composable
private fun Toggle(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

// ---------------------------------------------------------------------------------------- themes

@Composable
private fun ThemesScreen(store: SettingsStore, s: KeyboardSettings, update: (KeyboardSettings) -> Unit) {
    val themes = remember { store.allThemes() }
    val systemDark = isSystemInDarkTheme()
    val active = s.theme.resolve(systemDark, themes)
    val lang = Locale.getDefault().language
    LazyColumn(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.themes_mode), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    ThemeMode.SYSTEM to R.string.themes_system, ThemeMode.LIGHT to R.string.themes_light,
                    ThemeMode.DARK to R.string.themes_dark, ThemeMode.FIXED to R.string.themes_fixed,
                ).forEach { (m, label) ->
                    FilterChip(s.theme.mode == m, { update(s.copy(theme = s.theme.copy(mode = m, themeId = s.theme.themeId ?: active.id))) }, { Text(stringResource(label)) })
                }
            }
        }
        items(themes, key = { it.id }) { t ->
            ThemeCard(t, lang, isActive = t.id == active.id) {
                val sel = s.theme
                val newSel = when (sel.mode) {
                    ThemeMode.FIXED -> sel.copy(themeId = t.id)
                    else -> if (t.appearance == Appearance.DARK) sel.copy(darkThemeId = t.id) else sel.copy(lightThemeId = t.id)
                }
                update(s.copy(theme = newSel))
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ThemeCard(t: Theme, lang: String, isActive: Boolean, onClick: () -> Unit) {
    val p = remember(t) { ThemePalette(t, null) }
    val bg = if (t.background.type == BackgroundType.GRADIENT && p.gradient.size >= 2)
        Brush.verticalGradient(p.gradient.map { Color(it) }) else Brush.verticalGradient(listOf(Color(p.background), Color(p.background)))
    val warn = remember(t) { ContrastChecker.check(t).isNotEmpty() }
    Column(
        Modifier.fillMaxWidth()
            .border(if (isActive) 3.dp else 1.dp, if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.name.get(lang), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (isActive) Text(stringResource(R.string.themes_active), color = MaterialTheme.colorScheme.primary)
            if (warn) Text(" ⚠ " + stringResource(R.string.themes_contrast_warning), color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(8.dp))
        // Mini preview drawn like the real keyboard: main letter in the middle with the sub letter below it,
        // and a bottom row with "?", the tinted spacebar and return.
        Column(
            Modifier.fillMaxWidth().background(bg, RoundedCornerShape(8.dp)).padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ក" to "គ", "ត" to "ទ", "◌ា" to "◌ាំ", "ស" to "ៃ").forEach { (m, sub) ->
                    PreviewKey(t, p, Modifier.weight(1f), m, sub, Color(p.key), Color(p.main))
                }
                PreviewKey(t, p, Modifier.weight(1f), "⌫", null, Color(p.functionKey), Color(p.main))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PreviewKey(t, p, Modifier.weight(1f), "?", "!", Color(p.key), Color(p.main))
                PreviewKey(t, p, Modifier.weight(3f), "ដកឃ្លា", null, Color(p.spaceKey), Color(p.spaceLabel), mainSize = 13)
                PreviewKey(t, p, Modifier.weight(1f), "⏎", null, Color(p.functionKey), Color(p.main))
            }
        }
    }
}

/** One key of the theme preview, laid out like KeyboardView (sub letter centred below the main one). */
@Composable
private fun PreviewKey(
    t: Theme, p: ThemePalette, modifier: Modifier,
    main: String, sub: String?, fill: Color, labelColor: Color, mainSize: Int = 18,
) {
    val shape = RoundedCornerShape(t.key.cornerRadius.dp)
    Box(
        modifier.height(46.dp)
            .background(fill, shape)
            .then(if (t.key.borderWidth > 0f) Modifier.border(t.key.borderWidth.dp, Color(p.border), shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(main, color = labelColor, fontSize = mainSize.sp, lineHeight = (mainSize + 4).sp, maxLines = 1)
            if (sub != null) Text(sub, color = Color(p.sub), fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1)
        }
    }
}

// ---------------------------------------------------------------------------------------- test

@Composable
private fun TestScreen() {
    var text by remember { mutableStateOf("") }
    Column(Modifier.padding(20.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
            placeholder = { Text(stringResource(R.string.test_hint)) },
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 22.sp),
        )
        Spacer(Modifier.width(1.dp))
    }
}
