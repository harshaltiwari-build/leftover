package app.leftover.ui

import kotlinx.coroutines.delay
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NamedNavArgument
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.leftover.ui.components.SheetHost
import app.leftover.ui.components.SheetNavigator
import app.leftover.ui.theme.Motion
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation.NavBackStackEntry
import app.leftover.ui.components.OpensFromPill
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.leftover.domain.ME
import app.leftover.data.db.CategoryKind
import app.leftover.domain.Money
import app.leftover.ui.activity.AccountsScreen
import app.leftover.ui.activity.ActivityScreen
import app.leftover.ui.activity.AddAccountScreen
import app.leftover.data.db.AccountType
import app.leftover.ui.activity.CardScreen
import app.leftover.ui.activity.CashScreen
import app.leftover.ui.activity.TransactionDetailScreen
import app.leftover.ui.add.QuickAddScreen
import app.leftover.ui.add.VoiceScreen
import app.leftover.ui.home.AffordScreen
import app.leftover.ui.home.HomeScreen
import app.leftover.ui.home.LeftBreakdownScreen
import app.leftover.ui.insights.RecapScreen
import app.leftover.ui.insights.ReportsScreen
import app.leftover.ui.launch.LaunchScreen
import app.leftover.ui.onboarding.BalanceScreen
import app.leftover.ui.onboarding.FirstExpenseScreen
import app.leftover.ui.onboarding.OnboardingDraft
import app.leftover.ui.add.ConfirmScreenshotScreen
import app.leftover.ui.onboarding.RhythmScreen
import app.leftover.ui.onboarding.SetupDoneScreen
import app.leftover.ui.plan.AddBillScreen
import app.leftover.ui.plan.EditBillScreen
import app.leftover.ui.plan.AddEmiScreen
import app.leftover.ui.plan.TagDetailScreen
import app.leftover.ui.settings.RemindersScreen
import app.leftover.ui.plan.TagsScreen
import app.leftover.ui.plan.EmiDetailScreen
import app.leftover.ui.plan.AddGoalScreen
import app.leftover.ui.plan.BillsScreen
import app.leftover.ui.plan.BudgetsScreen
import app.leftover.ui.plan.CategoriesScreen
import app.leftover.ui.plan.EditLimitsScreen
import app.leftover.ui.plan.GoalDetailScreen
import app.leftover.ui.plan.GoalsScreen
import app.leftover.ui.settings.AboutScreen
import app.leftover.ui.settings.AppearanceScreen
import app.leftover.ui.settings.DeleteDataScreen
import app.leftover.ui.settings.MoneyRhythmScreen
import app.leftover.ui.settings.PrivacyScreen
import app.leftover.ui.settings.SettingsActions
import app.leftover.ui.settings.SettingsScreen
import app.leftover.ui.split.AddPersonScreen
import app.leftover.ui.backup.BackupScreen
import app.leftover.ui.backup.ImportScreen
import app.leftover.ui.backup.PassphraseDialog
import app.leftover.ui.sms.MandatesScreen
import app.leftover.ui.sms.OtherAppsScreen
import app.leftover.ui.sms.ReviewScreen
import app.leftover.ui.sms.RulesScreen
import app.leftover.ui.split.AddGroupScreen
import app.leftover.ui.split.GroupScreen
import app.leftover.ui.split.PersonScreen
import app.leftover.ui.split.SettleScreen
import app.leftover.ui.split.SplitBillScreen
import app.leftover.ui.split.SplitScreen
import app.leftover.ui.theme.Leftover

/** Screens that open out of the tab bar's Add button, over whatever was showing. */
private val fromPill = setOf(Routes.ADD_PATTERN, Routes.VOICE)
private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenTabs() = initialState.destination.route in Routes.withBottomBar && targetState.destination.route in Routes.withBottomBar

/** How long after a page opens or closes a tap is taken for the second half of the one that did it. */
private const val STRAY_TAP_MS = 220L

/**
 * Drops touches that start just after the page has changed. A double tap on Save would otherwise save twice, or press whatever is
 * underneath once the page has gone. Going from tab to tab is left alone, since people do that quickly on purpose.
 */
@Composable
private fun Modifier.dropsStrayTaps(nav: NavHostController, entry: NavBackStackEntry?): Modifier {
    var last by remember { mutableStateOf(entry) }
    var fresh by remember { mutableStateOf(false) }
    if (last?.id != entry?.id) {
        fresh = last != null && !(last?.destination?.route in Routes.withBottomBar && entry?.destination?.route in Routes.withBottomBar)
        last = entry
    }
    LaunchedEffect(entry?.id) { delay(STRAY_TAP_MS); fresh = false }
    // The page can change a moment before the new one is drawn, and a second tap in that moment is still on the old one's button.
    val leaving = {
        val now = nav.currentBackStackEntry
        now != null && last != null && now.id != last?.id && !(now.destination.route in Routes.withBottomBar && last?.destination?.route in Routes.withBottomBar)
    }
    return pointerInput(Unit) {
        awaitPointerEventScope {
            var dropping = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val left = leaving()
                if (event.type == PointerEventType.Press) dropping = fresh || left
                if (dropping || left) event.changes.forEach { it.consume() }
            }
        }
    }
}

@Composable
fun AppNav(viewModel: AppViewModel) {
    val snapshot by viewModel.snapshot.collectAsState()
    val toast by viewModel.toast.collectAsState()
    val syncView by viewModel.sync.view.collectAsState()
    val sheets = remember { SheetNavigator() }
    val nav = rememberNavController(sheets)
    val draft = remember { OnboardingDraft() }
    var restoreError by remember { mutableStateOf<String?>(null) }
    var welcomeEncrypted by remember { mutableStateOf<String?>(null) }
    var passphraseError by remember { mutableStateOf<String?>(null) }
    var passphraseBusy by remember { mutableStateOf(false) }
    val c = Leftover.colors

    val data = snapshot
    if (data == null) {
        Box(Modifier.fillMaxSize().background(c.ground))
        return
    }

    val entry by nav.currentBackStackEntryAsState()
    // A skipped balance goes on the account that's already there, not on a second one.
    val addBalance: () -> Unit = {
        val own = data.accounts.firstOrNull { it.includeInLeft && !it.archived && it.type != app.leftover.data.db.AccountType.CARD }
        nav.navigate(if (own == null) Routes.addAccount() else Routes.editAccount(own.id))
    }
    val route = entry?.destination?.route
    val pending by viewModel.pendingRoute.collectAsState()

    // Open a screen requested from a widget as soon as the opening animation and onboarding are out of the way.
    LaunchedEffect(pending, route) {
        val target = pending
        if (target != null && route != null && route != Routes.LAUNCH && !route.startsWith("onboarding") && data.settings.onboarded) {
            viewModel.requestRoute(null)
            nav.navigate(target) { launchSingleTop = true }
        }
    }
    // An entry opens over the page, so the page and its tab bar stay as they were underneath.
    val overlay = route == Routes.TX
    var page by rememberSaveable { mutableStateOf(route) }
    LaunchedEffect(route) { if (!overlay) page = route }
    val showBar = (if (overlay) page else route) in Routes.withBottomBar
    // The first time on a main page, it explains itself.
    val tips = when (route) {
        Routes.HOME -> app.leftover.domain.TipPage.TODAY
        Routes.ACTIVITY -> app.leftover.domain.TipPage.MONEY
        Routes.PLAN -> app.leftover.domain.TipPage.PLAN
        Routes.SPLIT -> app.leftover.domain.TipPage.PEOPLE
        Routes.INSIGHTS -> app.leftover.domain.TipPage.REPORTS
        else -> null
    }?.takeIf { it.name in data.settings.tipsLeft && toast == null }
    val spots = remember { app.leftover.ui.components.TipSpots() }

    androidx.compose.runtime.CompositionLocalProvider(app.leftover.ui.components.LocalTipSpots provides if (app.leftover.domain.TipPage.TODAY.name in data.settings.tipsLeft) spots else null) {
    Box(Modifier.fillMaxSize().background(c.ground).dropsStrayTaps(nav, entry)) {
        Column(Modifier.fillMaxSize().then(if (overlay || tips != null) Modifier.clearAndSetSemantics {} else Modifier)) {
            NavHost(
                navController = nav,
                startDestination = Routes.LAUNCH,
                modifier = Modifier.weight(1f),
                // Between tabs the page swaps at once and only the bar changes; deeper pages slide in.
                enterTransition = {
                    when {
                        betweenTabs() || targetState.destination.route in fromPill -> EnterTransition.None
                        initialState.destination.route == Routes.LAUNCH -> fadeIn(tween(160))
                        else -> fadeIn(tween(220)) + slideInHorizontally(tween(Motion.ENTER_MS, easing = Motion.settle)) { it / 8 }
                    }
                },
                exitTransition = { if (targetState.destination.route in fromPill) ExitTransition.KeepUntilTransitionsFinished else if (betweenTabs()) ExitTransition.None else fadeOut(tween(160)) },
                popEnterTransition = { if (betweenTabs() || initialState.destination.route in fromPill) EnterTransition.None else fadeIn(tween(240)) },
                popExitTransition = { if (betweenTabs() || initialState.destination.route in fromPill) ExitTransition.None else fadeOut(tween(180)) + slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 8 } },
            ) {
                composable(Routes.LAUNCH) {
                    val pickBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                        if (uri != null) {
                            restoreError = null
                            viewModel.readAndRestore(uri) { outcome ->
                                when (outcome) {
                                    RestoreOutcome.Done -> nav.navigate(Routes.HOME) { popUpTo(Routes.LAUNCH) { inclusive = true } }
                                    is RestoreOutcome.NeedsPassphrase -> { welcomeEncrypted = outcome.text; passphraseError = null }
                                    is RestoreOutcome.Failed -> restoreError = outcome.message
                                }
                            }
                        }
                    }
                    LaunchScreen(
                        showWelcome = !data.settings.onboarded,
                        restoreError = restoreError,
                        onGetStarted = { nav.navigate(Routes.ONB_TOUR) }, onSignIn = { nav.navigate(Routes.JOIN) },
                        onRestore = { pickBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                        onFinished = { nav.navigate(Routes.HOME) { popUpTo(Routes.LAUNCH) { inclusive = true } } },
                    )
                }
                composable(Routes.ONB_TOUR) { app.leftover.ui.onboarding.TourScreen(onBack = { nav.back() }, onDone = { nav.navigate(Routes.ONB_COMPANY) }) }
                composable(Routes.ONB_COMPANY) {
                    app.leftover.ui.onboarding.CompanyScreen(
                        draft.name, { draft.name = it }, data.settings.company.buddy,
                        // Someone you picked yourself also stands in for your picture.
                        { viewModel.setCompany(data.settings.company.copy(buddy = it, asPicture = it != null)) }, onBack = { nav.back() }, onNext = { nav.navigate(Routes.ONB_FIRST) },
                    )
                }
                composable(Routes.TOUR) {
                    app.leftover.ui.onboarding.TourScreen(onBack = { nav.back() }, onDone = { viewModel.replayTips(); nav.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = true } } }, doneLabel = "Show me around")
                }
                composable(Routes.CHARACTERS) { app.leftover.ui.settings.CharactersScreen(data.settings.company, onBack = { nav.back() }, onChange = viewModel::setCompany) }
                composable(Routes.ONB_FIRST) { FirstExpenseScreen(draft, onBack = { nav.back() }, onNext = { nav.navigate(Routes.ONB_RHYTHM) }) }
                composable(Routes.ONB_RHYTHM) { RhythmScreen(draft, onBack = { nav.back() }, onNext = { nav.navigate(Routes.ONB_BALANCE) }) }
                composable(Routes.ONB_BALANCE) { BalanceScreen(draft, onBack = { nav.back() }, onNext = { nav.navigate(Routes.ONB_DONE) }) }
                composable(Routes.ONB_DONE) {
                    SetupDoneScreen(draft, onFinish = { next ->
                        viewModel.completeOnboarding(draft.toAnswers(), draft.name.trim()) {
                            nav.navigate(Routes.HOME) { popUpTo(Routes.LAUNCH) { inclusive = true } }
                            if (next != null) nav.navigate(next)
                        }
                    })
                }

                composable(Routes.TIMELINE) { app.leftover.ui.home.TimelineScreen(data, onBack = { nav.back() }) }
                composable(Routes.CONFIRM_SHOT) {
                    val offer by viewModel.proposal.collectAsState()
                    val shown = offer
                    // Add, Edit and Cancel clear the offer themselves and navigate; only an offer that was never there
                    // (such as after the app was restarted) sends us back, so we never go back twice.
                    var leaving by remember { mutableStateOf(false) }
                    if (shown == null) { if (!leaving) LaunchedEffect(Unit) { nav.back() } }
                    else ConfirmScreenshotScreen(
                        shown.proposal, shown.app, data.categories.filter { it.kind == app.leftover.data.db.CategoryKind.EXPENSE && !it.hidden }, data.settings.hideBalances,
                        onAdd = { category -> leaving = true; viewModel.addProposal(category); nav.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = true } } },
                        onEdit = { leaving = true; viewModel.leaveProposal(keepDraft = true); nav.navigate(Routes.addDraft(false)) { popUpTo(Routes.CONFIRM_SHOT) { inclusive = true } } },
                        onCancel = { leaving = true; viewModel.leaveProposal(keepDraft = false); nav.back() },
                    )
                }
                composable(Routes.HOME) {
                    HomeScreen(
                        snapshot = data,
                        onToggleHide = { viewModel.setHideBalances(!data.settings.hideBalances) },
                        onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                        onOpenBills = { nav.switchTab(Routes.BILLS) },
                        onOpenReminders = { nav.navigate(Routes.REMINDERS) },
                        onOpenBreakdown = { nav.navigate(Routes.LEFT) },
                        onOpenAfford = { nav.navigate(Routes.AFFORD) },
                        onOpenInsights = { nav.switchTab(Routes.INSIGHTS) },
                        onOpenActivity = { nav.switchTab(Routes.ACTIVITY) },
                        onOpenTransaction = { nav.navigate(Routes.tx(it)) },
                        onOpenReview = { nav.navigate(Routes.REVIEW) },
                        onOpenBackup = { nav.navigate(Routes.BACKUP) },
                        onAddBalance = addBalance,
                        onOpenRecap = { nav.navigate(Routes.RECAP) },
                        onOpenTimeline = { nav.navigate(Routes.TIMELINE) },
                        newVersion = data.settings.newVersion, onOpenUpdates = { nav.navigate(Routes.UPDATES) },
                        onOpenProfile = { nav.navigate(Routes.SETTINGS) },
                        onOpenSplit = { nav.switchTab(Routes.SPLIT) },
                        onOpenMandates = { nav.navigate(Routes.MANDATES) },
                        onOpenPlan = { nav.switchTab(Routes.PLAN) },
                        onOpenGoals = { nav.switchTab(Routes.GOALS) },
                        onOpenGoal = { nav.navigate(Routes.goal(it)) },
                        onBillPaid = { bill, due ->
                            val from = data.accounts.firstOrNull { it.id == bill.accountId } ?: data.accounts.firstOrNull()
                            if (from != null) viewModel.markBillPaid(bill, due, from.id)
                        },
                    )
                }
                composable(Routes.LEFT) {
                    LeftBreakdownScreen(data, onBack = { nav.back() }, onSetIncluded = { account, included -> viewModel.updateAccount(account.copy(includeInLeft = included)) })
                }
                composable(
                    Routes.ADD_PATTERN,
                    arguments = listOf(
                        navArgument("kind") { type = NavType.StringType; defaultValue = "Expense" },
                        navArgument("draft") { type = NavType.BoolType; defaultValue = false },
                    ),
                ) { backStack ->
                    val draft = remember(backStack) { if (backStack.arguments?.getBoolean("draft") == true) viewModel.takeDraft() else null }
                    OpensFromPill {
                    QuickAddScreen(
                        initialKind = backStack.arguments?.getString("kind") ?: "Expense",
                        draft = draft,
                        snapshot = data,
                        onClose = { nav.back() },
                        onSave = { tx, message, tags ->
                            viewModel.saveWithToast(tx, message.title, message.subtitle, tags)
                            nav.back()
                        },
                        onAddTag = { viewModel.addTag(it, "lavender", null) },
                        onAddCategory = viewModel::addCategory,
                        onSaveTemplate = viewModel::addTemplate,
                        onDeleteTemplate = viewModel::deleteTemplate, onUpdateTemplate = viewModel::updateTemplate,
                        onOpenVoice = { nav.navigate(Routes.VOICE) { popUpTo(Routes.ADD_PATTERN) { inclusive = true } } },
                        onOpenImport = { nav.navigate(Routes.IMPORT_CSV) { popUpTo(Routes.ADD_PATTERN) { inclusive = true } } },
                        onAddAccount = { nav.navigate(Routes.addAccount()) },
                    )
                    }
                }
                composable(Routes.VOICE) {
                    OpensFromPill {
                    VoiceScreen(
                        snapshot = data,
                        onClose = { nav.back() },
                        onUndo = viewModel::removeTransactions,
                        onSave = viewModel::keepTransactions,
                    )
                    }
                }
                composable(Routes.AFFORD) {
                    AffordScreen(
                        snapshot = data,
                        onBack = { nav.back() },
                        onBought = { nav.navigate(Routes.ADD) { popUpTo(Routes.HOME) } },
                        onAddBalance = addBalance,
                    )
                }

                composable(Routes.ACTIVITY) {
                    ActivityScreen(data, onAdd = { nav.navigate(Routes.ADD) }, onOpenTransaction = { nav.navigate(Routes.tx(it)) }, onOpenAccounts = { nav.navigate(Routes.ACCOUNTS) }, onOpenInsights = { nav.navigate(Routes.INSIGHTS) }, onOpenReports = { nav.navigate(Routes.REPORTS) }, onOpenTags = { nav.navigate(Routes.TAGS) }, onOpenReview = { nav.navigate(Routes.REVIEW) },
                        onDelete = { tx -> viewModel.deleteWithUndo(tx, app.leftover.domain.TagTotals.tagsOf(tx.id, data.txTags)) }, onRecategorize = viewModel::recategorize,
                        onOpenAccount = { a -> nav.navigate(when (a.type) { app.leftover.data.db.AccountType.CARD -> Routes.card(a.id); app.leftover.data.db.AccountType.CASH -> Routes.cash(a.id); else -> Routes.editAccount(a.id) }) })
                }
                sheet(sheets, Routes.TX, listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                    val now by viewModel.snapshot.collectAsState()
                    val entryId = backStack.arguments?.getLong("id") ?: 0L
                    val changes by remember(entryId) { viewModel.entryChanges(entryId) }.collectAsState(emptyList())
                    TransactionDetailScreen(now ?: data, entryId, onBack = { nav.back() }, onUpdate = viewModel::updateTransaction, onDelete = { id ->
                        // A plain entry can come straight back; one that others depend on can't.
                        val all = now ?: data; val tx = all.transactions.firstOrNull { it.id == id }
                        val alone = tx != null && tx.partOf == null && tx.receiptFile == null && all.shared.expenses.none { it.transactionId == id } && all.shared.settlements.none { it.transactionId == id }
                        if (alone) viewModel.deleteWithUndo(tx, all.txTags.filter { it.transactionId == id }.map { it.tagId }.toSet()) else viewModel.deleteTransaction(id)
                    }, onSetTags = viewModel::setTransactionTags, onAttachReceipt = viewModel::attachReceipt, onOpenOther = { nav.navigate(Routes.tx(it)) }, onDivide = viewModel::divideTransaction, onJoin = viewModel::joinParts, onAgain = { viewModel.repeatTransaction(it); nav.back() }, changes = changes, onEditSplit = { nav.navigate(Routes.splitBill(editId = it)) }, onEdit = { nav.navigate(Routes.editTx(it)) })
                }
                composable(Routes.EDIT_TX, arguments = listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                    val id = backStack.arguments?.getLong("id") ?: 0L
                    // As it was when the page opened, so saving doesn't reset the page on its way out.
                    val tx = remember(id) { data.transactions.firstOrNull { it.id == id } }
                    if (tx == null) LaunchedEffect(Unit) { nav.back() }
                    else QuickAddScreen(
                        snapshot = data, editing = tx, onClose = { nav.back() },
                        onSave = { changed, _, tags -> viewModel.saveEdit(changed, tags); nav.back() },
                        onAddTag = { viewModel.addTag(it, "lavender", null) }, onAddCategory = viewModel::addCategory, onSaveTemplate = {}, onDeleteTemplate = {},
                    )
                }
                composable(Routes.ACCOUNTS) { AccountsScreen(data, onBack = { nav.back() }, onAdd = { nav.navigate(Routes.addAccount()) }, onAddCash = { nav.navigate(Routes.addAccount("CASH")) }, onOpenCard = { nav.navigate(Routes.card(it)) }, onOpenCash = { nav.navigate(Routes.cash(it)) }, onOpenGoals = { nav.switchTab(Routes.GOALS) }, onEdit = { nav.navigate(Routes.editAccount(it)) }) }
                composable(Routes.EDIT_ACCOUNT, arguments = listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                    val id = backStack.arguments?.getLong("id") ?: 0L
                    val account = (data.accounts + data.hiddenAccounts).firstOrNull { it.id == id }
                    val isCard = account?.type == app.leftover.data.db.AccountType.CARD
                    if (account == null) LaunchedEffect(Unit) { nav.back() }
                    else AddAccountScreen(
                        onClose = { nav.back() }, onSave = viewModel::updateAccount, existing = account,
                        currentBalance = data.ledger.balance(account.id), accounts = data.accounts,
                        onSetHidden = viewModel::setAccountHidden,
                        onOpenDetail = when (account.type) {
                            app.leftover.data.db.AccountType.CARD -> ({ nav.navigate(Routes.card(id)) })
                            app.leftover.data.db.AccountType.CASH -> ({ nav.navigate(Routes.cash(id)) })
                            app.leftover.data.db.AccountType.SAVINGS -> ({ nav.switchTab(Routes.GOALS) })
                            else -> null
                        },
                    )
                }
                composable(Routes.CASH, arguments = listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                    CashScreen(data, backStack.arguments?.getLong("id") ?: 0L, onBack = { nav.back() }, onAddTransaction = viewModel::addTransaction, onUpdateAccount = viewModel::updateAccount)
                }
                composable(Routes.CARD, arguments = listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                    CardScreen(data, backStack.arguments?.getLong("id") ?: 0L, onBack = { nav.back() }, onSave = viewModel::updateAccount, onAddTransaction = viewModel::addTransaction, onSavePerk = viewModel::saveCardPerk)
                }
                composable(Routes.ADD_ACCOUNT, arguments = listOf(navArgument("type") { type = NavType.StringType; nullable = true; defaultValue = null })) { backStack ->
                    val initial = backStack.arguments?.getString("type")?.let { runCatching { AccountType.valueOf(it) }.getOrNull() } ?: AccountType.BANK
                    AddAccountScreen(onClose = { nav.back() }, onSave = viewModel::addAccount, initialType = initial)
                }

                composable(Routes.PLAN) {
                    BudgetsScreen(
                        snapshot = data, onSelectTab = { nav.switchTab(it) }, onEditLimits = { nav.navigate(Routes.EDIT_LIMITS) }, onCategories = { nav.navigate(Routes.CATEGORIES) }, onOpenMandates = { nav.navigate(Routes.MANDATES) },
                        onOpenBreakdown = { nav.navigate(Routes.LEFT) }, onToggleRollover = { viewModel.updateCategory(it.copy(rollover = !it.rollover)) },
                        onOpenSplit = { nav.switchTab(Routes.SPLIT) },
                        onSetBudget = viewModel::setSpendingBudget, onSetView = viewModel::setBudgetView,
                        onOpenGoal = { nav.navigate(Routes.goal(it)) }, onOpenBill = { nav.navigate(Routes.bill(it)) }, onOpenEmi = { nav.navigate(Routes.emi(it)) },
                    )
                }
                composable(Routes.EDIT_LIMITS) { EditLimitsScreen(data, onClose = { nav.back() }, onSave = viewModel::updateCategories) }
                composable(Routes.CATEGORIES) { CategoriesScreen(data, onBack = { nav.back() }, onUpdate = viewModel::updateCategory, onAdd = viewModel::addCategory, onMerge = viewModel::mergeCategory) }
                composable(Routes.GOALS) { GoalsScreen(data, onSelectTab = { nav.leaveList(it) }, onOpenGoal = { nav.navigate(Routes.goal(it)) }, onAddGoal = { nav.navigate(Routes.addGoal(it)) }, onUpdateGoal = viewModel::updateGoal, onSetYearTarget = viewModel::setYearTarget) }
                composable(Routes.GOAL, arguments = listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                    GoalDetailScreen(data, backStack.arguments?.getLong("id") ?: 0L, onBack = { nav.back() }, onUpdate = viewModel::updateGoal, onMoveMoney = viewModel::moveGoalMoney,
                        onRemove = { goal, backTo -> nav.back(); viewModel.removeGoal(goal, backTo) })
                }
                composable(Routes.ADD_GOAL, arguments = listOf(navArgument("name") { type = NavType.StringType; nullable = true; defaultValue = null })) { backStack ->
                    AddGoalScreen(data, onClose = { nav.back() }, onSave = viewModel::addGoal, startWith = backStack.arguments?.getString("name"))
                }
                composable(Routes.BILLS) {
                    BillsScreen(
                        data, onSelectTab = { nav.leaveList(it) }, onAddBill = { nav.navigate(Routes.addBill(it)) },
                        onMarkPaid = { bill, due ->
                            val from = data.accounts.firstOrNull { it.id == bill.accountId } ?: data.accounts.firstOrNull()
                            if (from != null) viewModel.markBillPaid(bill, due, from.id)
                        },
                        onOpenEmi = { nav.navigate(Routes.emi(it)) }, onAddEmi = { nav.navigate(Routes.ADD_EMI) },
                        onMarkEmiPaid = { emi, due -> viewModel.markEmiPaid(emi, due, data.accounts.firstOrNull { it.type == app.leftover.data.db.AccountType.BANK }?.id) },
                        onKeepSubscription = viewModel::keepSubscription, onOpenBill = { nav.navigate(Routes.bill(it)) },
                    )
                }
                composable(Routes.REMINDERS) {
                    RemindersScreen(data, onBack = { nav.back() }, onBills = viewModel::setBillReminders, onPayday = viewModel::setPaydayReminder, onBudgets = viewModel::setBudgetAlerts, onDaily = viewModel::setDailyLog, onBackup = viewModel::setBackupReminder)
                }
                composable(Routes.TAGS) { TagsScreen(data, onBack = { nav.back() }, onOpen = { nav.navigate(Routes.tag(it)) }, onAdd = viewModel::addTag, onOpenGroup = { nav.navigate(Routes.group(it)) }, onAddGroup = { nav.navigate(Routes.ADD_GROUP) }) }
                composable(Routes.TAG, arguments = listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                    TagDetailScreen(data, backStack.arguments?.getLong("id") ?: 0L, onBack = { nav.back() }, onUpdate = viewModel::updateTag, onDelete = viewModel::deleteTag, onOpenTransaction = { nav.navigate(Routes.tx(it)) })
                }
                composable(Routes.ADD_EMI) { AddEmiScreen(data, onClose = { nav.back() }, onSave = viewModel::addEmi) }
                composable(Routes.EMI, arguments = listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                    EmiDetailScreen(
                        data, backStack.arguments?.getLong("id") ?: 0L, onBack = { nav.back() },
                        onMarkPaid = { emi, due -> viewModel.markEmiPaid(emi, due, data.accounts.firstOrNull { it.type == app.leftover.data.db.AccountType.BANK }?.id) },
                        onDelete = viewModel::deleteEmi, onUpdate = viewModel::updateEmi,
                    )
                }
                composable(Routes.BILL, arguments = listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                    EditBillScreen(data, backStack.arguments?.getLong("id") ?: 0L, onClose = { nav.back() }, onSave = viewModel::saveBill, onAddCategory = viewModel::addCategory)
                }
                composable(Routes.ADD_BILL, arguments = listOf(navArgument("pick") { type = NavType.StringType; nullable = true; defaultValue = null })) { backStack ->
                    AddBillScreen(
                        data, onClose = { nav.back() }, onSave = viewModel::saveBill, onAddCategory = viewModel::addCategory, pick = backStack.arguments?.getString("pick"),
                        onAddEmi = { nav.navigate(Routes.ADD_EMI) { popUpTo(Routes.ADD_BILL) { inclusive = true } } },
                    )
                }

                composable(Routes.SPLIT) {
                    SplitScreen(
                        data,
                        onSplitBill = { nav.navigate(Routes.splitBill()) },
                        onOpenPerson = { nav.navigate(Routes.person(it)) },
                        onOpenGroup = { nav.navigate(Routes.group(it)) },
                        onAddPerson = { nav.navigate(Routes.ADD_PERSON) },
                        onAddGroup = { nav.navigate(Routes.ADD_GROUP) },
                        onStopRepeat = viewModel::stopRecurringSplit,
                    )
                }
                composable(
                    Routes.SPLIT_BILL,
                    arguments = listOf(
                        navArgument("person") { type = NavType.LongType; defaultValue = -1L },
                        navArgument("group") { type = NavType.LongType; defaultValue = -1L },
                        navArgument("edit") { type = NavType.LongType; defaultValue = -1L },
                    ),
                ) { backStack ->
                    val editId = backStack.arguments?.getLong("edit")?.takeIf { it > 0 }
                    SplitBillScreen(
                        snapshot = data,
                        initialPersonId = backStack.arguments?.getLong("person")?.takeIf { it > 0 },
                        initialGroupId = backStack.arguments?.getLong("group")?.takeIf { it > 0 },
                        onClose = { nav.back() },
                        editingId = editId,
                        onAddPerson = { nav.navigate(Routes.ADD_PERSON) },
                        onSave = { expense, repeat ->
                            val mine = expense.shares[ME] ?: 0L
                            if (editId != null) viewModel.updateSharedExpense(editId, expense, Toast("Split updated", "${expense.title} · your share ${Money.display(mine, data.settings.hideBalances)}"))
                            else viewModel.addSharedExpense(expense, Toast("Split saved", "${expense.title} · your share ${Money.display(mine, data.settings.hideBalances)}" + if (repeat) " · repeats monthly" else ""), repeat)
                        },
                    )
                }
                composable(Routes.PERSON, arguments = listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                    val id = backStack.arguments?.getLong("id") ?: 0L
                    PersonScreen(
                        snapshot = data, personId = id, onBack = { nav.back() },
                        onSettle = { nav.navigate(Routes.settle(id)) },
                        onSplitBill = { nav.navigate(Routes.splitBill(personId = id)) },
                        onEditExpense = { nav.navigate(Routes.splitBill(editId = it)) },
                        onUpdatePerson = viewModel::updatePerson,
                        onDeleteExpense = viewModel::deleteSharedExpense,
                        onDeleteSettlement = viewModel::deleteSettlement,
                        onSaveMyUpi = viewModel::setUpiId,
                        onOpenGroup = { nav.navigate(Routes.group(it)) },
                    )
                }
                composable(
                    Routes.SETTLE,
                    arguments = listOf(
                        navArgument("id") { type = NavType.LongType },
                        navArgument("group") { type = NavType.LongType; defaultValue = -1L },
                        navArgument("amount") { type = NavType.LongType; defaultValue = -1L },
                    ),
                ) { backStack ->
                    val id = backStack.arguments?.getLong("id") ?: 0L
                    val group = backStack.arguments?.getLong("group")?.takeIf { it > 0 }
                    SettleScreen(
                        snapshot = data, personId = id, suggested = backStack.arguments?.getLong("amount")?.takeIf { it > 0 },
                        onClose = { nav.back() }, onUpdatePerson = viewModel::updatePerson,
                        groupId = group,
                        onRecord = { amount, direction, method, accountId, covers -> viewModel.addSettlement(id, amount, direction, method, accountId, group, covers) },
                    )
                }
                composable(Routes.ADD_GROUP) {
                    AddGroupScreen(data, onClose = { nav.back() }, onAddPerson = { nav.navigate(Routes.ADD_PERSON) }, onSave = viewModel::addGroup)
                }
                composable(Routes.GROUP, arguments = listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                    val id = backStack.arguments?.getLong("id") ?: 0L
                    GroupScreen(
                        snapshot = data, groupId = id, onBack = { nav.back() },
                        onSplitBill = { nav.navigate(Routes.splitBill(groupId = id)) },
                        onSettle = { person, amount -> nav.navigate(Routes.settle(person, groupId = id, amount = amount)) },
                        onSaveMyUpi = viewModel::setUpiId, onDeleteSettlement = viewModel::deleteSettlement,
                        onDeleteExpense = viewModel::deleteSharedExpense,
                        onEditExpense = { nav.navigate(Routes.splitBill(editId = it)) },
                        onDeleteGroup = { viewModel.deleteGroup(id); nav.back() },
                        onUpdateGroup = { g -> viewModel.updateGroup(g, data.shared.groupMembers(id).map { it.id }.toSet()) },
                    )
                }
                composable(Routes.ADD_PERSON) { AddPersonScreen(onClose = { nav.back() }, onSave = viewModel::addPerson) }

                composable(Routes.INSIGHTS) { ReportsScreen(data, onBack = { nav.back() }, onOpenRecap = { nav.navigate(Routes.RECAP) }, onOpenGoals = { nav.navigate(Routes.GOALS) }) }
                composable(Routes.REPORTS) { ReportsScreen(data, onBack = { nav.back() }, onOpenRecap = { nav.navigate(Routes.RECAP) }) }
                composable(Routes.RECAP) { RecapScreen(data, onClose = { nav.back() }) }
                composable(Routes.OTHER_APPS) {
                    OtherAppsScreen(
                        data, onBack = { nav.back() }, onOpenReview = { nav.navigate(Routes.REVIEW) }, onOpenRules = { nav.navigate(Routes.RULES) },
                        onAcceptLinks = viewModel::setAcceptLinks, onDeleteTextEntries = viewModel::deleteSmsData,
                    )
                }
                composable(Routes.BACKUP) {
                    BackupScreen(
                        snapshot = data, onBack = { nav.back() },
                        onWriteBackup = viewModel::writeBackup, onReadRestore = viewModel::readAndRestore, onRestoreEncrypted = viewModel::restoreEncrypted,
                        onSetPassphrase = viewModel::setBackupPassphrase, onClearPassphrase = viewModel::clearBackupPassphrase, onAutoBackup = viewModel::setAutoBackup,
                        onRestored = { nav.navigate(Routes.HOME) { popUpTo(0) } },
                        onOpenImport = { nav.navigate(Routes.IMPORT_CSV) },
                    )
                }
                composable(Routes.IMPORT_CSV) {
                    val imports by viewModel.imports.collectAsState()
                    ImportScreen(data, imports, onBack = { nav.back() }, onImport = viewModel::importTransactions, onUndo = viewModel::undoImport,
                        onImportSplitwise = { ch, done -> viewModel.importSplitwise(ch.name, ch.groupId, ch.members, ch.me, ch.people, ch.plan, done) },
                        onImportHistory = { ch, done -> viewModel.importHistory(ch.rows, ch.addCategories, ch.keepBalances, done) })
                }
                composable(Routes.RULES) { RulesScreen(data, onBack = { nav.back() }, onAdd = viewModel::addRule, onDelete = viewModel::deleteRule) }
                composable(Routes.MANDATES) {
                    MandatesScreen(data, onBack = { nav.back() }, onTrack = viewModel::trackMandate, onStatus = viewModel::setMandateStatus)
                }
                composable(Routes.REVIEW) {
                    ReviewScreen(data, onBack = { nav.back() }, onSave = viewModel::approvePending, onSkip = viewModel::dismissPending, onAcceptAll = viewModel::acceptSuggested)
                }
                composable(Routes.PROFILE) {
                    app.leftover.ui.settings.ProfileScreen(
                        data,
                        app.leftover.ui.settings.ProfileActions(
                            onBack = { nav.back() }, onSetName = viewModel::setName, onOpenRhythm = { nav.navigate(Routes.RHYTHM) },
                            onOpenBills = { nav.switchTab(Routes.BILLS) }, onOpenLimits = { nav.navigate(Routes.EDIT_LIMITS) }, onOpenGoals = { nav.switchTab(Routes.GOALS) },
                            onOpenBackup = { nav.navigate(Routes.BACKUP) },
                            onPickPhoto = viewModel::pickProfilePhoto, onCameraPhoto = viewModel::finishProfileCamera, onRemovePhoto = viewModel::removeProfilePhoto, onOpenCharacters = { nav.navigate(Routes.CHARACTERS) },
                        ),
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        data,
                        SettingsActions(
                            onBack = { nav.back() }, onSetHide = viewModel::setHideBalances, onSetAutoSaveScreenshots = viewModel::setAutoSaveScreenshots,
                            onSetTheme = viewModel::setThemeMode, onSetVoiceLanguage = viewModel::setVoiceLanguage, onOpenProfile = { nav.navigate(Routes.PROFILE) },
                            onOpenAccounts = { nav.navigate(Routes.ACCOUNTS) }, onOpenRecurring = { nav.navigate(Routes.BILLS) }, onOpenGoals = { nav.navigate(Routes.GOALS) },
                            onOpenCategories = { nav.navigate(Routes.CATEGORIES) },
                            onSetPayday = viewModel::setPaydayDay, onOpenRhythm = { nav.navigate(Routes.RHYTHM) }, onOpenOtherApps = { nav.navigate(Routes.OTHER_APPS) }, onOpenReminders = { nav.navigate(Routes.REMINDERS) },
                            onOpenLock = { nav.navigate(Routes.LOCK) }, onOpenBackup = { nav.navigate(Routes.BACKUP) }, onOpenImport = { nav.navigate(Routes.IMPORT_CSV) },
                            onOpenPrivacy = { nav.navigate(Routes.PRIVACY) }, onOpenAppearance = { nav.navigate(Routes.APPEARANCE) }, onOpenAbout = { nav.navigate(Routes.ABOUT) }, onOpenUpdates = { nav.navigate(Routes.UPDATES) },
                            onOpenDelete = { nav.navigate(Routes.DELETE) }, onOpenCharacters = { nav.navigate(Routes.CHARACTERS) }, onOpenTour = { nav.navigate(Routes.TOUR) },
                            onOpenSync = { nav.navigate(Routes.SYNC) },
                        ),
                        syncView,
                    )
                }
                composable(Routes.SYNC) { app.leftover.ui.sync.SyncScreen(viewModel.sync, syncView, onBack = { nav.back() }, onUseSynced = viewModel::tidyAfterSyncedCopy) }
                composable(Routes.JOIN) {
                    app.leftover.ui.sync.SyncScreen(
                        viewModel.sync, syncView, onBack = { nav.back() }, onUseSynced = viewModel::tidyAfterSyncedCopy, startWithSignIn = true,
                        // An account with nothing in it yet still needs setting up, so that carries on here.
                        onSignedIn = { viewModel.afterJoining { ready -> if (ready) nav.navigate(Routes.HOME) { popUpTo(0) } else nav.navigate(Routes.ONB_TOUR) { popUpTo(Routes.LAUNCH) } } },
                    )
                }
                composable(Routes.LOCK) {
                    app.leftover.ui.settings.LockScreen(
                        data, onBack = { nav.back() }, onSetAppLock = viewModel::setAppLock, onSetHideInSwitcher = viewModel::setHideInSwitcher,
                        onSetPin = { pin, done -> viewModel.setPin(pin, done) }, onClearPin = viewModel::clearPin, onCheckPin = { pin, done -> viewModel.tryPin(pin, done) },
                    )
                }
                composable(Routes.RHYTHM) { MoneyRhythmScreen(data, onBack = { nav.back() }, onSetPayday = viewModel::setPaydayDay, onSetIncome = viewModel::setIncome, onSetIrregular = viewModel::setIrregularIncome) }
                composable(Routes.APPEARANCE) { AppearanceScreen(data, onBack = { nav.back() }, onSetTheme = viewModel::setThemeMode, onSetVoiceLanguage = viewModel::setVoiceLanguage, onSetPureBlack = viewModel::setPureBlack, onSetAccent = viewModel::setAccent) }
                composable(Routes.UPDATES) {
                    val update by viewModel.updateState.collectAsState()
                    val context = androidx.compose.ui.platform.LocalContext.current
                    app.leftover.ui.settings.UpdatesScreen(
                        update, data.settings.autoCheckUpdates, onBack = { nav.back() }, onCheck = viewModel::checkForUpdates, onDownload = viewModel::downloadUpdate,
                        onCancel = viewModel::cancelUpdate, onInstall = { viewModel.installUpdate(context) }, onAutoCheck = viewModel::setAutoCheckUpdates,
                    )
                }
                composable(Routes.PRIVACY) { PrivacyScreen(onBack = { nav.back() }) }
                composable(Routes.ABOUT) { AboutScreen(onBack = { nav.back() }) }
                composable(Routes.DELETE) {
                    DeleteDataScreen(data, synced = syncView.state != app.leftover.sync.SyncState.OFF, onBack = { nav.back() }, onBackup = { nav.navigate(Routes.BACKUP) }, onDelete = { viewModel.deleteEverything { nav.navigate(Routes.LAUNCH) { popUpTo(0) } } })
                }
            }
        }

        AnimatedVisibility(
            visible = showBar,
            modifier = Modifier.align(Alignment.BottomCenter).then(if (overlay) Modifier.clearAndSetSemantics {} else Modifier),
            enter = slideInVertically(tween(Motion.ENTER_MS, easing = Motion.settle)) { it },
            exit = slideOutVertically(tween(200)) { it },
        ) {
            BottomBar(if (overlay) page else route, onTab = { nav.openTab(it) }, onAdd = { nav.navigate(Routes.ADD) }, onVoice = { nav.navigate(Routes.VOICE) })
        }
        SheetHost(sheets, onDismiss = { nav.back() })
        welcomeEncrypted?.let { text ->
            PassphraseDialog(
                title = "This backup is protected", message = "Enter the passphrase you chose when you made it.", confirmLabel = "Restore",
                creating = false, error = passphraseError, busy = passphraseBusy,
                onSubmit = { pass ->
                    passphraseBusy = true
                    viewModel.restoreEncrypted(text, pass) { outcome ->
                        passphraseBusy = false
                        when (outcome) {
                            RestoreOutcome.Done -> { welcomeEncrypted = null; nav.navigate(Routes.HOME) { popUpTo(Routes.LAUNCH) { inclusive = true } } }
                            is RestoreOutcome.Failed -> passphraseError = outcome.message
                            is RestoreOutcome.NeedsPassphrase -> Unit
                        }
                    }
                },
                onCancel = { welcomeEncrypted = null },
            )
        }
        ToastHost(
            toast = toast,
            onUndo = viewModel::undoToast,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        if (tips != null) app.leftover.ui.components.TipHost(tips, spots) { viewModel.finishTips(tips) }
    }
    }
}

/** Closes the page on top. The first page stays, however often this is asked for: with nothing under it, only a blank screen would be left. */
private fun NavHostController.back() { if (previousBackStackEntry != null) popBackStack() }

/** A tap on the tab bar. On a page opened from that tab, such as Insights from Activity, it goes back to the tab's own page. */
private fun NavHostController.openTab(route: String) {
    if (route != Routes.HOME && currentDestination?.route != route && popBackStack(route, inclusive = false)) return
    switchTab(route)
}

/** Leaves Bills or Goals for the page it was opened from: Settings, or Plan. */
private fun NavHostController.leaveList(route: String) {
    if (previousBackStackEntry?.destination?.route == Routes.SETTINGS) back() else switchTab(route)
}

private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** A page that opens as a sheet over the current one. */
private fun NavGraphBuilder.sheet(navigator: SheetNavigator, route: String, arguments: List<NamedNavArgument>, content: @Composable (NavBackStackEntry) -> Unit) {
    addDestination(SheetNavigator.Destination(navigator, content).also { d -> d.route = route; arguments.forEach { (name, argument) -> d.addArgument(name, argument) } })
}
