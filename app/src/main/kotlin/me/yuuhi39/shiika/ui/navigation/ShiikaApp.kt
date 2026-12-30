package me.yuuhi39.shiika.ui.navigation

import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.CustomFontManager
import me.yuuhi39.shiika.data.FormCategory
import me.yuuhi39.shiika.data.PrivacyConsentManager
import me.yuuhi39.shiika.settings.GlobalAppearance
import me.yuuhi39.shiika.settings.ReaderPreferencesRepository
import me.yuuhi39.shiika.settings.ReaderTheme
import me.yuuhi39.shiika.settings.ScriptMode
import me.yuuhi39.shiika.settings.WritingMode
import me.yuuhi39.shiika.ui.author.AuthorDetailScreen
import me.yuuhi39.shiika.ui.browse.BrowseScreen
import me.yuuhi39.shiika.ui.cipai.CipaiDetailScreen
import me.yuuhi39.shiika.ui.collection.CollectionHubScreen
import me.yuuhi39.shiika.ui.collection.FolderDetailScreen
import me.yuuhi39.shiika.ui.common.AppearanceSheet
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.library.LibraryScreen
import me.yuuhi39.shiika.ui.reader.PoemReaderScreen
import me.yuuhi39.shiika.ui.search.SearchScreen
import me.yuuhi39.shiika.ui.settings.LicensesScreen
import me.yuuhi39.shiika.ui.settings.SettingsScreen
import me.yuuhi39.shiika.ui.theme.ShiikaTheme

@HiltViewModel
class AppSettingsViewModel @Inject constructor(
    private val prefsRepository: ReaderPreferencesRepository,
    private val privacyConsentManager: PrivacyConsentManager,
    private val customFontManager: CustomFontManager,
) : ViewModel() {
    val globalAppearance: StateFlow<GlobalAppearance> = prefsRepository.globalAppearance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GlobalAppearance())

    val activeFontFile: StateFlow<java.io.File?> = prefsRepository.globalAppearance
        .map { customFontManager.resolveFontFile(it.fontId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val onlineWikiConsent: StateFlow<Boolean> = prefsRepository.onlineWikiConsent
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        viewModelScope.launch {
            prefsRepository.onlineWikiConsent.collect { allowed ->
                privacyConsentManager.setConsent(allowed)
            }
        }
    }

    fun setOnlineWikiConsent(allowed: Boolean) {
        privacyConsentManager.setConsent(allowed)
        viewModelScope.launch { prefsRepository.setOnlineWikiConsent(allowed) }
    }

    fun toggleGlobalScript() {
        viewModelScope.launch { prefsRepository.toggleGlobalScript() }
    }

    fun setWritingMode(mode: WritingMode) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(writingMode = mode) } }
    }

    fun setScriptMode(mode: ScriptMode) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(scriptMode = mode) } }
    }

    fun setReaderTheme(theme: ReaderTheme) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(readerTheme = theme) } }
    }

    fun setFontSizeSp(size: Float) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(fontSizeSp = size) } }
    }

    fun setLineHeightMultiplier(value: Float) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(lineHeightMultiplier = value) } }
    }

    fun setLetterSpacingEm(value: Float) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(letterSpacingEm = value) } }
    }

    fun setPagePaddingDp(value: Int) {
        viewModelScope.launch { prefsRepository.updateGlobal { it.copy(pagePaddingDp = value) } }
    }
}

private object Routes {
    const val LIBRARY = "library"
    const val SEARCH = "search"
    const val COLLECTION = "collection"
    const val FOLDER_DETAIL = "folder/{folderId}"
    const val BROWSE = "browse?title={title}&dynastyId={dynastyId}&formCategory={formCategory}&collectionId={collectionId}&cipaiId={cipaiId}&authorId={authorId}"
    const val POEM = "poem/{poemId}"
    const val AUTHOR = "author/{authorId}"
    const val CIPAI = "cipai/{cipaiId}"
    const val SETTINGS = "settings"
    const val LICENSES = "licenses"

    fun folder(folderId: String) = "folder/${Uri.encode(folderId)}"

    fun browse(
        title: String,
        dynastyId: String? = null,
        formCategory: FormCategory? = null,
        collectionId: String? = null,
        cipaiId: String? = null,
        authorId: String? = null,
    ): String {
        val parts = listOf(
            "title=${Uri.encode(title)}",
            "dynastyId=${Uri.encode(dynastyId.orEmpty())}",
            "formCategory=${Uri.encode(formCategory?.name.orEmpty())}",
            "collectionId=${Uri.encode(collectionId.orEmpty())}",
            "cipaiId=${Uri.encode(cipaiId.orEmpty())}",
            "authorId=${Uri.encode(authorId.orEmpty())}",
        )
        return "browse?${parts.joinToString("&")}"
    }

    fun poem(poemId: String) = "poem/${Uri.encode(poemId)}"
    fun author(authorId: String) = "author/${Uri.encode(authorId)}"
    fun cipai(cipaiId: String) = "cipai/${Uri.encode(cipaiId)}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiikaApp(
    appSettingsViewModel: AppSettingsViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isTopLevel = currentRoute == Routes.LIBRARY ||
        currentRoute == Routes.SEARCH ||
        currentRoute == Routes.COLLECTION ||
        currentRoute == null

    val globalAppearance by appSettingsViewModel.globalAppearance.collectAsState()
    val activeFontFile by appSettingsViewModel.activeFontFile.collectAsState()
    val onlineWikiConsent by appSettingsViewModel.onlineWikiConsent.collectAsState()
    val isSystemDark = isSystemInDarkTheme()
    val effectiveGlobal = remember(globalAppearance, isSystemDark) {
        globalAppearance.resolve(null, isSystemDark)
    }
    val isTrad = effectiveGlobal.isTrad

    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val animationsEnabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) > 0f
        }.getOrDefault(true)
    }
    val detailOffsetPx = with(density) { 24.dp.roundToPx() }

    val tabEnter: EnterTransition = if (animationsEnabled) {
        fadeIn(animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing))
    } else EnterTransition.None
    val tabExit: ExitTransition = if (animationsEnabled) {
        fadeOut(animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing))
    } else ExitTransition.None

    val detailEnter: EnterTransition = if (animationsEnabled) {
        slideInVertically(
            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
            initialOffsetY = { detailOffsetPx },
        ) + fadeIn(animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing))
    } else EnterTransition.None
    val detailPopExit: ExitTransition = if (animationsEnabled) {
        slideOutVertically(
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            targetOffsetY = { detailOffsetPx },
        ) + fadeOut(animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing))
    } else ExitTransition.None

    // API 30 / WebView 83 DrawGL safety: Routes.POEM uses pure displacement, NEVER alpha.
    val poemEnter: EnterTransition = if (animationsEnabled) {
        slideInVertically(
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            initialOffsetY = { detailOffsetPx },
        )
    } else EnterTransition.None
    val poemPopExit: ExitTransition = if (animationsEnabled) {
        slideOutVertically(
            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
            targetOffsetY = { detailOffsetPx },
        )
    } else ExitTransition.None

    var showGlobalSettings by remember { mutableStateOf(false) }

    ShiikaTheme(themeKey = effectiveGlobal.cssTheme, fontFile = activeFontFile) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    if (isTopLevel) {
                        TopAppBar(
                            title = {
                                Text(
                                    text = when (currentRoute) {
                                        Routes.SEARCH -> bi(isTrad, "拾叶 · 检索", "拾葉 · 檢索")
                                        Routes.COLLECTION -> bi(isTrad, "拾叶 · 收藏", "拾葉 · 收藏")
                                        else -> bi(isTrad, "拾叶 · 文库", "拾葉 · 文庫")
                                    },
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            },
                            actions = {
                                TopTextAction(
                                    label = if (isTrad) "繁" else "简",
                                    contentDesc = if (isTrad) {
                                        bi(isTrad, "切换简体", "切換簡體")
                                    } else {
                                        bi(isTrad, "切换繁体", "切換繁體")
                                    },
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        appSettingsViewModel.toggleGlobalScript()
                                    },
                                )
                                TopTextAction(
                                    label = bi(isTrad, "排版", "排版"),
                                    contentDesc = bi(isTrad, "全局默认排版设置", "全局默認排版設置"),
                                    onClick = { showGlobalSettings = true },
                                )
                                TopTextAction(
                                    label = bi(isTrad, "设置", "設置"),
                                    contentDesc = bi(isTrad, "设置与管理", "設置與管理"),
                                    onClick = { navController.navigate(Routes.SETTINGS) },
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                            ),
                        )
                    }
                },
                bottomBar = {
                    if (isTopLevel) {
                        val navigateTop: (String) -> Unit = { route ->
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.background,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.navigationBarsPadding()) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ShiikaBottomTab(
                                        label = bi(isTrad, "文库", "文庫"),
                                        selected = currentRoute == Routes.LIBRARY || currentRoute == null,
                                        onClick = { navigateTop(Routes.LIBRARY) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    ShiikaBottomTab(
                                        label = bi(isTrad, "检索", "檢索"),
                                        selected = currentRoute == Routes.SEARCH,
                                        onClick = { navigateTop(Routes.SEARCH) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    ShiikaBottomTab(
                                        label = bi(isTrad, "收藏", "收藏"),
                                        selected = currentRoute == Routes.COLLECTION,
                                        onClick = { navigateTop(Routes.COLLECTION) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                },
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (isTopLevel) padding else PaddingValues()),
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.LIBRARY,
                        enterTransition = { tabEnter },
                        exitTransition = { tabExit },
                        popEnterTransition = { tabEnter },
                        popExitTransition = { tabExit },
                    ) {
                        composable(
                            route = Routes.LIBRARY,
                            enterTransition = { tabEnter },
                            exitTransition = { tabExit },
                            popEnterTransition = { tabEnter },
                            popExitTransition = { tabExit },
                        ) {
                            LibraryScreen(
                                isTrad = isTrad,
                                onPoemClick = { id ->
                                    navController.navigate(Routes.poem(id))
                                },
                                onDynastyClick = { id, name ->
                                    navController.navigate(Routes.browse(title = name, dynastyId = id))
                                },
                                onFormClick = { category, label ->
                                    navController.navigate(Routes.browse(title = label, formCategory = category))
                                },
                                onCipaiClick = { id ->
                                    navController.navigate(Routes.cipai(id))
                                },
                                onCollectionClick = { id, name ->
                                    navController.navigate(Routes.browse(title = name, collectionId = id))
                                },
                                onAuthorClick = { id ->
                                    navController.navigate(Routes.author(id))
                                },
                            )
                        }

                        composable(
                            route = Routes.SEARCH,
                            enterTransition = { tabEnter },
                            exitTransition = { tabExit },
                            popEnterTransition = { tabEnter },
                            popExitTransition = { tabExit },
                        ) {
                            SearchScreen(
                                isTrad = isTrad,
                                onPoemClick = { id -> navController.navigate(Routes.poem(id)) },
                            )
                        }

                        composable(
                            route = Routes.COLLECTION,
                            enterTransition = { tabEnter },
                            exitTransition = { tabExit },
                            popEnterTransition = { tabEnter },
                            popExitTransition = { tabExit },
                        ) {
                            CollectionHubScreen(
                                isTrad = isTrad,
                                onPoemClick = { id -> navController.navigate(Routes.poem(id)) },
                                onFolderClick = { id -> navController.navigate(Routes.folder(id)) },
                            )
                        }

                        composable(
                            route = Routes.FOLDER_DETAIL,
                            arguments = listOf(navArgument("folderId") { type = NavType.StringType }),
                            enterTransition = { detailEnter },
                            exitTransition = { ExitTransition.None },
                            popEnterTransition = { EnterTransition.None },
                            popExitTransition = { detailPopExit },
                        ) {
                            FolderDetailScreen(
                                isTrad = isTrad,
                                onBack = { navController.popBackStack() },
                                onPoemClick = { id -> navController.navigate(Routes.poem(id)) },
                                onAuthorClick = { id -> navController.navigate(Routes.author(id)) },
                            )
                        }

                        composable(
                            route = Routes.BROWSE,
                            arguments = listOf(
                                navArgument("title") { type = NavType.StringType; defaultValue = "" },
                                navArgument("dynastyId") { type = NavType.StringType; defaultValue = "" },
                                navArgument("formCategory") { type = NavType.StringType; defaultValue = "" },
                                navArgument("collectionId") { type = NavType.StringType; defaultValue = "" },
                                navArgument("cipaiId") { type = NavType.StringType; defaultValue = "" },
                                navArgument("authorId") { type = NavType.StringType; defaultValue = "" },
                            ),
                            enterTransition = { detailEnter },
                            exitTransition = { ExitTransition.None },
                            popEnterTransition = { EnterTransition.None },
                            popExitTransition = { detailPopExit },
                        ) {
                            BrowseScreen(
                                isTrad = isTrad,
                                onBack = { navController.popBackStack() },
                                onPoemClick = { id -> navController.navigate(Routes.poem(id)) },
                            )
                        }

                        composable(
                            route = Routes.POEM,
                            arguments = listOf(navArgument("poemId") { type = NavType.StringType }),
                            enterTransition = { poemEnter },
                            exitTransition = { ExitTransition.None },
                            popEnterTransition = { EnterTransition.None },
                            popExitTransition = { poemPopExit },
                        ) {
                            PoemReaderScreen(
                                onBack = { navController.popBackStack() },
                                onAuthorClick = { id -> navController.navigate(Routes.author(id)) },
                                onCipaiClick = { id -> navController.navigate(Routes.cipai(id)) },
                                onCollectionClick = { colId, colName ->
                                    navController.navigate(Routes.browse(title = colName, collectionId = colId))
                                },
                            )
                        }

                        composable(
                            route = Routes.AUTHOR,
                            arguments = listOf(navArgument("authorId") { type = NavType.StringType }),
                            enterTransition = { detailEnter },
                            exitTransition = { ExitTransition.None },
                            popEnterTransition = { EnterTransition.None },
                            popExitTransition = { detailPopExit },
                        ) {
                            AuthorDetailScreen(
                                isTrad = isTrad,
                                onBack = { navController.popBackStack() },
                                onPoemClick = { id -> navController.navigate(Routes.poem(id)) },
                            )
                        }

                        composable(
                            route = Routes.CIPAI,
                            arguments = listOf(navArgument("cipaiId") { type = NavType.StringType }),
                            enterTransition = { detailEnter },
                            exitTransition = { ExitTransition.None },
                            popEnterTransition = { EnterTransition.None },
                            popExitTransition = { detailPopExit },
                        ) {
                            CipaiDetailScreen(
                                isTrad = isTrad,
                                onBack = { navController.popBackStack() },
                                onPoemClick = { id -> navController.navigate(Routes.poem(id)) },
                            )
                        }

                        composable(
                            route = Routes.SETTINGS,
                            enterTransition = { detailEnter },
                            exitTransition = { ExitTransition.None },
                            popEnterTransition = { EnterTransition.None },
                            popExitTransition = { detailPopExit },
                        ) {
                            SettingsScreen(
                                isTrad = isTrad,
                                onBack = { navController.popBackStack() },
                                onOpenLicenses = { navController.navigate(Routes.LICENSES) },
                            )
                        }

                        composable(
                            route = Routes.LICENSES,
                            enterTransition = { detailEnter },
                            exitTransition = { ExitTransition.None },
                            popEnterTransition = { EnterTransition.None },
                            popExitTransition = { detailPopExit },
                        ) {
                            LicensesScreen(
                                isTrad = isTrad,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }

            if (showGlobalSettings) {
                AppearanceSheet(
                    effective = effectiveGlobal,
                    isPoemOverrideMode = false,
                    onDismiss = { showGlobalSettings = false },
                    onWritingModeChange = appSettingsViewModel::setWritingMode,
                    onScriptModeChange = appSettingsViewModel::setScriptMode,
                    onThemeChange = appSettingsViewModel::setReaderTheme,
                    onFontSizeChange = appSettingsViewModel::setFontSizeSp,
                    onLineHeightChange = appSettingsViewModel::setLineHeightMultiplier,
                    onLetterSpacingChange = appSettingsViewModel::setLetterSpacingEm,
                    onPagePaddingChange = appSettingsViewModel::setPagePaddingDp,
                    onlineWikiConsent = onlineWikiConsent,
                    onOnlineWikiConsentChange = appSettingsViewModel::setOnlineWikiConsent,
                )
            }
        }
    }
}

@Composable
private fun TopTextAction(
    label: String,
    contentDesc: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .semantics { contentDescription = contentDesc }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ShiikaBottomTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(12.dp)
                .height(1.5.dp)
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
        )
    }
}
