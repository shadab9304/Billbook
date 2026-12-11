package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.AppLanguage
import com.example.ui.components.BarcodeQrScannerDialog
import com.example.ui.components.ScanTargetMode
import com.example.ui.components.UpiPaymentLogSheet
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.BulkBillingScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.CustomerFormScreen
import com.example.ui.screens.CustomerLedgerScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MapsAgentScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.util.FormatUtils
import com.example.util.ParsedUpiQr
import com.example.util.UpiQrParser
import com.example.viewmodel.LedgerViewModel
import com.example.viewmodel.MapsAgentViewModel

object Routes {
    const val DASHBOARD = "dashboard"
    const val BULK_BILLING = "bulk_billing"
    const val CATALOG = "catalog"
    const val MAPS_AGENT = "maps_agent"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val CUSTOMER_ADD = "customer_add"
    const val CUSTOMER_LEDGER = "customer_ledger/{customerId}"
    const val CUSTOMER_EDIT = "customer_edit/{customerId}"

    fun customerLedger(customerId: Long) = "customer_ledger/$customerId"
    fun customerEdit(customerId: Long) = "customer_edit/$customerId"
}

private data class TopNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun CableKhataApp(
    viewModel: LedgerViewModel = viewModel(),
    mapsAgentViewModel: MapsAgentViewModel = viewModel()
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val filteredCustomers by viewModel.filteredCustomers.collectAsStateWithLifecycle()
    val allCustomers by viewModel.allCustomers.collectAsStateWithLifecycle()
    val allPackages by viewModel.allPackages.collectAsStateWithLifecycle()
    val allProductsServices by viewModel.allProductsServices.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val activeFilter by viewModel.customerFilter.collectAsStateWithLifecycle()
    val selectedBillingMonth by viewModel.selectedBillingMonth.collectAsStateWithLifecycle()
    val bulkPreview by viewModel.bulkBillingPreview.collectAsStateWithLifecycle()
    val daybookEntries by viewModel.filteredDaybook.collectAsStateWithLifecycle()
    val daybookRange by viewModel.daybookRange.collectAsStateWithLifecycle()
    val daybookType by viewModel.daybookTypeFilter.collectAsStateWithLifecycle()
    val daybookMode by viewModel.daybookPaymentMode.collectAsStateWithLifecycle()

    // Global UPI QR Scanner & Payment Logger Modal State
    var showGlobalUpiScanner by remember { mutableStateOf(false) }
    var scannedUpiPayload by remember { mutableStateOf<ParsedUpiQr?>(null) }

    // SAF Launchers (Zero Storage Permissions — Play Policy Compliant)
    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportJsonBackupToUri(uri)
    }

    val restoreJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.restoreJsonBackupFromUri(uri)
    }

    val exportCustomersCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportCustomersCsvToUri(uri)
    }

    val exportDaybookCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportDaybookCsvToUri(uri)
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val appStrings = remember(settings.language) { stringsFor(settings.language) }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val topLevelItems = remember(appStrings) {
        listOf(
            TopNavItem(Routes.DASHBOARD, appStrings.navKhata, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
            TopNavItem(Routes.BULK_BILLING, appStrings.navBulkBill, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
            TopNavItem(Routes.CATALOG, appStrings.navCatalog, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
            TopNavItem(Routes.REPORTS, appStrings.navReports, Icons.Rounded.Assessment, Icons.Outlined.Assessment),
            TopNavItem(Routes.SETTINGS, appStrings.navSettings, Icons.Rounded.Settings, Icons.Outlined.Settings)
        )
    }
    val showTopLevelNav = currentRoute in topLevelItems.map { it.route }

    val navigateTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    CompositionLocalProvider(LocalAppStrings provides appStrings) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showTopLevelNav && !useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            topLevelItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTab(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = item.label,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_${item.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showTopLevelNav && useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.statusBarsPadding()
                        ) {
                            topLevelItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTab(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label) }
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = Routes.DASHBOARD,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(Routes.DASHBOARD) {
                            DashboardScreen(
                                settings = settings,
                                metrics = metrics,
                                customers = filteredCustomers,
                                totalCustomerCount = allCustomers.size,
                                searchQuery = searchQuery,
                                activeFilter = activeFilter,
                                onSearchChange = viewModel::setSearchQuery,
                                onFilterChange = viewModel::setCustomerFilter,
                                onToggleLanguage = {
                                    val next = if (settings.language == AppLanguage.ENGLISH) {
                                        AppLanguage.HINGLISH
                                    } else {
                                        AppLanguage.ENGLISH
                                    }
                                    viewModel.setLanguage(next)
                                },
                                onScanUpiQrClick = { showGlobalUpiScanner = true },
                                onOpenMapsAgent = { navController.navigate(Routes.MAPS_AGENT) },
                                onAddCustomerClick = { navController.navigate(Routes.CUSTOMER_ADD) },
                                onCustomerClick = { id -> navController.navigate(Routes.customerLedger(id)) }
                            )
                        }

                        composable(Routes.BULK_BILLING) {
                            BulkBillingScreen(
                                selectedMonthKey = selectedBillingMonth,
                                previewItems = bulkPreview,
                                onSelectMonth = viewModel::setSelectedBillingMonth,
                                onGenerateBills = viewModel::runBulkBilling,
                                modifier = Modifier.statusBarsPadding()
                            )
                        }

                        composable(Routes.CATALOG) {
                            CatalogScreen(
                                packages = allPackages,
                                productsServices = allProductsServices,
                                customers = allCustomers,
                                onSavePackage = viewModel::savePackage,
                                onDeletePackage = viewModel::deletePackage,
                                onSaveProductService = viewModel::saveProductService,
                                onDeleteProductService = viewModel::deleteProductService,
                                onBillCatalogItem = viewModel::billCatalogItemToCustomer,
                                modifier = Modifier.statusBarsPadding()
                            )
                        }

                        composable(Routes.MAPS_AGENT) {
                            val mapMessages by mapsAgentViewModel.messages.collectAsStateWithLifecycle()
                            val mapLoading by mapsAgentViewModel.isLoading.collectAsStateWithLifecycle()
                            MapsAgentScreen(
                                settings = settings,
                                customers = allCustomers,
                                messages = mapMessages,
                                isLoading = mapLoading,
                                onSendQuery = { q ->
                                    mapsAgentViewModel.sendQuery(q, allCustomers, settings.businessAddress)
                                },
                                onClearChat = mapsAgentViewModel::clearChat,
                                onBack = { navController.popBackStack() },
                                modifier = Modifier.statusBarsPadding()
                            )
                        }

                        composable(Routes.REPORTS) {
                            ReportsScreen(
                                settings = settings,
                                entries = daybookEntries,
                                selectedRange = daybookRange,
                                selectedType = daybookType,
                                selectedMode = daybookMode,
                                onRangeChange = viewModel::setDaybookRange,
                                onTypeChange = viewModel::setDaybookTypeFilter,
                                onModeChange = viewModel::setDaybookPaymentMode,
                                onExportDaybookCsv = {
                                    exportDaybookCsvLauncher.launch("Khancable_Daybook_${FormatUtils.formatFileTimestamp()}.csv")
                                },
                                onOpenCustomerLedger = { customerId ->
                                    navController.navigate(Routes.customerLedger(customerId))
                                },
                                modifier = Modifier.statusBarsPadding()
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                settings = settings,
                                onSaveBusinessSettings = viewModel::updateBusinessSettings,
                                onChangeLanguage = viewModel::setLanguage,
                                onExportJsonBackup = {
                                    exportJsonLauncher.launch("Khancable_Backup_${FormatUtils.formatFileTimestamp()}.json")
                                },
                                onRestoreJsonBackup = {
                                    restoreJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                onExportCustomersCsv = {
                                    exportCustomersCsvLauncher.launch("Khancable_Customers_${FormatUtils.formatFileTimestamp()}.csv")
                                },
                                onLaunchUpiQrScanner = { showGlobalUpiScanner = true },
                                modifier = Modifier.statusBarsPadding()
                            )
                        }

                        composable(Routes.CUSTOMER_ADD) {
                            CustomerFormScreen(
                                existingSummary = null,
                                savedPackages = allPackages,
                                onBack = { navController.popBackStack() },
                                onCreateCustomer = { name, phone, area, notes, stbs, openingDue ->
                                    viewModel.createCustomerWithStbs(name, phone, area, notes, stbs, openingDue) { newId ->
                                        navController.popBackStack()
                                        navController.navigate(Routes.customerLedger(newId))
                                    }
                                },
                                onUpdateCustomerAndStbs = { _, _, _ -> }
                            )
                        }

                        composable(
                            route = Routes.CUSTOMER_LEDGER,
                            arguments = listOf(navArgument("customerId") { type = NavType.LongType })
                        ) { entry ->
                            val customerId = entry.arguments?.getLong("customerId") ?: return@composable
                            val summary by viewModel.observeCustomerSummary(customerId)
                                .collectAsStateWithLifecycle(initialValue = null)
                            val timeline by viewModel.observeCustomerTimeline(customerId)
                                .collectAsStateWithLifecycle(initialValue = emptyList())

                            CustomerLedgerScreen(
                                summary = summary,
                                timeline = timeline,
                                settings = settings,
                                productsServices = allProductsServices,
                                onBack = { navController.popBackStack() },
                                onEditCustomer = { id -> navController.navigate(Routes.customerEdit(id)) },
                                onSaveTransaction = { tx -> viewModel.saveTransaction(tx) },
                                onDeleteTransaction = { txId -> viewModel.deleteTransaction(txId) }
                            )
                        }

                        composable(
                            route = Routes.CUSTOMER_EDIT,
                            arguments = listOf(navArgument("customerId") { type = NavType.LongType })
                        ) { entry ->
                            val customerId = entry.arguments?.getLong("customerId") ?: return@composable
                            val summary by viewModel.observeCustomerSummary(customerId)
                                .collectAsStateWithLifecycle(initialValue = null)

                            CustomerFormScreen(
                                existingSummary = summary,
                                savedPackages = allPackages,
                                onBack = { navController.popBackStack() },
                                onCreateCustomer = { _, _, _, _, _, _ -> },
                                onUpdateCustomerAndStbs = { updatedCustomer, updatedStbs, deletedIds ->
                                    viewModel.updateCustomer(updatedCustomer)
                                    updatedStbs.forEach { stb ->
                                        viewModel.saveStb(stb.copy(customerId = updatedCustomer.id))
                                    }
                                    deletedIds.forEach { delId ->
                                        viewModel.deleteStb(delId)
                                    }
                                    navController.popBackStack()
                                },
                                onDeleteCustomer = { delCustId ->
                                    viewModel.deleteCustomer(delCustId) {
                                        navController.popBackStack(Routes.DASHBOARD, inclusive = false)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Global UPI QR Scanner (launched from Dashboard or Settings)
    if (showGlobalUpiScanner) {
        BarcodeQrScannerDialog(
            mode = ScanTargetMode.UPI_PAYMENT_QR,
            onDismiss = { showGlobalUpiScanner = false },
            onResult = { raw ->
                showGlobalUpiScanner = false
                scannedUpiPayload = UpiQrParser.parse(raw)
            }
        )
    }

    // UPI Scanned Payment Logger Sheet
    scannedUpiPayload?.let { parsed ->
        UpiPaymentLogSheet(
            parsedQr = parsed,
            customers = allCustomers,
            onDismiss = { scannedUpiPayload = null },
            onConfirmLogPayment = { tx ->
                viewModel.saveTransaction(tx)
                scannedUpiPayload = null
            }
        )
    }
}
