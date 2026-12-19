package com.wira.perpustakaanminimodul4.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.wira.perpustakaanminimodul4.data.BookRepository
import com.wira.perpustakaanminimodul4.data.local.LibraryDatabase
import com.wira.perpustakaanminimodul4.data.remote.RemoteCatalogRepository
import com.wira.perpustakaanminimodul4.notifications.LibraryNotifier
import com.wira.perpustakaanminimodul4.ui.BookDetailScreen
import com.wira.perpustakaanminimodul4.ui.BookFormScreen
import com.wira.perpustakaanminimodul4.ui.BookListScreen
import com.wira.perpustakaanminimodul4.ui.FavoritesScreen
import com.wira.perpustakaanminimodul4.ui.HomeScreen
import com.wira.perpustakaanminimodul4.ui.OnlineBookDetailScreen
import com.wira.perpustakaanminimodul4.ui.OnlineCatalogScreen
import com.wira.perpustakaanminimodul4.viewmodel.LibraryViewModel
import com.wira.perpustakaanminimodul4.viewmodel.LibraryViewModelFactory
import com.wira.perpustakaanminimodul4.viewmodel.OnlineCatalogViewModel
import com.wira.perpustakaanminimodul4.viewmodel.OnlineCatalogViewModelFactory
import kotlinx.coroutines.launch

private const val HOME = "home"
private const val CATALOG = "catalog"
private const val FAVORITES = "favorites"
private const val DETAIL = "detail/{bookId}"
private const val FORM = "form?bookId={bookId}"
private const val ONLINE = "online"
private const val ONLINE_DETAIL = "online-detail/{workId}"

private data class MainTab(val route: String, val label: String, val marker: String)

private val mainTabs = listOf(
    MainTab(HOME, "Beranda", "B"),
    MainTab(CATALOG, "Katalog", "K"),
    MainTab(FAVORITES, "Favorit", "F"),
    MainTab(ONLINE, "Online", "O")
)

@Composable
fun LibraryApp() {
    // MODUL 7: context dan appContext
    val context = LocalContext.current
    val appContext = context.applicationContext
    val repository = remember(appContext) {
        BookRepository(LibraryDatabase.getInstance(appContext).bookDao())
    }
    val vm: LibraryViewModel = viewModel(factory = LibraryViewModelFactory(repository))
    val state by vm.uiState.collectAsStateWithLifecycle()

    val remoteRepository = remember { RemoteCatalogRepository.create() }
    val onlineVm: OnlineCatalogViewModel = viewModel(
        factory = OnlineCatalogViewModelFactory(remoteRepository)
    )
    val onlineState by onlineVm.uiState.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // MODUL 7: Snackbar
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    fun showMessage(message: String) {
        coroutineScope.launch { snackbarHostState.showSnackbar(message) }
    }

    // MODUL 7: izin notifikasi
    var pendingMessage by remember {
        mutableStateOf<Pair<String, String>?>(null)
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val info = pendingMessage
        pendingMessage = null
        if (granted && info != null) {
            LibraryNotifier.show(context, info.first, info.second)
        } else if (!granted) {
            showMessage("Izin notifikasi ditolak; aplikasi tetap berjalan")
        }
    }

    fun notifyOrRequest(title: String, message: String) {
        if (LibraryNotifier.hasPermission(context)) {
            LibraryNotifier.show(context, title, message)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingMessage = title to message
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    MaterialTheme {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (mainTabs.any { it.route == currentRoute }) {
                    NavigationBar {
                        mainTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTab(tab.route) },
                                icon = { Text(tab.marker) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = HOME,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(HOME) {
                    HomeScreen(
                        totalBooks = state.books.size,
                        totalFavorites = state.favoriteBooks.size,
                        onOpenCatalog = { navigateTab(CATALOG) },
                        onAddBook = { navController.navigate("form") },
                        onSeedDemo = vm::loadDemoBooks,
                        onTestNotification = {
                            notifyOrRequest("Demo Perpustakaan", "Notifikasi lokal sudah aktif")
                            showMessage("Perintah notifikasi diproses")
                        }
                    )
                }
                composable(CATALOG) {
                    BookListScreen(
                        books = state.visibleBooks,
                        searchQuery = state.searchQuery,
                        favoriteIds = state.favoriteIds,
                        onlyAvailable = state.onlyAvailable,
                        onQueryChange = vm::updateSearchQuery,
                        onOnlyAvailableChange = vm::setOnlyAvailable,
                        onBookClick = { navController.navigate("detail/$it") },
                        onToggleFavorite = vm::toggleFavorite,
                        onAddBook = { navController.navigate("form") }
                    )
                }
                composable(FAVORITES) {
                    FavoritesScreen(
                        favoriteBooks = state.favoriteBooks,
                        onBookClick = { navController.navigate("detail/$it") },
                        onRemoveFavorite = vm::toggleFavorite
                    )
                }
                composable(ONLINE) {
                    OnlineCatalogScreen(
                        state = onlineState,
                        onQueryChange = onlineVm::updateQuery,
                        onSearch = onlineVm::searchBooks,
                        onBookClick = { navController.navigate("online-detail/$it") }
                    )
                }
                composable(
                    ONLINE_DETAIL,
                    arguments = listOf(navArgument("workId") { type = NavType.StringType })
                ) { entry ->
                    val workId = entry.arguments?.getString("workId")
                    val selected = onlineState.books.firstOrNull { it.workId == workId }
                    OnlineBookDetailScreen(
                        book = selected,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(
                    DETAIL,
                    arguments = listOf(navArgument("bookId") { type = NavType.StringType })
                ) { entry ->
                    val bookId = entry.arguments?.getString("bookId")
                    val book = state.books.firstOrNull { it.id == bookId }
                    BookDetailScreen(
                        book = book,
                        isFavorite = book != null && book.id in state.favoriteIds,
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate("form?bookId=$it") },
                        onDelete = { id ->
                            vm.deleteBookWithResult(
                                id,
                                onSuccess = {
                                    navController.popBackStack()
                                    showMessage("Buku berhasil dihapus dari Room")
                                },
                                onFailure = { showMessage("Gagal menghapus: $it") }
                            )
                        },
                        onToggleFavorite = vm::toggleFavorite
                    )
                }
                composable(
                    FORM,
                    arguments = listOf(navArgument("bookId") {
                        type = NavType.StringType
                        defaultValue = ""
                    })
                ) { entry ->
                    val bookId = entry.arguments?.getString("bookId").orEmpty()
                    val selected = state.books.firstOrNull { it.id == bookId }
                    if (bookId.isNotEmpty() && selected == null) {
                        Text(if (state.isLoading) "Memuat buku..." else "Buku tidak ditemukan")
                    } else {
                        // Latihan A: pesan berbeda untuk tambah dan ubah
                        val isNew = selected == null
                        BookFormScreen(
                            book = selected,
                            onSave = { book ->
                                vm.saveBookWithResult(
                                    book,
                                    onSuccess = {
                                        navController.popBackStack()
                                        if (isNew) {
                                            showMessage("Buku ${book.title} berhasil ditambahkan ke Room")
                                            notifyOrRequest(
                                                "Buku Baru Ditambahkan",
                                                "Judul buku: ${book.title}"
                                            )
                                        } else {
                                            showMessage("Buku ${book.title} berhasil diperbarui")
                                            notifyOrRequest(
                                                "Buku Berhasil Diperbarui",
                                                "Perubahan pada: ${book.title}"
                                            )
                                        }
                                    },
                                    onFailure = { showMessage("Gagal menyimpan: $it") }
                                )
                            },
                            onCancel = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}