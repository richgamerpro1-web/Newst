# Graph Report - newst  (2026-12-23)

## Corpus Check
- 232 files · ~206,414 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 20 file(s) not represented in the graph (top: .xml 12, .ttf 6, (none) 1)

## Summary
- 3834 nodes · 12664 edges · 138 communities (97 shown, 41 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 385 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `c64f5bbd`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- CharacterWorldScreen.kt
- MallHuntApp.kt
- RadarViewModel
- MusicComponents.kt
- PromoItem
- Track
- VfxLayer
- SettingsStore
- FreeAiGuardState
- ThreadsScraperService
- PromoRepository
- MusicScreenshotTest.kt
- IntelViewModel
- IntelDao
- .item
- AnimationState
- MusicHub
- GlasmioBackdrop.kt
- AvengersPixelAnimation.kt
- FreeAiPolicyTest
- LocalTransformersEngine.kt
- LiquidSwipeTransition
- FreeAiRecoveryWorker.kt
- MusicPages.kt
- PromoSwipeDeck.kt
- DesktopHeroStage.kt
- CharacterWorldScreen
- dates.rs
- DesktopHeroWorld
- PerformanceGovernor
- IntelCollector
- GlasmioControls.kt
- newst-jni/src/lib.rs
- events.rs
- MusicScreens.kt
- SeededRandom
- SwipeStack
- MusicPlayer
- UiScreenshotTest
- .ingest
- UserPrefsRepository
- SortMode
- FreeAiRouter.kt
- text.rs
- FreeAiRouter
- MusicRepository
- AvengersSheet.kt
- PixelCanvasRenderer.kt
- DesktopHeroStage
- FreeAiRecoveryTest.kt
- MallHuntConstants
- FreeAiRecovery.kt
- ClaudeReferral
- PromoCard
- IntelTranslator.kt
- CalendarAndZoomTest.kt
- DesktopHeroWorldTest
- HeroPostCard
- SwipeDeckMath
- UiScreenshotTest.kt
- HeroStageInteraction.kt
- DesktopHeroStageUiTest.kt
- CostVerdict
- FreeAiPolicyTest.kt
- MusicDiscoveryTest.kt
- CharacterCatalog
- HeroStageEngine
- SourceCodeExportDialog.kt
- .parse
- IntelEngineTest
- NewstCore
- .poseHero
- HeroReactions.kt
- HeroAtlasTest.kt
- HeroStageTouchTest.kt
- EventCard
- PromoNotifier.kt
- WorldDefinition
- PromoCalendarScreen
- MusicServices.kt
- ParticleSystem
- HeroSpot
- RustParityTest
- IntelCategory
- CharacterAnimState
- HeroTouchNode
- wib.rs
- MusicLibraryData
- PlaybackService.kt
- RadarFeedList
- NewstIntro
- GlasmioTokens.kt
- AiFxMath
- ArticleReader
- MainActivity.kt
- PromoDateParser
- Ledge
- box
- SteppedLoop.kt
- AiChatbotRepository
- .extractEndDateIso
- .decode
- SpriteSheetLoader
- FreeAiNetwork.kt
- IntelImages.kt
- GenerateSourceBundleTask
- PromoMediaPreview
- WebView
- PromoNotifier
- HeroDock
- MeshBackdrop
- Theme.kt
- MhIcons.kt
- AppCheckInitializer.kt
- .loadAll
- InteractionPatterns
- Easing
- PixelSpriteSpec
- TranslationMode
- BodyPhase
- HeroStageEvent
- DeckCard
- HeroTimingTest.kt
- SyncOutcome
- TranslationState
- ChallengeEngine
- AuroraHolo.kt
- .fetchCatalog
- RobotsRules
- NestedScrollConnection
- gen_unicode.py
- Rust di MallHunt AI (Newst)
- JeffFxPreset
- LiquidSwipeConstants.kt
- newst-core

## God Nodes (most connected - your core abstractions)
1. `PromoItem` - 109 edges
2. `RadarViewModel` - 99 edges
3. `FreeAiGuardState` - 76 edges
4. `AiProviderId` - 71 edges
5. `Track` - 68 edges
6. `DesktopHeroWorld` - 65 edges
7. `FreeAiRouter` - 58 edges
8. `MallHuntApp()` - 57 edges
9. `ThreadsScraperService` - 51 edges
10. `IntelViewModel` - 50 edges

## Surprising Connections (you probably didn't know these)
- `Cara kerja di aplikasi` --references--> `RustParityTest`  [INFERRED]
  rust/README.md → app/src/test/java/id/hpdealfinder/RustParityTest.kt
- `Rust di MallHunt AI (Newst)` --references--> `NewstCore`  [INFERRED]
  rust/README.md → app/src/main/java/id/hpdealfinder/core/NewstCore.kt
- `Fungsi yang sudah di Rust` --references--> `FreeAiRouter`  [INFERRED]
  rust/README.md → app/src/main/java/id/hpdealfinder/data/ai/FreeAiRouter.kt
- `Fungsi yang sudah di Rust` --references--> `EventMatcher`  [INFERRED]
  rust/README.md → app/src/main/java/id/hpdealfinder/intel/IntelIntelligence.kt
- `Fungsi yang sudah di Rust` --references--> `looksIndonesian()`  [INFERRED]
  rust/README.md → app/src/main/java/id/hpdealfinder/intel/IntelTranslator.kt

## Import Cycles
- 2-file cycle: `rust/newst-core/src/dates.rs -> rust/newst-core/src/lib.rs -> rust/newst-core/src/dates.rs`
- 2-file cycle: `rust/newst-core/src/events.rs -> rust/newst-core/src/lib.rs -> rust/newst-core/src/events.rs`
- 2-file cycle: `rust/newst-core/src/lib.rs -> rust/newst-core/src/promos.rs -> rust/newst-core/src/lib.rs`
- 2-file cycle: `rust/newst-core/src/lib.rs -> rust/newst-core/src/text.rs -> rust/newst-core/src/lib.rs`
- 3-file cycle: `rust/newst-core/src/dates.rs -> rust/newst-core/src/wib.rs -> rust/newst-core/src/lib.rs -> rust/newst-core/src/dates.rs`
- 3-file cycle: `rust/newst-core/src/lib.rs -> rust/newst-core/src/promos.rs -> rust/newst-core/src/text.rs -> rust/newst-core/src/lib.rs`

## Communities (138 total, 41 thin omitted)

### Community 0 - "CharacterWorldScreen.kt"
Cohesion: 0.11
Nodes (7): AppSettings, PhotoModeHud(), NoticeCard(), ThirdPartyNoticesScreen(), PlaceholderSpriteFactory, ReferralActions(), ReferralNotice()

### Community 1 - "MallHuntApp.kt"
Cohesion: 0.08
Nodes (12): AddManualSheet(), AiChatbotSheet(), ChatMessageBubble(), FreeAiWaitingCard(), ThreadsInAppBrowserDialog(), CategoryStyles, PixelFxId, GlasmioFloatingBottomBar() (+4 more)

### Community 2 - "RadarViewModel"
Cohesion: 0.04
Nodes (24): ApkChatMessage, EffortLevel, GRATIS_MURNI, MODAL_REVIEW, SYARAT_BELANJA, MallHuntApp(), activeFilterCount(), FilterChipsStrip() (+16 more)

### Community 3 - "MusicComponents.kt"
Cohesion: 0.07
Nodes (25): auraRing(), bubbleEntrance(), CountdownRing(), FreeShieldBadge(), FreeShieldMood, ALERT, PROTECTED, WAITING (+17 more)

### Community 4 - "PromoItem"
Cohesion: 0.05
Nodes (35): ExtractionOutcome, OfflineDigest, PromoItem, PromoValidityStatus, AKTIF, KEDALUWARSA, PERLU_VERIFIKASI, StockStatus (+27 more)

### Community 5 - "Track"
Cohesion: 0.09
Nodes (31): arr(), child(), enc(), ItunesCatalog, list(), long(), MusicApiException, MusicCatalog (+23 more)

### Community 6 - "VfxLayer"
Cohesion: 0.04
Nodes (50): HeroVfxSpec, VfxLayer, AFTERMATH, CHARGE, CORE, DEBRIS, DUST, GLOW (+42 more)

### Community 7 - "SettingsStore"
Cohesion: 0.06
Nodes (17): IntelSettingsRepository, Keys, SettingsStore, Keys, SettingsScreen(), SettingToggle(), PixelWorldRoutes, PixelWorldsHost() (+9 more)

### Community 8 - "FreeAiGuardState"
Cohesion: 0.08
Nodes (20): FreeAiGuardState, CloudStatus, FreeAiRecovery, AiProviderId, AI_1, AI_2, AI_3, AI_4 (+12 more)

### Community 9 - "ThreadsScraperService"
Cohesion: 0.08
Nodes (5): RawThreadPost, ScrapeResult, ThreadsScraperService, ThreadsSessionGuard, ThreadsCookieSafetyTest

### Community 10 - "PromoRepository"
Cohesion: 0.07
Nodes (5): PromoDao, PromoEntity, toEntity(), PromoRepository, SyncOutcome

### Community 11 - "MusicScreenshotTest.kt"
Cohesion: 0.07
Nodes (24): MusicUiState, QueueItem, GlassRoundButton(), NowPlayingDetails(), NowPlayingScreen(), PollPlaybackPosition(), sourceText(), MiniPlayer() (+16 more)

### Community 12 - "IntelViewModel"
Cohesion: 0.06
Nodes (26): AddSourceDialog(), ChipRow(), DashboardTab(), EventDetailSheet(), EventPage(), GlobalRadarContent(), GlobalRadarScreen(), NewsTab() (+18 more)

### Community 13 - "IntelDao"
Cohesion: 0.08
Nodes (7): IntelDao, IntelDatabase, EventRow, IntelArticle, IntelStats, IntelSyncLog, RobotsRecord

### Community 14 - ".item"
Cohesion: 0.12
Nodes (42): AlbumTile(), MusicActions, musicFieldColors(), NowInfo, PillButton(), PlaylistPickerDialog(), PreviewBadge(), SectionHeader() (+34 more)

### Community 15 - "AnimationState"
Cohesion: 0.07
Nodes (39): CharacterController, Snapshot, FrameResolver, Resolved, AnimationDefinition, FrameEvent, CharacterDefinition, AnchorType (+31 more)

### Community 16 - "MusicHub"
Cohesion: 0.07
Nodes (13): MusicStore, MusicHub(), MusicRoute, Album, Artist, Favorites, Local, Playlist (+5 more)

### Community 17 - "GlasmioBackdrop.kt"
Cohesion: 0.06
Nodes (9): createBlurRenderEffect(), createLiquidGlassRenderEffect(), GlasmioBackdropHost(), NestedScrollConnection, GlasmioBackdropState, glasmioGlassSurface(), glasmioInteractiveScale(), GlassPanelContent() (+1 more)

### Community 18 - "AvengersPixelAnimation.kt"
Cohesion: 0.08
Nodes (26): AvengersCategoryRef, AvengersCinematicScreen(), AvengersEnsembleState, AvengersMotionCatalog, AvengersMotionProfile, AvengersPixelAnimationStage(), createDustEffect(), createSnapEffect() (+18 more)

### Community 19 - "FreeAiPolicyTest"
Cohesion: 0.10
Nodes (3): CatalogModel, FreeAiPolicy, FreeAiPolicyTest

### Community 20 - "LocalTransformersEngine.kt"
Cohesion: 0.06
Nodes (13): LocalModelOption, MDEBERTA_NLI, MULTILINGUAL_E5, LocalModelStatus, Downloading, Error, Idle, Processing (+5 more)

### Community 21 - "LiquidSwipeTransition"
Cohesion: 0.08
Nodes (24): cleanArtist(), formatDuration(), ArmoryPaths, Line, Path, Point, Quadratic, TieredPoint (+16 more)

### Community 22 - "FreeAiRecoveryWorker.kt"
Cohesion: 0.07
Nodes (6): AppDatabase, IntelSyncWorker, startIntelOnAppOpen(), ExpiryReminderWorker, FreeAiRecoveryWorker, PromoSyncWorker

### Community 24 - "PromoSwipeDeck.kt"
Cohesion: 0.06
Nodes (3): popOnChange(), rememberTapHaptic(), tabularNumbers()

### Community 25 - "DesktopHeroStage.kt"
Cohesion: 0.08
Nodes (7): PixelFx(), ChristmasParallaxScene(), intelCategorySprite(), PixelSprite(), rememberDeviceTilt(), SensorEventListener, SaveSparkleOverlay()

### Community 26 - "CharacterWorldScreen"
Cohesion: 0.08
Nodes (13): CameraMode, TWO_D, TWO_POINT_FIVE_D, CameraProjection, P, BayerDither, WorldRenderer, ParallaxShape (+5 more)

### Community 27 - "dates.rs"
Cohesion: 0.12
Nodes (42): contains_unicode(), digit_run(), is_az(), is_boundary(), is_digit(), is_word(), is_ws(), parse_digits() (+34 more)

### Community 28 - "DesktopHeroWorld"
Cohesion: 0.13
Nodes (3): DesktopHeroWorld, Gait, HeroBody

### Community 29 - "PerformanceGovernor"
Cohesion: 0.08
Nodes (15): FeedPlaybackCoordinator, PlaybackLevel, FULL, LOW_FPS, POSTER, PerformanceGovernor, QualityMode, HIGH (+7 more)

### Community 30 - "IntelCollector"
Cohesion: 0.12
Nodes (9): FetchResult, Failed, Items, NotModified, Skipped, IntelCollector, SyncSummary, IntelSource (+1 more)

### Community 31 - "GlasmioControls.kt"
Cohesion: 0.10
Nodes (11): AiSettingsSheet(), CategorySortRow(), SectionHeader(), GlasmioDiffusionSlider(), GlasmioGroupedSection(), GlasmioPillSurface(), GlasmioSearchBar(), GlasmioSectionDivider() (+3 more)

### Community 32 - "newst-jni/src/lib.rs"
Cohesion: 0.20
Nodes (24): event_index(), Java_id_hpdealfinder_core_NewstCore_nativeDaysUntil(), Java_id_hpdealfinder_core_NewstCore_nativeDedupPosts(), Java_id_hpdealfinder_core_NewstCore_nativeDedupSignature(), Java_id_hpdealfinder_core_NewstCore_nativeEventIndexFind(), Java_id_hpdealfinder_core_NewstCore_nativeEventIndexFree(), Java_id_hpdealfinder_core_NewstCore_nativeEventIndexNew(), Java_id_hpdealfinder_core_NewstCore_nativeEventIndexPushFront() (+16 more)

### Community 33 - "events.rs"
Cohesion: 0.11
Nodes (30): in_ranges(), is_decimal(), is_letter(), len16(), digits_at(), entities_cover_every_kind(), EventIndex, find_all() (+22 more)

### Community 34 - "MusicScreens.kt"
Cohesion: 0.10
Nodes (5): CloudDegradedBanner(), formatRetryWib(), icon(), lerpDark(), LiquidNavBar()

### Community 35 - "SeededRandom"
Cohesion: 0.08
Nodes (27): CrowdModule, Formation, BLOCK, COLUMN, CRESCENT, LINE, RING, SCATTER (+19 more)

### Community 36 - "SwipeStack"
Cohesion: 0.13
Nodes (5): HeroReactionMath, Pos, SavePose, SwipeStack(), HeroReactionMathTest

### Community 39 - ".ingest"
Cohesion: 0.14
Nodes (9): TextCore, ClusterConfig, EventClusterer, EventMatcher, EventSignature, IntelEvent, kotlinLooksIndonesian(), looksIndonesian() (+1 more)

### Community 40 - "UserPrefsRepository"
Cohesion: 0.09
Nodes (10): FreeAiGuardStore, decodeGuard(), ThreadsAccountProfile, UserPrefs, UserPrefsRepository, Keys, AppThemeMode, DARK (+2 more)

### Community 41 - "SortMode"
Cohesion: 0.12
Nodes (8): LocalClassificationResult, ScraperConfig, SortMode, MOST_ENGAGED, NEWEST, POPULAR_AND_NEWEST, AiAndScraperParsingTest, ThreadsDiagnosticTest

### Community 42 - "FreeAiRouter.kt"
Cohesion: 0.09
Nodes (6): ChatbotUiState, Error, Idle, Loading, Streaming, WaitingForFreeAi

### Community 43 - "text.rs"
Cohesion: 0.12
Nodes (28): java_hash(), VERSION, dedup_posts(), dedup_uses_text_author_and_image(), food_needs_whole_words(), FOOD_WORDS, is_food_text(), PostKey (+20 more)

### Community 44 - "FreeAiRouter"
Cohesion: 0.12
Nodes (9): FreeAiRouter, toDomain(), KategoriPromo, AI, EVENT, FREEBIES, GIVEAWAY, PROMO (+1 more)

### Community 45 - "MusicRepository"
Cohesion: 0.14
Nodes (11): CacheEntry, MusicCache, Entry, MusicErrorKind, EMPTY, OFFLINE, SERVER, MusicRepository (+3 more)

### Community 46 - "AvengersSheet.kt"
Cohesion: 0.11
Nodes (18): AvengersAction, ATTACK, CAST, DIE, HURT, IDLE, JUMP, RUN (+10 more)

### Community 47 - "PixelCanvasRenderer.kt"
Cohesion: 0.11
Nodes (13): GestureArbiter, Gesture, DoubleTap, Drag, LongPress, SwipeHorizontal, SwipeVertical, Tap (+5 more)

### Community 48 - "DesktopHeroStage"
Cohesion: 0.11
Nodes (8): DesktopHeroStage(), drawWidowScan(), FeedReactions(), PhoneCondition, readPhoneCondition(), HeroStageMath, Duet, HeroStageMathTest

### Community 49 - "FreeAiRecoveryTest.kt"
Cohesion: 0.15
Nodes (7): InMemoryFreeAiGuardStore, FreeTierValidator, FreeAiConfig, FreeAiRecoveryTest, FakeFreeServer, Sent, verifiedGuard()

### Community 50 - "MallHuntConstants"
Cohesion: 0.11
Nodes (4): MallHuntConstants, CachedFormat, SourceLink, WibTimeFormatTest

### Community 51 - "FreeAiRecovery.kt"
Cohesion: 0.11
Nodes (17): AiAnswerCache, CachedAiAnswer, CloudMode, DEGRADED_OFFLINE, OFFLINE_BY_CHOICE, READY, WAITING, EnqueueResult (+9 more)

### Community 52 - "ClaudeReferral"
Cohesion: 0.13
Nodes (7): ClaudeReferral, SyncFocus, CLAUDE_REFERRAL, FOOD, buildPromoShareText(), sharePromo(), ClaudeReferralTest

### Community 53 - "PromoCard"
Cohesion: 0.14
Nodes (15): CardActionChip(), EffortBadge(), EngagementMetric(), formatCompactMetric(), formatThreadsCompactAge(), LikesBadge(), MiniTogglePill(), PillBadge() (+7 more)

### Community 55 - "CalendarAndZoomTest.kt"
Cohesion: 0.12
Nodes (3): PhotoZoomViewer(), ZoomPhoto(), CalendarAndZoomTest

### Community 57 - "HeroPostCard"
Cohesion: 0.12
Nodes (5): SceneClock(), AnimationClock, LifecycleAwareClock(), ChallengeScreen(), HeroPostCard()

### Community 58 - "SwipeDeckMath"
Cohesion: 0.12
Nodes (13): DeckCommand, EmojiBurst(), DeckFilter, ALL, EVENT, FOOD, FREEBIES, SwipeDecision (+5 more)

### Community 59 - "UiScreenshotTest.kt"
Cohesion: 0.12
Nodes (7): open(), position(), promo(), step(), swipingManyTellsFeedOnlyOnceWhenClosing(), syncWhileReadingKeepsTheSameArticleAndOrder(), UiFullAppScreenshotTest

### Community 60 - "HeroStageInteraction.kt"
Cohesion: 0.13
Nodes (5): HeroScan, heroSpot(), HeroStageController, heroStageTouch(), HeroTouchElement

### Community 63 - "CostVerdict"
Cohesion: 0.13
Nodes (10): KeylessRateGate, CostSignal, AUTH_FAILED, FREE_QUOTA_EXHAUSTED, MODEL_UNAVAILABLE, NONE, PAYMENT_REQUIRED, RATE_LIMITED (+2 more)

### Community 64 - "FreeAiPolicyTest.kt"
Cohesion: 0.11
Nodes (12): NoFreeAiAvailableException, CostRoute, FIREBASE_SPARK_ONLY, KEYLESS_NO_ACCOUNT, PollinationsCatalog, ProviderBlock, ProviderBadge, ACTIVE (+4 more)

### Community 65 - "MusicDiscoveryTest.kt"
Cohesion: 0.22
Nodes (8): DeezerCatalog, MusicHttp, trackSubtitle(), waveformLevels(), interleave(), greetingFor(), MusicDiscoveryTest, FakeHttp

### Community 66 - "CharacterCatalog"
Cohesion: 0.23
Nodes (17): attackAnim(), idleAnim(), movementAnim(), rowFrames(), specialAnim(), ultimateAnim(), CharacterCatalog, Spec (+9 more)

### Community 67 - "HeroStageEngine"
Cohesion: 0.14
Nodes (5): LedgeKind, BUTTON, CARD, FLOOR, HeroStageEngine

### Community 68 - "SourceCodeExportDialog.kt"
Cohesion: 0.13
Nodes (7): BundledSourceFile, parseBundleFiles(), saveToDownloadsMediaStore(), SourceCodeBundleState, SourceCodeExportDialog(), splitIntoClipboardChunks(), writeSourceBundlePdf()

### Community 69 - ".parse"
Cohesion: 0.22
Nodes (5): ApiParsers, cleanText(), FeedParser, IntelDates, ParsedItem

### Community 73 - ".poseHero"
Cohesion: 0.15
Nodes (8): DesktopHeroLooks, HeroLook, HeroStrip, WalkStyle, GLIDE, SKIP, STEP, HeroPose

### Community 74 - "HeroReactions.kt"
Cohesion: 0.23
Nodes (11): AssembleReaction(), CapShieldReaction(), drawPixelBolt(), drawPixelLine(), drawPixelWeb(), HeroFrame(), IronManIntro(), rememberLoopClockMs() (+3 more)

### Community 77 - "EventCard"
Cohesion: 0.11
Nodes (16): EventCard(), formatInterval(), ReliabilityBadge(), SourceRow(), SourceStatus, DISABLED, FAILED, NEEDS_CREDENTIAL (+8 more)

### Community 78 - "PromoNotifier.kt"
Cohesion: 0.15
Nodes (4): filterSongs(), MusicLibrary, Song, toTrack()

### Community 79 - "WorldDefinition"
Cohesion: 0.19
Nodes (15): Worlds, WorldSpec, EnvironmentReaction, InteractionKind, ATTACKABLE, DOUBLE_TAP, DRAG, HIDDEN (+7 more)

### Community 80 - "PromoCalendarScreen"
Cohesion: 0.23
Nodes (7): PromoCalendar, PromoDay, DayCell(), Dot(), Legend(), MonthBar(), PromoCalendarScreen()

### Community 81 - "MusicServices.kt"
Cohesion: 0.15
Nodes (3): MusicConnectivity, MusicServices, PhotoModeController

### Community 82 - "ParticleSystem"
Cohesion: 0.21
Nodes (4): Particle, ParticlePool, ParticleSystem, GoldenDigestTest

### Community 83 - "HeroSpot"
Cohesion: 0.12
Nodes (12): HeroSpot, ADD, BAR, CHAT, HEADER, MENU, PLAYER, RAIL (+4 more)

### Community 85 - "IntelCategory"
Cohesion: 0.13
Nodes (13): TopicClassifier, IntelCategory, AI, DEV, GAMING, GITHUB, HARDWARE, LINUX (+5 more)

### Community 86 - "CharacterAnimState"
Cohesion: 0.22
Nodes (6): CharacterAnimState, drawCharacter(), drawGroundShadow(), integerScaleFor(), rememberOrdered(), SpriteScene()

### Community 88 - "wib.rs"
Cohesion: 0.20
Nodes (17): days_until(), is_past(), past_and_days(), civil_from_days(), civil_roundtrip(), days_from_civil(), days_in_month(), is_leap() (+9 more)

### Community 89 - "MusicLibraryData"
Cohesion: 0.32
Nodes (4): MusicLibraryData, UserPlaylist, MusicLibraryOps, topArtistLabel()

### Community 91 - "RadarFeedList"
Cohesion: 0.24
Nodes (7): FeedCardRegistry, EmptyStateView(), RadarFeedList(), SavedSummaryList(), ScrollToArticle(), SyncErrorBanner(), SyncProgressBanner()

### Community 93 - "GlasmioTokens.kt"
Cohesion: 0.27
Nodes (7): defaultGlassColors(), GlassAppearance, GlassColors, GlassDimensions, ProvideGlasmioTheme(), supportsGlassBlur(), supportsLiquidGlassShaders()

### Community 95 - "ArticleReader"
Cohesion: 0.24
Nodes (5): ArticleReader(), ReaderCard(), returnTargets(), stacked(), StepButton()

### Community 100 - "SteppedLoop.kt"
Cohesion: 0.27
Nodes (5): loopPhase(), msToNextStep(), pingPong(), rememberSteppedPhase(), SteppedLoopTest

### Community 101 - "AiChatbotRepository"
Cohesion: 0.27
Nodes (5): AiChatbotRepository, ChatAttempt, Failed, Skipped, Success

### Community 104 - "SpriteSheetLoader"
Cohesion: 0.26
Nodes (3): SpriteSheetLoader, CharacterRosterCard(), CharacterSelectionScreen()

### Community 105 - "FreeAiNetwork.kt"
Cohesion: 0.29
Nodes (3): FreeAiHttp, FreeOnlyInterceptor, FreeOnlyViolationException

### Community 108 - "PromoMediaPreview"
Cohesion: 0.29
Nodes (5): PromoMediaPreview(), PromoVideoPlayer(), Listener, ThreadsAsyncImage(), ThreadsAuthorAvatar()

### Community 111 - "HeroDock"
Cohesion: 0.31
Nodes (6): drawHero(), drawHeroes(), HeroSprites, DockRow(), HeroDock(), HeroFace()

### Community 112 - "MeshBackdrop"
Cohesion: 0.29
Nodes (4): drawBlobs(), MeshBackdrop(), MeshShader, rememberMeshTime()

### Community 116 - ".loadAll"
Cohesion: 0.36
Nodes (3): AtlasBundle, AtlasLoader, loadHeroSprites()

### Community 119 - "PixelSpriteSpec"
Cohesion: 0.32
Nodes (3): PixelArtAssets, PixelSpriteSpec, HeroSwipeAssets

### Community 120 - "TranslationMode"
Cohesion: 0.29
Nodes (4): TranslationMode, AUTO, OFF, ON_DEMAND

### Community 121 - "BodyPhase"
Cohesion: 0.29
Nodes (7): BodyPhase, AIR, FLY, HELD, HOP, STAND, WALK

### Community 122 - "HeroStageEvent"
Cohesion: 0.29
Nodes (6): HeroStageEvent, FastScroll, NewItems, PromoSaved, SyncStarted, TabChanged

### Community 123 - "DeckCard"
Cohesion: 0.48
Nodes (4): DeckButton(), DeckCard(), deckGradient(), Stamp()

### Community 125 - "SyncOutcome"
Cohesion: 0.33
Nodes (6): SyncOutcome, ERROR, NEEDS_CREDENTIAL, NOT_MODIFIED, OK, SKIPPED_ROBOTS

### Community 126 - "TranslationState"
Cohesion: 0.33
Nodes (6): TranslationState, DONE, FAILED, NOT_NEEDED, PENDING, SKIPPED

### Community 129 - ".fetchCatalog"
Cohesion: 0.60
Nodes (4): CatalogFetch, Models, Refused, Unavailable

### Community 133 - "Rust di MallHunt AI (Newst)"
Cohesion: 0.40
Nodes (4): Build lokal, Cara kerja di aplikasi, Kapan pakai Rust, Rust di MallHunt AI (Newst)

### Community 134 - "JeffFxPreset"
Cohesion: 0.50
Nodes (3): JeffFxPreset, Globals, Layer

## Knowledge Gaps
- **290 isolated node(s):** `FOOD`, `CLAUDE_REFERRAL`, `FREEBIES`, `PROMO`, `EVENT` (+285 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 659 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **41 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `PromoItem` connect `PromoItem` to `CharacterWorldScreen.kt`, `MallHuntApp.kt`, `RadarViewModel`, `FreeAiGuardState`, `ThreadsScraperService`, `PromoRepository`, `.item`, `MusicPages.kt`, `PromoSwipeDeck.kt`, `SwipeStack`, `UiScreenshotTest`, `SortMode`, `FreeAiRouter.kt`, `FreeAiRouter`, `MallHuntConstants`, `FreeAiRecovery.kt`, `ClaudeReferral`, `PromoCard`, `CalendarAndZoomTest.kt`, `SwipeDeckMath`, `UiScreenshotTest.kt`, `DesktopHeroStageUiTest.kt`, `HeroStageEngine.kt`, `HeroReactions.kt`, `PromoNotifier.kt`, `PromoCalendarScreen`, `RadarFeedList`, `ArticleReader`, `PromoNotifier`, `DeckCard`?**
  _High betweenness centrality (0.057) - this node is a cross-community bridge._
- **What connects `FOOD`, `CLAUDE_REFERRAL`, `FREEBIES` to the rest of the system?**
  _290 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `CharacterWorldScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.11260923845193509 - nodes in this community are weakly interconnected._
- **Why does `RadarViewModel` connect `RadarViewModel` to `PromoItem`, `FreeAiGuardState`, `ThreadsScraperService`, `PromoRepository`, `LocalTransformersEngine.kt`, `FreeAiRecoveryWorker.kt`, `UserPrefsRepository`, `SortMode`, `FreeAiRouter.kt`, `FreeAiRouter`, `FreeAiRecovery.kt`, `DesktopHeroStageUiTest.kt`, `CostVerdict`, `MainActivity.kt`, `AiChatbotRepository`?**
  _High betweenness centrality (0.034) - this node is a cross-community bridge._
- **Should `MallHuntApp.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.08125854993160055 - nodes in this community are weakly interconnected._
- **Why does `MallHuntConstants` connect `MallHuntConstants` to `CharacterWorldScreen.kt`, `MallHuntApp.kt`, `RadarViewModel`, `ThreadsScraperService`, `PromoRepository`, `IntelViewModel`, `FreeAiRecoveryWorker.kt`, `MusicPages.kt`, `IntelCollector`, `.ingest`, `SortMode`, `FreeAiRouter.kt`, `PromoCard`, `FreeAiPolicyTest.kt`, `PixelWorldsEngineTest.kt`, `PromoCalendarScreen`, `RustParityTest`, `PromoDateParser`?**
  _High betweenness centrality (0.031) - this node is a cross-community bridge._
- **Should `RadarViewModel` be split into smaller, more focused modules?**
  _Cohesion score 0.04186952288218111 - nodes in this community are weakly interconnected._