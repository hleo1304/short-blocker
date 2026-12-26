package com.shortblocker.app.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.telecom.TelecomManager
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shortblocker.app.R
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerPreferences
import com.shortblocker.app.ui.theme.LocalShortBlockerThemeTokens
import java.text.Collator
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_ICON_CACHE_ENTRIES = 128
private const val ICON_BITMAP_SIZE_PX = 96
private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

private val MONOCHROME_COLOR_FILTER: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply { setToSaturation(0f) }
)

private val COMBINING_DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

data class InstalledAppItem(
    val packageName: String,
    val label: String,
    val isInstalled: Boolean = true
)

object InstalledAppCatalog {

    fun shouldExcludePackage(
        packageName: String?,
        ownPackageName: String,
        dynamicExcludedPackages: Set<String> = emptySet()
    ): Boolean {
        val normalized = packageName?.trim() ?: return true
        if (normalized.isEmpty()) return true
        if (normalized in dynamicExcludedPackages) return true
        return BlockTarget.isExcludedPackage(normalized, ownPackageName)
    }

    fun querySelectableApps(
        context: Context,
        currentlySelectedPackages: Set<String> = emptySet()
    ): List<InstalledAppItem> {
        val appContext = context.applicationContext ?: context
        val pm = appContext.packageManager
        val ownPackageName = appContext.packageName
        val prefs = BlockerPreferences(appContext)
        val dynamicExcluded = queryDynamicExcludedPackages(appContext, pm)

        val itemsByPackage = LinkedHashMap<String, InstalledAppItem>()
        val selectedLabelsToPersist = LinkedHashMap<String, String>()
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launcherEntries = queryActivitiesCompat(pm, launcherIntent)

        for (resolveInfo in launcherEntries) {
            val pkg = resolveInfo.activityInfo?.packageName?.trim() ?: continue
            if (pkg in itemsByPackage) continue
            if (!BlockTarget.isValidPackageName(pkg)) continue
            if (shouldExcludePackage(pkg, ownPackageName, dynamicExcluded)) continue

            val resolvedLabel = BlockTarget.getCachedMemoryLabel(pkg)
                ?: runCatching {
                    resolveInfo.loadLabel(pm).toString().trim()
                }.getOrDefault("")
            if (resolvedLabel.isNotEmpty()) {
                BlockTarget.putCachedMemoryLabel(pkg, resolvedLabel)
                if (pkg in currentlySelectedPackages) {
                    selectedLabelsToPersist[pkg] = resolvedLabel
                }
            }
            val displayLabel = resolvedLabel
                .takeIf { it.isNotEmpty() }
                ?: prefs.getCachedAppLabel(pkg)
                ?: BlockTarget.forAppPackage(pkg)?.fallbackDisplayName
                ?: pkg

            itemsByPackage[pkg] = InstalledAppItem(
                packageName = pkg,
                label = displayLabel,
                isInstalled = true
            )
        }

        if (selectedLabelsToPersist.isNotEmpty()) {
            prefs.cacheAppLabels(selectedLabelsToPersist)
        }

        for (rawPkg in currentlySelectedPackages) {
            val pkg = rawPkg.trim()
            if (pkg in itemsByPackage) continue
            if (!BlockTarget.isValidPackageName(pkg)) continue
            if (shouldExcludePackage(pkg, ownPackageName, dynamicExcluded)) continue

            val fallbackLabel = BlockTarget.forAppPackage(pkg)?.getDisplayName(appContext) ?: pkg
            itemsByPackage[pkg] = InstalledAppItem(
                packageName = pkg,
                label = fallbackLabel,
                isInstalled = false
            )
        }

        val locale = activeLocale(appContext)
        val collator = Collator.getInstance(locale).apply {
            strength = Collator.PRIMARY
        }

        return itemsByPackage.values.sortedWith { a, b ->
            val cmp = collator.compare(a.label, b.label)
            if (cmp != 0) cmp else a.packageName.compareTo(b.packageName)
        }
    }

    private fun queryDynamicExcludedPackages(
        context: Context,
        pm: PackageManager
    ): Set<String> {
        val excluded = LinkedHashSet<String>()

        runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            for (info in queryActivitiesCompat(pm, homeIntent)) {
                info.activityInfo?.packageName?.trim()?.takeIf { it.isNotEmpty() }?.let(excluded::add)
            }
        }

        runCatching {
            val dialIntent = Intent(Intent.ACTION_DIAL)
            for (info in queryActivitiesCompat(pm, dialIntent)) {
                info.activityInfo?.packageName?.trim()?.takeIf { it.isNotEmpty() }?.let(excluded::add)
            }
        }

        runCatching {
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecomManager?.defaultDialerPackage?.trim()?.takeIf { it.isNotEmpty() }?.let(excluded::add)
        }

        runCatching {
            val installerIntent = Intent(Intent.ACTION_VIEW).apply {
                type = APK_MIME_TYPE
            }
            for (info in queryActivitiesCompat(pm, installerIntent)) {
                info.activityInfo?.packageName?.trim()?.takeIf { it.isNotEmpty() }?.let(excluded::add)
            }
        }

        return excluded
    }

    private fun queryActivitiesCompat(
        pm: PackageManager,
        intent: Intent
    ): List<ResolveInfo> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
    }.getOrDefault(emptyList())

    private fun activeLocale(context: Context): Locale {
        val locales = context.resources.configuration.locales
        return if (!locales.isEmpty) locales[0] else Locale.getDefault()
    }
}

object MonochromeAppIconCache {

    private val cache = LruCache<String, ImageBitmap>(MAX_ICON_CACHE_ENTRIES)

    fun get(packageName: String): ImageBitmap? = cache.get(packageName)

    internal fun put(packageName: String, image: ImageBitmap) {
        cache.put(packageName, image)
    }

    fun clear() {
        cache.evictAll()
    }
}

@Composable
fun MonochromeTargetIcon(
    target: BlockTarget,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tintForVector: Color = MaterialTheme.colorScheme.onSurface
) {
    when (target) {
        BlockTarget.InstagramReels -> Icon(
            painter = painterResource(R.drawable.ic_instagram_mono),
            contentDescription = contentDescription,
            tint = tintForVector,
            modifier = modifier
        )

        BlockTarget.YoutubeShorts -> Icon(
            painter = painterResource(R.drawable.ic_youtube_shorts_mono),
            contentDescription = contentDescription,
            tint = tintForVector,
            modifier = modifier
        )

        BlockTarget.YoutubeVideos -> Icon(
            painter = painterResource(R.drawable.ic_youtube_mono),
            contentDescription = contentDescription,
            tint = tintForVector,
            modifier = modifier
        )

        BlockTarget.TikTok -> Icon(
            painter = painterResource(R.drawable.ic_tiktok_mono),
            contentDescription = contentDescription,
            tint = tintForVector,
            modifier = modifier
        )

        is BlockTarget.GenericApp -> GenericAppMonochromeIcon(
            packageName = target.packageName,
            tint = tintForVector,
            contentDescription = contentDescription,
            modifier = modifier
        )
    }
}

@Composable
private fun GenericAppMonochromeIcon(
    packageName: String,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext ?: context }
    var iconBitmap by remember(packageName) {
        mutableStateOf(MonochromeAppIconCache.get(packageName))
    }

    LaunchedEffect(packageName) {
        if (iconBitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            loadAppIconBitmap(appContext, packageName)
        }
        if (loaded != null) {
            MonochromeAppIconCache.put(packageName, loaded)
            iconBitmap = loaded
        }
    }

    val currentBitmap = iconBitmap
    if (currentBitmap != null) {
        Image(
            bitmap = currentBitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            colorFilter = MONOCHROME_COLOR_FILTER,
            modifier = modifier.clip(RoundedCornerShape(percent = 22))
        )
    } else {
        val legacyIconRes = legacyFallbackIconRes(packageName)
        if (legacyIconRes != null) {
            Icon(
                painter = painterResource(legacyIconRes),
                contentDescription = contentDescription,
                tint = tint,
                modifier = modifier
            )
        } else {
            GenericAppGridFallbackIcon(
                tint = tint,
                contentDescription = contentDescription,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun GenericAppGridFallbackIcon(
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val semanticModifier = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }

    Canvas(modifier = semanticModifier) {
        val w = size.width
        val h = size.height
        val inset = size.minDimension * 0.14f
        val gap = size.minDimension * 0.12f
        val cellW = (w - inset * 2f - gap) / 2f
        val cellH = (h - inset * 2f - gap) / 2f
        val radius = CornerRadius(minOf(cellW, cellH) * 0.28f, minOf(cellW, cellH) * 0.28f)
        val cellSize = Size(cellW, cellH)

        drawRoundRect(tint, Offset(inset, inset), cellSize, radius)
        drawRoundRect(tint, Offset(inset + cellW + gap, inset), cellSize, radius)
        drawRoundRect(tint, Offset(inset, inset + cellH + gap), cellSize, radius)
        drawRoundRect(tint, Offset(inset + cellW + gap, inset + cellH + gap), cellSize, radius)
    }
}

@Composable
fun AppPickerDialog(
    selectedPackages: Set<String>,
    onTogglePackage: (packageName: String, selected: Boolean, label: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext ?: context }
    val initialSelectedSnapshot = remember { selectedPackages }

    var searchQuery by remember { mutableStateOf("") }
    var showSelectedOnly by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var installedApps by remember { mutableStateOf<List<InstalledAppItem>>(emptyList()) }

    LaunchedEffect(Unit) {
        isLoading = true
        installedApps = withContext(Dispatchers.IO) {
            InstalledAppCatalog.querySelectableApps(appContext, initialSelectedSnapshot)
        }
        isLoading = false
    }

    val filteredApps = remember(installedApps, searchQuery, showSelectedOnly, selectedPackages, initialSelectedSnapshot) {
        val normalizedQuery = normalizeForSearch(searchQuery)
        val base = if (showSelectedOnly) {
            installedApps.filter { it.packageName in selectedPackages }
        } else {
            installedApps
        }
        val searched = if (normalizedQuery.isEmpty()) {
            base
        } else {
            base.filter { item ->
                normalizeForSearch(item.label).contains(normalizedQuery) ||
                    normalizeForSearch(item.packageName).contains(normalizedQuery)
            }
        }
        if (showSelectedOnly) {
            searched
        } else {
            // Pin initially selected apps at the top so users immediately find checked apps
            // without jarring row jumps while toggling items in place.
            searched.sortedByDescending { it.packageName in initialSelectedSnapshot }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val colors = MaterialTheme.colorScheme
        val tokens = LocalShortBlockerThemeTokens.current
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            shape = RoundedCornerShape(tokens.cardCornerRadius),
            color = colors.surface,
            border = BorderStroke(tokens.cardEmphasisBorderWidth, colors.outline)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.app_picker_title),
                        color = colors.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.app_picker_selected_count_format,
                            selectedPackages.size
                        ),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                MonochromeDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val clearSearchCd = stringResource(R.string.app_picker_clear_search_cd)
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.app_picker_search_placeholder),
                                fontSize = 13.sp,
                                color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.semantics { contentDescription = clearSearchCd }
                                ) {
                                    CloseCrossIcon(
                                        color = colors.onSurface,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.outline,
                            unfocusedBorderColor = colors.outlineVariant,
                            cursorColor = colors.primary,
                            focusedTextColor = colors.onSurface,
                            unfocusedTextColor = colors.onSurface
                        )
                    )

                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = { showSelectedOnly = false },
                                shape = RoundedCornerShape(8.dp),
                                color = if (!showSelectedOnly) colors.primary else Color.Transparent,
                                border = BorderStroke(1.dp, colors.outline)
                            ) {
                                Text(
                                    text = stringResource(R.string.app_picker_filter_all),
                                    color = if (!showSelectedOnly) colors.onPrimary else colors.onSurface,
                                    fontSize = 12.sp,
                                    fontWeight = if (!showSelectedOnly) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            Surface(
                                onClick = { showSelectedOnly = true },
                                shape = RoundedCornerShape(8.dp),
                                color = if (showSelectedOnly) colors.primary else Color.Transparent,
                                border = BorderStroke(1.dp, colors.outline)
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.app_picker_filter_selected_format,
                                        selectedPackages.size
                                    ),
                                    color = if (showSelectedOnly) colors.onPrimary else colors.onSurface,
                                    fontSize = 12.sp,
                                    fontWeight = if (showSelectedOnly) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                MonochromeDivider()

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when {
                        isLoading -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = colors.primary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = stringResource(R.string.app_picker_loading),
                                    color = colors.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        installedApps.isEmpty() -> {
                            Text(
                                text = stringResource(R.string.app_picker_empty_installed),
                                color = colors.onSurfaceVariant,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp)
                            )
                        }

                        filteredApps.isEmpty() -> {
                            Text(
                                text = stringResource(
                                    if (showSelectedOnly && searchQuery.isBlank()) {
                                        R.string.app_picker_empty_selected
                                    } else {
                                        R.string.app_picker_empty_search
                                    }
                                ),
                                color = colors.onSurfaceVariant,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp)
                            )
                        }

                        else -> {
                            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                                items(
                                    items = filteredApps,
                                    key = { it.packageName }
                                ) { item ->
                                    val isSelected = item.packageName in selectedPackages
                                    AppPickerRow(
                                        item = item,
                                        isSelected = isSelected,
                                        onToggle = { checked ->
                                            onTogglePackage(item.packageName, checked, item.label)
                                        }
                                    )
                                    MonochromeDivider(
                                        modifier = Modifier.padding(horizontal = 18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                MonochromeDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        ),
                        modifier = Modifier.height(42.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_picker_done),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppPickerRow(
    item: InstalledAppItem,
    isSelected: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val target = remember(item.packageName) {
        BlockTarget.GenericApp(item.packageName)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = isSelected,
                role = Role.Switch,
                onValueChange = onToggle
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MonochromeTargetIcon(
            target = target,
            modifier = Modifier.size(28.dp),
            contentDescription = stringResource(R.string.cd_generic_app_icon, item.label)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = item.label,
                color = colors.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!item.isInstalled) {
                Text(
                    text = stringResource(R.string.app_picker_uninstalled_badge),
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.size(2.dp))

        Switch(
            checked = isSelected,
            onCheckedChange = null,
            colors = monochromeSwitchColors()
        )
    }
}

private fun loadAppIconBitmap(context: Context, packageName: String): ImageBitmap? =
    runCatching {
        val drawable = context.packageManager.getApplicationIcon(packageName)
        drawableToImageBitmap(drawable, ICON_BITMAP_SIZE_PX)
    }.getOrNull()

private fun drawableToImageBitmap(drawable: Drawable, targetSizePx: Int): ImageBitmap {
    val bitmap = Bitmap.createBitmap(targetSizePx, targetSizePx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val oldBounds = drawable.copyBounds()
    try {
        val intrinsicW = drawable.intrinsicWidth
        val intrinsicH = drawable.intrinsicHeight
        if (intrinsicW > 0 && intrinsicH > 0 && intrinsicW != intrinsicH) {
            val scale = targetSizePx.toFloat() / maxOf(intrinsicW, intrinsicH).toFloat()
            val drawW = (intrinsicW * scale).toInt().coerceAtLeast(1)
            val drawH = (intrinsicH * scale).toInt().coerceAtLeast(1)
            val left = (targetSizePx - drawW) / 2
            val top = (targetSizePx - drawH) / 2
            drawable.setBounds(left, top, left + drawW, top + drawH)
        } else {
            drawable.setBounds(0, 0, targetSizePx, targetSizePx)
        }
        drawable.draw(canvas)
    } finally {
        drawable.bounds = oldBounds
    }
    return bitmap.asImageBitmap()
}

private fun legacyFallbackIconRes(packageName: String): Int? = when (packageName) {
    BlockTarget.PACKAGE_BRAWL_STARS -> R.drawable.ic_brawlstars_mono
    BlockTarget.PACKAGE_CLASH_OF_CLANS -> R.drawable.ic_clashofclans_mono
    BlockTarget.PACKAGE_CLASH_ROYALE -> R.drawable.ic_clashroyale_mono
    else -> null
}

private fun normalizeForSearch(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val decomposed = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
    return COMBINING_DIACRITICS_REGEX.replace(decomposed, "").lowercase(Locale.ROOT)
}
