package app.leftover.ui.components

import app.leftover.domain.Buddy

/** How a whole character moves while it does its own thing. */
internal enum class Move { SWAY, SQUASH, FLOAT, RATTLE, HOP, LEAN, ROLL, SWING }

/** How one part of the picture moves on its own. */
internal enum class Way { STILL, SWING, BOB, RISE, FALL, COIN, TWINKLE, PULSE, SPIN, FLICKER, SLIDE, PUFF, ORBIT, TOSS }

/**
 * Something that moves apart from the body: steam, a coin, a tail. Its [pieces] are drawn round [x], [y], which is also
 * what it turns and grows about. [far] is how far it goes, [times] how often in a turn, [late] how far into its round it starts.
 */
internal class Part(val pieces: List<Piece>, val way: Way, val x: Float, val y: Float, val far: Float = 6f, val times: Int = 2, val late: Float = 0f, val behind: Boolean = false)

/** What makes a character itself besides its shape: how it moves, what it holds, what goes on around it, and its shoes. */
internal class Look(val move: Move, val holds: List<Piece>? = null, val swing: Float = 9f, val parts: List<Part> = emptyList(), val glasses: Boolean = false, val face: Float = 1f)

/** Small things to hold or have floating about, each drawn round 0, 0. A held one sits in the hand, so it points up from there. */
internal object Props {
    private const val INK = 0xFF20251B
    private fun one(path: String, color: Long, line: Float = 0f, alpha: Float = 1f) = Piece(path, color, line, alpha)
    private fun disc(x: Float, y: Float, r: Float, color: Long, alpha: Float = 1f) =
        Piece("M${x - r} ${y}A$r $r 0 1 1 ${x + r} ${y}A$r $r 0 1 1 ${x - r} ${y}Z", color, alpha = alpha)

    val coin = listOf(disc(0f, 0f, 6.4f, 0xFFE0AC2C), disc(0f, 0f, 4.7f, 0xFFF9D865), one("M-2.2 -2.6H2.4M-2.2 -0.6H2.4M-1.4 -2.6C2 -2.6 2 1 -1.6 1L1.6 3.4", 0xFF8F6510, 1.1f))
    val steam = listOf(one("M0 6Q-4 2 0 -1T0 -8", 0xFFB4B9AB, 2.6f, 0.9f))
    val spark = listOf(one("M0 -5L1.4 -1.4L5 0L1.4 1.4L0 5L-1.4 1.4L-5 0L-1.4 -1.4Z", 0xFFB9DD45))
    val gold = listOf(one("M0 -5L1.4 -1.4L5 0L1.4 1.4L0 5L-1.4 1.4L-5 0L-1.4 -1.4Z", 0xFFF3C23F))
    val drop = listOf(one("M0 -5C2.6 -1.4 3.6 0.4 3.6 2A3.6 3.6 0 0 1 -3.6 2C-3.6 0.4 -2.6 -1.4 0 -5Z", 0xFF5AB0E6), one("M-1.6 1.6Q-1.4 3.2 0 3.6", 0xFFD3EEFC, 1f))
    val bubble = listOf(one("M-3.4 0A3.4 3.4 0 1 1 3.4 0A3.4 3.4 0 1 1 -3.4 0Z", 0xFF7CC6F2, 1.5f), disc(-1.1f, -1.2f, 0.8f, 0xFFD3EEFC))
    val puff = listOf(disc(0f, 0f, 4f, 0xFFC9CEC2), disc(4f, 1f, 3f, 0xFFC9CEC2), disc(-3.6f, 1.4f, 2.8f, 0xFFC9CEC2))
    val note = listOf(disc(-2f, 4f, 2.7f, 0xFF7C6BD6), one("M0.4 4V-5Q3 -4.6 4.6 -1.4", 0xFF7C6BD6, 1.7f))
    val heart = listOf(one("M0 5C-8 -1 -5 -6.4 -1.6 -5.4Q-0.4 -5 0 -3.6Q0.4 -5 1.6 -5.4C5 -6.4 8 -1 0 5Z", 0xFFEF6F7E))
    val flame = listOf(one("M0 -11Q7 -3 5 3Q3.4 7 0 7Q-3.4 7 -5 3Q-7 -3 0 -11Z", 0xFFF58A3C), one("M0 -4Q3.4 0 2.4 3.6Q1.6 6 0 6Q-1.6 6 -2.4 3.6Q-3.4 0 0 -4Z", 0xFFFFD75E))
    val pop = listOf(disc(-2f, 0f, 2.8f, 0xFFFFF3D0), disc(2f, -0.6f, 2.8f, 0xFFFFE7A8), disc(0f, 2f, 2.6f, 0xFFFFF9E6))
    val star = listOf(one("M0 -6.5L1.9 -2.2L6.6 -1.8L3 1.3L4.1 5.9L0 3.4L-4.1 5.9L-3 1.3L-6.6 -1.8L-1.9 -2.2Z", 0xFFF9C846))
    val wave = listOf(one("M0 -7Q5 0 0 7", 0xFF7C6BD6, 2.2f))
    val waveLeft = listOf(one("M0 -7Q-5 0 0 7", 0xFF7C6BD6, 2.2f))
    val plus = listOf(one("M-3.4 0H3.4M0 -3.4V3.4", 0xFF7E9C2E, 2.2f))
    val minus = listOf(one("M-3.4 0H3.4", 0xFFE5665A, 2.2f))
    val paper = listOf(one("M-6 -5H6V5H-6Z", 0xFFFFFFFF), one("M-3.6 -1.8H3.6M-3.6 1.4H1.4", 0xFFB9BDB0, 1.2f))
    val plane = listOf(one("M-7 1L7 -5L2 6L-0.6 1.8Z", 0xFFFFFFFF), one("M7 -5L-0.6 1.8L-1.6 5.6Z", 0xFF8FB6DB))

    // To hold
    val heldCoin = listOf(disc(0f, -9f, 7.4f, 0xFFE0AC2C), disc(0f, -9f, 5.6f, 0xFFF9D865), one("M-2.6 -12H2.8M-2.6 -9.6H2.8M-1.6 -12C2.4 -12 2.4 -7.8 -1.8 -7.8L1.8 -5", 0xFF8F6510, 1.2f))
    val biscuit = listOf(one("M-6 -20Q-6 -23 -3 -23H3Q6 -23 6 -20V-3Q6 0 3 0H-3Q-6 0 -6 -3Z", 0xFFE9B56B), one("M-3 -17.6H3M-3 -12.6H3M-3 -7.6H3", 0xFFB97C34, 1.5f))
    val pencil = listOf(one("M-2.6 -19H2.6V2L0 7L-2.6 2Z", 0xFFF3B93A), one("M-2.6 -19H2.6V-22.4Q2.6 -24 0 -24Q-2.6 -24 -2.6 -22.4Z", 0xFFEF7F6D), one("M-1.3 4.6L0 7L1.3 4.6Z", INK))
    val key = listOf(one("M0 -3V-13M0 -4.6H4M0 -8H3", 0xFFF3C23F, 2.8f), one("M-4.6 -17A4.6 4.6 0 1 1 4.6 -17A4.6 4.6 0 1 1 -4.6 -17Z", 0xFFF3C23F, 2.8f))
    val spoon = listOf(one("M0 2V-13", 0xFF9AA6A0, 2.8f), one("M-4 -18.4A4 5.2 0 1 1 4 -18.4A4 5.2 0 1 1 -4 -18.4Z", 0xFFBCC7C1))
    val fork = listOf(one("M0 2V-12M-3.6 -21V-15Q-3.6 -12 0 -12Q3.6 -12 3.6 -15V-21M0 -21V-12", 0xFF9AA6A0, 2.2f))
    val umbrella = listOf(one("M0 4V-22", 0xFF6B4A2B, 2.2f), one("M-15 -18Q-13 -32 0 -33Q13 -32 15 -18Q11.4 -21.6 7.6 -18Q3.8 -21.6 0 -18Q-3.8 -21.6 -7.6 -18Q-11.4 -21.6 -15 -18Z", 0xFFEF6F5E), one("M-7.6 -18Q-6 -30 0 -33Q6 -30 7.6 -18Q3.8 -21.6 0 -18Q-3.8 -21.6 -7.6 -18Z", 0xFFFFD9C8))
    val flag = listOf(one("M0 4V-23", 0xFF6B4A2B, 2.2f), one("M1 -23Q7 -26 13 -22.4V-12.6Q7 -16 1 -13Z", 0xFFB9DD45))
    val popper = listOf(one("M-4.4 1L0 -14L6 -9Z", 0xFF7C6BD6), one("M-2.8 -4L2.6 -1.6", 0xFFF9C846, 1.8f))
    val fan = listOf(one("M0 0L-10 -14Q0 -23 10 -14Z", 0xFFEF7F9A), one("M0 0L-4 -17M0 0L4 -17M0 0V-18", 0xFFFFD6E0, 1.2f))
    val brush = listOf(one("M0 3V-13", 0xFFB97C3E, 2.8f), one("M-3 -13H3L2 -20Q0 -25 -2 -20Z", 0xFF5AA3DB), one("M-3 -15.4V-12.2H3V-15.4Z", 0xFFC9D2D8))
    val stick = listOf(one("M0 3L1 -17", 0xFFB97C3E, 3f), disc(1f, -18.5f, 3f, 0xFFF6E3B4))
    val bucket = listOf(one("M-6.6 -8Q0 -19 6.6 -8", 0xFF87958E, 1.8f), one("M-7.4 -9H7.4L5.6 3H-5.6Z", 0xFFF3CB5B), one("M-7.4 -9H7.4V-6.4H-7.4Z", 0xFFDDA92F))
    val popcorn = listOf(disc(-4f, -13f, 3.6f, 0xFFFFF3D0), disc(4f, -13f, 3.6f, 0xFFFFE7A8), disc(0f, -15f, 4f, 0xFFFFF9E6), one("M-7.4 -12H7.4L5.4 3H-5.4Z", 0xFFFFFFFF), one("M-7.4 -12H-3.4L-2.6 3H-5.4ZM0.4 -12H4.2L3.2 3H0.4Z", 0xFFE5554B))
    val can = listOf(one("M-5 -8H6V2H-5Z", 0xFF5AA3DB), one("M-5 -4L-13 -10", 0xFF3E86BD, 2.4f), one("M6 -7Q12 -3 6 1", 0xFF3E86BD, 2f), one("M-15.4 -9L-11.4 -13", 0xFF3E86BD, 2.4f))
    val glass = listOf(one("M-5 -14H5L3.8 2H-3.8Z", 0xFFDDEFF2), one("M-4.6 -9H4.6L3.8 2H-3.8Z", 0xFFF9DF6A), one("M1 -6L4 -21H7.6", 0xFFEF6F5E, 1.7f))
    val list = listOf(one("M-6 -19H7V2H-6Z", 0xFFFFFFFF), one("M-3 -14.4H4M-3 -10H4M-3 -5.6H1.6", 0xFFB9BDB0, 1.4f), one("M-3 -1.6L-1.4 0L1.6 -3.2", 0xFF7E9C2E, 1.6f))
    val stamp = listOf(one("M-6 1H6V-3.4Q6 -5 4 -5H-4Q-6 -5 -6 -3.4Z", 0xFF7C4A2B), one("M-2 -5L-2.6 -12A3.6 3.6 0 1 1 2.6 -12L2 -5Z", 0xFFA9764A), one("M-6 1H6", 0xFFE5554B, 2f))
    val chilli = listOf(one("M-2 -2C-7 -8 -5 -16 1 -19C3 -12 5 -6 -2 -2Z", 0xFFE5483D), one("M1 -18Q1 -22 4.4 -23", 0xFF5E9A3C, 2.2f))
    val torch = listOf(one("M0 4V-9", 0xFF8C5A33, 3.4f), one("M0 -24Q7 -16 5 -11Q3.4 -8 0 -8Q-3.4 -8 -5 -11Q-7 -16 0 -24Z", 0xFFF58A3C), one("M0 -17Q3 -13.6 2.2 -10.8Q1.4 -9 0 -9Q-1.4 -9 -2.2 -10.8Q-3 -13.6 0 -17Z", 0xFFFFD75E))
    val compass = listOf(disc(0f, -9f, 8f, 0xFFDDA92F), disc(0f, -9f, 6f, 0xFFFFFDF2), one("M0 -14L1.8 -9H-1.8Z", 0xFFE5554B), one("M0 -4L1.8 -9H-1.8Z", 0xFF5B6B66))
    val gauge = listOf(disc(0f, -9f, 7.6f, 0xFF87958E), disc(0f, -9f, 5.6f, 0xFFFFFDF2), one("M0 -9L3 -12", 0xFFE5554B, 1.8f), one("M0 -1.4V2", 0xFF87958E, 3f))
    val phone = listOf(one("M-5.4 -18Q-5.4 -20 -3.4 -20H3.4Q5.4 -20 5.4 -18V0Q5.4 2 3.4 2H-3.4Q-5.4 2 -5.4 0Z", 0xFF2A302A), one("M-3.8 -17.4H3.8V-1H-3.8Z", 0xFFD6F478), one("M-1.8 -9.4L-0.4 -8L2 -10.8", 0xFF39540F, 1.5f))
    val marker = listOf(one("M-2.6 -17H2.6V0L0 4L-2.6 0Z", 0xFFE5554B), one("M-2.6 -17H2.6V-12H-2.6Z", 0xFFB33A30))
    val pin = listOf(one("M0 -20C5 -20 7.4 -16.6 7.4 -13C7.4 -8 0 0 0 0C0 0 -7.4 -8 -7.4 -13C-7.4 -16.6 -5 -20 0 -20Z", 0xFFE5554B), disc(0f, -13f, 2.7f, 0xFFFFFFFF))
}

/** Everyone's own look. */
internal object BuddyLooks {
    private fun steam(vararg at: Float, y: Float = 14f) = at.mapIndexed { i, x -> Part(Props.steam, Way.RISE, x, y, 13f, 2, i * 0.33f, behind = true) }
    private fun sparks(shape: List<Piece>, vararg at: Pair<Float, Float>) = at.mapIndexed { i, (x, y) -> Part(shape, Way.TWINKLE, x, y, 1f, 2, i * 0.3f) }

    fun of(buddy: Buddy): Look = all.getValue(buddy)

    private val all: Map<Buddy, Look> by lazy { mapOf(
        Buddy.PENNY to Look(Move.ROLL, parts = listOf(Part(Props.coin, Way.TOSS, 90f, 34f, 24f)) + sparks(Props.spark, 22f to 16f, 82f to 20f)),
        Buddy.GULLAK to Look(Move.SQUASH, parts = listOf(Part(Props.coin, Way.COIN, 50f, 9f, 24f, behind = true)) + sparks(Props.spark, 20f to 22f, 82f to 18f, 66f to 4f)),
        Buddy.NOTE to Look(Move.FLOAT, Props.phone, parts = listOf(Part(Props.heart, Way.RISE, 16f, 22f, 16f, 2), Part(Props.heart, Way.RISE, 84f, 18f, 14f, 2, 0.5f)), glasses = true),
        Buddy.BATUA to Look(Move.SQUASH, Props.heldCoin, 14f, listOf(
            Part(listOf(Piece("M-18 -12Q-18 -16 -14 -16H16Q20 -16 20 -12V14H-18Z", 0xFF9CCB6A), Piece("M-5 -5A5 5 0 1 1 5 -5A5 5 0 1 1 -5 -5Z", 0xFFD9F0BE)), Way.BOB, 48f, 22f, 7f, behind = true),
        ) + sparks(Props.gold, 18f to 22f, 84f to 16f)),
        Buddy.KHATA to Look(Move.LEAN, Props.pencil, 16f, listOf(Part(Props.paper, Way.BOB, 12f, 34f, 3f, 2), Part(Props.plus, Way.RISE, 88f, 20f, 12f)), glasses = true),
        Buddy.PARCHI to Look(Move.RATTLE, Props.stamp, 20f, listOf(Part(Props.paper, Way.RISE, 12f, 24f, 14f), Part(Props.spark, Way.TWINKLE, 88f, 16f))),
        Buddy.SWIPE to Look(Move.LEAN, null, parts = listOf(
            Part(listOf(Piece("M-8 0H8M-4 8H8M-10 16H6", 0xFFB4A7F0, 2.6f)), Way.SLIDE, 4f, 48f, 6f, 4),
        ) + sparks(Props.spark, 90f to 18f)),
        Buddy.TIJORI to Look(Move.SWAY, Props.key, 18f, listOf(
            Part(listOf(Piece("M-6.5 0A6.5 6.5 0 1 1 6.5 0A6.5 6.5 0 1 1 -6.5 0Z", 0xFF66798E), Piece("M0 -4.6V4.6M-4.6 0H4.6", 0xFFF3CB5B, 1.8f)), Way.SPIN, 50f, 35f),
        ) + sparks(Props.gold, 14f to 18f)),
        Buddy.HISAAB to Look(Move.SWAY, Props.pencil, 14f, listOf(
            Part(listOf(Piece("M-4.5 -3.5H4.5V3.5H-4.5Z", 0xFFFFF3B0)), Way.TWINKLE, 34.5f, 57.5f, late = 0f), Part(listOf(Piece("M-4.5 -3.5H4.5V3.5H-4.5Z", 0xFFFFF3B0)), Way.TWINKLE, 50f, 69f, late = 0.35f),
            Part(listOf(Piece("M-4.5 -3.5H4.5V3.5H-4.5Z", 0xFFFFF3B0)), Way.TWINKLE, 65.5f, 57.5f, late = 0.65f),
            Part(Props.plus, Way.RISE, 14f, 26f, 16f), Part(Props.minus, Way.RISE, 88f, 18f, 14f, late = 0.5f),
        ), face = 0.82f),
        Buddy.CHITTHI to Look(Move.FLOAT, null, parts = listOf(
            Part(listOf(Piece("M0 0Q-16 -16 -20 2Q-14 8 0 8Z", 0xFFFFFFFF), Piece("M-3 5Q-12 3 -17 1", 0xFFEED09A, 1.6f)), Way.SWING, 16f, 40f, 22f, 6, behind = true),
            Part(listOf(Piece("M0 0Q16 -16 20 2Q14 8 0 8Z", 0xFFFFFFFF), Piece("M3 5Q12 3 17 1", 0xFFEED09A, 1.6f)), Way.SWING, 84f, 40f, -22f, 6, behind = true),
            Part(Props.heart, Way.RISE, 50f, 14f, 14f, 2),
        ), face = 0.9f),
        Buddy.DABBA to Look(Move.SQUASH, Props.spoon, 16f, steam(34f, 50f, 66f, y = 8f)),
        Buddy.CUTTING to Look(Move.SWAY, Props.biscuit, -24f, steam(38f, 50f, 62f, y = 10f) + Part(listOf(Piece("M-19 0Q-9.5 -4 0 0T19 0", 0xFFF6D7B2, 2.4f)), Way.SLIDE, 50f, 34f, 1.6f, 2)),
        Buddy.SAMOSA to Look(Move.HOP, Props.chilli, 14f, steam(38f, 64f, y = 8f)),
        Buddy.PAV to Look(Move.SQUASH, Props.fork, 14f, steam(34f, 64f, y = 6f)),
        Buddy.LADDU to Look(Move.ROLL, Props.popper, 14f, sparks(Props.spark, 88f to 14f, 14f to 18f) + sparks(Props.gold, 98f to 30f, 50f to 4f) + Part(Props.heart, Way.TWINKLE, 6f, 38f, late = 0.6f)),
        Buddy.KULFI to Look(Move.SWAY, Props.fan, 22f, listOf(Part(Props.drop, Way.FALL, 29f, 52f, 34f, 1), Part(Props.drop, Way.FALL, 71f, 48f, 36f, 1, 0.5f))),
        Buddy.BHUTTA to Look(Move.SWAY, Props.umbrella, 5f, listOf(Part(Props.drop, Way.FALL, 8f, 4f, 78f, 3), Part(Props.drop, Way.FALL, 24f, -2f, 60f, 3, 0.4f), Part(Props.drop, Way.FALL, 60f, -4f, 14f, 3, 0.7f))),
        Buddy.MIRCHI to Look(Move.RATTLE, null, parts = listOf(Part(Props.flame, Way.FLICKER, 18f, 20f, 0.22f), Part(Props.flame, Way.FLICKER, 88f, 26f, 0.26f, late = 0.4f), Part(Props.puff, Way.PUFF, 90f, 60f, 10f)), face = 0.96f),
        Buddy.NIMBU to Look(Move.SQUASH, Props.glass, 10f, listOf(Part(Props.drop, Way.FALL, 14f, 34f, 46f, 2), Part(Props.gold, Way.TWINKLE, 22f, 14f))),
        Buddy.AAM to Look(Move.SWAY, null, parts = listOf(
            Part(listOf(Piece("M-5 0A5 5 0 1 1 5 0A5 5 0 1 1 -5 0Z", 0xFFFFD04A), Piece("M0 -8V-10.6M0 8V10.6M-8 0H-10.6M8 0H10.6M-5.6 -5.6L-7.4 -7.4M5.6 -5.6L7.4 -7.4M-5.6 5.6L-7.4 7.4M5.6 5.6L7.4 7.4", 0xFFFFC02E, 2f)), Way.SPIN, 14f, 16f),
        ) + sparks(Props.gold, 94f to 30f)),
        Buddy.NARIYAL to Look(Move.SWAY, Props.umbrella, 8f, listOf(Part(Props.bubble, Way.RISE, 42f, 20f, 16f), Part(Props.bubble, Way.RISE, 54f, 18f, 14f, late = 0.5f), Part(Props.star, Way.TWINKLE, 12f, 20f))),
        Buddy.JHOLA to Look(Move.SWAY, Props.list, 10f, listOf(
            Part(listOf(Piece("M-4 10L0 -8L4 10Z", 0xFFF58A3C), Piece("M0 -7Q-5 -13 -4 -16M0 -7V-17M0 -7Q5 -13 4 -16", 0xFF5E9A3C, 2.2f)), Way.BOB, 40f, 26f, 5f, behind = true),
            Part(listOf(Piece("M-7 0A7 7 0 1 1 7 0A7 7 0 1 1 -7 0Z", 0xFFE5554B)), Way.BOB, 60f, 28f, 5f, late = 0.5f, behind = true),
        )),
        Buddy.AUTO to Look(Move.RATTLE, null, parts = listOf(Part(Props.puff, Way.PUFF, 10f, 84f, -14f, 3), Part(Props.puff, Way.PUFF, 10f, 84f, -14f, 3, 0.5f), Part(Props.note, Way.RISE, 90f, 24f, 14f), Part(listOf(Piece("M-5 0A5 5 0 1 1 5 0A5 5 0 1 1 -5 0Z", 0xFFFFF8D8)), Way.TWINKLE, 75f, 71f, late = 0.3f)), face = 0.82f),
        Buddy.TIKAT to Look(Move.FLOAT, Props.popcorn, 8f, listOf(Part(Props.pop, Way.TOSS, 90f, 26f, 18f, 3), Part(Props.pop, Way.TOSS, 98f, 28f, 14f, 3, 0.45f), Part(Props.star, Way.TWINKLE, 14f, 16f))),
        Buddy.SAFAR to Look(Move.LEAN, Props.flag, 12f, listOf(Part(Props.plane, Way.ORBIT, 48f, 20f, 44f, 1))),
        Buddy.PATANG to Look(Move.FLOAT, null, parts = listOf(
            Part(listOf(Piece("M0 0Q-9 6 -1 12T0 24", 0xFF5546A8, 2f), Piece("M-1 9L-8 5V13ZM-1 9L6 5V13Z", 0xFFD6F478), Piece("M-2 19L-8 15.6V22.4ZM-2 19L4 15.6V22.4Z", 0xFFF49B6C)), Way.SWING, 50f, 86f, 16f, 4, behind = true),
            Part(listOf(Piece("M-7 0Q-3.6 -4 0 0Q3.6 -4 7 0", 0xFF8B9382, 1.8f)), Way.SLIDE, 14f, 20f, 7f, 1),
            Part(listOf(Piece("M-6 0Q-3 -3.4 0 0Q3 -3.4 6 0", 0xFF8B9382, 1.8f)), Way.SLIDE, 88f, 16f, -6f, 1, 0.3f),
        ), face = 0.92f),
        Buddy.NAKSHA to Look(Move.SWAY, Props.compass, 14f, listOf(Part(Props.pin, Way.BOB, 24f, 24f, 6f, 2), Part(Props.spark, Way.TWINKLE, 50f, 8f)), glasses = false),
        Buddy.DHOL to Look(Move.RATTLE, Props.stick, 26f, listOf(Part(Props.note, Way.RISE, 14f, 20f, 16f), Part(Props.note, Way.RISE, 86f, 14f, 14f, late = 0.5f), Part(listOf(Piece("M-22 0A22 5.4 0 1 1 22 0A22 5.4 0 1 1 -22 0Z", 0xFFFFFFFF, 1.6f)), Way.PULSE, 50f, 24.5f, 0.12f, 8))),
        Buddy.BIJLI to Look(Move.SWAY, null, parts = listOf(
            Part(listOf(Piece("M0 -42V-48M-30 -30L-35 -34M30 -30L35 -34M-41 0H-47M41 0H47", 0xFFF3C23F, 3f)), Way.PULSE, 50f, 44f, 0.07f, 3, behind = true),
            Part(listOf(Piece("M-36 0A36 36 0 1 1 36 0A36 36 0 1 1 -36 0Z", 0xFFFFE27A, alpha = 0.35f)), Way.PULSE, 50f, 40f, 0.08f, 3, behind = true),
        )),
        Buddy.BOOND to Look(Move.SQUASH, Props.bucket, 10f, listOf(Part(Props.drop, Way.TOSS, 12f, 46f, 22f, 2), Part(Props.drop, Way.TOSS, 88f, 40f, 20f, 2, 0.5f), Part(Props.bubble, Way.RISE, 26f, 22f, 14f))),
        Buddy.CYLINDER to Look(Move.RATTLE, Props.gauge, 10f, listOf(Part(Props.flame, Way.FLICKER, 50f, 6f, 0.2f), Part(Props.puff, Way.PUFF, 14f, 30f, -8f, 2))),
        Buddy.RING to Look(Move.RATTLE, null, parts = listOf(
            Part(Props.waveLeft, Way.PULSE, 16f, 28f, 0.25f, 4), Part(Props.waveLeft, Way.PULSE, 9f, 28f, 0.35f, 4, 0.2f), Part(Props.wave, Way.PULSE, 84f, 28f, 0.25f, 4), Part(Props.wave, Way.PULSE, 91f, 28f, 0.35f, 4, 0.2f),
        ), face = 0.94f),
        Buddy.GHADI to Look(Move.RATTLE, null, parts = listOf(
            Part(listOf(Piece("M0 -31.4L-2.6 -26.4H2.6Z", 0xFFD2513F)), Way.SPIN, 50f, 55f), Part(Props.waveLeft, Way.PULSE, 8f, 22f, 0.3f, 6), Part(Props.wave, Way.PULSE, 92f, 22f, 0.3f, 6),
        )),
        Buddy.PAUDHA to Look(Move.SWAY, Props.can, 18f, listOf(
            Part(listOf(Piece("M0 0Q-2 -18 -22 -18Q-22 0 0 0Z", 0xFF9BD06B)), Way.SWING, 50f, 40f, 9f, 2, behind = true), Part(listOf(Piece("M0 0Q3 -14 18 -13Q17 1 0 0Z", 0xFF7DB64A)), Way.SWING, 50f, 38f, -9f, 2, behind = true),
            Part(Props.drop, Way.FALL, 74f, 32f, 16f, 3), Part(Props.spark, Way.TWINKLE, 20f, 30f),
        ), face = 0.88f),
        Buddy.DIYA to Look(Move.SWAY, null, parts = listOf(
            Part(listOf(Piece("M0 -26Q12 -8 7 5Q4 12 0 12Q-4 12 -7 5Q-12 -8 0 -26Z", 0xFFFFB04A), Piece("M0 -10Q6 -1 4 6Q2.4 10 0 10Q-2.4 10 -4 6Q-6 -1 0 -10Z", 0xFFFFF0A8)), Way.FLICKER, 50f, 40f, 0.14f, 2),
            Part(Props.gold, Way.RISE, 32f, 26f, 18f), Part(Props.gold, Way.RISE, 68f, 24f, 18f, late = 0.5f),
        ), face = 0.88f),
        Buddy.POTLI to Look(Move.SQUASH, null, parts = listOf(Part(Props.coin, Way.TOSS, 36f, 14f, 22f, 2, behind = true), Part(Props.coin, Way.TOSS, 62f, 14f, 20f, 2, 0.5f, behind = true)) + sparks(Props.gold, 12f to 34f, 90f to 28f)),
        Buddy.KHOJI to Look(Move.LEAN, Props.list, 12f, listOf(
            Part(listOf(Piece("M-24 8Q-22 -8 0 -8Q22 -8 24 8Z", 0xFF9A7448), Piece("M-32 9Q0 2 32 9Q30 13 0 11Q-30 13 -32 9Z", 0xFF7A5934), Piece("M-23.4 4Q0 -2 23.4 4", 0xFFE5554B, 2.6f)), Way.BOB, 50f, 14f, 1.6f, 2),
        )),
        Buddy.PANCHANG to Look(Move.SWAY, Props.marker, 16f, listOf(
            Part(listOf(Piece("M-7 0A7 6 0 1 1 7 0A7 6 0 1 1 -7 0Z", 0xFFE5554B, 2.2f)), Way.PULSE, 66f, 74f, 0.14f, 3),
            Part(Props.paper, Way.PUFF, 16f, 22f, -8f, 2),
        ), face = 0.94f),
        Buddy.SEEDHI to Look(Move.SWAY, Props.flag, 12f, listOf(Part(Props.star, Way.BOB, 50f, 2f, 5f, 2)) + sparks(Props.spark, 14f to 24f, 88f to 16f), face = 0.92f),
        Buddy.TALA to Look(Move.SQUASH, Props.key, 22f, sparks(Props.gold, 16f to 24f, 86f to 18f)),
        Buddy.RANG to Look(Move.SWAY, Props.brush, 20f, listOf(
            Part(listOf(Piece("M-4 0A4 3.6 0 1 1 4 0A4 3.6 0 1 1 -4 0Z", 0xFFFF7B72)), Way.PULSE, 31f, 37f, 0.4f, 3), Part(listOf(Piece("M-4 0A4 3.6 0 1 1 4 0A4 3.6 0 1 1 -4 0Z", 0xFFFFE07A)), Way.PULSE, 45f, 29f, 0.4f, 3, 0.25f),
            Part(listOf(Piece("M-4 0A4 3.6 0 1 1 4 0A4 3.6 0 1 1 -4 0Z", 0xFFABDB72)), Way.PULSE, 60f, 29.5f, 0.4f, 3, 0.5f),
            Part(listOf(Piece("M-2.4 0A2.4 2.4 0 1 1 2.4 0A2.4 2.4 0 1 1 -2.4 0Z", 0xFF5AA3DB)), Way.TOSS, 92f, 24f, 12f, 3),
        )),
        Buddy.GHANTI to Look(Move.SWING, null, parts = listOf(Part(Props.waveLeft, Way.PULSE, 8f, 40f, 0.3f, 4), Part(Props.wave, Way.PULSE, 92f, 40f, 0.3f, 4), Part(Props.note, Way.RISE, 84f, 18f, 14f))),
        Buddy.JHADU to Look(Move.LEAN, null, parts = listOf(Part(Props.puff, Way.PUFF, 14f, 86f, -14f, 4), Part(Props.puff, Way.PUFF, 86f, 86f, 14f, 4, 0.5f), Part(Props.spark, Way.TWINKLE, 80f, 24f)), face = 0.92f),
        Buddy.NAL to Look(Move.SQUASH, null, parts = listOf(Part(Props.drop, Way.FALL, 78f, 80f, 14f, 3), Part(Props.bubble, Way.RISE, 20f, 26f, 16f), Part(Props.bubble, Way.RISE, 74f, 24f, 14f, late = 0.5f)), face = 0.92f),
    ) }
}
