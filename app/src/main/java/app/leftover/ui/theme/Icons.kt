package app.leftover.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Leftover's outline icon set: 24-unit grid, one thin 1.6 stroke with rounded ends
 * and corners. Selected tabs use the solid versions below. Tint with Icon(tint = …).
 */
object LeftoverIcons {
    private fun circle(cx: Float, cy: Float, r: Float) = "M${cx - r} $cy a$r $r 0 1 0 ${2 * r} 0 a$r $r 0 1 0 ${-2 * r} 0"

    private fun icon(name: String, vararg paths: String, stroke: Float = 1.6f): ImageVector {
        val builder = ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        paths.forEach { d ->
            builder.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = stroke,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return builder.build()
    }

    private fun solid(name: String, vararg paths: String): ImageVector {
        val builder = ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        // Even-odd, so a shape inside another is cut out of it.
        paths.forEach { builder.addPath(PathParser().parsePathString(it).toNodes(), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black)) }
        return builder.build()
    }

    private const val HOUSE = "M4 10.2 12 3.6l8 6.6V20.5h-5.6v-5.4h-4.8v5.4H4z"
    private const val SLIP = "M4 4.5h16v15l-2.7-1.8-2.6 1.8-2.7-1.8-2.7 1.8-2.6-1.8L4 19.5z"
    val Home by lazy { icon("home", HOUSE) }
    val HomeSolid by lazy { solid("home_solid", HOUSE) }

    /** Entries on a slip of paper: Activity. */
    val Slip by lazy { icon("slip", SLIP, "M8 9.2h8M8 13h8") }
    val SlipSolid by lazy { solid("slip_solid", SLIP + "M8 8.4h8v1.6H8zM8 12.2h8v1.6H8z") }
    val PieSolid by lazy { solid("pie_solid", "M11 4.1V13h8.9A9 9 0 1 1 11 4.1z", "M13 3.1a9 9 0 0 1 7.9 7.9H13z") }
    val PeopleSolid by lazy { solid("people_solid", circle(9f, 8f, 4.1f) + "z", "M1.8 20.8a7.2 7.2 0 0 1 14.4 0z", circle(17.4f, 8.8f, 3.1f) + "z", "M18.1 20.8h4.4a5.7 5.7 0 0 0-7.2-6.9 9 9 0 0 1 2.8 6.9z") }
    val Bars by lazy { icon("bars", "M4 14.5h5V20H4zM9.5 9.5h5V20h-5zM15 4h5v16h-5zM2.5 20h19") }
    val List by lazy { icon("list", "M9 6h12M9 12h12M9 18h12M4 6h.01M4 12h.01M4 18h.01") }
    val Filters by lazy { icon("filters", "M4 7h9M19 7h1M4 17h1M11 17h9", circle(16f, 7f, 2.6f), circle(8f, 17f, 2.6f)) }
    val Sort by lazy { icon("sort", "M7 4v16M3.5 16.5L7 20l3.5-3.5", "M13.5 6h7M13.5 11h5.5M13.5 16h4") }
    val Target by lazy { icon("target", circle(12f, 12f, 9f), circle(12f, 12f, 5f), circle(12f, 12f, 1f)) }
    val People by lazy { icon("people", circle(9f, 8f, 3.5f), "M2.5 20a6.5 6.5 0 0 1 13 0", "M16 4.5a3.5 3.5 0 0 1 0 7M18 14.5a6.5 6.5 0 0 1 3.5 5.5") }
    val Repeat by lazy { icon("repeat", "M17 2l4 4-4 4M3 11V9a3 3 0 0 1 3-3h15M7 22l-4-4 4-4M21 13v2a3 3 0 0 1-3 3H3", stroke = 1.8f) }
    val Import by lazy { icon("import", "M12 3v12M7 10l5 5 5-5M4 19h16", stroke = 1.8f) }
    val Plus by lazy { icon("plus", "M12 5v14M5 12h14", stroke = 1.8f) }
    val Minus by lazy { icon("minus", "M5 12h14", stroke = 1.8f) }
    val Back by lazy { icon("back", "m15 6-6 6 6 6", stroke = 1.8f) }
    val Close by lazy { icon("close", "M6 6l12 12M18 6 6 18", stroke = 1.8f) }
    val Chevron by lazy { icon("chevron", "m9 6 6 6-6 6", stroke = 1.8f) }
    val ChevronDown by lazy { icon("chevron_down", "m6 9 6 6 6-6", stroke = 1.8f) }
    val Arrow by lazy { icon("arrow", "M5 12h14M13 6l6 6-6 6", stroke = 1.8f) }
    val Out by lazy { icon("out", "M7 17 17 7M8.5 7H17v8.5") }
    val Eye by lazy { icon("eye", "M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z", circle(12f, 12f, 3f)) }
    val EyeOff by lazy { icon("eye_off", "M3 3l18 18M10.6 5.1A10 10 0 0 1 12 5c6.4 0 10 7 10 7a17 17 0 0 1-3.2 4.2M6.6 6.6A17 17 0 0 0 2 12s3.6 7 10 7a9.7 9.7 0 0 0 5.4-1.6M9.9 9.9a3 3 0 0 0 4.2 4.2") }
    val Bell by lazy { icon("bell", "M6 8a6 6 0 1 1 12 0c0 7 3 9 3 9H3s3-2 3-9M10.3 21a1.9 1.9 0 0 0 3.4 0") }
    val Search by lazy { icon("search", circle(11f, 11f, 7f), "m20 20-3.5-3.5", stroke = 1.8f) }
    val Check by lazy { icon("check", "m5 12 5 5 9-10", stroke = 1.8f) }
    val Calendar by lazy { icon("calendar", "M3 7a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M3 10h18M8 3v4M16 3v4", "M8 14h.01M12 14h.01M16 14h.01M8 17.5h.01M12 17.5h.01") }
    val Info by lazy { icon("info", circle(12f, 12f, 9f), "M12 11v5M12 8h.01") }
    val Trend by lazy { icon("trend", "M3 17l6-6 4 4 8-8M14 7h7v7", stroke = 1.8f) }
    val Camera by lazy { icon("camera", "M4 8h3l2-3h6l2 3h3a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z", circle(12f, 13.5f, 3.5f)) }
    val Mic by lazy { icon("mic", "M9 6a3 3 0 0 1 6 0v5a3 3 0 0 1-6 0z", "M5 11a7 7 0 0 0 14 0M12 18v3") }
    val Lock by lazy { icon("lock", "M4 13a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2z", "M8 11V7a4 4 0 0 1 8 0v4") }
    val Settings by lazy { icon("settings", "M12 2.8l2.3 2.6 3.5-.2.5 3.4 2.9 1.9-1.6 3.1 1 3.3-3.3 1.1-1.6 3.1-3.7-1.4-3.7 1.4-1.6-3.1-3.3-1.1 1-3.3-1.6-3.1 2.9-1.9.5-3.4 3.5.2z", circle(12f, 12f, 3f)) }
    val Clock by lazy { icon("clock", circle(12f, 12f, 9f), "M12 7v5l3 2") }
    val Delete by lazy { icon("delete", "M21 5H9l-6 7 6 7h12z", "m16 9-5 6M11 9l5 6") }
    val Trash by lazy { icon("trash", "M4 7h16", "M10 11v6M14 11v6", "M6 7l1 13h10l1-13", "M9 7V4h6v3") }
    val Download by lazy { icon("download", "M12 15V3M7 10l5 5 5-5M5 21h14") }
    val Wallet by lazy { icon("wallet", "M3 7a2 2 0 0 1 2-2h13v4", "M3 9a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M16 13.5h.01") }

    // Categories and money moves
    val Food by lazy { icon("food", "M3 11h18a9 9 0 0 1-18 0z", "M8 7c0-1.5 1.5-1.5 1.5-3M12.5 7c0-1.5 1.5-1.5 1.5-3") }
    val Coffee by lazy { icon("coffee", "M4 9h13v4a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5z", "M17 10h1.5a2.5 2.5 0 0 1 0 5H17M8 3v3M12 3v3") }
    val Groceries by lazy { icon("groceries", "M3 4h2l2.4 10.5h10.2L20 7H6.3", circle(9f, 19f, 1.5f), circle(17f, 19f, 1.5f)) }
    val Transport by lazy { icon("transport", "M5 16v-4l2-5h10l2 5v4", "M3 16h18v3H3z", "M7.5 12h9") }
    val Shopping by lazy { icon("shopping", "M5 8h14l-1 13H6z", "M9 8V6a3 3 0 0 1 6 0v2") }
    val Fun by lazy { icon("fun", "M3 7h18v3a2 2 0 0 0 0 4v3H3v-3a2 2 0 0 0 0-4z", "M14 7v10") }
    val Personal by lazy { icon("personal", "M12 3s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11z") }
    val Snacks by lazy { icon("snacks", circle(12f, 12f, 9f), "M9 9h.01M14.5 8.5h.01M15 13.5h.01M9.5 14.5h.01M12 11.5h.01") }
    val Other by lazy { icon("other", "M5 12h.01M12 12h.01M19 12h.01", stroke = 2.6f) }
    val Transfer by lazy { icon("transfer", "M4 8h14l-3-3M20 16H6l3 3") }
    val MoneyBack by lazy { icon("moneyback", "M17 7 7 17M7 9v8h8") }
    val Income by lazy { icon("income", "M12 4v12M6 10l6 6 6-6M5 20h14") }
    val Refund by lazy { icon("refund", "M3 12a9 9 0 1 0 3-6.7L3 8", "M3 3v5h5") }
    val Bank by lazy { icon("bank", "M3 10 12 4l9 6M5 10v8M9.5 10v8M14.5 10v8M19 10v8M3 20h18") }
    val Cash by lazy { icon("cash", "M2 8a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2z", circle(12f, 12f, 2.5f)) }
    val Card by lazy { icon("card", "M3 7a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M3 10h18M7 15h3") }
    val Gym by lazy { icon("gym", "M6 7v10M18 7v10M3 10v4M21 10v4M6 12h12") }
    val Tv by lazy { icon("tv", "M3 7a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M8 21h8M12 17v4") }
    val Music by lazy { icon("music", "M9 18V5l11-2v13", circle(6f, 18f, 3f), circle(17f, 16f, 3f)) }
    val Phone by lazy { icon("phone", "M7 4a2 2 0 0 1 2-2h6a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2z", "M11 18h2") }
    val Bolt by lazy { icon("bolt", "M13 2 4 14h7l-1 8 9-12h-7z") }
    val Wifi by lazy { icon("wifi", "M5 12.5a10 10 0 0 1 14 0M8.5 16a5 5 0 0 1 7 0M2 9a15 15 0 0 1 20 0M12 19.5h.01") }
    /** A jar, so saving doesn't look like Plan's target. */
    val Savings by lazy { icon("jar", "M8 3h8M9 3v3a5 5 0 0 0-4 4.9V19a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-8.1A5 5 0 0 0 15 6V3", "M9.5 14h5") }

    // Features
    val Person by lazy { icon("person", circle(12f, 8f, 4f), "M4 21a8 8 0 0 1 16 0") }
    val Pie by lazy { icon("pie", circle(12f, 12f, 9f), "M12 3v9h9") }
    val Tag by lazy { icon("tag", "M3 12.6V4a1 1 0 0 1 1-1h8.6a1 1 0 0 1 0.7 0.3l7.4 7.4a1 1 0 0 1 0 1.4l-8.6 8.6a1 1 0 0 1-1.4 0l-7.4-7.4a1 1 0 0 1-0.3-0.7z", circle(7.5f, 7.5f, 1.5f)) }
    val Flag by lazy { icon("flag", "M5 21V4", "M5 4h12l-2.5 4.5L17 13H5") }
    val Receipt by lazy { icon("receipt", "M6 3h12v18l-3-2-3 2-3-2-3 2z", "M9 8h6M9 12h6M9 16h3") }
    val Grid by lazy { icon("grid", "M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z") }
    val Hash by lazy { icon("hash", "M5 9h15M4 15h15M10 3 8 21M16 3l-2 18") }
    val Message by lazy { icon("message", "M21 15a2 2 0 0 1-2 2H8l-5 4V6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z", "M8 9h8M8 13h5") }
    val Shield by lazy { icon("shield", "M12 3 4 6v6c0 5 3.5 8 8 9 4.5-1 8-4 8-9V6z", "m9 12 2 2 4-4") }
    val Palette by lazy { icon("palette", "M12 3a9 9 0 0 0 0 18c1.1 0 2-0.9 2-2 0-0.5-0.2-1-0.5-1.3-0.3-0.4-0.5-0.8-0.5-1.3 0-1.1 0.9-2 2-2h2.4a4.6 4.6 0 0 0 4.6-4.6C21 6 17 3 12 3z", circle(7.5f, 11f, 1f), circle(10.5f, 7f, 1f), circle(15.5f, 7.5f, 1f)) }
    val Heart by lazy { icon("heart", "M12 20s-7-4.4-9-9a4.5 4.5 0 0 1 9-3 4.5 4.5 0 0 1 9 3c-2 4.6-9 9-9 9z") }
    val Image by lazy { icon("image", "M4 5h16a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z", "m3 16 5-5 4 4 3-3 6 6", circle(15.5f, 9f, 1.5f)) }

    // Settings
    val Moon by lazy { icon("moon", "M20 14.5A8.5 8.5 0 0 1 9.5 4a8.5 8.5 0 1 0 10.5 10.5z") }
    val Pencil by lazy { icon("pencil", "M4 20l1-4.5L16.5 4a2 2 0 0 1 2.8 0l.7.7a2 2 0 0 1 0 2.8L8.5 19z", "M14.5 6l3.5 3.5") }
    val File by lazy { icon("file", "M13.5 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8.5z", "M13.5 3v5.5H19M9 13h6M9 17h4") }
    val CheckCircle by lazy { icon("check_circle", circle(12f, 12f, 9f), "m8.5 12.2 2.4 2.4 4.7-4.9") }
    val Laptop by lazy { icon("laptop", "M5 6a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v9H5z", "M2 19h20") }
    val Globe by lazy { icon("globe", circle(12f, 12f, 9f), "M3 12h18M12 3c3 2.6 4 5.6 4 9s-1 6.4-4 9c-3-2.6-4-5.6-4-9s1-6.4 4-9z") }
    val Smile by lazy { icon("smile", circle(12f, 12f, 9f), "M8.5 14.5a4.5 4.5 0 0 0 7 0M9 9.5h.01M15 9.5h.01") }

    // Things you pay for that have no logo
    val Flame by lazy { icon("flame", "M12 21a6.5 6.5 0 0 1-6.5-6.5c0-3 2-4.8 3-6.5.5 1.2 1.2 2 2 2.3C10 7.5 11 5 13.5 3c0 3.5 5 5.8 5 11.5A6.5 6.5 0 0 1 12 21z") }
    val Building by lazy { icon("building", "M5 21V5a1 1 0 0 1 1-1h7a1 1 0 0 1 1 1v16M14 10h4a1 1 0 0 1 1 1v10M3 21h18", "M8.5 8h2M8.5 12h2M8.5 16h2") }
    val Bottle by lazy { icon("bottle", "M10 3h4M10.5 3v3.5L8 10v9.5A1.5 1.5 0 0 0 9.5 21h5a1.5 1.5 0 0 0 1.5-1.5V10l-2.5-3.5V3", "M8 13.5h8") }
    val Newspaper by lazy { icon("newspaper", "M4 5h13v13a2 2 0 0 0 2 2H6a2 2 0 0 1-2-2zM17 9h3v9a2 2 0 0 1-1 2", "M7.5 9h6M7.5 12.5h6M7.5 16h3.5") }
    val Cap by lazy { icon("cap", "M2 9.5 12 5l10 4.5L12 14z", "M6.5 11.5V16c1.5 1.5 3.4 2.3 5.5 2.3s4-.8 5.5-2.3v-4.5M22 9.5V15") }
    val Drop by lazy { icon("drop", "M12 3s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11z", "M9.5 14.5a2.5 2.5 0 0 0 2 2.3") }

    /** An icon key guessed from a name someone typed. */
    fun guessKey(name: String): String = app.leftover.domain.IconKeys.guess(name)

    /** Looks up an icon by the key stored on categories and bills. */
    fun forKey(key: String): ImageVector = when (key) {
        "food" -> Food
        "coffee" -> Coffee
        "groceries" -> Groceries
        "transport" -> Transport
        "shopping" -> Shopping
        "fun" -> Fun
        "personal" -> Personal
        "snacks" -> Snacks
        "transfer" -> Transfer
        "moneyback" -> MoneyBack
        "income" -> Income
        "refund" -> Refund
        "bank" -> Bank
        "cash" -> Cash
        "card" -> Card
        "gym" -> Gym
        "tv" -> Tv
        "music" -> Music
        "phone" -> Phone
        "bolt" -> Bolt
        "wifi" -> Wifi
        "home" -> Home
        "calendar" -> Calendar
        "savings" -> Savings
        "receipt" -> Receipt
        "flame" -> Flame
        "building" -> Building
        "bottle" -> Bottle
        "newspaper" -> Newspaper
        "cap" -> Cap
        "drop" -> Drop
        "person" -> Person
        "trend" -> Trend
        "shield" -> Shield
        else -> Other
    }
}

/** The icon for each feature, by the label people see. Kept in one place so every screen uses the same one. */
object FeatureIcons {
    val tabs by lazy { linkedMapOf("Today" to LeftoverIcons.Home, "Money" to LeftoverIcons.Slip, "Plan" to LeftoverIcons.Pie, "People" to LeftoverIcons.People) }

    /** The open tab's icon, filled in. */
    val tabsSolid by lazy { mapOf("Today" to LeftoverIcons.HomeSolid, "Money" to LeftoverIcons.SlipSolid, "Plan" to LeftoverIcons.PieSolid, "People" to LeftoverIcons.PeopleSolid) }
    val planTabs by lazy { linkedMapOf("Budgets" to LeftoverIcons.Wallet, "Goals" to LeftoverIcons.Flag, "Bills" to LeftoverIcons.Receipt) }
    val rhythm by lazy {
        linkedMapOf(
            "Payday" to LeftoverIcons.Calendar, "Comes in" to LeftoverIcons.Income, "Bills and EMIs" to LeftoverIcons.Receipt,
            "Spending budget" to LeftoverIcons.Wallet, "Saving" to LeftoverIcons.Savings,
        )
    }
    /** The tiles at the top of Settings: the pages you'd open most. */
    val settingsTiles by lazy {
        linkedMapOf(
            "Accounts" to LeftoverIcons.Wallet, "Recurring" to LeftoverIcons.Repeat, "Goals" to LeftoverIcons.Target, "Categories" to LeftoverIcons.Grid,
            "Reports" to LeftoverIcons.Bars, "Trips" to LeftoverIcons.Flag,
        )
    }
    val settings by lazy {
        linkedMapOf(
            "Payday and income" to LeftoverIcons.Calendar, "Theme" to LeftoverIcons.Moon, "Colours" to LeftoverIcons.Palette, "Characters" to LeftoverIcons.Smile,
            "Notifications" to LeftoverIcons.Bell, "Voice language" to LeftoverIcons.Mic,
            "App lock" to LeftoverIcons.Lock, "Hide balance" to LeftoverIcons.EyeOff, "Permissions" to LeftoverIcons.Shield,
            "Sync" to LeftoverIcons.Transfer, "Web app" to LeftoverIcons.Laptop, "Rules and other apps" to LeftoverIcons.List, "Payment screenshots" to LeftoverIcons.Image, "Storage and backup" to LeftoverIcons.File,
            "Bring in your history" to LeftoverIcons.Import, "Delete all data" to LeftoverIcons.Trash,
            "How Leftover works" to LeftoverIcons.Cap, "Updates" to LeftoverIcons.Download, "Website" to LeftoverIcons.Globe, "About Leftover" to LeftoverIcons.Info,
        )
    }
}

/**
 * The picture on a category's tile, drawn by the phone's own emoji font. Only ones old enough for Android 8, so none
 * shows up as an empty box.
 */
object CategoryEmoji {
    fun forKey(key: String): String = when (key) {
        "food" -> "🍜"
        "coffee" -> "☕"
        "groceries" -> "🛒"
        "transport" -> "🚕"
        "shopping" -> "🛍️"
        "fun" -> "🎬"
        "personal" -> "💆"
        "snacks" -> "🍿"
        "transfer" -> "🔁"
        "moneyback" -> "💸"
        "income" -> "💰"
        "refund" -> "🔙"
        "bank" -> "🏦"
        "cash" -> "💵"
        "card" -> "💳"
        "gym" -> "🏋️"
        "tv" -> "📺"
        "music" -> "🎧"
        "phone" -> "📱"
        "bolt" -> "💡"
        "wifi" -> "📶"
        "home" -> "🏠"
        "calendar" -> "📅"
        "savings" -> "🐷"
        "receipt" -> "📃"
        "flame" -> "🔥"
        "building" -> "🏢"
        "bottle" -> "🥛"
        "newspaper" -> "📰"
        "cap" -> "🎓"
        "drop" -> "💧"
        "person" -> "👩"
        "trend" -> "📈"
        "shield" -> "🛡️"
        // One you picked yourself is stored as the emoji.
        else -> if ((key.firstOrNull()?.code ?: 0) > 0x2000) key else "📦"
    }
}
