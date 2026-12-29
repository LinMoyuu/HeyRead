package cn.heyread.app.navigation

import cn.heyread.app.ui.theme.*
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import cn.heyread.app.ui.theme.LocalMiuix
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import cn.heyread.app.data.account.SharedArticleContentParser
import cn.heyread.app.data.account.StoryDetailResolver
import cn.heyread.app.data.model.AuthorProfile
import cn.heyread.app.data.model.ContentBlockingAction
import cn.heyread.app.data.model.SearchScope
import cn.heyread.app.data.model.SearchScopeType
import cn.heyread.app.data.model.Source
import cn.heyread.app.data.model.articleGameIds
import cn.heyread.app.data.remote.CaptchaCallbackResult
import cn.heyread.app.ui.components.CaptchaChallengeDialog
import kotlinx.coroutines.CompletableDeferred
import cn.heyread.app.data.remote.DestinationTarget
import cn.heyread.app.data.remote.DestinationType
import cn.heyread.app.data.remote.StoryRepository
import cn.heyread.app.ui.components.ContentBlockingContext
import cn.heyread.app.ui.components.ContentBlockingCardActions
import cn.heyread.app.ui.components.ContentBlockingFeedbackHost
import cn.heyread.app.ui.components.LocalContentBlockingContext
import cn.heyread.app.ui.components.LocalContentBlockingCardActions
import cn.heyread.app.ui.components.LocalCustomReadingTypeface
import cn.heyread.app.ui.components.LocalGlobalReadingFont
import cn.heyread.app.ui.components.toComposeFontFamily
import cn.heyread.app.ui.components.LocalPaneContentActive
import cn.heyread.app.ui.components.LocalPaneResizeEpoch
import cn.heyread.app.ui.components.LocalScrollChrome
import cn.heyread.app.ui.components.LocalScrollChromeInputSuspended
import cn.heyread.app.ui.components.rememberScrollChromeState
import cn.heyread.app.ui.components.PageTopBar
import cn.heyread.app.ui.motion.LocalSharedCoverCoordinator
import cn.heyread.app.ui.motion.LocalSharedCoverEntryId
import cn.heyread.app.ui.motion.LocalSharedCoverIsDetail
import cn.heyread.app.ui.motion.LocalSharedCoverOriginId
import cn.heyread.app.ui.motion.MotionTokens
import cn.heyread.app.ui.motion.SharedCoverCoordinator
import cn.heyread.app.ui.motion.SharedCoverOverlayHost
import cn.heyread.app.ui.motion.pageInputGate
import cn.heyread.app.ui.motion.rememberMotionEnabled
import cn.heyread.app.ui.motion.rememberMotionFrameRateHintController
import cn.heyread.app.ui.screens.*
import cn.heyread.app.ui.theme.HeyReadTheme
import cn.heyread.app.viewmodel.AccountViewModel
import cn.heyread.app.viewmodel.AppViewModel
import cn.heyread.app.viewmodel.AuthorFollowViewModel
import cn.heyread.app.viewmodel.CommentActionsViewModel
import cn.heyread.app.viewmodel.DestinationViewModel
import cn.heyread.app.viewmodel.DynamicFeedViewModel
import cn.heyread.app.viewmodel.SearchViewModel
import cn.heyread.app.viewmodel.SocialActionsViewModel
import cn.heyread.app.viewmodel.SteamGameSearchViewModel
import cn.heyread.app.viewmodel.SteamTranslationViewModel
import cn.heyread.app.di.ActivityFactoryEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.collect
import cn.heyread.app.data.model.ArticleOpenMode

private tailrec fun Context.findActivity(): Activity =
    when (this) {
      is Activity -> this
      is ContextWrapper -> baseContext.findActivity()
      else -> error("导航需要Activity宿主")
    }

private class ShareCaptcha(val appId: String) {
  val attemptId = System.nanoTime()
  val result = CompletableDeferred<CaptchaCallbackResult>()
}

@Composable
fun HeyReadNavigation(vm: AppViewModel) {
  val links: LinkViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
  val pendingLink by links.pending.collectAsStateWithLifecycle()
  var shareRetry by remember(pendingLink) { mutableIntStateOf(0) }
  var shareError by remember(pendingLink) { mutableStateOf<String?>(null) }
  var shareCaptcha by remember(pendingLink) { mutableStateOf<ShareCaptcha?>(null) }
  var resolvingLink by remember(pendingLink) { mutableStateOf(false) }
  val ui by vm.state.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val activity = remember(context) { context.findActivity() }
  val runtimeFactories =
    remember(activity) {
      EntryPointAccessors.fromActivity(activity, ActivityFactoryEntryPoint::class.java)
        .runtimeViewModelFactories()
    }
  val accountViewModel: AccountViewModel = hiltViewModel()
  val account by accountViewModel.state.collectAsStateWithLifecycle()
  val contentBlockingSnackbar = remember { SnackbarHostState() }
  LaunchedEffect(ui.startupAppearanceNotice) {
    ui.startupAppearanceNotice?.let { message -> contentBlockingSnackbar.showSnackbar(message) }
  }
  LaunchedEffect(ui.historyError) {
    ui.historyError?.let { message -> contentBlockingSnackbar.showSnackbar(message) }
  }
  LaunchedEffect(account.session?.userId, account.revision) {
    vm.dismissContentBlockingFeedback()
  }
  val dynamicFeedViewModel: DynamicFeedViewModel =
    androidx.lifecycle.viewmodel.compose.viewModel(
      factory =
        runtimeFactories.dynamicFeed(
          vm::loadRecommendedDynamicFeed,
          accountViewModel.repository::loadFollowedActivity,
          accountViewModel::handleSessionExpired,
          accountViewModel.repository::loadFollowedUsers,
        )
    )
  val dynamicFeed by dynamicFeedViewModel.state.collectAsStateWithLifecycle()
  val socialViewModel: SocialActionsViewModel =
    androidx.lifecycle.viewmodel.compose.viewModel(
      factory =
        runtimeFactories.socialActions(accountViewModel::handleSessionExpired)
    )
  val commentActionsViewModel: CommentActionsViewModel =
    androidx.lifecycle.viewmodel.compose.viewModel(
      factory =
        runtimeFactories.commentActions(accountViewModel::handleSessionExpired)
    )
  val authorFollowViewModel: AuthorFollowViewModel =
    androidx.lifecycle.viewmodel.compose.viewModel(
      factory =
        runtimeFactories.authorFollow(accountViewModel::handleSessionExpired)
    )
  LaunchedEffect(account.session?.userId, account.revision, account.loadingSession) {
    dynamicFeedViewModel.bindAccount(
      account.session?.userId,
      account.revision,
      account.loadingSession,
    )
    socialViewModel.bindSession(account.session?.userId, account.revision)
    commentActionsViewModel.bindSession(account.session?.userId, account.revision)
    authorFollowViewModel.bindSession(account.session?.userId, account.revision)
  }
  val nav = rememberNavController()
  val rootNav = nav
  val detailNav = rememberNavController()
  var settingsScrollPositions by
    rememberSaveable(stateSaver = settingsScrollPositionsSaver) {
      mutableStateOf<Map<String, Int>>(emptyMap())
    }
  var settingsGatewayDrafts by
    rememberSaveable(stateSaver = settingsGatewayDraftsSaver) {
      mutableStateOf<Map<String, String>>(emptyMap())
    }
  var settingsAdvancedValues by
    rememberSaveable(stateSaver = settingsAdvancedValuesSaver) {
      mutableStateOf<Map<String, Boolean>>(emptyMap())
    }
  val settingsScrollStates = remember { mutableMapOf<String, ScrollState>() }
  var currentSplit by remember { mutableStateOf(false) }
  var rightPaneArticles by remember { mutableStateOf(false) }
  var leftPaneFraction by rememberSaveable { mutableFloatStateOf(SPLIT_PANE_DEFAULT_LEFT_FRACTION) }
  var dividerResetCount by remember { mutableIntStateOf(0) }
  LaunchedEffect(dividerResetCount) {
    if (dividerResetCount > 0) contentBlockingSnackbar.showSnackbar("已恢复默认左右栏宽度。")
  }
  var paneResizeEpoch by rememberSaveable { mutableIntStateOf(0) }
  var resizingPanes by remember { mutableStateOf(false) }
  fun resetDivider() {
    leftPaneFraction = SPLIT_PANE_DEFAULT_LEFT_FRACTION
    dividerResetCount++
    paneResizeEpoch++
  }
  var pendingFontPickerEntryId by rememberSaveable { mutableStateOf<String?>(null) }
  var fontImportOwnerEntryId by rememberSaveable { mutableStateOf<String?>(null) }
  var fontImportObservedBusy by rememberSaveable { mutableStateOf(false) }
  val motionEnabled = rememberMotionEnabled(ui.motionEnabled)
  val sharedCoverCoordinator = if (motionEnabled) remember { SharedCoverCoordinator() } else null
  val pageTransitionRecords =
    if (motionEnabled)
      remember { androidx.compose.runtime.mutableStateMapOf<String, PageTransitionRecord>() }
    else null
  val activeBackStackEntry by nav.currentBackStackEntryAsState()
  val rootRoute = activeBackStackEntry?.destination?.route
  val refresh = remember { RootRefresh() }
  val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
  val scrollChrome =
    rememberScrollChromeState(
      enabled = ui.scrollChromeEnabled,
      scope = ui.scrollChromeScope,
      motionEnabled = motionEnabled,
      sessionKey = activeBackStackEntry?.id to account.revision,
    )
  val activeDetailBackStackEntry by detailNav.currentBackStackEntryAsState()
  LaunchedEffect(
    activeDetailBackStackEntry?.id,
    pendingFontPickerEntryId,
    fontImportOwnerEntryId,
    ui.fontBusy,
  ) {
    val activeEntryId = activeDetailBackStackEntry?.id
    if (
      activeEntryId != null &&
        pendingFontPickerEntryId != null &&
        activeEntryId != pendingFontPickerEntryId
    ) {
      pendingFontPickerEntryId = null
      vm.cancelFontImport()
    }
    if (activeEntryId != null && fontImportOwnerEntryId != null) {
      if (activeEntryId != fontImportOwnerEntryId) {
        vm.cancelFontImport()
        fontImportOwnerEntryId = null
        fontImportObservedBusy = false
      } else if (ui.fontBusy) {
        fontImportObservedBusy = true
      } else if (fontImportObservedBusy) {
        fontImportOwnerEntryId = null
        fontImportObservedBusy = false
      }
    }
  }
  val detailRouteName = activeDetailBackStackEntry?.destination?.route
  val detailPaneOpen = detailRouteName != null && detailRouteName != "detail-empty"
  val selectedStoryIdentity by remember {
    derivedStateOf {
      activeDetailBackStackEntry?.let { entry ->
        val args = entry.arguments
        if (isArticleDetailRoute(entry.destination.route)) {
          val source = args?.getString("source")
          val id = args?.getString("id")
          if (source.isNullOrBlank() || id.isNullOrBlank()) null else "$source:$id"
        } else if (entry.destination.route == DESTINATION_ROUTE &&
          args?.getBoolean("fromArticle") == true
        ) {
          args.getString("sourceStory")
        } else null
      }
    }
  }
  LaunchedEffect(sharedCoverCoordinator, activeBackStackEntry?.id, activeDetailBackStackEntry?.id) {
    sharedCoverCoordinator?.setCurrentEntries(
      setOfNotNull(
        activeBackStackEntry?.id,
        activeDetailBackStackEntry?.id?.takeUnless {
          activeDetailBackStackEntry?.destination?.route == "detail-empty"
        },
      ),
      focusedEntryId =
        if (
          activeDetailBackStackEntry?.destination?.route != null &&
            activeDetailBackStackEntry?.destination?.route != "detail-empty"
        )
          activeDetailBackStackEntry?.id
        else activeBackStackEntry?.id,
    )
  }
  LaunchedEffect(account.session?.userId, account.revision, sharedCoverCoordinator) {
    sharedCoverCoordinator?.cancel()
  }
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

  fun openStoryInDetailPane(
    story: cn.heyread.app.data.model.Story,
    sourceEntryId: String,
    sourceIsDetailPane: Boolean,
  ) {
    val existing =
      runCatching { detailNav.getBackStackEntry("detail/{source}/{id}?origin={origin}") }
        .getOrNull()
    val sameStory =
      existing?.arguments?.getString("source") == story.source.name &&
        existing.arguments?.getString("id") == story.id
    val current = detailNav.currentBackStackEntry
    val currentlyShowingSame =
      current?.destination?.route == "detail/{source}/{id}?origin={origin}" && sameStory
    if (currentlyShowingSame) return
    vm.opened(story)
    if (rightPaneArticles) sharedCoverCoordinator?.cancel()
    if (sameStory) {
      detailNav.popBackStack("detail/{source}/{id}?origin={origin}", inclusive = false)
      return
    }
    if (!rightPaneArticles) beginStoryCoverTransition(sharedCoverCoordinator, story, sourceEntryId, ui.noImages)
    detailNav.navigate(detailRoute(story, sourceEntryId)) {
      if (!sourceIsDetailPane) popUpTo("detail-empty") { inclusive = false }
    }
    if (!rightPaneArticles) sharedCoverCoordinator?.bindExpectedTarget(detailNav.currentBackStackEntry?.id)
  }
  LaunchedEffect(pendingLink, shareRetry, activeDetailBackStackEntry != null) {
    val request = pendingLink ?: return@LaunchedEffect
    if (activeDetailBackStackEntry == null) return@LaunchedEffect
    val parsed = parseHeyboxLink(request.url)
    resolvingLink = parsed is HeyboxLink.Share || parsed is HeyboxLink.Game
    val link = if (parsed is HeyboxLink.Share) {
      parsed.resolve { token ->
        vm.resolveShareId(token) { appId ->
          val prompt = ShareCaptcha(appId)
          shareCaptcha = prompt
          try {
            prompt.result.await()
          } finally {
            prompt.result.cancel()
            shareCaptcha = null
          }
        }
      }
    } else parsed
    var message = "盒阅暂不支持此链接"
    val route = when (link) {
      is HeyboxLink.ShareFailure -> {
        message = link.reason
        null
      }
      is HeyboxLink.Share -> {
        message = "小黑盒未返回有效的帖子 ID，请重试或打开分享页。"
        null
      }
      is HeyboxLink.Post -> "detail/HEYBOX/${link.id}?origin=external"
      is HeyboxLink.Destination -> destinationRoute(link.target)
      is HeyboxLink.Game -> {
        val games = EntryPointAccessors.fromActivity(activity, ActivityFactoryEntryPoint::class.java)
          .articleGameRepository()
        try {
          val label = games.resolveTopic(link.appId).label
          destinationRoute(DestinationTarget(DestinationType.SECTION, label.id, label.name, label.imageUrl))
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
          throw cancelled
        } catch (_: Exception) {
          message = "暂时无法获取该游戏的分区"
          null
        }
      }
      is HeyboxLink.Web -> {
        message = "前往 ${link.url.host} 查看网页？"
        null
      }
      null -> null
    }
    resolvingLink = false
    if (links.pending.value != request) return@LaunchedEffect
    if (route != null) {
      sharedCoverCoordinator?.cancel()
      detailNav.navigate(route) {
        if (!request.internal) popUpTo("detail-empty") { inclusive = false }
      }
    } else if (parsed is HeyboxLink.Share) {
      shareError = message
      return@LaunchedEffect
    } else {
      val openWeb = link is HeyboxLink.Web
      val result = contentBlockingSnackbar.showSnackbar(
        message = message,
        actionLabel = if (openWeb) "打开网页" else "用小黑盒打开",
        duration = SnackbarDuration.Long,
      )
      if (result == SnackbarResult.ActionPerformed) {
        if (link is HeyboxLink.Web) context.openExternalLink(link.url.toString())
        else context.openExternalLink(request.url, preferOfficial = !openWeb)
      }
    }
    links.consume(request)
  }

  fun navigateRootTab(target: String) {
    sharedCoverCoordinator?.cancel()
    detailNav.popBackStack("detail-empty", inclusive = false)
    nav.navigate(target) {
      popUpTo("discover") { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }
  fun openAccountFavorites() {
    sharedCoverCoordinator?.cancel()
    detailNav.popBackStack("detail-empty", inclusive = false)
    nav.navigate("saved") { launchSingleTop = true }
  }
  fun openAccountOwnProfile() {
    val currentAccount = accountViewModel.state.value
    val session = currentAccount.session ?: return
    if (currentAccount.loadingSession || session.userId.isBlank()) return
    sharedCoverCoordinator?.cancel()
    detailNav.popBackStack("detail-empty", inclusive = false)
    openUser(
      nav,
      AuthorProfile(
        name = session.nickname.ifBlank { "小黑盒用户" },
        avatarUrl = session.avatarUrl,
        userId = session.userId,
      ),
    )
  }
  fun openSettingsCategory(category: SettingsCategory) {
    val current = detailNav.currentBackStackEntry
    if (
      current?.destination?.route == "settings/{category}" &&
        current.arguments?.getString("category") == category.name
    )
      return
    sharedCoverCoordinator?.cancel()
    detailNav.navigate("settings/${category.name}") {
      popUpTo("detail-empty") { inclusive = false }
      launchSingleTop = true
    }
  }
  fun NavGraphBuilder.registerContentRoutes(hostNav: NavHostController) {
    val nav = hostNav
    val hostIsRoot = hostNav === rootNav
    composable("login") { entry ->
      val isCurrentPage =
        nav.currentBackStackEntryAsState().value?.id == entry.id &&
          (!hostIsRoot || LocalPaneContentActive.current)
      SharedMotionPage(
        this@composable,
        entry.id,
        entry.id,
        route = entry.destination.route,
        currentRoute = nav.currentBackStackEntryAsState().value?.destination?.route,
        previousRoute = nav.previousBackStackEntry?.destination?.route,
        isCurrentPage = isCurrentPage,
        motionEnabled = motionEnabled,
        isRtl = isRtl,
      ) {
        LoginScreen(
          accountViewModel,
          onBack = { nav.popBackStack() },
          isCurrentPage = isCurrentPage,
        )
      }
    }
    composable("messages") { entry ->
      val isCurrentPage =
        nav.currentBackStackEntryAsState().value?.id == entry.id &&
          (!hostIsRoot || LocalPaneContentActive.current)
      SharedMotionPage(
        this@composable,
        entry.id,
        entry.id,
        route = entry.destination.route,
        currentRoute = nav.currentBackStackEntryAsState().value?.destination?.route,
        previousRoute = nav.previousBackStackEntry?.destination?.route,
        isCurrentPage = isCurrentPage,
        motionEnabled = motionEnabled,
        isRtl = isRtl,
      ) {
        cn.heyread.app.ui.screens.InboxScreen(
          state = account, active = isCurrentPage,
          load = accountViewModel::loadInbox,
          onLogin = { nav.navigate("login") },
          onBack = { nav.popBackStack() },
          onOpen = { story -> openStoryInDetailPane(story, entry.id, hostNav !== rootNav) },
        )
      }
    }
    composable("account-history") { entry ->
      val isCurrentPage =
        nav.currentBackStackEntryAsState().value?.id == entry.id &&
          (!hostIsRoot || LocalPaneContentActive.current)
      SharedMotionPage(
        this@composable,
        entry.id,
        entry.id,
        route = entry.destination.route,
        currentRoute = nav.currentBackStackEntryAsState().value?.destination?.route,
        previousRoute = nav.previousBackStackEntry?.destination?.route,
        isCurrentPage = isCurrentPage,
        motionEnabled = motionEnabled,
        isRtl = isRtl,
      ) {
        AccountLibraryScreen(
          state = account,
          scrollChromeEnabled = ui.scrollChromeEnabled && ui.scrollChromeScope != "bottom",
          account = accountViewModel,
          noImages = ui.noImages,
          homeLayout = ui.homeLayout,
          onLogin = { nav.navigate("login") },
          isCurrentPage = isCurrentPage,
          selectedStoryIdentity = selectedStoryIdentity,
          onOpen = { s -> openStoryInDetailPane(s, entry.id, hostNav !== rootNav) },
          onOpenSection = { label ->
            nav.openDestination(
              DestinationTarget(DestinationType.SECTION, label.id, label.name, label.imageUrl)
            )
          },
          history = true,
          onBack = { nav.popBackStack() },
        )
      }
    }
    composable(
      "search?scopeType={scopeType}&scopeId={scopeId}&scopeName={scopeName}&query={query}",
      arguments =
        listOf(
          navArgument("scopeType") {
            type = NavType.StringType
            nullable = true
            defaultValue = null
          },
          navArgument("scopeId") {
            type = NavType.StringType
            nullable = true
            defaultValue = null
          },
          navArgument("scopeName") {
            type = NavType.StringType
            nullable = true
            defaultValue = null
          },
          navArgument("query") {
            type = NavType.StringType
            nullable = true
            defaultValue = null
          },
        ),
    ) { entry ->
      val isCurrentPage =
        nav.currentBackStackEntryAsState().value?.id == entry.id &&
          (!hostIsRoot || LocalPaneContentActive.current)
      val searchViewModel: SearchViewModel =
        hiltViewModel(viewModelStoreOwner = entry)
      LaunchedEffect(account.revision) { searchViewModel.bindSession(account.revision) }
      SharedMotionPage(
        this@composable,
        entry.id,
        entry.id,
        route = entry.destination.route,
        currentRoute = nav.currentBackStackEntryAsState().value?.destination?.route,
        previousRoute = nav.previousBackStackEntry?.destination?.route,
        isCurrentPage = isCurrentPage,
        motionEnabled = motionEnabled,
        isRtl = isRtl,
      ) {
        SearchScreen(
          ui,
          searchViewModel,
          onBack = { nav.popBackStack() },
          onOpen = { s -> openStoryInDetailPane(s, entry.id, hostNav !== rootNav) },
          onOpenHistoryScope = { record -> nav.navigate(searchRoute(record.scope, record.query)) },
          isCurrentPage = isCurrentPage,
          selectedStoryIdentity = selectedStoryIdentity,
        )
      }
    }
    composable(
      DESTINATION_ROUTE,
      arguments =
        listOf(
          navArgument("type") { type = NavType.StringType },
          navArgument("id") { type = NavType.StringType },
          navArgument("name") { type = NavType.StringType },
          navArgument("icon") { type = NavType.StringType },
          navArgument("sourceStory") {
            type = NavType.StringType
            nullable = true
            defaultValue = null
          },
          navArgument("fromArticle") {
            type = NavType.BoolType
            defaultValue = false
          },
        ),
    ) { entry ->
      val isCurrentPage =
        nav.currentBackStackEntryAsState().value?.id == entry.id &&
          (!hostIsRoot || LocalPaneContentActive.current)
      val type =
        runCatching { DestinationType.valueOf(entry.arguments?.getString("type").orEmpty()) }
          .getOrDefault(DestinationType.SECTION)
      val target =
        DestinationTarget(
          type,
          entry.arguments?.getString("id").orEmpty(),
          entry.arguments?.getString("name").orEmpty(),
          entry.arguments?.getString("icon")?.takeIf { it.isNotBlank() && it != "-" },
        )
      val destinationVm: DestinationViewModel =
        hiltViewModel(viewModelStoreOwner = entry)
      SharedMotionPage(
        this@composable,
        entry.id,
        entry.id,
        slidePage = hostIsRoot || entry.arguments?.getBoolean("fromArticle") != true ||
          !LocalArticleSplitHost.current,
        route = entry.destination.route,
        currentRoute = nav.currentBackStackEntryAsState().value?.destination?.route,
        previousRoute = nav.previousBackStackEntry?.destination?.route,
        isCurrentPage = isCurrentPage,
        motionEnabled = motionEnabled,
        isRtl = isRtl,
      ) {
        DestinationScreen(
          target = target,
          viewModel = destinationVm,
          ui = ui,
          onBack = { nav.popBackStack() },
          onOpenStory = { story -> openStoryInDetailPane(story, entry.id, hostNav !== rootNav) },
          onOpenSection = { label ->
            nav.openDestination(
              DestinationTarget(DestinationType.SECTION, label.id, label.name, label.imageUrl)
            )
          },
          onSearch = {
            nav.navigate(
              searchRoute(
                SearchScope(
                  if (type == DestinationType.SECTION) SearchScopeType.SECTION
                  else SearchScopeType.HASHTAG,
                  target.id,
                  target.name,
                )
              )
            )
          },
          onContentBlockingAction = vm::onContentBlockingAction,
          isCurrentPage = isCurrentPage,
          selectedStoryIdentity = selectedStoryIdentity,
        )
      }
    }
    composable(
      "detail/{source}/{id}?origin={origin}",
      arguments =
        listOf(
          navArgument("source") { type = NavType.StringType },
          navArgument("id") { type = NavType.StringType },
          navArgument("origin") {
            type = NavType.StringType
            defaultValue = ""
          },
        ),
    ) { entry ->
      val isCurrentPage =
        nav.currentBackStackEntryAsState().value?.id == entry.id &&
          (!hostIsRoot || LocalPaneContentActive.current)
      val source =
        runCatching { Source.valueOf(entry.arguments?.getString("source") ?: "DEMO") }
          .getOrDefault(Source.DEMO)
      val id = entry.arguments?.getString("id") ?: ""
      val key = "$source:$id"
      val translationViewModel: SteamTranslationViewModel =
        hiltViewModel(viewModelStoreOwner = entry)
      val articleGameViewModel: cn.heyread.app.viewmodel.ArticleGameViewModel =
        hiltViewModel(viewModelStoreOwner = entry)
      val openedStory = ui.knownStories[key]
      val found =
        if (openedStory?.source == source && openedStory.id == id) {
          openedStory
        } else {
          val candidates =
            remember(
              ui.discoverFeed.items,
              ui.gamesFeed.items,
              ui.history,
              account.cloudFavorites,
              account.cloudHistory,
            ) {
              ui.discoverFeed.items +
                ui.gamesFeed.items +
                ui.history +
                account.cloudFavorites +
                account.cloudHistory +
                cn.heyread.app.data.remote.StoryRepository.demos
            }
          remember(source, id, openedStory, candidates) {
            StoryDetailResolver.currentStory(
              source = source,
              id = id,
              openedStory = openedStory,
              candidates = candidates,
            ) ?: if (source == Source.HEYBOX && entry.arguments?.getString("origin") == "external") {
              externalStory(id)
            } else null
          }
        }
      val cachedDetail = ui.details[key]
      val story =
        remember(found, cachedDetail) {
          found?.let { StoryDetailResolver.mergeCachedDetail(it, cachedDetail) }
        }
      val fullArticleStory = account.fullArticles[key]?.story
      val detailPresentationStory =
        remember(story, fullArticleStory) {
          story?.let { StoryDetailResolver.mergeCachedDetail(it, fullArticleStory) }
        }
      val detailStory = story
      val originEntryId = entry.arguments?.getString("origin").orEmpty()
      var publicAttemptedForEntry by rememberSaveable(entry.id, key) { mutableStateOf(false) }
      val detailCoverIdentity =
        story?.let {
          storyCoverSharedIdentity(
            it.source.name,
            it.id,
            it.image,
            originEntryId,
            enabled = !ui.noImages,
          )
        }
      val rightPaneArticle = nav === detailNav && LocalArticleSplitHost.current
      val onDetailBack: () -> Unit =
        remember(nav, sharedCoverCoordinator, detailCoverIdentity, originEntryId, entry.id, rightPaneArticle) {
          {
            val leavingDetailHost = nav === detailNav &&
              nav.previousBackStackEntry?.destination?.route == "detail-empty"
            val destination = if (leavingDetailHost) rootNav.currentBackStackEntry
              else nav.previousBackStackEntry
            if (rightPaneArticle || isWaterfallFeedRoute(destination?.destination?.route)) {
              sharedCoverCoordinator?.cancel()
            } else {
              sharedCoverCoordinator?.beginReturn(detailCoverIdentity, originEntryId, entry.id)
            }
            nav.popBackStack()
            Unit
          }
        }
      BackHandler(enabled = isCurrentPage, onBack = onDetailBack)
      val fullArticleBlocks = account.fullArticles[key]?.blocks
      val articleFeedVideo = story?.feedVideo
      val cachedDetailBlocks = story?.detailBlocks
      val gameBlocks =
        remember(key, fullArticleBlocks, articleFeedVideo, cachedDetailBlocks) {
          fullArticleBlocks
            ?.takeIf { it.isNotEmpty() }
            ?.let { SharedArticleContentParser.withFeedVideo(it, articleFeedVideo) }
            ?: cachedDetailBlocks.orEmpty()
        }
      val gameIds = remember(key, gameBlocks) { articleGameIds(gameBlocks) }
      LaunchedEffect(key, gameBlocks) { articleGameViewModel.bindArticle(key, gameIds) }
      val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
      androidx.compose.runtime.DisposableEffect(
        articleGameViewModel,
        lifecycleOwner,
        isCurrentPage,
      ) {
        fun syncActive() {
          articleGameViewModel.setActive(
            isCurrentPage &&
              lifecycleOwner.lifecycle.currentState.isAtLeast(
                androidx.lifecycle.Lifecycle.State.RESUMED
              )
          )
        }
        val observer = androidx.lifecycle.LifecycleEventObserver { _, _ -> syncActive() }
        lifecycleOwner.lifecycle.addObserver(observer)
        syncActive()
        onDispose {
          lifecycleOwner.lifecycle.removeObserver(observer)
          articleGameViewModel.setActive(false)
        }
      }
      LaunchedEffect(
        key,
        found,
        account.session?.userId,
        account.revision,
        account.loadingSession,
        account.fullArticles[key],
        key in account.articleLoading,
        account.articleErrors[key],
        ui.detailRequests[key],
      ) {
        if (detailStory != null && detailStory.source == Source.HEYBOX && !account.loadingSession) {
          if (
            account.session != null &&
              account.fullArticles[key] == null &&
              key !in account.articleErrors
          ) {
            accountViewModel.loadFullArticle(detailStory)
          } else if (
            account.session == null ||
              account.articleErrors.containsKey(key) ||
              account.fullArticles[key]?.blocks.isNullOrEmpty()
          ) {
            val publicRequest = ui.detailRequests[key]
            val hasPublicBody = ui.details[key]?.detailBlocks?.isNotEmpty() == true
            val requestAlreadyLoading =
              publicRequest?.phase == cn.heyread.app.viewmodel.DetailRequestPhase.LOADING
            if (requestAlreadyLoading && !publicAttemptedForEntry) {
              publicAttemptedForEntry = true
            } else if (
              !hasPublicBody &&
                publicRequest?.phase != cn.heyread.app.viewmodel.DetailRequestPhase.READY &&
                (!publicAttemptedForEntry ||
                  publicRequest == null ||
                  publicRequest.phase == cn.heyread.app.viewmodel.DetailRequestPhase.IDLE)
            ) {
              publicAttemptedForEntry = true
              val retryFailedRequest =
                publicRequest?.phase == cn.heyread.app.viewmodel.DetailRequestPhase.FAILED ||
                  publicRequest?.phase == cn.heyread.app.viewmodel.DetailRequestPhase.LIMITED
              vm.detail(detailStory, force = retryFailedRequest)
            }
          }
        }
      }
      if (story != null)
        SharedMotionPage(
          this@composable,
          entry.id,
          entry.arguments?.getString("origin"),
          isDetail = true,
          slidePage = !LocalArticleSplitHost.current,
          fixedActions = story.source == cn.heyread.app.data.model.Source.HEYBOX && !ui.floatingArticleActions,
          route = entry.destination.route,
          currentRoute = nav.currentBackStackEntryAsState().value?.destination?.route,
          previousRoute = nav.previousBackStackEntry?.destination?.route,
          isCurrentPage = isCurrentPage,
          motionEnabled = motionEnabled,
          isRtl = isRtl,
        ) {
          val presentationStory = detailPresentationStory ?: story
          DetailScreen(
            presentationStory,
            ui,
            vm,
            account,
            accountViewModel,
            socialViewModel,
            commentActionsViewModel,
            authorFollowViewModel,
            translationViewModel,
            articleGameViewModel,
            onBack = onDetailBack,
            onLogin = { nav.navigate("login") },
            onShare = {
              val share =
                Intent(Intent.ACTION_SEND)
                  .setType("text/plain")
                  .putExtra(Intent.EXTRA_TEXT, presentationStory.shareText())
              context.startActivity(Intent.createChooser(share, "分享文章"))
            },
            onOpenUrl = { url ->
              if (Uri.parse(url).scheme.equals("heybox", ignoreCase = true)) {
                links.accept(url, internal = true)
              } else {
                context.openExternalLink(url)
              }
            },
            onOpenProfile = { profile ->
              sharedCoverCoordinator?.cancel()
              openUser(nav, profile, fromArticle = true, sourceStoryIdentity = key)
            },
            onOpenSection = { label ->
              nav.openDestination(
                DestinationTarget(DestinationType.SECTION, label.id, label.name, label.imageUrl)
              )
            },
            onOpenHashtag = { label ->
              nav.openDestination(DestinationTarget(DestinationType.HASHTAG, label.id, label.name))
            },
            isCurrentPage = isCurrentPage,
            publicAttemptedForEntry = publicAttemptedForEntry,
            wideImagePage = LocalWideArticlePage.current &&
              !LocalPhotoCards.current &&
              ui.homeLayout == cn.heyread.app.data.model.HomeLayout.C,
            swipeAuthorContent = { profile, onBackToComments, authorActive, authorInputEnabled ->
              val target = DestinationTarget(
                DestinationType.USER, profile.userId.orEmpty(), profile.name, profile.avatarUrl,
              )
              val authorVm: DestinationViewModel =
                hiltViewModel(viewModelStoreOwner = entry, key = "article-author:${target.id}")
              androidx.compose.runtime.CompositionLocalProvider(
                LocalSharedCoverIsDetail provides false,
                LocalSharedCoverOriginId provides entry.id,
              ) {
                DestinationScreen(
                  target = target,
                  viewModel = authorVm,
                  ui = ui,
                  onBack = onBackToComments,
                  onOpenStory = { opened -> openStoryInDetailPane(opened, entry.id, hostNav !== rootNav) },
                  onOpenSection = { label ->
                    nav.openDestination(
                      DestinationTarget(DestinationType.SECTION, label.id, label.name, label.imageUrl)
                    )
                  },
                  onContentBlockingAction = vm::onContentBlockingAction,
                  isCurrentPage = authorActive,
                  inputEnabled = authorInputEnabled,
                  animateFeedEntrance = false,
                )
              }
            },
          )
        }
      else Box(Modifier.fillMaxSize().padding(top = LocalPaneEdges.current.top, bottom = LocalPaneEdges.current.bottom)) {
        ErrorPage("文章暂不可用", onDetailBack, isCurrentPage)
      }
    }
  }
  HeyReadTheme(
    ui.theme,
    ui.accent,
    motionEnabled,
    vm::setThemeNotice,
    miuix = ui.miuix,
    miuixMonet = ui.miuixMonet,
    miuixHaptics = ui.miuixHaptics,
    miuixGlass = ui.miuixGlass,
    onMonetChange = vm::setMiuixMonet,
    onHapticsChange = vm::setMiuixHaptics,
    onGlassChange = vm::setMiuixGlass,
    onStyleChange = vm::setMiuix,
    globalFontFamily = ui.readingPreferences.font.toComposeFontFamily(ui.customFontTypeface),
  ) {
    shareError?.let { message ->
      val request = pendingLink ?: return@let
      val share = parseHeyboxLink(request.url) as? HeyboxLink.Share ?: return@let
      AlertDialog(
        onDismissRequest = { links.consume(request) },
        title = { Text("未能打开分享的帖子") },
        text = { Text(message) },
        confirmButton = {
          TextButton(onClick = { shareError = null; shareRetry++ }) { Text("重试") }
        },
        dismissButton = {
          TextButton(onClick = {
            links.consume(request)
            context.openExternalLink("https://www.xiaoheihe.cn/bbs/post_share?link_id=${share.token}")
          }) { Text("打开分享页") }
        },
      )
    }
    shareCaptcha?.let { prompt ->
      CaptchaChallengeDialog(
        appId = prompt.appId,
        attemptId = prompt.attemptId,
        onCallback = { id, result ->
          if (id == prompt.attemptId) prompt.result.complete(result)
        },
        onDismiss = { prompt.result.complete(CaptchaCallbackResult.Cancelled) },
      )
    }
    ContentBlockingFeedbackHost(
      ui = ui,
      hostState = contentBlockingSnackbar,
      onAction = vm::onContentBlockingAction,
      onDismiss = vm::dismissContentBlockingFeedback,
    )
    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = {
        val hasBottomBar = activeBackStackEntry?.destination?.route in listOf("discover", "games", "dynamic", "mine")
        SnackbarHost(
          contentBlockingSnackbar,
          modifier = Modifier.padding(bottom = if (hasBottomBar && !scrollChrome.hideBottom) 72.dp else 0.dp),
        )
      },
    ) { padding ->
      // Only gesture navigation can be drawn through. Keep buttons, IME and side cutouts clear.
      val direction = LocalLayoutDirection.current
      val safeTop = padding.calculateTopPadding()
      val safeBottom = padding.calculateBottomPadding()
      val fixedBottom = if (keyboardVisible || WindowInsets.tappableElement.getBottom(LocalDensity.current) > 0)
        safeBottom else 0.dp
      val horizontalAndFixedInsets = PaddingValues(
        start = padding.calculateStartPadding(direction),
        end = padding.calculateEndPadding(direction),
        bottom = fixedBottom,
      )
      CompositionLocalProvider(
        LocalSharedCoverCoordinator provides sharedCoverCoordinator,
        LocalPageTransitionRecords provides (pageTransitionRecords ?: emptyMap()),
        LocalPaneResizeEpoch provides paneResizeEpoch,
        LocalOpenSharedLink provides { url -> links.accept(url, internal = true) },
        LocalRootRefresh provides refresh,
        LocalScrollChrome provides scrollChrome,
        LocalScrollChromeInputSuspended provides keyboardVisible,
        LocalCustomReadingTypeface provides ui.customFontTypeface,
        LocalGlobalReadingFont provides ui.readingPreferences.font,
        LocalContentBlockingContext provides
          ContentBlockingContext(
            config = ui.contentBlocking,
            ready = ui.contentBlockingLoaded,
            loading = !ui.contentBlockingLoaded && ui.contentBlockingLoading,
            error = if (ui.contentBlockingLoaded) null else ui.contentBlockingError,
            sessionKey = "${account.session?.userId.orEmpty()}:${account.revision}",
          ),
        LocalContentBlockingCardActions provides
          ContentBlockingCardActions(
            ui = ui,
            sessionKey = "${account.session?.userId.orEmpty()}:${account.revision}",
            onAction = vm::onContentBlockingAction,
          ),
      ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
          val tablet = isLandscapeTablet(maxWidth.value, maxHeight.value)
          val navigation = rootNavigation(tablet, ui.tabletRail, rootRoute)
          val rail = navigation == RootNavigation.RAIL
          val systemEdges = PaneEdges(safeTop, safeBottom - fixedBottom)
          val waterfall = tablet && ui.tabletLayout == cn.heyread.app.data.model.TabletLayout.WATERFALL
          val splitEnabled = tablet &&
            ArticleOpenMode.resolve(ui.articleOpenMode, ui.tabletLayout) == ArticleOpenMode.RIGHT
          val settingsSplitEnabled = tablet && rootRoute == "mine"
          fun usesSidePane(entry: androidx.navigation.NavBackStackEntry?): Boolean =
            when (val route = entry?.destination?.route) {
              "settings/{category}" -> settingsSplitEnabled
              DESTINATION_ROUTE -> splitEnabled && entry.arguments?.getBoolean("fromArticle") == true
              else -> splitEnabled && isArticleDetailRoute(route)
            }
          val useSplitPane = if (detailPaneOpen) usesSidePane(activeDetailBackStackEntry)
            else splitEnabled || settingsSplitEnabled
          SideEffect {
            rightPaneArticles = splitEnabled
            val dualPane = useSplitPane && detailPaneOpen
            if (currentSplit != dualPane) {
              currentSplit = dualPane
              paneResizeEpoch++
            }
          }
          val photoCards = waterfall && ui.waterfallCardStyle == cn.heyread.app.data.model.WaterfallCardStyle.PHOTO
          var previousLayout by rememberSaveable { mutableStateOf(ui.tabletLayout.name + photoCards) }
          val layoutKey = ui.tabletLayout.name + photoCards
          SideEffect {
            if (previousLayout != layoutKey) {
              previousLayout = layoutKey
              paneResizeEpoch++
            }
          }
          CompositionLocalProvider(
            LocalTabletWindow provides tablet,
            LocalWaterfall provides waterfall,
            LocalPhotoCards provides photoCards,
          ) {
            AdaptiveSplitPane(
              splitArticle = useSplitPane,
              onFullWidthPlaced = { sharedCoverCoordinator?.onFullWidthPlaced() },
              modifier = Modifier.fillMaxSize().padding(horizontalAndFixedInsets).consumeWindowInsets(padding),
              rootRailWidth = if (rail) 80.dp else 0.dp,
              keepRootStationary = tablet,
              savedLeftFraction = leftPaneFraction,
              dividerResetCount = dividerResetCount,
              paneOpen = detailPaneOpen,
              scrollChrome = scrollChrome,
              bottomBarVisible = navigation == RootNavigation.BOTTOM,
              motionEnabled = motionEnabled,
              systemEdges = systemEdges,
              floatingBottomBar = ui.floatingBottomBar,
              onFractionChanged = { leftPaneFraction = it },
              onResizeStarted = {
                if (!resizingPanes) paneResizeEpoch++
                resizingPanes = true
                sharedCoverCoordinator?.cancel()
              },
              onResizeFinished = { resizingPanes = false },
              onWindowWidthChanged = {
                sharedCoverCoordinator?.cancel()
                if (!resizingPanes) paneResizeEpoch++
                resizingPanes = false
              },
              mainContent = { paneModifier, paneVisible ->
                CompositionLocalProvider(
                  LocalPaneContentActive provides paneVisible,
                  cn.heyread.app.ui.screens.LocalFeedDividerDragging provides resizingPanes,
                ) {
                  Box(
                    paneModifier.then(if (paneVisible) Modifier else Modifier.clearAndSetSemantics {})
                  ) {
                    NavHost(
                      nav,
                      "discover",
                      Modifier.fillMaxSize().padding(start = if (rail) 80.dp else 0.dp),
                      enterTransition = { pageEnter(motionEnabled, isRtl, pageTransitionRecords) },
                      exitTransition = { pageExit(motionEnabled, isRtl, pageTransitionRecords) },
                      popEnterTransition = {
                        pagePopEnter(motionEnabled, isRtl, pageTransitionRecords)
                      },
                      popExitTransition = {
                        pagePopExit(motionEnabled, isRtl, pageTransitionRecords)
                      },
                      sizeTransform = { null },
                    ) {
                      composable("discover") { entry ->
                        val isCurrentPage =
                          nav.currentBackStackEntryAsState().value?.id == entry.id &&
                            LocalPaneContentActive.current
                        SharedMotionPage(
                          this@composable,
                          entry.id,
                          entry.id,
                          route = entry.destination.route,
                          currentRoute = nav.currentBackStackEntryAsState().value?.destination?.route,
                          previousRoute = nav.previousBackStackEntry?.destination?.route,
                          isCurrentPage = isCurrentPage,
                          motionEnabled = motionEnabled,
                          isRtl = isRtl,
                        ) {
                          FeedScreen(
                            "发现",
                            ui,
                            vm,
                            onOpen = { story -> openStoryInDetailPane(story, entry.id, false) },
                            onSearch = { nav.navigate("search") },
                            onOpenSection = { label ->
                              nav.openDestination(
                                DestinationTarget(
                                  DestinationType.SECTION,
                                  label.id,
                                  label.name,
                                  label.imageUrl,
                                )
                              )
                            },
                            isCurrentPage = isCurrentPage,
                            paneResizeEpoch = paneResizeEpoch,
                            selectedStoryIdentity = selectedStoryIdentity,
                          )
                        }
                      }
                      composable("games") { entry ->
                        val isCurrentPage =
                          nav.currentBackStackEntryAsState().value?.id == entry.id &&
                            LocalPaneContentActive.current
                        val steamGameSearchViewModel: SteamGameSearchViewModel =
                          hiltViewModel(viewModelStoreOwner = entry)
                        val steamGameSearch by
                          steamGameSearchViewModel.state.collectAsStateWithLifecycle()
                        LaunchedEffect(isCurrentPage) {
                          if (!isCurrentPage) steamGameSearchViewModel.pause()
                        }
                        DisposableEffect(steamGameSearchViewModel) {
                          onDispose { steamGameSearchViewModel.pause() }
                        }
                        SharedMotionPage(
                          this@composable,
                          entry.id,
                          entry.id,
                          route = entry.destination.route,
                          currentRoute = nav.currentBackStackEntryAsState().value?.destination?.route,
                          previousRoute = nav.previousBackStackEntry?.destination?.route,
                          isCurrentPage = isCurrentPage,
                          motionEnabled = motionEnabled,
                          isRtl = isRtl,
                        ) {
                          FeedScreen(
                            "游戏",
                            ui,
                            vm,
                            onOpen = { story -> openStoryInDetailPane(story, entry.id, false) },
                            onSearch = {},
                            games = true,
                            isCurrentPage = isCurrentPage,
                            paneResizeEpoch = paneResizeEpoch,
                            selectedStoryIdentity = selectedStoryIdentity,
                            steamGameSearchState = steamGameSearch,
                            onSteamGameQueryChange = steamGameSearchViewModel::updateQuery,
                            onSteamGameSearchSubmit = steamGameSearchViewModel::submit,
                            onSteamGameSearchClear = steamGameSearchViewModel::clear,
                            onSteamGameSelect = { game -> vm.selectGame(game.appId, game.name) },
                          )
                        }
                      }
                      composable("dynamic") { entry ->
                        val isCurrentPage =
                          nav.currentBackStackEntryAsState().value?.id == entry.id &&
                            LocalPaneContentActive.current
                        SharedMotionPage(
                          this@composable,
                          entry.id,
                          entry.id,
                          route = entry.destination.route,
                          currentRoute = nav.currentBackStackEntryAsState().value?.destination?.route,
                          previousRoute = nav.previousBackStackEntry?.destination?.route,
                          isCurrentPage = isCurrentPage,
                          motionEnabled = motionEnabled,
                          isRtl = isRtl,
                        ) {
                          DynamicFeedScreen(
                            state =
                              dynamicFeed.forAccountPresentation(
                                account.session?.userId,
                                account.revision,
                                account.loadingSession,
                              ),
                            ui = ui,
                            viewModel = dynamicFeedViewModel,
                            isCurrentPage = isCurrentPage,
                            onLogin = { nav.navigate("login") },
                            onOpenStory = { story -> openStoryInDetailPane(story, entry.id, false) },
                            selectedStoryIdentity = selectedStoryIdentity,
                          )
                        }
                      }
                      composable("saved") { entry ->
                        val isCurrentPage =
                          nav.currentBackStackEntryAsState().value?.id == entry.id &&
                            LocalPaneContentActive.current
                        SharedMotionPage(
                          this@composable,
                          entry.id,
                          entry.id,
                          route = entry.destination.route,
                          currentRoute = nav.currentBackStackEntryAsState().value?.destination?.route,
                          previousRoute = nav.previousBackStackEntry?.destination?.route,
                          isCurrentPage = isCurrentPage,
                          motionEnabled = motionEnabled,
                          isRtl = isRtl,
                        ) {
                          AccountLibraryScreen(
                            state = account,
                            scrollChromeEnabled = ui.scrollChromeEnabled && ui.scrollChromeScope != "bottom",
                            account = accountViewModel,
                            noImages = ui.noImages,
                            homeLayout = ui.homeLayout,
                            isCurrentPage = isCurrentPage,
                            selectedStoryIdentity = selectedStoryIdentity,
                            isRoot = false,
                            onLogin = { nav.navigate("login") },
                            onBack = { nav.popBackStack() },
                            onOpen = { s -> openStoryInDetailPane(s, entry.id, false) },
                            onOpenSection = { label ->
                              nav.openDestination(
                                DestinationTarget(
                                  DestinationType.SECTION,
                                  label.id,
                                  label.name,
                                  label.imageUrl,
                                )
                              )
                            },
                          )
                        }
                      }
                      composable("mine") { entry ->
                        val isCurrentPage =
                          nav.currentBackStackEntryAsState().value?.id == entry.id &&
                            LocalPaneContentActive.current
                        SharedMotionPage(
                          this@composable,
                          entry.id,
                          entry.id,
                          route = entry.destination.route,
                          currentRoute = nav.currentBackStackEntryAsState().value?.destination?.route,
                          previousRoute = nav.previousBackStackEntry?.destination?.route,
                          isCurrentPage = isCurrentPage,
                          motionEnabled = motionEnabled,
                          isRtl = isRtl,
                        ) {
                          MineScreen(
                            ui,
                            vm,
                            account,
                            accountViewModel,
                            onLogin = { nav.navigate("login") },
                            onOpenFavorites = ::openAccountFavorites,
                            onOpenOwnProfile = ::openAccountOwnProfile,
                            onMessages = { nav.navigate("messages") { launchSingleTop = true } },
                            onAccountHistory = { nav.navigate("account-history") },
                            onOpenSettingsCategory = ::openSettingsCategory,
                            onResetDivider = ::resetDivider,
                            selectedSettingsCategory =
                              if (
                                activeDetailBackStackEntry?.destination?.route ==
                                  "settings/{category}"
                              )
                                SettingsCategory.entries.firstOrNull {
                                  it.name ==
                                    activeDetailBackStackEntry?.arguments?.getString("category")
                                }
                              else null,
                            isCurrentPage = isCurrentPage,
                          ) { s ->
                            openStoryInDetailPane(s, entry.id, false)
                          }
                        }
                      }
                      registerContentRoutes(nav)
                    }
                    if (rail) {
                      HeyReadNavigationRail(rootRoute.orEmpty(), refresh::request, ::navigateRootTab)
                    }
                  }
                }
              },
              detailContent = { paneModifier, paneVisible, _ ->
                CompositionLocalProvider(
                  LocalPaneContentActive provides paneVisible,
                  LocalArticleSplitHost provides splitEnabled,
                  LocalWideArticlePage provides (tablet && !splitEnabled),
                ) {
                  Box(
                    paneModifier.then(if (paneVisible) Modifier else Modifier.clearAndSetSemantics {})
                  ) {
                    NavHost(
                      detailNav,
                      "detail-empty",
                      // The moving pane owns its system bar area from the first animation frame.
                      Modifier.fillMaxSize(),
                      enterTransition = {
                        if (usesSidePane(targetState) && initialState.destination.route == "detail-empty")
                          EnterTransition.None
                        else pageEnter(motionEnabled, isRtl, pageTransitionRecords)
                      },
                      exitTransition = { pageExit(motionEnabled, isRtl, pageTransitionRecords) },
                      popEnterTransition = {
                        pagePopEnter(motionEnabled, isRtl, pageTransitionRecords)
                      },
                      popExitTransition = {
                        // Retain the outgoing article until the pane is outside the viewport.
                        // A normal child fade exposes an empty surface during the slide.
                        if (motionEnabled && usesSidePane(initialState) && targetState.destination.route == "detail-empty")
                          fadeOut(animationSpec = tween(durationMillis = 1, delayMillis = SPLIT_MOTION_MS))
                        else pagePopExit(motionEnabled, isRtl, pageTransitionRecords)
                      },
                      sizeTransform = { null },
                    ) {
                      composable("detail-empty") {}
                      composable(
                        "settings/{category}",
                        arguments = listOf(navArgument("category") { type = NavType.StringType }),
                      ) { entry ->
                        val category =
                          SettingsCategory.entries.firstOrNull {
                            it.name == entry.arguments?.getString("category")
                          }
                        val currentEntry by detailNav.currentBackStackEntryAsState()
                        val isCurrentPage =
                          currentEntry?.id == entry.id && LocalPaneContentActive.current
                        val isEntryActive by rememberUpdatedState(isCurrentPage)
                        val latestDetailEntryId by
                          rememberUpdatedState(detailNav.currentBackStackEntry?.id)
                        val openDocument =
                          rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
                            uri ->
                            if (pendingFontPickerEntryId == entry.id) {
                              pendingFontPickerEntryId = null
                              if (uri != null && isEntryActive && latestDetailEntryId == entry.id) {
                                fontImportOwnerEntryId = entry.id
                                fontImportObservedBusy = false
                                vm.importReadingFont(uri)
                              }
                            }
                          }
                        val onBack = {
                          if (pendingFontPickerEntryId == entry.id) {
                            pendingFontPickerEntryId = null
                          }
                          detailNav.popBackStack()
                          Unit
                        }
                        BackHandler(enabled = isCurrentPage, onBack = onBack)
                        if (category == null) {
                          Box(Modifier.fillMaxSize().padding(top = systemEdges.top, bottom = systemEdges.bottom)) { ErrorPage("设置分类不存在", onBack, isCurrentPage) }
                        } else {
                          SharedMotionPage(
                            this@composable,
                            entry.id,
                            entry.id,
                            slidePage = !settingsSplitEnabled,
                            route = entry.destination.route,
                            currentRoute = currentEntry?.destination?.route,
                            previousRoute = detailNav.previousBackStackEntry?.destination?.route,
                            isCurrentPage = isCurrentPage,
                            motionEnabled = motionEnabled,
                            isRtl = isRtl,
                          ) {
                            Column(
                              Modifier.fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                                .pageInputGate(isCurrentPage)
                                .testTag("settings-detail-${categoryTag(category)}")
                            ) {
                              if (category != SettingsCategory.LocalHistory) {
                                PageTopBar(category.title, isRoot = false, onBack = onBack)
                              }
                              Box(Modifier.weight(1f).fillMaxWidth()) {
                                val gatewayDraft = settingsGatewayDrafts[category.name] ?: ui.gateway
                                val advanced = settingsAdvancedValues[category.name] ?: false
                                val scrollState =
                                  remember(category.name) {
                                    settingsScrollStates.getOrPut(category.name) {
                                      ScrollState(settingsScrollPositions[category.name] ?: 0)
                                    }
                                  }
                                LaunchedEffect(category.name, scrollState) {
                                  snapshotFlow { scrollState.value }
                                    .collect { position ->
                                      if (settingsScrollPositions[category.name] != position) {
                                        settingsScrollPositions =
                                          settingsScrollPositions + (category.name to position)
                                      }
                                    }
                                }
                                SettingsCategoryScreen(
                                  category = category,
                                  ui = ui,
                                  gatewayValue = gatewayDraft,
                                  advanced = advanced,
                                  onGatewayChange = {
                                    settingsGatewayDrafts =
                                      settingsGatewayDrafts + (category.name to it)
                                  },
                                  onAdvancedChange = {
                                    settingsAdvancedValues =
                                      settingsAdvancedValues + (category.name to it)
                                  },
                                  onThemeChange = { vm.settings(theme = it) },
                                  onHomeLayoutChange = vm::setHomeLayout,
                                  onTabletLayoutChange = vm::setTabletLayout,
                                  onWaterfallCardStyleChange = vm::setWaterfallCardStyle,
                                  onArticleOpenModeChange = vm::setArticleOpenMode,
                                  onScrollChromeEnabledChange = vm::setScrollChromeEnabled,
                                  onTabletRailChange = vm::setTabletRail,
                                  onFloatingBottomBarChange = vm::setFloatingBottomBar,
                                  onFloatingArticleActionsChange = vm::setFloatingArticleActions,
                                  onScrollChromeScopeChange = vm::setScrollChromeScope,
                                  showTopBar = category == SettingsCategory.LocalHistory,
                                  onAccentChange = vm::setAccent,
                                  onMotionChange = vm::setMotionEnabled,
                                  onNoImagesChange = { vm.settings(noImages = it) },
                                  onGatewaySave = { vm.testGateway(gatewayDraft) },
                                  onClearCache = vm::clearCache,
                                  onOpenStory = { story ->
                                    openStoryInDetailPane(story, entry.id, true)
                                  },
                                  onClearHistory = vm::clearHistory,
                                  onRetryHistory = vm::retryHistory,
                                  onBack = onBack,
                                  onReadingPreferencesChange = vm::setReadingPreferences,
                                  onImportFont = {
                                    if (
                                      !ui.fontBusy &&
                                        pendingFontPickerEntryId == null &&
                                        isEntryActive
                                    ) {
                                      pendingFontPickerEntryId = entry.id
                                      openDocument.launch(arrayOf("*/*"))
                                    }
                                  },
                                  onRemoveFont = vm::removeReadingFont,
                                  onContentBlockingAction = vm::onContentBlockingAction,
                                  fontPickerPending = pendingFontPickerEntryId == entry.id,
                                  isCurrentPage = isCurrentPage,
                                  scrollState = scrollState,
                                  onResetSettings = vm::resetSettings,
                                  onResetDivider = ::resetDivider,
                                )
                              }
                            }
                          }
                        }
                      }
                      registerContentRoutes(detailNav)
                    }
                  }
                }
              },
              bottomBar = { _ ->
                HeyReadBottomBar(rootRoute.orEmpty(), motionEnabled, ui.floatingBottomBar, refresh::request, ::navigateRootTab)
              },
            )
          }
          sharedCoverCoordinator?.let { SharedCoverOverlayHost(it) }
          if (resolvingLink) {
            LinearProgressIndicator(Modifier.align(Alignment.TopCenter).statusBarsPadding().fillMaxWidth())
          }
        }
      }
    }
  }
}

internal class RootRefresh {
  var handler: Pair<String, () -> Unit>? = null
  fun request(route: String) {
    handler?.takeIf { it.first == route }?.second?.invoke()
  }
}

internal val LocalOpenSharedLink = staticCompositionLocalOf<(String) -> Unit> { {} }
private val LocalRootRefresh = staticCompositionLocalOf<RootRefresh?> { null }

@Composable
internal fun BindRootRefresh(route: String, active: Boolean, action: () -> Unit) {
  val refresh = LocalRootRefresh.current ?: return
  val current by rememberUpdatedState(action)
  DisposableEffect(refresh, route, active) {
    val binding = route to { current() }
    if (active) refresh.handler = binding
    onDispose { if (refresh.handler === binding) refresh.handler = null }
  }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Modifier.rootTabAction(
  name: String, active: Boolean, refresh: (String) -> Unit, navigate: (String) -> Unit,
): Modifier {
  val source = remember { MutableInteractionSource() }
  return if (active && name != "mine") {
    semantics { selected = true }.combinedClickable(
      interactionSource = source, indication = null, role = Role.Tab,
      onClick = {}, onDoubleClick = { refresh(name) },
    )
  } else {
    selectable(
      selected = active, role = Role.Tab, interactionSource = source, indication = null,
      onClick = { if (!active) navigate(name) },
    )
  }
}

private val rootTabs =
    listOf(
      Triple("discover", "发现", Icons.Filled.Home),
      Triple("games", "游戏", Icons.Filled.Star),
      Triple("dynamic", "动态", Icons.AutoMirrored.Filled.List),
      Triple("mine", "我的", Icons.Filled.Person),
    )

@Composable
private fun selectedTabText() =
  if (LocalMiuix.current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface

@Composable
private fun tabLabelStyle(selected: Boolean, style: androidx.compose.ui.text.TextStyle) =
  if (LocalMiuix.current && selected) style.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
  else style

@Composable
private fun Modifier.miuixTabIcon(selected: Boolean, motion: Boolean): Modifier {
  if (!LocalMiuix.current) return this
  val target = if (selected) 1f else 0f
  val progress = if (motion) androidx.compose.animation.core.animateFloatAsState(
    target, androidx.compose.animation.core.tween(180), label = "miuix-tab-selection",
  ) else null
  return graphicsLayer {
    val fraction = progress?.value ?: target
    scaleX = .96f + .12f * fraction
    scaleY = scaleX
    translationY = -1.dp.toPx() * fraction
  }
}

@Composable
internal fun HeyReadNavigationRail(
  route: String,
  onRefresh: (String) -> Unit,
  onNavigate: (String) -> Unit,
) {
  val edges = LocalPaneEdges.current
  NavigationRail(
    modifier = Modifier.padding(top = edges.top, bottom = edges.bottom).width(80.dp).testTag("heyread-rail"),
    containerColor = androidx.compose.ui.graphics.Color.Transparent,
    windowInsets = WindowInsets(0, 0, 0, 0),
  ) {
    Spacer(Modifier.weight(1f))
    rootTabs.forEach { (target, label, icon) ->
      val active = route == target
      var lastTap by remember(route) { mutableLongStateOf(0L) }
      NavigationRailItem(
        selected = active,
        onClick = {
          if (!active) onNavigate(target)
          else if (target != "mine") {
            val now = android.os.SystemClock.uptimeMillis()
            if (lastTap != 0L && now - lastTap <= android.view.ViewConfiguration.getDoubleTapTimeout()) {
              lastTap = 0L
              onRefresh(target)
            } else lastTap = now
          }
        },
        icon = { Icon(icon, null) },
        label = { Text(label) },
        modifier = Modifier.testTag("root-tab-$target"),
      )
    }
    Spacer(Modifier.weight(1f))
  }
}

private val LocalWideArticlePage = androidx.compose.runtime.compositionLocalOf { false }

private val LocalArticleSplitHost = androidx.compose.runtime.compositionLocalOf { false }

internal val LocalPhotoCards = androidx.compose.runtime.compositionLocalOf { false }
internal val LocalWaterfall = androidx.compose.runtime.compositionLocalOf { false }

@Composable
internal fun HeyReadBottomBar(
  route: String,
  motionEnabled: Boolean,
  floating: Boolean = false,
  onRefresh: (String) -> Unit = {},
  onNavigate: (String) -> Unit,
) {
  val tabs = rootTabs
  if (floating) {
    BoxWithConstraints(
      Modifier.fillMaxSize().padding(top = 6.dp, bottom = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      val glass = LocalBarGlass.current
      val barWidth = (maxWidth * 0.74f).coerceIn(200.dp, 420.dp).coerceAtMost(maxWidth)
      Surface(
        modifier = Modifier.width(barWidth).fillMaxHeight().testTag("heyread-bottom-tabs"),
        shape = RoundedCornerShape(50),
        color = if (glass == null) MaterialTheme.colorScheme.surfaceContainerHigh else androidx.compose.ui.graphics.Color.Transparent,
        shadowElevation = 5.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
      ) {
        Row(Modifier.fillMaxSize().glassBackground(glass, MaterialTheme.colorScheme.surfaceContainerHigh)
          .padding(4.dp).selectableGroup().testTag("floating-bottom-bar")) {
          tabs.forEach { (name, label, icon) ->
            val selected = route == name
            val tint =
              if (selected) MaterialTheme.colorScheme.onSecondaryContainer
              else MaterialTheme.colorScheme.onSurfaceVariant
            Box(
              Modifier.weight(1f)
                .fillMaxHeight()
                .rootTabAction(name, selected, onRefresh, onNavigate)
                .testTag("root-tab-$name"),
              contentAlignment = Alignment.Center,
            ) {
              RootTabCapsule(selected, motionEnabled, name, floating = true)
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(icon, null, Modifier.size(22.dp).miuixTabIcon(selected, motionEnabled).testTag("root-tab-icon-$name"), tint = tint)
                Text(
                  label,
                  modifier = Modifier.testTag("root-tab-label-$name"),
                  style = tabLabelStyle(selected, MaterialTheme.typography.labelSmall),
                  color = tint,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }
    }
    return
  }
  Surface(
    modifier = Modifier.fillMaxWidth().testTag("heyread-bottom-tabs"),
    color = if (LocalMiuix.current) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface,
  ) {
    Column(Modifier.fillMaxWidth()) {
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Row(Modifier.fillMaxWidth().height(80.dp)) {
        tabs.forEach { (routeName, label, icon) ->
          val selected = route == routeName
          Box(
            Modifier.weight(1f)
              .fillMaxHeight()
              .rootTabAction(routeName, selected, onRefresh, onNavigate)
              .testTag("root-tab-$routeName")
          ) {
            Column(
              Modifier.align(Alignment.Center),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Box(Modifier.width(64.dp).height(32.dp)) {
                RootTabCapsule(selected, motionEnabled, routeName)
                Icon(
                  icon,
                  contentDescription = null,
                  modifier = Modifier.align(Alignment.Center).miuixTabIcon(selected, motionEnabled).testTag("root-tab-icon-$routeName"),
                  tint =
                    if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(Modifier.height(if (LocalMiuix.current) 2.dp else 4.dp))
              Text(
                label,
                modifier = Modifier.testTag("root-tab-label-$routeName"),
                style = tabLabelStyle(selected, MaterialTheme.typography.labelSmall),
                color =
                  if (selected) selectedTabText()
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}


@Composable
internal fun SharedMotionPage(
  visibilityScope: androidx.compose.animation.AnimatedVisibilityScope,
  entryId: String,
  originId: String?,
  isDetail: Boolean = false,
  slidePage: Boolean = true,
  fixedActions: Boolean = false,
  route: String? = null,
  currentRoute: String? = null,
  previousRoute: String? = null,
  isCurrentPage: Boolean = true,
  motionEnabled: Boolean = true,
  isRtl: Boolean = false,
  content: @Composable () -> Unit,
) {
  val transitionRecord = LocalPageTransitionRecords.current[entryId]
  val edges = LocalPaneEdges.current
  val scrollPage = isDetail || route in listOf("discover", "games", "dynamic", "saved", "account-history") ||
    route?.startsWith("search?") == true || route?.startsWith("destination/") == true
  val pageEdges = when {
    // The article pager owns a sliding header, unlike ScrollChromePage.
    isDetail -> PaneEdges(bottom = if (fixedActions) 0.dp else edges.bottom)
    scrollPage -> edges
    route == "mine" -> PaneEdges(bottom = edges.bottom)
    else -> PaneEdges()
  }
  val fixedTop = edges.top - pageEdges.top
  val fixedBottom = edges.bottom - pageEdges.bottom
  CompositionLocalProvider(
    cn.heyread.app.ui.components.LocalScrollEdges provides pageEdges,
    LocalSharedCoverEntryId provides entryId,
    LocalSharedCoverOriginId provides originId,
    LocalSharedCoverIsDetail provides isDetail,
    LocalPaneContentActive provides isCurrentPage,
    content = {
      PageMotionContainer(
        modifier = Modifier.fillMaxSize(),
        visibility = visibilityScope,
        route = route,
        currentRoute = currentRoute,
        previousRoute = previousRoute,
        isCurrentPage = isCurrentPage,
        motionEnabled = motionEnabled && slidePage,
        isRtl = isRtl,
        transitionRecord = transitionRecord,
      ) {
        Box(
          Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = fixedTop, bottom = fixedBottom),
        ) {
          content()
        }
      }
    },
  )
}

private fun detailRoute(story: cn.heyread.app.data.model.Story, originEntryId: String): String =
  "detail/${enc(story.source.name)}/${enc(story.id)}?origin=${enc(originEntryId)}"

private fun beginStoryCoverTransition(
  coordinator: SharedCoverCoordinator?,
  story: cn.heyread.app.data.model.Story,
  sourceEntryId: String,
  noImages: Boolean,
) {
  if (noImages) return
  val identity =
    storyCoverSharedIdentity(
      story.source.name,
      story.id,
      story.image,
      sourceEntryId,
      enabled = true,
    )
  coordinator?.begin(identity, sourceEntryId, sourceEntryId)
}

@Composable
private fun RootTabCapsule(
  selected: Boolean,
  motionEnabled: Boolean,
  route: String,
  floating: Boolean = false,
) {
  if (cn.heyread.app.ui.theme.LocalMiuix.current) return
  val color = MaterialTheme.colorScheme.secondaryContainer
  val shape = RoundedCornerShape(50)
  if (!motionEnabled) {
    if (selected)
      Box(Modifier.fillMaxSize().background(color, shape).testTag("root-tab-capsule-$route"))
    return
  }
  val progress = remember(route) { Animatable(if (selected) 1f else 0f) }
  var animating by remember(route) { mutableStateOf(false) }
  var previousSelected by remember(route) { mutableStateOf(selected) }
  val frameRateController =
    rememberMotionFrameRateHintController(
      motionEnabled && (selected != previousSelected || animating)
    )
  SideEffect { previousSelected = selected }
  LaunchedEffect(selected) {
    val target = if (selected) 1f else 0f
    if (progress.value == target) {
      animating = false
    } else {
      animating = true
      val frameRateLease = frameRateController?.acquire()
      try {
        progress.animateTo(
          target,
          tween(if (floating) 210 else MotionTokens.ITEM, easing = MotionTokens.EMPHASIZED),
        )
      } finally {
        frameRateLease?.close()
        animating = false
      }
    }
  }
  val transitionStarted = selected != previousSelected
  if (selected || previousSelected || animating) {
    val animatedModifier =
      Modifier.fillMaxSize()
        .then(
          if (animating || transitionStarted)
            Modifier.graphicsLayer {
              val fraction = progress.value
              alpha = fraction
              scaleX = if (floating) 0.18f + 0.82f * fraction else fraction
              scaleY = if (floating) 1f else fraction
            }
          else Modifier
        )
        .background(color, shape)
        .testTag("root-tab-capsule-$route")
    Box(animatedModifier)
  }
}

private fun NavHostController.openDestination(target: DestinationTarget) {
  destinationRoute(target)?.let(::navigate)
}

internal fun searchRoute(scope: SearchScope, query: String? = null): String {
  if (scope.type == SearchScopeType.GLOBAL)
    return query?.let { "search?query=${enc(it)}" } ?: "search"
  return "search?scopeType=${scope.type.name}&scopeId=${enc(scope.id)}&scopeName=${enc(scope.name)}&query=${enc(query.orEmpty())}"
}

private fun isArticleDetailRoute(route: String?): Boolean = route?.startsWith("detail/") == true

private fun isWaterfallFeedRoute(route: String?): Boolean =
  route == "discover" || route == "games" || route == "dynamic"

private const val DESTINATION_ROUTE = "destination/{type}/{id}/{name}/{icon}?fromArticle={fromArticle}&sourceStory={sourceStory}"

internal fun destinationRoute(target: DestinationTarget, fromArticle: Boolean = false): String? {
  if (target.id.isBlank()) return null
  val fallbackName =
    when (target.type) {
      DestinationType.SECTION -> "分区"
      DestinationType.HASHTAG -> "话题"
      DestinationType.USER -> "用户主页"
    }
  val base = "destination/${target.type.name}/${enc(target.id)}/${enc(target.name.ifBlank { fallbackName })}/${enc(target.iconUrl.orEmpty().ifBlank { "-" })}"
  return if (fromArticle && target.type == DestinationType.USER) "$base?fromArticle=true" else base
}

private fun openUser(
  nav: NavHostController,
  profile: AuthorProfile,
  fromArticle: Boolean = false,
  sourceStoryIdentity: String? = null,
) {
  val id = profile.userId?.takeIf(String::isNotBlank) ?: return
  destinationRoute(DestinationTarget(DestinationType.USER, id, profile.name, profile.avatarUrl), fromArticle)
    ?.let { route ->
      val source = sourceStoryIdentity?.takeIf { fromArticle }
      nav.navigate(if (source == null) route else "$route&sourceStory=${enc(source)}") {
        launchSingleTop = true
      }
    }
}

fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20")

private val settingsScrollPositionsSaver =
  listSaver<Map<String, Int>, Any>(
    save = { values -> values.flatMap { (category, position) -> listOf(category, position) } },
    restore = { values ->
      values
        .chunked(2)
        .mapNotNull { pair ->
          val category = pair.getOrNull(0) as? String
          val position = (pair.getOrNull(1) as? Number)?.toInt()
          if (category != null && position != null) category to position else null
        }
        .toMap()
    },
  )

private val settingsGatewayDraftsSaver =
  listSaver<Map<String, String>, Any>(
    save = { values -> values.flatMap { (category, draft) -> listOf(category, draft) } },
    restore = { values ->
      values
        .chunked(2)
        .mapNotNull { pair ->
          val category = pair.getOrNull(0) as? String
          val draft = pair.getOrNull(1) as? String
          if (category != null && draft != null) category to draft else null
        }
        .toMap()
    },
  )

private val settingsAdvancedValuesSaver =
  listSaver<Map<String, Boolean>, Any>(
    save = { values -> values.flatMap { (category, advanced) -> listOf(category, advanced) } },
    restore = { values ->
      values
        .chunked(2)
        .mapNotNull { pair ->
          val category = pair.getOrNull(0) as? String
          val advanced = pair.getOrNull(1) as? Boolean
          if (category != null && advanced != null) category to advanced else null
        }
        .toMap()
    },
  )
