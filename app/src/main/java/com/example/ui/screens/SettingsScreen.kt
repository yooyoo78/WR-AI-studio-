package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoSizeSelectSmall
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import com.example.data.ai.AiModelCatalog
import com.example.data.ai.AiProviderId
import com.example.data.ai.ExternalApiKeyStatus
import com.example.data.local.CoachCacheStats
import com.example.data.local.UserPreferences
import com.example.data.model.AppDarkThemePreset
import com.example.data.model.AppFontPreset
import com.example.data.model.AppLanguage
import com.example.data.model.IconSizePreset
import com.example.data.model.OverlayCornerAnchor
import com.example.data.model.OverlaySizePreset
import com.example.data.model.OverlayWindowRatioPreset
import com.example.data.model.TextScalePreset
import com.example.ui.components.AbilityIconBadge
import com.example.ui.components.FreeApiKeysBottomSheet
import com.example.ui.components.HextechCard
import com.example.ui.components.LocalOverlayContainerMode
import com.example.ui.components.ModelPickerBottomSheet
import com.example.ui.theme.AdvantageEmerald
import com.example.ui.theme.ArcaneCyan
import com.example.ui.theme.HextechGold
import com.example.ui.theme.HextechGoldBright
import com.example.ui.theme.LocalInGameMiniMode
import com.example.ui.theme.LocalRiftPalette
import com.example.ui.theme.LocalUiStrings
import com.example.ui.theme.ThreatCrimson
import com.example.ui.theme.fontFamilyFor
import com.example.ui.theme.minimalSurfaceBorder
import com.example.ui.theme.riftPaletteFor
import com.example.ui.viewmodel.ProviderKeyTestState
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  preferences: UserPreferences,
  keyStatus: ExternalApiKeyStatus = ExternalApiKeyStatus(),
  keyTestStates: Map<AiProviderId, ProviderKeyTestState> = emptyMap(),
  cacheStats: CoachCacheStats = CoachCacheStats(),
  cooldownModelIds: Set<String> = emptySet(),
  onSelectLanguage: (AppLanguage) -> Unit,
  onChangeFontScale: (Float) -> Unit,
  onSelectThemePreset: (AppDarkThemePreset) -> Unit = {},
  onSelectFontPreset: (AppFontPreset) -> Unit = {},
  onSelectIconSizePreset: (IconSizePreset) -> Unit = {},
  onToggleHighContrast: (Boolean) -> Unit,
  onToggleMiniMode: (Boolean) -> Unit,
  onOpenMiniTutorial: () -> Unit = {},
  onSelectCoachModel: (String) -> Unit = {},
  onSaveAndTestApiKey: (AiProviderId, String) -> Unit = { _, _ -> },
  onClearApiKey: (AiProviderId) -> Unit = {},
  onClearAiCache: () -> Unit = {},
  isOverlayHubRunning: Boolean = false,
  onToggleOverlayHub: (Boolean) -> Unit = {},
  onSelectOverlayRatio: (OverlayWindowRatioPreset) -> Unit = {},
  onSelectOverlaySize: (OverlaySizePreset) -> Unit = {},
  onSelectOverlayCorner: (OverlayCornerAnchor) -> Unit = {},
  onChangeOverlayOpacity: (Float) -> Unit = {},
  onToggleOverlayZeroOcclusion: (Boolean) -> Unit = {},
  onChangeOverlayCountdown: (Int) -> Unit = {},
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val strings = LocalUiStrings.current
  val palette = LocalRiftPalette.current
  val isMiniMode = LocalInGameMiniMode.current
  val inOverlay = LocalOverlayContainerMode.current
  val lang = preferences.language
  var showModelPicker by remember { mutableStateOf(false) }
  var showKeysSheet by remember { mutableStateOf(false) }

  Scaffold(
    contentWindowInsets =
      if (inOverlay) androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)
      else androidx.compose.material3.ScaffoldDefaults.contentWindowInsets,
    topBar = {
      TopAppBar(
        windowInsets =
          if (inOverlay) androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)
          else TopAppBarDefaults.windowInsets,
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = palette.textPrimary,
          ),
        title = { Text(strings.settingsTitle, modifier = Modifier.testTag("settings_title_text")) },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
      )
    }
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 720.dp).testTag("settings_lazy_column"),
        contentPadding = PaddingValues(if (isMiniMode) 10.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (isMiniMode) 10.dp else 14.dp),
      ) {
        // Language Selector (Thai default + English)
        item(key = "settings_lang_section") {
          HextechCard(accentColor = palette.primary) {
            Text(text = strings.languageSectionTitle, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              AppLanguage.entries.forEach { option ->
                FilterChip(
                  selected = preferences.language == option,
                  onClick = { onSelectLanguage(option) },
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .testTag("settings_lang_${option.code}"),
                  label = { Text(option.displayLabel) },
                )
              }
            }
          }
        }

        // 4 Dark GUI Theme Modes
        item(key = "settings_theme_section") {
          HextechCard(
            accentColor = palette.primary,
            modifier = Modifier.testTag("settings_theme_card"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Palette,
                contentDescription = null,
                tint = palette.primaryBright,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = strings.themeSectionTitle,
                style = MaterialTheme.typography.titleMedium,
              )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text =
                if (lang == AppLanguage.TH) {
                  "เลือกโทนมืดได้ 4 รูปแบบตามสภาพแสง และสลับด่วนจากแถบทางลัดบนหน้าหลักได้"
                } else {
                  "Pick from 4 dark palettes or cycle quickly via the Home shortcut tile."
                },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              AppDarkThemePreset.entries.forEach { preset ->
                val p = riftPaletteFor(preset)
                val selected = preferences.darkThemePreset == preset
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = if (selected) p.surfaceHigh else p.surfaceNavy,
                  border =
                    if (selected) BorderStroke(1.25.dp, p.primaryBright.copy(alpha = 0.72f))
                    else minimalSurfaceBorder(),
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .semantics { this.selected = selected }
                      .clip(RoundedCornerShape(12.dp))
                      .clickable { onSelectThemePreset(preset) }
                      .testTag("settings_theme_${preset.id}"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Box(
                      modifier =
                        Modifier.size(14.dp)
                          .clip(CircleShape)
                          .background(p.primary)
                          .border(1.dp, p.textPrimary.copy(alpha = 0.5f), CircleShape)
                    )
                    Box(
                      modifier =
                        Modifier.size(12.dp)
                          .clip(CircleShape)
                          .background(p.secondary)
                    )
                    Text(
                      text = preset.displayLabel(lang),
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                      color = if (selected) p.primaryBright else p.textPrimary,
                    )
                    if (selected) {
                      Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = p.primaryBright,
                        modifier = Modifier.size(15.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // AI Coach Free Models, External Keys & Persistent Cache
        item(key = "settings_ai_providers_section") {
          val activeSpec = AiModelCatalog.findById(preferences.selectedCoachModelId)
          HextechCard(
            accentColor = palette.secondary,
            modifier = Modifier.testTag("settings_ai_providers_card"),
          ) {
            Text(
              text =
                if (lang == AppLanguage.TH) "AI Coach: โมเดลฟรี, Key เสริม & แคชประหยัดโทเคน"
                else "AI Coach: Free Models, Keys & Response Cache",
              style = MaterialTheme.typography.titleMedium,
              color = palette.secondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text =
                if (lang == AppLanguage.TH) {
                  "• โมเดลที่เลือก: ${activeSpec.displayName}\n" +
                    "• Free API Key ที่ใส่แล้ว: ${keyStatus.configuredExternalCount}/3 (Groq / OpenRouter / AI Studio)\n" +
                    "• คำตอบที่แคชลงเครื่อง: ${cacheStats.entryCount} รายการ • ประหยัดซ้ำแล้ว ${cacheStats.totalHitsSaved} ครั้ง (0 โทเคน)"
                } else {
                  "• Active Model: ${activeSpec.displayName}\n" +
                    "• External Free Keys: ${keyStatus.configuredExternalCount}/3 (Groq / OpenRouter / AI Studio)\n" +
                    "• Persistent Cache: ${cacheStats.entryCount} answers saved • ${cacheStats.totalHitsSaved} repeat hits served free"
                },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Surface(
                onClick = { showModelPicker = true },
                shape = RoundedCornerShape(10.dp),
                color = palette.surfaceHigh,
                border = minimalSurfaceBorder(palette.secondary),
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("settings_select_model_button"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = if (lang == AppLanguage.TH) "เลือกโมเดล AI" else "Select AI Model",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.secondary,
                  )
                }
              }
              Surface(
                onClick = { showKeysSheet = true },
                shape = RoundedCornerShape(10.dp),
                color = palette.primaryContainer,
                border = minimalSurfaceBorder(palette.primary),
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("settings_manage_keys_button"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(Icons.Default.Key, contentDescription = null, tint = palette.primaryBright, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = if (lang == AppLanguage.TH) "จัดการ Free Keys" else "Manage Free Keys",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primaryBright,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }
              Surface(
                onClick = { if (cacheStats.entryCount > 0) onClearAiCache() },
                shape = RoundedCornerShape(10.dp),
                color = palette.surfaceHigh,
                border =
                  minimalSurfaceBorder(
                    if (cacheStats.entryCount > 0) ThreatCrimson else null
                  ),
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("settings_clear_cache_button"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    Icons.Default.DeleteSweep,
                    contentDescription = null,
                    tint = if (cacheStats.entryCount > 0) ThreatCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = if (lang == AppLanguage.TH) "ล้างแคช AI" else "Clear AI Cache",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (cacheStats.entryCount > 0) ThreatCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        // Font Family & Adjustable Text Readability Controls
        item(key = "settings_font_section") {
          HextechCard(
            accentColor = palette.secondary,
            modifier = Modifier.testTag("settings_font_card"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Default.TextFields,
                  contentDescription = null,
                  tint = palette.secondary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = strings.fontFamilySectionTitle,
                  style = MaterialTheme.typography.titleMedium,
                )
              }
              Text(
                text = "${(preferences.fontScaleMultiplier * 100).toInt()}%",
                style = MaterialTheme.typography.titleSmall,
                color = palette.secondary,
              )
            }
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              AppFontPreset.entries.forEach { fontOption ->
                val isSelected = preferences.fontPreset == fontOption
                FilterChip(
                  selected = isSelected,
                  onClick = { onSelectFontPreset(fontOption) },
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .testTag("settings_font_${fontOption.id}"),
                  label = {
                    Text(
                      text = fontOption.displayLabel(lang),
                      fontFamily = fontFamilyFor(fontOption),
                    )
                  },
                )
              }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = strings.textSizeSectionTitle,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              TextScalePreset.PRESETS.forEach { preset ->
                val isSelected = abs(preferences.fontScaleMultiplier - preset.multiplier) < 0.03f
                FilterChip(
                  selected = isSelected,
                  onClick = { onChangeFontScale(preset.multiplier) },
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .testTag("settings_scale_${preset.id}"),
                  label = {
                    Text(if (lang == AppLanguage.TH) preset.labelTh else preset.labelEn)
                  },
                )
              }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Slider(
              value = preferences.fontScaleMultiplier,
              onValueChange = onChangeFontScale,
              valueRange = 0.88f..1.30f,
              modifier = Modifier.fillMaxWidth().testTag("settings_font_slider"),
            )

            Spacer(modifier = Modifier.height(8.dp))
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = palette.surfaceHigh,
              border = minimalSurfaceBorder(),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text =
                  if (lang == AppLanguage.TH) {
                    "ตัวอย่างข้อความ (${preferences.fontPreset.displayLabel(lang)}): ออก Stasis Enchant ก่อนไฟต์มังกรที่ 2 เพื่อกันอัลติของ Zed และเก็บสกิล E ไว้หนี"
                  } else {
                    "Preview (${preferences.fontPreset.displayLabel(lang)}): Prioritize Stasis Enchant before 2nd Dragon to nullify Zed's Death Mark combo."
                  },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(10.dp),
              )
            }
          }
        }

        // Icon Size Preset (Compact vs Standard) for Skills, Items, Spells & Runes
        item(key = "settings_icon_size_section") {
          HextechCard(
            accentColor = palette.primary,
            modifier = Modifier.testTag("settings_icon_size_card"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Default.PhotoSizeSelectSmall,
                contentDescription = null,
                tint = palette.primaryBright,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = strings.iconSizeSectionTitle,
                style = MaterialTheme.typography.titleMedium,
              )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text =
                if (lang == AppLanguage.TH) {
                  "ย่อขนาดไอคอนสกิล ไอเทม สเปล และรูนให้กระชับขึ้น เพื่อเพิ่มพื้นที่อ่านชื่อและค่าพลังชัดเจน"
                } else {
                  "Reduces skill, item, spell, and rune icon frames so stat descriptions stay clean and readable."
                },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              IconSizePreset.entries.forEach { preset ->
                FilterChip(
                  selected = preferences.iconSizePreset == preset,
                  onClick = { onSelectIconSizePreset(preset) },
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .testTag("settings_icon_size_${preset.id}"),
                  label = { Text(preset.displayLabel(lang)) },
                )
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              AbilityIconBadge(
                slot = "Q",
                iconUrl = "",
                contentDescription = "Sample skill",
                size = 44.dp,
              )
              AbilityIconBadge(
                slot = "R",
                iconUrl = "",
                contentDescription = "Sample ultimate",
                size = 44.dp,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text =
                    if (lang == AppLanguage.TH) "สัดส่วนไอคอนปัจจุบัน (${preferences.iconSizePreset.displayLabel(lang)})"
                    else "Live icon preview (${preferences.iconSizePreset.displayLabel(lang)})",
                  style = MaterialTheme.typography.labelMedium,
                  color = palette.primaryBright,
                )
                Text(
                  text =
                    if (lang == AppLanguage.TH) "มีผลทันทีกับหน้าวิเคราะห์ 1v5, สกิลแชมเปี้ยน, ไอเทม, สเปล และรูน"
                    else "Applies across 1v5 Analyzer, Champion Skills, Items, Spells, and Runes.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        // Overlay-Hub (Curated 3-Tab Corner Bubble Card)
        item(key = "settings_overlay_hub_section") {
          HextechCard(
            accentColor = palette.primaryBright,
            modifier = Modifier.testTag("settings_overlay_hub_card"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                  text =
                    if (lang == AppLanguage.TH) "โหมด Bubble Card (การ์ดมุมจอ 3 แท็บ)"
                    else "Corner Bubble Card (Curated 3 Tabs)",
                  style = MaterialTheme.typography.titleMedium,
                  color = palette.primaryBright,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text =
                    if (lang == AppLanguage.TH) {
                      "เปิดปุ่ม Bubble ลอยมุมจอ คัดเฉพาะ 3 แท็บจำเป็น: สแกน • AI โค้ช • แก้ทาง/ของ พร้อมการ์ดสรุป 3 บรรทัดไม่บังแมพ"
                    } else {
                      "Floating corner Bubble with 3 essential cards: Scan • AI Coach • Counter & Build, tuned for 3-line readability."
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = isOverlayHubRunning,
                onCheckedChange = onToggleOverlayHub,
                modifier = Modifier.testTag("settings_overlay_hub_switch"),
              )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text =
                if (lang == AppLanguage.TH) "สัดส่วนหน้าต่าง Bubble Card (Window Ratio)"
                else "Overlay Window Ratio Preset",
              style = MaterialTheme.typography.labelLarge,
              color = palette.secondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              OverlayWindowRatioPreset.entries.forEach { preset ->
                FilterChip(
                  selected = preferences.overlayRatioPreset == preset,
                  onClick = { onSelectOverlayRatio(preset) },
                  modifier = Modifier.testTag("settings_overlay_ratio_${preset.id}"),
                  label = { Text(preset.displayLabel(lang)) },
                )
              }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text =
                if (lang == AppLanguage.TH) "ขนาดความกะทัดรัดของหน้าต่าง"
                else "Overlay Compact Size",
              style = MaterialTheme.typography.labelLarge,
              color = palette.secondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OverlaySizePreset.entries.forEach { size ->
                FilterChip(
                  selected = preferences.overlaySizePreset == size,
                  onClick = { onSelectOverlaySize(size) },
                  modifier = Modifier.testTag("settings_overlay_size_${size.id}"),
                  label = { Text(size.displayLabel(lang)) },
                )
              }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                  text =
                    if (lang == AppLanguage.TH) "สแกนไร้การบดบัง (ซ่อนทั้ง Bubble และการ์ด)"
                    else "Zero-Occlusion Scan (Hide Bubble & Card)",
                  style = MaterialTheme.typography.labelLarge,
                )
                Text(
                  text =
                    if (lang == AppLanguage.TH) {
                      "ซ่อนทั้งปุ่ม Bubble และแผงการ์ดชั่วคราว ~0.2 วิ หลังนับถอยหลัง เพื่อไม่ให้ภาพแอพติดในสกรีนช็อต"
                    } else {
                      "Temporarily hides both Bubble & Card right before capture so the overlay never occludes Wild Rift."
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = preferences.overlayZeroOcclusionScan,
                onCheckedChange = onToggleOverlayZeroOcclusion,
                modifier = Modifier.testTag("settings_overlay_zero_occlusion_switch"),
              )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text =
                if (lang == AppLanguage.TH) "มุมยึดการ์ดลอยบนจอ (Corner Anchor)"
                else "Corner Dock Anchor",
              style = MaterialTheme.typography.labelLarge,
              color = palette.secondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              OverlayCornerAnchor.entries.forEach { anchor ->
                FilterChip(
                  selected = preferences.overlayCornerAnchor == anchor,
                  onClick = { onSelectOverlayCorner(anchor) },
                  modifier = Modifier.testTag("settings_overlay_corner_${anchor.id}"),
                  label = { Text(anchor.displayLabel(lang)) },
                )
              }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text =
                if (lang == AppLanguage.TH) "นับถอยหลังซ่อนแอพก่อนสแกน (Countdown)"
                else "Pre-Scan Countdown Hide",
              style = MaterialTheme.typography.labelLarge,
              color = palette.secondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(0, 2).forEach { sec ->
                FilterChip(
                  selected = preferences.overlayCountdownSeconds == sec,
                  onClick = { onChangeOverlayCountdown(sec) },
                  modifier = Modifier.testTag("settings_overlay_countdown_$sec"),
                  label = {
                    Text(
                      when {
                        sec == 0 && lang == AppLanguage.TH -> "ซ่อนทันที (0 วิ)"
                        sec == 0 -> "Instant (0s)"
                        lang == AppLanguage.TH -> "นับถอยหลัง $sec วิ (แนะนำ)"
                        else -> "${sec}s Countdown"
                      }
                    )
                  },
                )
              }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text =
                  if (lang == AppLanguage.TH) "ความทึบหน้าต่าง Bubble Card"
                  else "Overlay Window Opacity",
                style = MaterialTheme.typography.labelLarge,
              )
              Text(
                text = "${(preferences.overlayWindowOpacity * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = palette.primaryBright,
              )
            }
            Slider(
              value = preferences.overlayWindowOpacity,
              onValueChange = onChangeOverlayOpacity,
              valueRange = 0.65f..1.0f,
              modifier = Modifier.fillMaxWidth().testTag("settings_overlay_opacity_slider"),
            )
          }
        }

        // In-Game Mini-Window Mode
        item(key = "settings_mini_mode_section") {
          HextechCard(accentColor = palette.secondary) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                  text = strings.miniModeTitle,
                  style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = strings.miniModeDesc,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = preferences.inGameMiniMode,
                onCheckedChange = onToggleMiniMode,
                modifier = Modifier.testTag("settings_mini_mode_switch"),
              )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
              onClick = onOpenMiniTutorial,
              shape = RoundedCornerShape(10.dp),
              color = palette.surfaceHigh,
              border = minimalSurfaceBorder(palette.secondary),
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("settings_mini_tutorial_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                  contentDescription = null,
                  tint = palette.secondary,
                  modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text =
                    if (lang == AppLanguage.TH) "ดูคู่มือวิธีใช้ Mini-Window & Bubble Mode"
                    else "View Mini-Window & Bubble Mode Guide",
                  style = MaterialTheme.typography.labelLarge,
                  color = palette.secondary,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
        }

        // High-Contrast Card Borders
        item(key = "settings_contrast_section") {
          HextechCard {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                  text = strings.contrastSectionTitle,
                  style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text =
                    if (lang == AppLanguage.TH) {
                      "เพิ่มความชัดของเส้นขอบการ์ดและคอนทราสต์ตัวอักษรเพื่อให้อ่านไวขณะเลือกตัวละคร"
                    } else {
                      "Boosts card rim borders and separation for fast scanning under draft timers."
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = preferences.highContrastCards,
                onCheckedChange = onToggleHighContrast,
                modifier = Modifier.testTag("settings_contrast_switch"),
              )
            }
          }
        }
      }
    }
  }

  if (showModelPicker) {
    ModelPickerBottomSheet(
      selectedModelId = preferences.selectedCoachModelId,
      keyStatus = keyStatus,
      cooldownModelIds = cooldownModelIds,
      forVision = false,
      language = lang,
      onSelectModel = onSelectCoachModel,
      onOpenApiKeys = { showKeysSheet = true },
      onDismiss = { showModelPicker = false },
    )
  }

  if (showKeysSheet) {
    FreeApiKeysBottomSheet(
      keyStatus = keyStatus,
      keyTestStates = keyTestStates,
      language = lang,
      onSaveAndTestKey = onSaveAndTestApiKey,
      onClearKey = onClearApiKey,
      onDismiss = { showKeysSheet = false },
    )
  }
}
