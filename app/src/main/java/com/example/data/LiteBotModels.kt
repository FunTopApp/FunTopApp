package com.example.data

import androidx.compose.ui.graphics.Color

enum class LiteBotTheme(
    val id: String,
    val title: String,
    val subtitle: String,
    val bgHex: String,
    val surfaceHex: String,
    val panelHex: String,
    val glassBgCss: String,
    val borderHex: String,
    val headerStartHex: String,
    val headerMidHex: String,
    val accentHex: String,
    val accentBorderHex: String,
    val linkHex: String,
    val defaultSnowfall: Boolean,
    val hasScenicWallpaper: Boolean,
    val isLight: Boolean,
    val composeBg: Color,
    val composeSurface: Color,
    val composePrimary: Color,
    val composeSecondary: Color
) {
    NEW_YEAR(
        id = "new_year",
        title = "Новогодняя",
        subtitle = "Зимний лес, жидкое стекло и снег",
        bgHex = "#09121E",
        surfaceHex = "#101D30",
        panelHex = "#132238",
        glassBgCss = "rgba(14, 27, 46, 0.80)",
        borderHex = "rgba(96, 165, 250, 0.30)",
        headerStartHex = "#3D0A10",
        headerMidHex = "#0F1D32",
        accentHex = "#EB1112",
        accentBorderHex = "#FBBF24",
        linkHex = "#60A5FA",
        defaultSnowfall = false,
        hasScenicWallpaper = true,
        isLight = false,
        composeBg = Color(0xFF09121E),
        composeSurface = Color(0xFF101D30),
        composePrimary = Color(0xFFEB1112),
        composeSecondary = Color(0xFF38BDF8)
    ),
    FIREWATCH(
        id = "firewatch",
        title = "Firewatch",
        subtitle = "Закатный лес, горы и янтарное стекло",
        bgHex = "#1B1024",
        surfaceHex = "#241630",
        panelHex = "#2F1C3D",
        glassBgCss = "rgba(31, 18, 42, 0.78)",
        borderHex = "rgba(251, 146, 60, 0.34)",
        headerStartHex = "#7C2D12",
        headerMidHex = "#3B1732",
        accentHex = "#EA580C",
        accentBorderHex = "#FDBA74",
        linkHex = "#FB923C",
        defaultSnowfall = false,
        hasScenicWallpaper = true,
        isLight = false,
        composeBg = Color(0xFF1B1024),
        composeSurface = Color(0xFF281836),
        composePrimary = Color(0xFFEA580C),
        composeSecondary = Color(0xFFFB923C)
    ),
    RED_MOON(
        id = "red_moon",
        title = "Red Moon",
        subtitle = "Кровавая луна и рубиновое стекло",
        bgHex = "#12080C",
        surfaceHex = "#1D0E14",
        panelHex = "#29121B",
        glassBgCss = "rgba(24, 10, 16, 0.82)",
        borderHex = "rgba(244, 63, 94, 0.35)",
        headerStartHex = "#6B0F1A",
        headerMidHex = "#280B14",
        accentHex = "#DC2626",
        accentBorderHex = "#FDA4AF",
        linkHex = "#FB7185",
        defaultSnowfall = false,
        hasScenicWallpaper = true,
        isLight = false,
        composeBg = Color(0xFF12080C),
        composeSurface = Color(0xFF1E0F15),
        composePrimary = Color(0xFFDC2626),
        composeSecondary = Color(0xFFFB7185)
    ),
    DARK(
        id = "dark",
        title = "Тёмная (Dark)",
        subtitle = "Классическая строгая тёмная тема",
        bgHex = "#11141A",
        surfaceHex = "#191E27",
        panelHex = "#202733",
        glassBgCss = "rgba(25, 30, 39, 0.96)",
        borderHex = "#2D3546",
        headerStartHex = "#151921",
        headerMidHex = "#191E27",
        accentHex = "#2563EB",
        accentBorderHex = "#60A5FA",
        linkHex = "#60A5FA",
        defaultSnowfall = false,
        hasScenicWallpaper = false,
        isLight = false,
        composeBg = Color(0xFF11141A),
        composeSurface = Color(0xFF191E27),
        composePrimary = Color(0xFF3B82F6),
        composeSecondary = Color(0xFF60A5FA)
    ),
    CYBER_FROST(
        id = "cyber_frost",
        title = "Cyber Frost",
        subtitle = "Неоновое сияние и ледяное стекло",
        bgHex = "#07111A",
        surfaceHex = "#0D1E2E",
        panelHex = "#12293D",
        glassBgCss = "rgba(11, 26, 40, 0.80)",
        borderHex = "rgba(34, 211, 238, 0.34)",
        headerStartHex = "#0B3347",
        headerMidHex = "#0D1E2E",
        accentHex = "#0891B2",
        accentBorderHex = "#34D399",
        linkHex = "#22D3EE",
        defaultSnowfall = false,
        hasScenicWallpaper = true,
        isLight = false,
        composeBg = Color(0xFF07111A),
        composeSurface = Color(0xFF0D1E2E),
        composePrimary = Color(0xFF0891B2),
        composeSecondary = Color(0xFF22D3EE)
    ),
    LIGHT(
        id = "light",
        title = "Светлая",
        subtitle = "Оригинальный светлый стиль FunPay",
        bgHex = "#F4F6F9",
        surfaceHex = "#FFFFFF",
        panelHex = "#F8FAFC",
        glassBgCss = "rgba(255, 255, 255, 0.96)",
        borderHex = "#E2E8F0",
        headerStartHex = "#FFFFFF",
        headerMidHex = "#F8FAFC",
        accentHex = "#2563EB",
        accentBorderHex = "#3B82F6",
        linkHex = "#2563EB",
        defaultSnowfall = false,
        hasScenicWallpaper = false,
        isLight = true,
        composeBg = Color(0xFFF3F6FA),
        composeSurface = Color(0xFFFFFFFF),
        composePrimary = Color(0xFF2563EB),
        composeSecondary = Color(0xFF0284C7)
    );

    companion object {
        fun fromId(id: String?): LiteBotTheme =
            entries.firstOrNull { it.id == id } ?: NEW_YEAR
    }
}

enum class NicknameEffect(
    val id: String,
    val label: String,
    val cssGradient: String,
    val glowHex: String
) {
    NONE(
        id = "none",
        label = "Обычный",
        cssGradient = "",
        glowHex = ""
    ),
    FIREWATCH(
        id = "firewatch",
        label = "Firewatch",
        cssGradient = "linear-gradient(90deg, #FDBA74, #FB923C, #F43F5E)",
        glowHex = "#FB923C"
    ),
    RED_MOON(
        id = "red_moon",
        label = "Red Moon",
        cssGradient = "linear-gradient(90deg, #FDA4AF, #EF4444, #BE123C)",
        glowHex = "#EF4444"
    ),
    FROST(
        id = "frost",
        label = "Новогодний",
        cssGradient = "linear-gradient(90deg, #E0F2FE, #38BDF8, #818CF8)",
        glowHex = "#38BDF8"
    ),
    GOLD(
        id = "gold",
        label = "Золотой",
        cssGradient = "linear-gradient(90deg, #FEF08A, #FBBF24, #F59E0B)",
        glowHex = "#FBBF24"
    ),
    NEON(
        id = "neon",
        label = "Кибер-неон",
        cssGradient = "linear-gradient(90deg, #34D399, #22D3EE, #A78BFA)",
        glowHex = "#22D3EE"
    );

    companion object {
        fun fromId(id: String?): NicknameEffect =
            entries.firstOrNull { it.id == id } ?: NONE
    }
}

data class LiteBotOrderRecord(
    val orderId: String,
    val title: String,
    val counterparty: String,
    val amountText: String,
    val amountNumeric: Double,
    val status: String,
    val dateText: String,
    val isSale: Boolean
)

data class LiteBotConfigState(
    val selectedTheme: LiteBotTheme = LiteBotTheme.NEW_YEAR,
    val snowfallEnabled: Boolean = false,
    val hideBalance: Boolean = false,
    val highlightOwnLots: Boolean = true,
    val showRealPrices: Boolean = true,
    val copyOrderIdButton: Boolean = true,
    val emojiBarEnabled: Boolean = true,
    val welcomeMessageEnabled: Boolean = false,
    val welcomeMessageText: String = "Привет! Спасибо за обращение, я на связи и скоро отвечу.",
    val afterConfirmReplyEnabled: Boolean = false,
    val afterConfirmReplyText: String = "Спасибо за подтверждение заказа! Буду рад вашему отзыву ⭐",
    val reviewAutoReplyEnabled: Boolean = false,
    val reviewAutoReplyText: String = "Спасибо за покупку и отзыв! Буду рад видеть вас снова!",
    val commissionPercent: Double = 9.0,
    val nicknameEffect: NicknameEffect = NicknameEffect.NONE,
    val customBackgroundDataUri: String = "",
    val backgroundDimPercent: Int = 45,
    val useWillPayEnabled: Boolean = true,
    // Lots & Profile
    val showPromoBadges: Boolean = false,
    val exactPriceHelper: Boolean = true,
    val buyerLotLink: Boolean = true,
    val favoriteGamesEnabled: Boolean = true,
    val profileLotsPanel: Boolean = true,
    val showCategoryCommission: Boolean = true,
    val withdrawFeePercent: Double = 6.0,
    // Chat
    val messageReplyQuotes: Boolean = true,
    val chatTagsEnabled: Boolean = true,
    val chatPinsEnabled: Boolean = true,
    val markAllReadButton: Boolean = true,
    val chatDraftsEnabled: Boolean = true,
    val slashQuickReplies: Boolean = true,
    val chatFoldersEnabled: Boolean = true,
    val buyerStatsInChat: Boolean = true,
    val afkModeEnabled: Boolean = false,
    val afkModeText: String = "Сейчас я не на месте, но скоро вернусь и обязательно выполню ваш заказ!",
    val reviewChatAutoReplyEnabled: Boolean = false,
    val reviewChatAutoReplyText: String = "Большое спасибо за отзыв! Буду рад видеть вас снова!",
    // Sales & Finance
    val copyUnconfirmedIds: Boolean = true,
    val confirmReminderButton: Boolean = true,
    val ordersSummaryBanner: Boolean = true,
    val balanceStatsEnabled: Boolean = true,
    val scannedOrders: List<LiteBotOrderRecord> = emptyList()
) {
    val activeFeaturesCount: Int
        get() = listOf(
            hideBalance,
            highlightOwnLots,
            showRealPrices,
            copyOrderIdButton,
            emojiBarEnabled,
            welcomeMessageEnabled,
            afterConfirmReplyEnabled,
            reviewAutoReplyEnabled,
            nicknameEffect != NicknameEffect.NONE,
            customBackgroundDataUri.isNotBlank(),
            useWillPayEnabled,
            showPromoBadges,
            exactPriceHelper,
            buyerLotLink,
            favoriteGamesEnabled,
            profileLotsPanel,
            showCategoryCommission,
            messageReplyQuotes,
            chatTagsEnabled,
            chatPinsEnabled,
            markAllReadButton,
            chatDraftsEnabled,
            slashQuickReplies,
            chatFoldersEnabled,
            buyerStatsInChat,
            afkModeEnabled,
            reviewChatAutoReplyEnabled,
            copyUnconfirmedIds,
            confirmReminderButton,
            ordersSummaryBanner,
            balanceStatsEnabled
        ).count { it }

    val totalSalesSum: Double
        get() = scannedOrders.filter { it.isSale }.sumOf { it.amountNumeric }

    val totalPurchasesSum: Double
        get() = scannedOrders.filter { !it.isSale }.sumOf { it.amountNumeric }
}
