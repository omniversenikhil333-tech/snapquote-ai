package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.QuoteStatus
import com.example.pdf.PdfShareUtils
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.ClientViewQuoteScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.NewQuoteIntakeScreen
import com.example.ui.screens.QuoteEditorScreen
import com.example.ui.screens.QuotesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.IndustrialSurface
import com.example.ui.theme.SnapQuoteTheme
import com.example.ui.theme.TextMuted
import com.example.ui.viewmodel.PdfExportUiState
import com.example.ui.viewmodel.QuoteViewModel
import com.example.ui.viewmodel.ScreenTab

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SnapQuoteTheme(darkTheme = true) {
                SnapQuoteApp()
            }
        }
    }
}

@Composable
fun SnapQuoteApp(
    viewModel: QuoteViewModel = viewModel(),
    intakeViewModel: com.example.ui.viewmodel.IntakeViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(state.pdfExportState) {
        when (val exportState = state.pdfExportState) {
            is PdfExportUiState.ReadyToShare -> {
                try {
                    val chooserIntent = PdfShareUtils.createShareChooserIntent(
                        context,
                        exportState.file,
                        exportState.quoteTitle
                    )
                    context.startActivity(chooserIntent)
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar("No app available to share PDFs.")
                } finally {
                    viewModel.consumePdfShareEvent()
                }
            }
            is PdfExportUiState.Error -> {
                snackbarHostState.showSnackbar(exportState.message)
                viewModel.dismissPdfExportError()
            }
            else -> {}
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = IndustrialSurface,
                tonalElevation = 8.dp,
                modifier = Modifier.testTag("bottom_nav_bar")
            ) {
                // Tab 1: Dashboard
                NavigationBarItem(
                    selected = state.currentTab == ScreenTab.DASHBOARD,
                    onClick = { viewModel.navigateTo(ScreenTab.DASHBOARD) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Dashboard,
                            contentDescription = "Dashboard"
                        )
                    },
                    label = { Text("Dashboard", fontSize = 12.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ElectricBlue,
                        selectedTextColor = ElectricBlue,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted,
                        indicatorColor = ElectricBlue.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.testTag("nav_item_dashboard")
                )

                // Tab 2: Quotes
                NavigationBarItem(
                    selected = state.currentTab == ScreenTab.QUOTES,
                    onClick = { viewModel.navigateTo(ScreenTab.QUOTES) },
                    icon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = "Quotes"
                        )
                    },
                    label = { Text("Quotes", fontSize = 12.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ElectricBlue,
                        selectedTextColor = ElectricBlue,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted,
                        indicatorColor = ElectricBlue.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.testTag("nav_item_quotes")
                )

                // Tab 3: Catalog
                NavigationBarItem(
                    selected = state.currentTab == ScreenTab.CATALOG,
                    onClick = { viewModel.navigateTo(ScreenTab.CATALOG) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Category,
                            contentDescription = "Catalog"
                        )
                    },
                    label = { Text("Catalog", fontSize = 12.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ElectricBlue,
                        selectedTextColor = ElectricBlue,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted,
                        indicatorColor = ElectricBlue.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.testTag("nav_item_catalog")
                )

                // Tab 4: Settings
                NavigationBarItem(
                    selected = state.currentTab == ScreenTab.SETTINGS,
                    onClick = { viewModel.navigateTo(ScreenTab.SETTINGS) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings"
                        )
                    },
                    label = { Text("Settings", fontSize = 12.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ElectricBlue,
                        selectedTextColor = ElectricBlue,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted,
                        indicatorColor = ElectricBlue.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.testTag("nav_item_settings")
                )
            }
        }
    ) { innerPadding ->
        val screenModifier = Modifier.padding(innerPadding)

        when (state.currentTab) {
            ScreenTab.DASHBOARD -> {
                DashboardScreen(
                    state = state,
                    onSnapNewQuote = {
                        intakeViewModel.reset()
                        viewModel.startNewQuoteIntake()
                    },
                    onViewAllQuotes = { viewModel.navigateTo(ScreenTab.QUOTES) },
                    onOpenQuote = { id -> viewModel.openQuote(id) },
                    onOpenSettings = { viewModel.navigateTo(ScreenTab.SETTINGS) },
                    modifier = screenModifier
                )
            }

            ScreenTab.QUOTES -> {
                BackHandler {
                    viewModel.navigateTo(ScreenTab.DASHBOARD)
                }
                QuotesScreen(
                    state = state,
                    onSnapNewQuote = {
                        intakeViewModel.reset()
                        viewModel.startNewQuoteIntake()
                    },
                    onOpenQuote = { id -> viewModel.openQuote(id) },
                    onOpenClientView = { id -> viewModel.openClientPreview(id) },
                    onFilterTrade = { trade -> viewModel.setFilterTrade(trade) },
                    modifier = screenModifier
                )
            }

            ScreenTab.CATALOG -> {
                BackHandler {
                    viewModel.navigateTo(ScreenTab.DASHBOARD)
                }
                CatalogScreen(
                    modifier = screenModifier
                )
            }

            ScreenTab.SETTINGS -> {
                BackHandler {
                    viewModel.navigateTo(ScreenTab.DASHBOARD)
                }
                SettingsScreen(
                    state = state,
                    onBack = { viewModel.navigateTo(ScreenTab.DASHBOARD) },
                    onSaveProfile = { profile -> viewModel.saveContractorProfile(profile) },
                    modifier = screenModifier
                )
            }

            ScreenTab.NEW_QUOTE -> {
                NewQuoteIntakeScreen(
                    state = state,
                    intakeViewModel = intakeViewModel,
                    onBack = { viewModel.navigateTo(ScreenTab.DASHBOARD) },
                    onGenerate = { captureInput ->
                        viewModel.generateEstimateFromIntake(captureInput)
                    },
                    modifier = screenModifier
                )
            }

            ScreenTab.QUOTE_EDITOR -> {
                QuoteEditorScreen(
                    state = state,
                    onBack = {
                        if (!state.isCurrentQuotePersisted) {
                            viewModel.discardCurrentQuote()
                        } else {
                            viewModel.navigateTo(ScreenTab.QUOTES)
                        }
                    },
                    onClientPreview = {
                        viewModel.saveCurrentQuote(navigateOnSuccess = false)
                        viewModel.navigateTo(ScreenTab.CLIENT_PREVIEW)
                    },
                    onAdjustLaborHours = { delta -> viewModel.adjustLaborHours(delta) },
                    onAdjustLaborRate = { delta -> viewModel.adjustLaborRate(delta) },
                    onAdjustMarkup = { delta -> viewModel.adjustMarkup(delta) },
                    onAdjustTax = { delta -> viewModel.adjustTax(delta) },
                    onAdjustItemQty = { itemId, delta -> viewModel.adjustItemQuantity(itemId, delta) },
                    onDeleteItem = { itemId -> viewModel.removeItem(itemId) },
                    onUpdateItem = { updatedItem -> viewModel.updateItem(updatedItem) },
                    onAddNewItem = { type, name, qty, unit, cost ->
                        viewModel.addNewItem(type, name, qty, unit, cost)
                    },
                    onUpdateClientDetails = { name, phone, address ->
                        viewModel.updateClientDetails(name, phone, address)
                    },
                    onUpdateStatus = { status -> viewModel.updateQuoteStatus(status) },
                    onApplyTier = { tier -> viewModel.applyPackageTier(tier) },
                    onDeleteQuote = { viewModel.deleteCurrentQuote() },
                    onSaveQuote = { viewModel.saveCurrentQuote(navigateOnSuccess = true) },
                    onDiscard = { viewModel.discardCurrentQuote() },
                    onExportPdf = { viewModel.exportCurrentQuotePdf(context) },
                    modifier = screenModifier
                )
            }

            ScreenTab.CLIENT_PREVIEW -> {
                BackHandler {
                    viewModel.navigateTo(ScreenTab.QUOTE_EDITOR)
                }
                ClientViewQuoteScreen(
                    state = state,
                    onBack = { viewModel.navigateTo(ScreenTab.QUOTE_EDITOR) },
                    onAcceptQuote = { viewModel.updateQuoteStatus(QuoteStatus.ACCEPTED) },
                    modifier = screenModifier
                )
            }
        }
    }
}
