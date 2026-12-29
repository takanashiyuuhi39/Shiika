package me.yuuhi39.shiika.ui.navigation

import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.FormCategory
import me.yuuhi39.shiika.settings.GlobalAppearance
import me.yuuhi39.shiika.settings.ReaderPreferencesRepository
import me.yuuhi39.shiika.settings.ReaderTheme
import me.yuuhi39.shiika.settings.ScriptMode
import me.yuuhi39.shiika.settings.WritingMode
import me.yuuhi39.shiika.ui.author.AuthorDetailScreen
import me.yuuhi39.shiika.ui.browse.BrowseScreen
import me.yuuhi39.shiika.ui.cipai.CipaiDetailScreen
import me.yuuhi39.shiika.ui.common.AppearanceSheet
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.library.LibraryScreen
import me.yuuhi39.shiika.ui.reader.PoemReaderScreen
import me.yuuhi39.shiika.ui.search.SearchScreen

@HiltViewModel
class AppSettingsViewModel @Inject constructor(
    private val prefsRepository: ReaderPreferencesRepository,
) : ViewModel() {
    val globalAppearance: StateFlow<GlobalAppearance> = prefsRepository.globalAppearance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GlobalAppearance())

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
    const val BROWSE = "browse?title={title}&dynastyId={dynastyId}&formCategory={formCategory}&collectionId={collectionId}&cipaiId={cipaiId}&authorId={authorId}"
    const val POEM = "poem/{poemId}"
    const val AUTHOR = "author/{authorId}"
    const val CIPAI = "cipai/{cipaiId}"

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
    val isTopLevel = currentRoute == Routes.LIBRARY || currentRoute == Routes.SEARCH || currentRoute == null

    val globalAppearance by appSettingsViewModel.globalAppearance.collectAsState()
    val isSystemDark = isSystemInDarkTheme()
    val effectiveGlobal = remember(globalAppearance, isSystemDark) {
        globalAppearance.resolve(null, isSystemDark)
    }
    val isTrad = effectiveGlobal.isTrad

    var showGlobalSettings by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            if (isTopLevel) {
                TopAppBar(
                    title = {
                        Text(
                            text = if (currentRoute == Routes.SEARCH) {
                                bi(isTrad, "拾叶 · 检索", "拾葉 · 檢索")
                            } else {
                                bi(isTrad, "拾叶 · 文库", "拾葉 · 文庫")
                            },
                            style = MaterialTheme.typography.headlineMedium,
                        )
                    },
                    actions = {
                        TextButton(onClick = appSettingsViewModel::toggleGlobalScript) {
                            Text(
                                text = if (isTrad) "繁" else "简",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        IconButton(onClick = { showGlobalSettings = true }) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = bi(isTrad, "全局默认排版设置", "全局默認排版設置"),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            }
        },
        bottomBar = {
            if (isTopLevel) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    NavigationBarItem(
                        selected = currentRoute == Routes.LIBRARY || currentRoute == null,
                        onClick = {
                            navController.navigate(Routes.LIBRARY) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null) },
                        label = { Text(bi(isTrad, "文库", "文庫")) },
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.SEARCH,
                        onClick = {
                            navController.navigate(Routes.SEARCH) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        label = { Text(bi(isTrad, "检索", "檢索")) },
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isTopLevel) padding else androidx.compose.foundation.layout.PaddingValues()),
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.LIBRARY,
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None },
            ) {
                composable(Routes.LIBRARY) {
                    LibraryScreen(
                        isTrad = isTrad,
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

                composable(Routes.SEARCH) {
                    SearchScreen(
                        isTrad = isTrad,
                        onPoemClick = { id -> navController.navigate(Routes.poem(id)) },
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
                ) {
                    CipaiDetailScreen(
                        isTrad = isTrad,
                        onBack = { navController.popBackStack() },
                        onPoemClick = { id -> navController.navigate(Routes.poem(id)) },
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
        )
    }
}
