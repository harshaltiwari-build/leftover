package app.leftover.ui.components

import app.leftover.domain.Buddy

/** One flat shape of a character, on a 100 by 100 square. A [line] wide outline when that's set, filled otherwise. */
internal class Piece(val path: String, val color: Long, val line: Float = 0f, val alpha: Float = 1f)

/** What's behind the arms, what's in front of them, and where the arms and face go. */
internal class BuddyBody(
    val feet: List<Piece>, val body: List<Piece>, val cheeks: List<Piece>,
    val limb: Long, val leftArm: Float, val rightArm: Float, val armY: Float,
    val leftEye: Float, val rightEye: Float, val eyeY: Float, val mouthY: Float,
)

/** Leftover's own characters. Drawn as shapes, so they stay sharp at any size and need no picture files. */
internal object BuddyArt {
    fun of(buddy: Buddy): BuddyBody = when (buddy) {
        Buddy.PENNY -> penny
        Buddy.DABBA -> dabba
        Buddy.GULLAK -> gullak
        Buddy.CUTTING -> cutting
        Buddy.NOTE -> note
        Buddy.BATUA -> batua
        Buddy.KHATA -> khata
        Buddy.PARCHI -> parchi
        Buddy.SWIPE -> swipe
        Buddy.TIJORI -> tijori
        Buddy.POTLI -> potli
        Buddy.SAMOSA -> samosa
        Buddy.NIMBU -> nimbu
        Buddy.KULFI -> kulfi
        Buddy.MIRCHI -> mirchi
        Buddy.AAM -> aam
        Buddy.LADDU -> laddu
        Buddy.PAV -> pav
        Buddy.BHUTTA -> bhutta
        Buddy.NARIYAL -> nariyal
        Buddy.AUTO -> auto
        Buddy.TIKAT -> tikat
        Buddy.SAFAR -> safar
        Buddy.PATANG -> patang
        Buddy.JHOLA -> jhola
        Buddy.BIJLI -> bijli
        Buddy.DIYA -> diya
        Buddy.BOOND -> boond
        Buddy.PAUDHA -> paudha
        Buddy.GHADI -> ghadi
        Buddy.RING -> ring
        Buddy.CYLINDER -> cylinder
        Buddy.NAKSHA -> naksha
        Buddy.KHOJI -> khoji
        Buddy.HISAAB -> hisaab
        Buddy.PANCHANG -> panchang
        Buddy.SEEDHI -> seedhi
        Buddy.CHITTHI -> chitthi
        Buddy.TALA -> tala
        Buddy.RANG -> rang
        Buddy.GHANTI -> ghanti
        Buddy.DHOL -> dhol
        Buddy.JHADU -> jhadu
        Buddy.NAL -> nal
    }

    private val penny by lazy {
        BuddyBody(
            listOf(
            Piece("M36 92Q35 86 41 86Q47 86 46 92Z", 0xFF8FB02E),
            Piece("M54 92Q53 86 59 86Q65 86 64 92Z", 0xFF8FB02E),
            ),
            listOf(
            Piece("M17 54.5A33 33 0 1 1 83 54.5A33 33 0 1 1 17 54.5Z", 0xFF9DBF34),
            Piece("M17 49.5A33 33 0 1 1 83 49.5A33 33 0 1 1 17 49.5Z", 0xFFD6F478),
            Piece("M22.5 49.5A27.5 27.5 0 1 1 77.5 49.5A27.5 27.5 0 1 1 22.5 49.5Z", 0xFFB4D64B, 2.2f),
            Piece("M25 38Q32 23 48 20", 0xFFF1FFC0, 4f),
            ),
            listOf(
            Piece("M29 55A4 2.5 0 1 1 37 55A4 2.5 0 1 1 29 55Z", 0xFFF2A07B, alpha = 0.7f),
            Piece("M63 55A4 2.5 0 1 1 71 55A4 2.5 0 1 1 63 55Z", 0xFFF2A07B, alpha = 0.7f),
            ),
            limb = 0xFFA9CC3F, leftArm = 23f, rightArm = 77f, armY = 58f, leftEye = 40f, rightEye = 60f, eyeY = 46f, mouthY = 53f,
        )
    }

    private val dabba by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF5E6B53),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF5E6B53),
            ),
            listOf(
            Piece("M34 21Q34 9 50 9Q66 9 66 21", 0xFF7C8A70, 4.5f),
            Piece("M21 40H79V80Q79 90 69 90H31Q21 90 21 80Z", 0xFFE4DDFB),
            Piece("M73.5 40H79V80Q79 90 69 90H65Q73.5 88 73.5 80Z", 0xFFCBC0F2),
            Piece("M21 74H79V80Q79 90 69 90H31Q21 90 21 80Z", 0xFFCBC0F2),
            Piece("M18 33Q18 20 31 20H69Q82 20 82 33V38Q82 42 78 42H22Q18 42 18 38Z", 0xFFD6F478),
            Piece("M18 36H82V38Q82 42 78 42H22Q18 42 18 38Z", 0xFFB4D64B),
            Piece("M26 27Q28 24.5 33 24.5H45", 0xFFF6FFD2, 3f),
            Piece("M46 35.5H54V46Q54 48 52 48H48Q46 48 46 46Z", 0xFF20251B),
            ),
            listOf(
            Piece("M26.5 65A4 2.5 0 1 1 34.5 65A4 2.5 0 1 1 26.5 65Z", 0xFFF2A07B, alpha = 0.7f),
            Piece("M65.5 65A4 2.5 0 1 1 73.5 65A4 2.5 0 1 1 65.5 65Z", 0xFFF2A07B, alpha = 0.7f),
            ),
            limb = 0xFF7C8A70, leftArm = 22f, rightArm = 78f, armY = 62f, leftEye = 38f, rightEye = 62f, eyeY = 57f, mouthY = 62f,
        )
    }

    private val gullak by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF8E4527),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF8E4527),
            ),
            listOf(
            Piece("M50 24C72 24 83 41 83 59C83 79 69 91 50 91C31 91 17 79 17 59C17 41 28 24 50 24Z", 0xFFD97B4F),
            Piece("M66 28C77 34 83 46 83 59C83 79 69 91 50 91C46 91 42 90.5 38.5 89.3C60 88 73 76 73 57C73 45 71 35 66 28Z", 0xFFBF6239),
            Piece("M40 14Q40 10 44 10H56Q60 10 60 14Q60 18 58 20Q59 25 63 27Q50 32 37 27Q41 25 42 20Q40 18 40 14Z", 0xFFBF6239),
            Piece("M40 13.5Q40 10 44 10H56Q60 10 60 13.5Q50 17 40 13.5Z", 0xFFE8936A),
            Piece("M40.5 33H59.5A2.5 2.5 0 0 1 59.5 38H40.5A2.5 2.5 0 0 1 40.5 33Z", 0xFF20251B),
            Piece("M24 50Q27 39 34 34", 0xFFF0A784, 4f),
            Piece("M20 74Q26 79 32 74T44 74T56 74T68 74T80 74", 0xFFF6E3B4, 2.4f),
            ),
            listOf(
            Piece("M27 60A4 2.5 0 1 1 35 60A4 2.5 0 1 1 27 60Z", 0xFFF7B79A, alpha = 0.9f),
            Piece("M65 60A4 2.5 0 1 1 73 60A4 2.5 0 1 1 65 60Z", 0xFFF7B79A, alpha = 0.9f),
            ),
            limb = 0xFFB85F38, leftArm = 20f, rightArm = 80f, armY = 62f, leftEye = 39f, rightEye = 61f, eyeY = 51f, mouthY = 57f,
        )
    }

    private val cutting by lazy {
        BuddyBody(
            listOf(
            Piece("M38 94Q37 88 43 88Q49 88 48 94Z", 0xFF7A4A2B),
            Piece("M52 94Q51 88 57 88Q63 88 62 94Z", 0xFF7A4A2B),
            ),
            listOf(
            Piece("M42 14Q38 9 42 4M56 14Q52 8 57 3", 0xFFB9BDB0, 3f),
            Piece("M25 22H75L69 84Q68.5 91 62 91H38Q31.5 91 31 84Z", 0xFFE9F2EE),
            Piece("M27.3 33H72.7L68 82Q67.5 88 62 88H38Q32.5 88 32 82Z", 0xFFD9985A),
            Piece("M63.5 33H72.7L68 82Q67.5 88 62 88H55Q60.5 88 61 82Z", 0xFFC27F42),
            Piece("M27.4 33.5A22.6 4 0 1 1 72.6 33.5A22.6 4 0 1 1 27.4 33.5Z", 0xFFEDBE8C),
            Piece("M25 22Q50 28 75 22L74.5 27Q50 32 25.5 27Z", 0xFFFFFFFF, alpha = 0.75f),
            Piece("M33 42L35.5 76", 0xFFF3CFA6, 3.4f),
            ),
            listOf(
            Piece("M30.7 60A3.8 2.4 0 1 1 38.3 60A3.8 2.4 0 1 1 30.7 60Z", 0xFFF2A07B),
            Piece("M61.7 60A3.8 2.4 0 1 1 69.3 60A3.8 2.4 0 1 1 61.7 60Z", 0xFFF2A07B),
            ),
            limb = 0xFFA8693C, leftArm = 29f, rightArm = 71f, armY = 60f, leftEye = 41f, rightEye = 59f, eyeY = 51f, mouthY = 57f,
        )
    }

    private val note by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF5C7FA6),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF5C7FA6),
            ),
            listOf(
            Piece("M20 28Q20 22 26 22H66L80 36V84Q80 90 74 90H26Q20 90 20 84Z", 0xFFCFE4F7),
            Piece("M66 22L80 36H70Q66 36 66 32Z", 0xFF8FB6DB),
            Piece("M74.5 36H80V84Q80 90 74 90H68Q74.5 90 74.5 84Z", 0xFFB4D2EE),
            Piece("M27 77H49M27 82H41", 0xFFA9CBEA, 2.4f),
            Piece("M27 29.5H39M27 35H39M28 29.5C38 29.5 38 40.5 28 40.5L37 48", 0xFF5C7FA6, 2.6f),
            ),
            listOf(
            Piece("M27.5 68A4 2.5 0 1 1 35.5 68A4 2.5 0 1 1 27.5 68Z", 0xFFF2A07B, alpha = 0.7f),
            Piece("M64.5 68A4 2.5 0 1 1 72.5 68A4 2.5 0 1 1 64.5 68Z", 0xFFF2A07B, alpha = 0.7f),
            ),
            limb = 0xFF86AACF, leftArm = 20f, rightArm = 80f, armY = 60f, leftEye = 39f, rightEye = 61f, eyeY = 59f, mouthY = 65f,
        )
    }

    private val batua by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF5F3B22),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF5F3B22),
            ),
            listOf(
            Piece("M27 38V20Q27 15 32 15H67Q72 15 72 20V38Z", 0xFFB7DB8C),
            Piece("M34 22H62", 0xFF8DB860, 2.4f),
            Piece("M18 42Q18 32 28 32H72Q82 32 82 42V80Q82 90 72 90H28Q18 90 18 80Z", 0xFFB47A50),
            Piece("M77 34Q82 36 82 42V80Q82 90 72 90H69Q77 88 77 80Z", 0xFF96603B),
            Piece("M18 42Q18 32 28 32H72Q82 32 82 42V45Q50 57 18 45Z", 0xFF96603B),
            Piece("M45.4 50A4.6 4.6 0 1 1 54.6 50A4.6 4.6 0 1 1 45.4 50Z", 0xFFF3CB5B),
            Piece("M26 38H44", 0xFFC99A72, 2.6f),
            ),
            listOf(
            Piece("M28 72A4 2.5 0 1 1 36 72A4 2.5 0 1 1 28 72Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 72A4 2.5 0 1 1 72 72A4 2.5 0 1 1 64 72Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFF96603B, leftArm = 20f, rightArm = 80f, armY = 66f, leftEye = 40f, rightEye = 60f, eyeY = 64f, mouthY = 70f,
        )
    }

    private val khata by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF6E2620),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF6E2620),
            ),
            listOf(
            Piece("M22 24Q22 16 30 16H72Q80 16 80 24V82Q80 90 72 90H30Q22 90 22 82Z", 0xFFD9564B),
            Piece("M22 24Q22 16 30 16H33V90H30Q22 90 22 82Z", 0xFFA93D35),
            Piece("M76 17Q80 19 80 24V82Q80 87 76 89Z", 0xFFF6E3B4),
            Piece("M42 24H68Q70 24 70 26V36Q70 38 68 38H42Q40 38 40 36V26Q40 24 42 24Z", 0xFFF6E3B4),
            Piece("M45 29H64M45 33.5H57", 0xFFA93D35, 2f),
            ),
            listOf(
            Piece("M30 64A4 2.5 0 1 1 38 64A4 2.5 0 1 1 30 64Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 64A4 2.5 0 1 1 72 64A4 2.5 0 1 1 64 64Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFA93D35, leftArm = 23f, rightArm = 79f, armY = 62f, leftEye = 42f, rightEye = 60f, eyeY = 56f, mouthY = 62f,
        )
    }

    private val parchi by lazy {
        BuddyBody(
            listOf(
            Piece("M36 93Q35 87 41 87Q47 87 46 93Z", 0xFFB4663F),
            Piece("M54 93Q53 87 59 87Q65 87 64 93Z", 0xFFB4663F),
            ),
            listOf(
            Piece("M24 18Q24 12 30 12H70Q76 12 76 18V85L69.5 91L63 85L56.5 91L50 85L43.5 91L37 85L30.5 91L24 85Z", 0xFFFFDCC6),
            Piece("M71 12.2Q76 13 76 18V85L71 89.5Z", 0xFFF4BD9C),
            Piece("M32 22H54M32 29H46", 0xFFD98A63, 2.4f),
            Piece("M62 22H65M62 29H65", 0xFFD98A63, 2.4f),
            Piece("M32 36H65", 0xFFF4BD9C, 2f),
            ),
            listOf(
            Piece("M28 60A4 2.5 0 1 1 36 60A4 2.5 0 1 1 28 60Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 60A4 2.5 0 1 1 72 60A4 2.5 0 1 1 64 60Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFE09A74, leftArm = 26f, rightArm = 74f, armY = 60f, leftEye = 40f, rightEye = 60f, eyeY = 52f, mouthY = 58f,
        )
    }

    private val swipe by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF4D3E99),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF4D3E99),
            ),
            listOf(
            Piece("M14 34Q14 26 22 26H78Q86 26 86 34V82Q86 90 78 90H22Q14 90 14 82Z", 0xFF8E7CE0),
            Piece("M81 27Q86 29 86 34V82Q86 90 78 90H74Q81 88 81 80Z", 0xFF7462C8),
            Piece("M14 36H86V46H14Z", 0xFF20251B),
            Piece("M23 74H31Q33 74 33 76V81Q33 83 31 83H23Q21 83 21 81V76Q21 74 23 74Z", 0xFFF3CB5B),
            Piece("M66 83H75", 0xFFCFC6F7, 2.4f),
            Piece("M20 31H34", 0xFFB4A7F0, 2.4f),
            ),
            listOf(
            Piece("M28 67A4 2.5 0 1 1 36 67A4 2.5 0 1 1 28 67Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 67A4 2.5 0 1 1 72 67A4 2.5 0 1 1 64 67Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFF7462C8, leftArm = 16f, rightArm = 84f, armY = 64f, leftEye = 40f, rightEye = 60f, eyeY = 59f, mouthY = 65f,
        )
    }

    private val tijori by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF46566A),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF46566A),
            ),
            listOf(
            Piece("M18 28Q18 18 28 18H72Q82 18 82 28V80Q82 90 72 90H28Q18 90 18 80Z", 0xFF7F93A8),
            Piece("M77 20Q82 22 82 28V80Q82 90 72 90H69Q77 88 77 80Z", 0xFF66798E),
            Piece("M25 32Q25 25 32 25H68Q75 25 75 32V76Q75 83 68 83H32Q25 83 25 76Z", 0xFFA9BBCD),
            Piece("M43.5 35A6.5 6.5 0 1 1 56.5 35A6.5 6.5 0 1 1 43.5 35Z", 0xFF66798E),
            Piece("M47.4 35A2.6 2.6 0 1 1 52.6 35A2.6 2.6 0 1 1 47.4 35Z", 0xFFF3CB5B),
            Piece("M50 31V28.5M46.5 37L44.5 38.5M53.5 37L55.5 38.5", 0xFFF3CB5B, 1.8f),
            Piece("M30 40V32Q30 30 32 30H38", 0xFFD3DFEA, 2.6f),
            ),
            listOf(
            Piece("M28 63A4 2.5 0 1 1 36 63A4 2.5 0 1 1 28 63Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 63A4 2.5 0 1 1 72 63A4 2.5 0 1 1 64 63Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFF66798E, leftArm = 20f, rightArm = 80f, armY = 62f, leftEye = 40f, rightEye = 60f, eyeY = 55f, mouthY = 61f,
        )
    }

    private val potli by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF7B2A50),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF7B2A50),
            ),
            listOf(
            Piece("M33 38Q22 20 35 14Q42 20 50 11Q58 20 65 14Q78 20 67 38Z", 0xFFE27BAA),
            Piece("M50 34C70 36 84 54 84 70C84 84 72 91 50 91C28 91 16 84 16 70C16 54 30 36 50 34Z", 0xFFC9528A),
            Piece("M66 39C78 46 84 59 84 70C84 84 72 91 50 91C46 91 42 90.7 39 90.2C62 89 75 80 75 66C75 55 72 46 66 39Z", 0xFFA93C6F),
            Piece("M35 36Q50 42 65 36", 0xFFF3CB5B, 5f),
            Piece("M22 79Q29 84 36 80T50 81T64 80T78 79", 0xFFF3CB5B, 2.4f),
            Piece("M26 58Q30 49 36 45", 0xFFE89BC0, 4f),
            ),
            listOf(
            Piece("M28 67A4 2.5 0 1 1 36 67A4 2.5 0 1 1 28 67Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 67A4 2.5 0 1 1 72 67A4 2.5 0 1 1 64 67Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFA93C6F, leftArm = 20f, rightArm = 80f, armY = 66f, leftEye = 40f, rightEye = 60f, eyeY = 59f, mouthY = 65f,
        )
    }

    private val samosa by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF8A5518),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF8A5518),
            ),
            listOf(
            Piece("M50 12Q55 12 58 18L86 78Q91 90 78 90H22Q9 90 14 78L42 18Q45 12 50 12Z", 0xFFE3A549),
            Piece("M58 18L86 78Q91 90 78 90H62Q76 88 72 76L50 12Q55 12 58 18Z", 0xFFC98731),
            Piece("M20 84Q25 79 30 84T40 84T50 84T60 84T70 84T80 84", 0xFFF6D08B, 3f),
            Piece("M34 47L43 28", 0xFFF6CD84, 4f),
            ),
            listOf(
            Piece("M28 65A4 2.5 0 1 1 36 65A4 2.5 0 1 1 28 65Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 65A4 2.5 0 1 1 72 65A4 2.5 0 1 1 64 65Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFB97727, leftArm = 28f, rightArm = 72f, armY = 52f, leftEye = 40f, rightEye = 60f, eyeY = 57f, mouthY = 63f,
        )
    }

    private val nimbu by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFFA3861A),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFFA3861A),
            ),
            listOf(
            Piece("M43 24Q50 10 57 24Z", 0xFFD9BC2E),
            Piece("M54 17Q64 3 79 9Q72 23 54 17Z", 0xFF7FB548),
            Piece("M50 20C71 20 84 36 84 55C84 76 70 90 50 90C30 90 16 76 16 55C16 36 29 20 50 20Z", 0xFFF7DE55),
            Piece("M66 24C78 31 84 43 84 55C84 76 70 90 50 90C46 90 42.5 89.5 39 88.5C61 87 74 73 74 53C74 41 71 31 66 24Z", 0xFFE3C233),
            Piece("M25 47Q28 35 37 29", 0xFFFFF3AE, 4f),
            Piece("M28.6 72A1.4 1.4 0 1 1 31.4 72A1.4 1.4 0 1 1 28.6 72Z", 0xFFD9BC2E),
            Piece("M62.6 80A1.4 1.4 0 1 1 65.4 80A1.4 1.4 0 1 1 62.6 80Z", 0xFFD9BC2E),
            Piece("M36.6 80A1.4 1.4 0 1 1 39.4 80A1.4 1.4 0 1 1 36.6 80Z", 0xFFD9BC2E),
            ),
            listOf(
            Piece("M28 58A4 2.5 0 1 1 36 58A4 2.5 0 1 1 28 58Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 58A4 2.5 0 1 1 72 58A4 2.5 0 1 1 64 58Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFCBAA26, leftArm = 20f, rightArm = 80f, armY = 62f, leftEye = 40f, rightEye = 60f, eyeY = 50f, mouthY = 56f,
        )
    }

    private val kulfi by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF76923F),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF76923F),
            ),
            listOf(
            Piece("M45 4Q50 2 55 4V28H45Z", 0xFFD9A867),
            Piece("M26 40Q26 18 50 18Q74 18 74 40V80Q74 90 64 90H36Q26 90 26 80Z", 0xFFD3E6A4),
            Piece("M68 26Q74 31 74 40V80Q74 90 64 90H60Q68 88 68 80Z", 0xFFB7D07E),
            Piece("M26 40Q26 18 50 18Q74 18 74 40V44Q71 50 67 44Q63 38 59 44Q55 51 50 44Q46 38 42 44Q38 51 34 44Q30 39 26 45Z", 0xFFF4B95A),
            Piece("M34 30Q38 25 45 24", 0xFFFBDCA0, 3.6f),
            Piece("M34 78L37 80M62 75L65 73M46 83L49 82", 0xFF7FA545, 2.6f),
            ),
            listOf(
            Piece("M28 65A4 2.5 0 1 1 36 65A4 2.5 0 1 1 28 65Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 65A4 2.5 0 1 1 72 65A4 2.5 0 1 1 64 65Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFA5C168, leftArm = 28f, rightArm = 72f, armY = 66f, leftEye = 40f, rightEye = 60f, eyeY = 57f, mouthY = 63f,
        )
    }

    private val mirchi by lazy {
        BuddyBody(
            listOf(
            Piece("M34 93Q33 87 39 87Q45 87 44 93Z", 0xFF8C1F1A),
            Piece("M46 93Q45 87 51 87Q57 87 56 93Z", 0xFF8C1F1A),
            ),
            listOf(
            Piece("M52 22Q50 10 60 6", 0xFF5E9A3C, 5f),
            Piece("M50 18C72 18 80 34 78 52C76 74 62 90 38 92Q31 92 34 86C40 78 34 72 28 62C16 40 28 18 50 18Z", 0xFFE5483D),
            Piece("M66 22C77 28 80 40 78 52C76 74 62 90 38 92Q34 92 33.5 89.5C56 86 69 70 70 48C70.5 37 69.5 29 66 22Z", 0xFFC2332B),
            Piece("M28 28Q34 14 50 14Q68 14 73 28Q66 34 60 27Q55 34 49 27Q43 34 38 27Q33 33 28 28Z", 0xFF6FAE48),
            Piece("M29 48Q28 42 30 37", 0xFFF79086, 4f),
            ),
            listOf(
            Piece("M29 54A4 2.5 0 1 1 37 54A4 2.5 0 1 1 29 54Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M63 54A4 2.5 0 1 1 71 54A4 2.5 0 1 1 63 54Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFC2332B, leftArm = 26f, rightArm = 76f, armY = 58f, leftEye = 41f, rightEye = 59f, eyeY = 46f, mouthY = 52f,
        )
    }

    private val aam by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF9C5A17),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF9C5A17),
            ),
            listOf(
            Piece("M58 20Q56 11 62 7", 0xFF8A5A2E, 4f),
            Piece("M62 13Q74 1 88 10Q78 24 62 13Z", 0xFF7FB548),
            Piece("M58 18C78 20 87 40 84 60C81 80 66 91 47 90C28 89 15 76 16 58C17 40 36 16 58 18Z", 0xFFF9B13F),
            Piece("M58 18C78 20 87 40 84 60C81 80 66 91 47 90C44 90 41 89.5 38.5 88.7C60 86 73 72 74 52C74.5 38 70 25 62 18.6Z", 0xFFEE8D34),
            Piece("M58 18C70 19 78 27 82 37C74 34 64 28 58 18Z", 0xFFE9573F, alpha = 0.75f),
            Piece("M25 52Q29 38 40 29", 0xFFFFDD8E, 4f),
            ),
            listOf(
            Piece("M28 60A4 2.5 0 1 1 36 60A4 2.5 0 1 1 28 60Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 60A4 2.5 0 1 1 72 60A4 2.5 0 1 1 64 60Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFE08A2B, leftArm = 20f, rightArm = 81f, armY = 64f, leftEye = 40f, rightEye = 60f, eyeY = 52f, mouthY = 58f,
        )
    }

    private val laddu by lazy {
        BuddyBody(
            listOf(
            Piece("M36 95Q35 89 41 89Q47 89 46 95Z", 0xFF8A7BC4),
            Piece("M54 95Q53 89 59 89Q65 89 64 95Z", 0xFF8A7BC4),
            ),
            listOf(
            Piece("M50 16C70 16 83 31 83 50C83 70 70 83 50 83C30 83 17 70 17 50C17 31 30 16 50 16Z", 0xFFF5A833),
            Piece("M66 21C77 28 83 38 83 50C83 70 70 83 50 83C46 83 43 82.5 40 81.7C61 79 73 66 73 47C73 36 70.5 28 66 21Z", 0xFFDD8820),
            Piece("M30.6 31A2.4 2.4 0 1 1 35.4 31A2.4 2.4 0 1 1 30.6 31Z", 0xFFFFD07A),
            Piece("M44 25A2 2 0 1 1 48 25A2 2 0 1 1 44 25Z", 0xFFFFD07A),
            Piece("M57.6 28A2.4 2.4 0 1 1 62.4 28A2.4 2.4 0 1 1 57.6 28Z", 0xFFC97514),
            Piece("M66 41A2 2 0 1 1 70 41A2 2 0 1 1 66 41Z", 0xFFC97514),
            Piece("M25.2 43A1.8 1.8 0 1 1 28.8 43A1.8 1.8 0 1 1 25.2 43Z", 0xFFC97514),
            Piece("M38.4 36A1.6 1.6 0 1 1 41.6 36A1.6 1.6 0 1 1 38.4 36Z", 0xFFC97514),
            Piece("M14 70L20 65L26 70L32 65L38 70L44 65L50 70L56 65L62 70L68 65L74 70L80 65L86 70L78 87Q77 91 72 91H28Q23 91 22 87Z", 0xFFE4DDFB),
            Piece("M75 69L80 65L86 70L78 87Q77 91 72 91H66Q71 90 72 86Z", 0xFFCBC0F2),
            Piece("M32 74L35 84M50 75V84M68 74L65 84", 0xFFCBC0F2, 2.4f),
            ),
            listOf(
            Piece("M28 55A4 2.5 0 1 1 36 55A4 2.5 0 1 1 28 55Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 55A4 2.5 0 1 1 72 55A4 2.5 0 1 1 64 55Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFC97514, leftArm = 20f, rightArm = 80f, armY = 60f, leftEye = 40f, rightEye = 60f, eyeY = 47f, mouthY = 53f,
        )
    }

    private val pav by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF8F5A23),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF8F5A23),
            ),
            listOf(
            Piece("M14 46Q14 14 50 14Q86 14 86 46Q86 52 80 52H20Q14 52 14 46Z", 0xFFE0A45C),
            Piece("M74 21Q86 29 86 46Q86 52 80 52H70Q78 46 74 21Z", 0xFFC98841),
            Piece("M27 33Q32 25 42 22", 0xFFF5CC93, 4f),
            Piece("M12 56Q18 50 24 55T36 55T48 55T60 55T72 55T84 54Q92 56 86 62H14Q9 61 12 56Z", 0xFF7DB64A),
            Piece("M16 60H84Q86 68 80 70H20Q14 68 16 60Z", 0xFFD9702F),
            Piece("M16 68H84V78Q84 90 72 90H28Q16 90 16 78Z", 0xFFEDBB78),
            Piece("M78 68H84V78Q84 90 72 90H67Q78 88 78 78Z", 0xFFD49A51),
            ),
            listOf(
            Piece("M28 44A4 2.5 0 1 1 36 44A4 2.5 0 1 1 28 44Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 44A4 2.5 0 1 1 72 44A4 2.5 0 1 1 64 44Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFC98841, leftArm = 18f, rightArm = 82f, armY = 74f, leftEye = 40f, rightEye = 60f, eyeY = 36f, mouthY = 42f,
        )
    }

    private val bhutta by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF4B7A2A),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF4B7A2A),
            ),
            listOf(
            Piece("M50 8C66 8 73 26 73 48C73 72 66 91 50 91C34 91 27 72 27 48C27 26 34 8 50 8Z", 0xFFF8D34C),
            Piece("M39.7 19A2.3 2.3 0 1 1 44.3 19A2.3 2.3 0 1 1 39.7 19Z", 0xFFE3B32C),
            Piece("M47.7 17A2.3 2.3 0 1 1 52.3 17A2.3 2.3 0 1 1 47.7 17Z", 0xFFE3B32C),
            Piece("M55.7 19A2.3 2.3 0 1 1 60.3 19A2.3 2.3 0 1 1 55.7 19Z", 0xFFE3B32C),
            Piece("M33.7 29A2.3 2.3 0 1 1 38.3 29A2.3 2.3 0 1 1 33.7 29Z", 0xFFE3B32C),
            Piece("M41.7 28A2.3 2.3 0 1 1 46.3 28A2.3 2.3 0 1 1 41.7 28Z", 0xFFE3B32C),
            Piece("M53.7 28A2.3 2.3 0 1 1 58.3 28A2.3 2.3 0 1 1 53.7 28Z", 0xFFE3B32C),
            Piece("M61.7 29A2.3 2.3 0 1 1 66.3 29A2.3 2.3 0 1 1 61.7 29Z", 0xFFE3B32C),
            Piece("M30.7 40A2.3 2.3 0 1 1 35.3 40A2.3 2.3 0 1 1 30.7 40Z", 0xFFE3B32C),
            Piece("M64.7 40A2.3 2.3 0 1 1 69.3 40A2.3 2.3 0 1 1 64.7 40Z", 0xFFE3B32C),
            Piece("M40.7 69A2.3 2.3 0 1 1 45.3 69A2.3 2.3 0 1 1 40.7 69Z", 0xFFE3B32C),
            Piece("M47.7 70A2.3 2.3 0 1 1 52.3 70A2.3 2.3 0 1 1 47.7 70Z", 0xFFE3B32C),
            Piece("M54.7 69A2.3 2.3 0 1 1 59.3 69A2.3 2.3 0 1 1 54.7 69Z", 0xFFE3B32C),
            Piece("M30 91C10 84 8 62 18 44C22 56 28 62 36 66C44 72 46 84 42 91Z", 0xFF86BE57),
            Piece("M70 91C90 84 92 62 82 44C78 56 72 62 64 66C56 72 54 84 58 91Z", 0xFF6CA540),
            Piece("M20 60Q24 74 34 82M80 60Q76 74 66 82", 0xFFA9D67C, 2.4f),
            ),
            listOf(
            Piece("M31 54A4 2.5 0 1 1 39 54A4 2.5 0 1 1 31 54Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M61 54A4 2.5 0 1 1 69 54A4 2.5 0 1 1 61 54Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFF6CA540, leftArm = 16f, rightArm = 84f, armY = 70f, leftEye = 41f, rightEye = 59f, eyeY = 46f, mouthY = 52f,
        )
    }

    private val nariyal by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF4B7A2A),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF4B7A2A),
            ),
            listOf(
            Piece("M58 26L66 4L76 2", 0xFFF27D5E, 4f),
            Piece("M50 18C72 18 85 34 85 56C85 78 70 91 50 91C30 91 15 78 15 56C15 34 28 18 50 18Z", 0xFF8CC25A),
            Piece("M68 23C79 31 85 42 85 56C85 78 70 91 50 91C46 91 42 90.4 38.5 89.3C61 87 75 73 75 52C75 40 72 31 68 23Z", 0xFF6CA540),
            Piece("M50 15C61 15 70 19 70 24C70 30 61 34 50 34C39 34 30 30 30 24C30 19 39 15 50 15Z", 0xFFFFFDF2),
            Piece("M50 19C57 19 63 21 63 24.5C63 28 57 30 50 30C43 30 37 28 37 24.5C37 21 43 19 50 19Z", 0xFFCFE9F0),
            Piece("M57 26L59.5 19", 0xFFF27D5E, 4f),
            Piece("M23 54Q24 44 30 37", 0xFFB9E08D, 4f),
            ),
            listOf(
            Piece("M28 61A4 2.5 0 1 1 36 61A4 2.5 0 1 1 28 61Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 61A4 2.5 0 1 1 72 61A4 2.5 0 1 1 64 61Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFF6CA540, leftArm = 19f, rightArm = 81f, armY = 64f, leftEye = 40f, rightEye = 60f, eyeY = 53f, mouthY = 59f,
        )
    }

    private val auto by lazy {
        BuddyBody(
            listOf(
            Piece("M27 92Q26 86 32 86Q38 86 37 92Z", 0xFF5B6B66),
            Piece("M63 92Q62 86 68 86Q74 86 73 92Z", 0xFF5B6B66),
            ),
            listOf(
            Piece("M22 44Q20 12 50 12Q80 12 78 44Z", 0xFFF8CF3F),
            Piece("M70 17Q80 24 78 44H70Q72 28 66 15Z", 0xFFDDB126),
            Piece("M24 38H76L80 62H20Z", 0xFFCFE9F5),
            Piece("M30 44L28 57", 0xFFFFFFFF, 3.4f),
            Piece("M16 62Q16 58 20 58H80Q84 58 84 62V80Q84 88 76 88H24Q16 88 16 80Z", 0xFF3E8E5A),
            Piece("M78 58H80Q84 58 84 62V80Q84 88 76 88H70Q78 86 78 78Z", 0xFF2F7147),
            Piece("M20.4 71A4.6 4.6 0 1 1 29.6 71A4.6 4.6 0 1 1 20.4 71Z", 0xFFFFF2B8),
            Piece("M70.4 71A4.6 4.6 0 1 1 79.6 71A4.6 4.6 0 1 1 70.4 71Z", 0xFFFFF2B8),
            Piece("M40 74H60V80Q60 82 58 82H42Q40 82 40 80Z", 0xFF20251B),
            Piece("M37 27H63", 0xFFFFFFFF, 3f),
            ),
            listOf(
            Piece("M29 55A4 2.5 0 1 1 37 55A4 2.5 0 1 1 29 55Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M63 55A4 2.5 0 1 1 71 55A4 2.5 0 1 1 63 55Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFF2F7147, leftArm = 18f, rightArm = 82f, armY = 68f, leftEye = 40f, rightEye = 60f, eyeY = 47f, mouthY = 53f,
        )
    }

    private val tikat by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFFA9502F),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFFA9502F),
            ),
            listOf(
            Piece("M14 34Q14 26 22 26H78Q86 26 86 34V50Q78 52 78 58Q78 64 86 66V82Q86 90 78 90H22Q14 90 14 82V66Q22 64 22 58Q22 52 14 50Z", 0xFFF7A98C),
            Piece("M81 27Q86 29 86 34V50Q78 52 78 58Q78 64 86 66V82Q86 90 78 90H74Q81 88 81 80V68Q73 64 73 58Q73 52 81 48Z", 0xFFE88863),
            Piece("M26 36H33M40 36H47M54 36H61M68 36H73", 0xFFFFD9C8, 3f),
            Piece("M34 80H66", 0xFFFFD9C8, 3f),
            ),
            listOf(
            Piece("M28 63A4 2.5 0 1 1 36 63A4 2.5 0 1 1 28 63Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 63A4 2.5 0 1 1 72 63A4 2.5 0 1 1 64 63Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFE88863, leftArm = 22f, rightArm = 78f, armY = 60f, leftEye = 40f, rightEye = 60f, eyeY = 55f, mouthY = 61f,
        )
    }

    private val safar by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF20584E),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF20584E),
            ),
            listOf(
            Piece("M38 30V18Q38 12 44 12H56Q62 12 62 18V30", 0xFF5B6B66, 5f),
            Piece("M18 38Q18 28 28 28H72Q82 28 82 38V80Q82 90 72 90H28Q18 90 18 80Z", 0xFF4DB3A2),
            Piece("M77 30Q82 32 82 38V80Q82 90 72 90H69Q77 88 77 80Z", 0xFF37917F),
            Piece("M27 28H33V90H28L27 89.9Z", 0xFF2F7F70),
            Piece("M67 28H73V89.9L67 90Z", 0xFF2F7F70),
            Piece("M45 37A5 5 0 1 1 55 37A5 5 0 1 1 45 37Z", 0xFFF3CB5B),
            Piece("M47.5 37L49.5 39L53 35.5", 0xFF7A5A12, 1.8f),
            Piece("M40 81H60", 0xFF8AD4C7, 2.8f),
            ),
            listOf(
            Piece("M35.7 63A4 2.5 0 1 1 43.7 63A4 2.5 0 1 1 35.7 63Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M56.3 63A4 2.5 0 1 1 64.3 63A4 2.5 0 1 1 56.3 63Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFF37917F, leftArm = 20f, rightArm = 80f, armY = 64f, leftEye = 41.5f, rightEye = 58.5f, eyeY = 55f, mouthY = 61f,
        )
    }

    private val patang by lazy {
        BuddyBody(
            listOf(
            Piece("M39 94Q38 88 44 88Q50 88 49 94Z", 0xFF5546A8),
            Piece("M51 94Q50 88 56 88Q62 88 61 94Z", 0xFF5546A8),
            ),
            listOf(
            Piece("M46 10Q50 6 54 10L84 46Q87 50 84 54L54 88Q50 92 46 88L16 54Q13 50 16 46Z", 0xFFF2637E),
            Piece("M50 7Q52 7.5 54 10L84 46Q86 48 86 50H50Z", 0xFFF9C846),
            Piece("M50 91Q52 90.5 54 88L84 54Q86 52 86 50H50Z", 0xFF7C6BD6),
            Piece("M50 91Q48 90.5 46 88L16 54Q14 52 14 50H50Z", 0xFF4DB3A2),
            Piece("M50 8V34M50 74V90", 0xFFFFF3D6, 2f),
            Piece("M50 32C62 32 70 41 70 51C70 63 62 71 50 71C38 71 30 63 30 51C30 41 38 32 50 32Z", 0xFFFFF3D6),
            ),
            listOf(
            Piece("M33 57A4 2.5 0 1 1 41 57A4 2.5 0 1 1 33 57Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M59 57A4 2.5 0 1 1 67 57A4 2.5 0 1 1 59 57Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFD94A66, leftArm = 24f, rightArm = 76f, armY = 58f, leftEye = 42f, rightEye = 58f, eyeY = 49f, mouthY = 55f,
        )
    }

    private val jhola by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF8A6114),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF8A6114),
            ),
            listOf(
            Piece("M34 40V22Q34 10 50 10Q66 10 66 22V40", 0xFFB98324, 5f),
            Piece("M28 40Q24 24 34 22Q36 30 42 26Q44 16 52 20Q58 16 60 26Q70 20 72 30L70 42Z", 0xFF7FB548),
            Piece("M22 40Q22 36 26 36H74Q78 36 78 40L82 82Q82 90 74 90H26Q18 90 18 82Z", 0xFFEDB94C),
            Piece("M73 36H74Q78 36 78 40L82 82Q82 90 74 90H69Q77 88 76.5 80Z", 0xFFD39C2D),
            Piece("M24 42H72", 0xFFF8DA92, 2.6f),
            Piece("M24 80L29 75L34 80L39 75L44 80L49 75L54 80L59 75L64 80L69 75L74 80", 0xFFD9564B, 2.4f),
            ),
            listOf(
            Piece("M28 63A4 2.5 0 1 1 36 63A4 2.5 0 1 1 28 63Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 63A4 2.5 0 1 1 72 63A4 2.5 0 1 1 64 63Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFC48F28, leftArm = 21f, rightArm = 79f, armY = 62f, leftEye = 40f, rightEye = 60f, eyeY = 55f, mouthY = 61f,
        )
    }

    private val bijli by lazy {
        BuddyBody(
            listOf(
            Piece("M36 95Q35 89 41 89Q47 89 46 95Z", 0xFF5B6B66),
            Piece("M54 95Q53 89 59 89Q65 89 64 95Z", 0xFF5B6B66),
            ),
            listOf(
            Piece("M50 8C70 8 83 22 83 40C83 55 71 61 68 74H32C29 61 17 55 17 40C17 22 30 8 50 8Z", 0xFFFFE27A),
            Piece("M66 12C77 18 83 28 83 40C83 55 71 61 68 74H58C61 61 73 54 73 38C73 28 71 19 66 12Z", 0xFFF5CB47),
            Piece("M25 36Q27 24 37 17", 0xFFFFF6CF, 4f),
            Piece("M42 72L44 60M58 72L56 60", 0xFFE0A92B, 2.4f),
            Piece("M33 73H67Q70 73 70 76.5Q70 80 67 80H33Q30 80 30 76.5Q30 73 33 73Z", 0xFFA9B5AF),
            Piece("M35 80H65V86Q65 91 60 91H40Q35 91 35 86Z", 0xFF87958E),
            Piece("M36 85H64", 0xFFA9B5AF, 2f),
            ),
            listOf(
            Piece("M28 48A4 2.5 0 1 1 36 48A4 2.5 0 1 1 28 48Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 48A4 2.5 0 1 1 72 48A4 2.5 0 1 1 64 48Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFE0B43A, leftArm = 22f, rightArm = 78f, armY = 52f, leftEye = 40f, rightEye = 60f, eyeY = 40f, mouthY = 46f,
        )
    }

    private val diya by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF7A3517),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF7A3517),
            ),
            listOf(
            Piece("M50 4Q68 26 62 42Q58 53 50 53Q42 53 38 42Q32 26 50 4Z", 0xFFF58A3C),
            Piece("M50 20Q59 32 56 43Q54 50 50 50Q46 50 44 43Q41 32 50 20Z", 0xFFFFD75E),
            Piece("M10 54Q10 50 14 50H86Q90 50 90 54Q88 90 50 91Q12 90 10 54Z", 0xFFD0683E),
            Piece("M80 50H86Q90 50 90 54Q88 90 50 91Q45 91 41 90Q76 88 80 50Z", 0xFFAE5029),
            Piece("M10 54Q10 49 16 49H84Q90 49 90 54Q90 59 84 59H16Q10 59 10 54Z", 0xFFE88B60),
            Piece("M26 84Q32 80 38 84M62 84Q68 80 74 84", 0xFFF6E3B4, 2.4f),
            ),
            listOf(
            Piece("M28 75A4 2.5 0 1 1 36 75A4 2.5 0 1 1 28 75Z", 0xFFF7B79A, alpha = 0.75f),
            Piece("M64 75A4 2.5 0 1 1 72 75A4 2.5 0 1 1 64 75Z", 0xFFF7B79A, alpha = 0.75f),
            ),
            limb = 0xFFAE5029, leftArm = 17f, rightArm = 83f, armY = 68f, leftEye = 40f, rightEye = 60f, eyeY = 67f, mouthY = 73f,
        )
    }

    private val boond by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF2E78A8),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF2E78A8),
            ),
            listOf(
            Piece("M46 9Q50 3 54 9C68 29 83 43 83 61C83 80 69 91 50 91C31 91 17 80 17 61C17 43 32 29 46 9Z", 0xFF7CC6F2),
            Piece("M54 9C68 29 83 43 83 61C83 80 69 91 50 91C46 91 42 90.5 38.5 89.5C61 88 73 76 72 57C71 40 60 26 52 6.5Q53 7.5 54 9Z", 0xFF55A8DD),
            Piece("M27 58Q29 47 37 38", 0xFFD3EEFC, 4.4f),
            ),
            listOf(
            Piece("M28 64A4 2.5 0 1 1 36 64A4 2.5 0 1 1 28 64Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 64A4 2.5 0 1 1 72 64A4 2.5 0 1 1 64 64Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFF55A8DD, leftArm = 20f, rightArm = 80f, armY = 66f, leftEye = 40f, rightEye = 60f, eyeY = 56f, mouthY = 62f,
        )
    }

    private val paudha by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF83441F),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF83441F),
            ),
            listOf(
            Piece("M50 48V26", 0xFF5E9A3C, 4.5f),
            Piece("M50 30Q48 10 24 10Q24 32 50 30Z", 0xFF86BE57),
            Piece("M50 24Q54 4 78 6Q76 28 50 24Z", 0xFF6CA540),
            Piece("M32 17Q42 20 48 28M70 12Q60 14 52 22", 0xFFB9E08D, 2f),
            Piece("M23 52H77L72 84Q71 91 64 91H36Q29 91 28 84Z", 0xFFDB8A5C),
            Piece("M71 52H77L72 84Q71 91 64 91H58Q65 90 66 84Z", 0xFFBF6E42),
            Piece("M22 44H78Q82 44 82 48V52Q82 56 78 56H22Q18 56 18 52V48Q18 44 22 44Z", 0xFFEDA47A),
            Piece("M76 44H78Q82 44 82 48V52Q82 56 78 56H72Q76 52 76 44Z", 0xFFD0845A),
            ),
            listOf(
            Piece("M29 75A4 2.5 0 1 1 37 75A4 2.5 0 1 1 29 75Z", 0xFFF9C7AC, alpha = 0.75f),
            Piece("M63 75A4 2.5 0 1 1 71 75A4 2.5 0 1 1 63 75Z", 0xFFF9C7AC, alpha = 0.75f),
            ),
            limb = 0xFFBF6E42, leftArm = 26f, rightArm = 74f, armY = 68f, leftEye = 41f, rightEye = 59f, eyeY = 67f, mouthY = 73f,
        )
    }

    private val ghadi by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF8C2F22),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF8C2F22),
            ),
            listOf(
            Piece("M18 34Q12 20 24 14Q36 10 40 22Z", 0xFFF3CB5B),
            Piece("M82 34Q88 20 76 14Q64 10 60 22Z", 0xFFDDB03C),
            Piece("M50 20V13M45 12H55", 0xFF5B6B66, 4f),
            Piece("M14.5 55A35.5 35.5 0 1 1 85.5 55A35.5 35.5 0 1 1 14.5 55Z", 0xFFEF6F5E),
            Piece("M68 24.5C79 31 85.5 42 85.5 55C85.5 75 70 90.5 50 90.5C46 90.5 42 90 38.5 88.7C62 87 76 72 76 52C76 41 73 32 68 24.5Z", 0xFFD2513F),
            Piece("M23 55A27 27 0 1 1 77 55A27 27 0 1 1 23 55Z", 0xFFFFF6E3),
            Piece("M50 32V35.5M50 74.5V78M27 55H30M70 55H73", 0xFFD9B98A, 2.6f),
            ),
            listOf(
            Piece("M30 59A4 2.5 0 1 1 38 59A4 2.5 0 1 1 30 59Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M62 59A4 2.5 0 1 1 70 59A4 2.5 0 1 1 62 59Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFD2513F, leftArm = 18f, rightArm = 82f, armY = 66f, leftEye = 40f, rightEye = 60f, eyeY = 51f, mouthY = 57f,
        )
    }

    private val ring by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF5B6B5C),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF5B6B5C),
            ),
            listOf(
            Piece("M25 18Q25 8 35 8H65Q75 8 75 18V80Q75 90 65 90H35Q25 90 25 80Z", 0xFF5B6B5C),
            Piece("M29.5 19Q29.5 13 35.5 13H64.5Q70.5 13 70.5 19V79Q70.5 85 64.5 85H35.5Q29.5 85 29.5 79Z", 0xFFD6F478),
            Piece("M65.5 13.1Q70.5 14 70.5 19V79Q70.5 85 64.5 85H61Q65.5 84 65.5 78Z", 0xFFB4D64B),
            Piece("M45 17H55", 0xFF39443A, 3f),
            Piece("M37 74V78M43 71V78M49 68V78M55 65.5V78", 0xFF7E9C2E, 3f),
            ),
            listOf(
            Piece("M31.5 52A4 2.5 0 1 1 39.5 52A4 2.5 0 1 1 31.5 52Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M60.5 52A4 2.5 0 1 1 68.5 52A4 2.5 0 1 1 60.5 52Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFF5B6B5C, leftArm = 27f, rightArm = 73f, armY = 54f, leftEye = 41f, rightEye = 59f, eyeY = 44f, mouthY = 50f,
        )
    }

    private val cylinder by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF7D211A),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF7D211A),
            ),
            listOf(
            Piece("M36 28V16Q36 11 41 11H59Q64 11 64 16V28", 0xFFB33A30, 5f),
            Piece("M46 18H54V28H46Z", 0xFF8B9382),
            Piece("M24 42Q24 26 40 26H60Q76 26 76 42V80Q76 90 66 90H34Q24 90 24 80Z", 0xFFE8574A),
            Piece("M68 29Q76 33 76 42V80Q76 90 66 90H60Q68 88 68 78Z", 0xFFC74136),
            Piece("M24 74H76V80Q76 90 66 90H34Q24 90 24 80Z", 0xFFC74136),
            Piece("M32 44Q32 35 40 33", 0xFFF79A90, 4f),
            ),
            listOf(
            Piece("M28 60A4 2.5 0 1 1 36 60A4 2.5 0 1 1 28 60Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M64 60A4 2.5 0 1 1 72 60A4 2.5 0 1 1 64 60Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFC74136, leftArm = 26f, rightArm = 74f, armY = 62f, leftEye = 40f, rightEye = 60f, eyeY = 52f, mouthY = 58f,
        )
    }

    private val naksha by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF5E7F4E),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF5E7F4E),
            ),
            listOf(
            Piece("M16 26L38 18V84L16 92Z", 0xFFCFE8B4),
            Piece("M38 18L62 26V92L38 84Z", 0xFFE9F5D6),
            Piece("M62 26L84 18V84L62 92Z", 0xFFBFDDA0),
            Piece("M16 74L38 66L62 74L84 66V84L62 92L38 84L16 92Z", 0xFF9CCBE6, alpha = 0.8f),
            Piece("M23 40Q30 30 40 35T58 34T73 38", 0xFFE0823D, 2.6f),
            Piece("M75 26C79.5 26 82 29 82 32.5C82 37 75 44 75 44C75 44 68 37 68 32.5C68 29 70.5 26 75 26Z", 0xFFE5554B),
            Piece("M72.6 32.5A2.4 2.4 0 1 1 77.4 32.5A2.4 2.4 0 1 1 72.6 32.5Z", 0xFFFFFFFF),
            ),
            listOf(
            Piece("M28.5 61A4 2.5 0 1 1 36.5 61A4 2.5 0 1 1 28.5 61Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M63.5 61A4 2.5 0 1 1 71.5 61A4 2.5 0 1 1 63.5 61Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFF7FA36B, leftArm = 18f, rightArm = 82f, armY = 60f, leftEye = 40f, rightEye = 60f, eyeY = 52f, mouthY = 58f,
        )
    }

    private val khoji by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF5A4632),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF5A4632),
            ),
            listOf(
            Piece("M44 70H56V84Q56 90 50 90Q44 90 44 84Z", 0xFFA9764A),
            Piece("M52 70H56V84Q56 90 50 90Q52 88 52 84Z", 0xFF8A5C36),
            Piece("M17 44A33 33 0 1 1 83 44A33 33 0 1 1 17 44Z", 0xFF3C4A57),
            Piece("M23 44A27 27 0 1 1 77 44A27 27 0 1 1 23 44Z", 0xFFD7ECF7),
            Piece("M31 37Q35 25 48 22", 0xFFFFFFFF, 4f),
            Piece("M66 62Q73 55 74 45", 0xFFB9DAEC, 4f),
            ),
            listOf(
            Piece("M29.5 53A4 2.5 0 1 1 37.5 53A4 2.5 0 1 1 29.5 53Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M62.5 53A4 2.5 0 1 1 70.5 53A4 2.5 0 1 1 62.5 53Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFF8A6B4B, leftArm = 23f, rightArm = 77f, armY = 66f, leftEye = 41f, rightEye = 59f, eyeY = 44f, mouthY = 50f,
        )
    }

    private val hisaab by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF39424A),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF39424A),
            ),
            listOf(
            Piece("M22 20Q22 12 30 12H70Q78 12 78 20V82Q78 90 70 90H30Q22 90 22 82Z", 0xFF6F7E8A),
            Piece("M72 12.2Q78 13 78 20V82Q78 90 70 90H66Q72 88 72 82Z", 0xFF596772),
            Piece("M28 21Q28 18 31 18H69Q72 18 72 21V45Q72 48 69 48H31Q28 48 28 45Z", 0xFFD9F0C2),
            Piece("M30 54H39V61H30ZM45.5 54H54.5V61H45.5ZM30 65.5H39V72.5H30ZM45.5 65.5H54.5V72.5H45.5ZM30 77H39V84H30ZM45.5 77H54.5V84H45.5Z", 0xFFF4F6F2),
            Piece("M61 54H70V61H61ZM61 65.5H70V72.5H61Z", 0xFFF3CB5B),
            Piece("M61 77H70V84H61Z", 0xFFD6F478),
            ),
            listOf(
            Piece("M29.5 40A4 2.5 0 1 1 37.5 40A4 2.5 0 1 1 29.5 40Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M62.5 40A4 2.5 0 1 1 70.5 40A4 2.5 0 1 1 62.5 40Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFF5B6770, leftArm = 22f, rightArm = 78f, armY = 60f, leftEye = 41f, rightEye = 59f, eyeY = 33f, mouthY = 38f,
        )
    }

    private val panchang by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF8C3B32),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF8C3B32),
            ),
            listOf(
            Piece("M20 24Q20 17 27 17H73Q80 17 80 24V83Q80 90 73 90H27Q20 90 20 83Z", 0xFFFFF7E6),
            Piece("M75 17.3Q80 18 80 24V83Q80 90 73 90H70Q75 88 75 83Z", 0xFFEBDDC0),
            Piece("M20 24Q20 17 27 17H73Q80 17 80 24V36H20Z", 0xFFE5665A),
            Piece("M34 11V23M66 11V23", 0xFF5B3A34, 4f),
            Piece("M28 71H34V76H28ZM39.5 71H45.5V76H39.5ZM51 71H57V76H51ZM28 80H34V85H28ZM39.5 80H45.5V85H39.5Z", 0xFFD9C7A2),
            Piece("M61 70H71V78H61Z", 0xFFD6F478),
            Piece("M63.5 74L65.5 76L69 72", 0xFF39540F, 1.8f),
            ),
            listOf(
            Piece("M28.5 60A4 2.5 0 1 1 36.5 60A4 2.5 0 1 1 28.5 60Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M63.5 60A4 2.5 0 1 1 71.5 60A4 2.5 0 1 1 63.5 60Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFC9584C, leftArm = 20f, rightArm = 80f, armY = 62f, leftEye = 40f, rightEye = 60f, eyeY = 51f, mouthY = 57f,
        )
    }

    private val seedhi by lazy {
        BuddyBody(
            listOf(
            Piece("M36 95Q35 89 41 89Q47 89 46 95Z", 0xFF7A4E22),
            Piece("M54 95Q53 89 59 89Q65 89 64 95Z", 0xFF7A4E22),
            ),
            listOf(
            Piece("M26 8Q26 5 29.5 5Q33 5 33 8V90H26Z", 0xFFD99A54),
            Piece("M67 8Q67 5 70.5 5Q74 5 74 8V90H67Z", 0xFFC2833F),
            Piece("M31 14H69V21H31Z", 0xFFEDB672),
            Piece("M31 28H69V35H31Z", 0xFFEDB672),
            Piece("M30 40H70Q73 40 73 43V62Q73 65 70 65H30Q27 65 27 62V43Q27 40 30 40Z", 0xFFF6CB8E),
            Piece("M31 71H69V78H31Z", 0xFFEDB672),
            Piece("M31 19H69V21H31ZM31 33H69V35H31ZM31 76H69V78H31Z", 0xFFC2833F),
            ),
            listOf(
            Piece("M29.5 57A4 2.5 0 1 1 37.5 57A4 2.5 0 1 1 29.5 57Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M62.5 57A4 2.5 0 1 1 70.5 57A4 2.5 0 1 1 62.5 57Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFB97C3E, leftArm = 24f, rightArm = 76f, armY = 58f, leftEye = 41f, rightEye = 59f, eyeY = 48f, mouthY = 54f,
        )
    }

    private val chitthi by lazy {
        BuddyBody(
            listOf(
            Piece("M36 93Q35 87 41 87Q47 87 46 93Z", 0xFF9A6A2F),
            Piece("M54 93Q53 87 59 87Q65 87 64 93Z", 0xFF9A6A2F),
            ),
            listOf(
            Piece("M14 32Q14 26 20 26H80Q86 26 86 32V80Q86 87 79 87H21Q14 87 14 80Z", 0xFFFCE7BE),
            Piece("M81 26Q86 27 86 32V80Q86 87 79 87H75Q81 85 81 80Z", 0xFFEED09A),
            Piece("M15 29Q17 26 20 26H80Q83 26 85 29L54 52Q50 55 46 52Z", 0xFFF3CF93),
            Piece("M15 29L46 52Q50 55 54 52L85 29", 0xFFD9A95C, 2.4f),
            Piece("M43 45A7 7 0 1 1 57 45A7 7 0 1 1 43 45Z", 0xFFE5554B),
            Piece("M47 45L49.3 47.3L53.3 43", 0xFFFFFFFF, 2f),
            ),
            listOf(
            Piece("M28.5 71A4 2.5 0 1 1 36.5 71A4 2.5 0 1 1 28.5 71Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M63.5 71A4 2.5 0 1 1 71.5 71A4 2.5 0 1 1 63.5 71Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFCFA05A, leftArm = 16f, rightArm = 84f, armY = 62f, leftEye = 40f, rightEye = 60f, eyeY = 62f, mouthY = 68f,
        )
    }

    private val tala by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF8A6516),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF8A6516),
            ),
            listOf(
            Piece("M33 44V28Q33 12 50 12Q67 12 67 28V44", 0xFF8D98A1, 8f),
            Piece("M37 28Q38 16 50 16", 0xFFC9D2D8, 2.6f),
            Piece("M20 49Q20 41 28 41H72Q80 41 80 49V80Q80 90 70 90H30Q20 90 20 80Z", 0xFFF3C64B),
            Piece("M74 41.3Q80 43 80 49V80Q80 90 70 90H66Q74 88 74 80Z", 0xFFDBA62F),
            Piece("M27 47H45", 0xFFFCE39B, 3f),
            Piece("M50 73A3.6 3.6 0 0 1 52 79.6L53 85H47L48 79.6A3.6 3.6 0 0 1 50 73Z", 0xFF6B4A0C),
            ),
            listOf(
            Piece("M28.5 66A4 2.5 0 1 1 36.5 66A4 2.5 0 1 1 28.5 66Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M63.5 66A4 2.5 0 1 1 71.5 66A4 2.5 0 1 1 63.5 66Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFC49329, leftArm = 21f, rightArm = 79f, armY = 64f, leftEye = 40f, rightEye = 60f, eyeY = 57f, mouthY = 63f,
        )
    }

    private val rang by lazy {
        BuddyBody(
            listOf(
            Piece("M36 93Q35 87 41 87Q47 87 46 93Z", 0xFF8C5A33),
            Piece("M54 93Q53 87 59 87Q65 87 64 93Z", 0xFF8C5A33),
            ),
            listOf(
            Piece("M50 18C72 18 86 32 86 52C86 74 70 88 50 88C30 88 14 74 14 53C14 32 29 18 50 18Z", 0xFFE9BE8B),
            Piece("M76 28C83 34 86 42 86 52C86 74 70 88 50 88C46 88 42 87.4 38 86C62 86 78 72 78 50C78 42 77.5 34 76 28Z", 0xFFD3A069),
            Piece("M25 37A6 5.4 0 1 1 37 37A6 5.4 0 1 1 25 37Z", 0xFFE5554B),
            Piece("M39 29A6 5.4 0 1 1 51 29A6 5.4 0 1 1 39 29Z", 0xFFF3CB5B),
            Piece("M54 29.5A6 5.4 0 1 1 66 29.5A6 5.4 0 1 1 54 29.5Z", 0xFF8CC152),
            Piece("M67.4 40A5.6 5.4 0 1 1 78.6 40A5.6 5.4 0 1 1 67.4 40Z", 0xFF5AA3DB),
            Piece("M20.6 69A5.4 5 0 1 1 31.4 69A5.4 5 0 1 1 20.6 69Z", 0xFFA98BE0),
            ),
            listOf(
            Piece("M30.5 64A4 2.5 0 1 1 38.5 64A4 2.5 0 1 1 30.5 64Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M63.5 64A4 2.5 0 1 1 71.5 64A4 2.5 0 1 1 63.5 64Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFB98351, leftArm = 17f, rightArm = 83f, armY = 62f, leftEye = 42f, rightEye = 60f, eyeY = 55f, mouthY = 61f,
        )
    }

    private val ghanti by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF8A6516),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF8A6516),
            ),
            listOf(
            Piece("M44 14A6 6 0 1 1 56 14A6 6 0 1 1 44 14Z", 0xFFC49329, 3.4f),
            Piece("M42 85A8 7 0 1 1 58 85A8 7 0 1 1 42 85Z", 0xFFB07F1F),
            Piece("M50 18C67 18 73 32 74 50C74.5 62 77 68 82 74Q85 80 78 80H22Q15 80 18 74C23 68 25.5 62 26 50C27 32 33 18 50 18Z", 0xFFF6CF5A),
            Piece("M62 21C70 27 73.3 37 74 50C74.5 62 77 68 82 74Q85 80 78 80H68C70 70 68 60 67.6 48C67.3 36 66 27 62 21Z", 0xFFDFAE37),
            Piece("M34 44Q35 32 42 26", 0xFFFDEBAE, 4f),
            Piece("M19.5 73H80.5", 0xFFB07F1F, 2.6f),
            ),
            listOf(
            Piece("M29.5 59A4 2.5 0 1 1 37.5 59A4 2.5 0 1 1 29.5 59Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M62.5 59A4 2.5 0 1 1 70.5 59A4 2.5 0 1 1 62.5 59Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFC49329, leftArm = 22f, rightArm = 78f, armY = 60f, leftEye = 41f, rightEye = 59f, eyeY = 50f, mouthY = 56f,
        )
    }

    private val dhol by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF6E2620),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF6E2620),
            ),
            listOf(
            Piece("M22 26C14 40 14 70 22 84Q50 95 78 84C86 70 86 40 78 26Z", 0xFFD9564B),
            Piece("M70 29C76 44 76 70 70 87Q75 86 78 84C86 70 86 40 78 26Z", 0xFFB8443A),
            Piece("M22 32L33 40L44 34L55 40L66 34L78 32", 0xFFF6E3B4, 2.6f),
            Piece("M19 76L30 70L42 78L54 71L66 78L81 74", 0xFFF6E3B4, 2.6f),
            Piece("M21 26A29 9 0 1 1 79 26A29 9 0 1 1 21 26Z", 0xFF8C5A33),
            Piece("M24 24.5A26 7 0 1 1 76 24.5A26 7 0 1 1 24 24.5Z", 0xFFFBEBCB),
            Piece("M40 24.5A10 2.8 0 1 1 60 24.5A10 2.8 0 1 1 40 24.5Z", 0xFFE7CE9D),
            ),
            listOf(
            Piece("M28.5 59A4 2.5 0 1 1 36.5 59A4 2.5 0 1 1 28.5 59Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M63.5 59A4 2.5 0 1 1 71.5 59A4 2.5 0 1 1 63.5 59Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFA93D35, leftArm = 16f, rightArm = 84f, armY = 58f, leftEye = 40f, rightEye = 60f, eyeY = 50f, mouthY = 56f,
        )
    }

    private val jhadu by lazy {
        BuddyBody(
            listOf(
            Piece("M36 95Q35 89 41 89Q47 89 46 95Z", 0xFF7A6420),
            Piece("M54 95Q53 89 59 89Q65 89 64 95Z", 0xFF7A6420),
            ),
            listOf(
            Piece("M46 4H54V44H46Z", 0xFF8C5A33),
            Piece("M51.5 4H54V44H51.5Z", 0xFF6F4526),
            Piece("M40 36H60L78 84Q79 90 72 89L66 91L58 88L50 91.5L42 88L34 91L28 89Q21 90 22 84Z", 0xFFE8CB6B),
            Piece("M56 36H60L78 84Q79 90 72 89L66 91Q68 70 56 36Z", 0xFFCFAE48),
            Piece("M38 40Q50 46 62 40V48Q50 54 38 48Z", 0xFFE5554B),
            Piece("M36 80V88M50 82V90M63 80V88", 0xFFB0923A, 2f),
            ),
            listOf(
            Piece("M29.5 73A4 2.5 0 1 1 37.5 73A4 2.5 0 1 1 29.5 73Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M62.5 73A4 2.5 0 1 1 70.5 73A4 2.5 0 1 1 62.5 73Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFFB0923A, leftArm = 24f, rightArm = 76f, armY = 64f, leftEye = 41f, rightEye = 59f, eyeY = 64f, mouthY = 70f,
        )
    }

    private val nal by lazy {
        BuddyBody(
            listOf(
            Piece("M36 94Q35 88 41 88Q47 88 46 94Z", 0xFF4E6472),
            Piece("M54 94Q53 88 59 88Q65 88 64 94Z", 0xFF4E6472),
            ),
            listOf(
            Piece("M41 14H57V34H41Z", 0xFF8FA5B3),
            Piece("M28 8Q28 5 31 5H67Q70 5 70 8V13Q70 16 67 16H31Q28 16 28 13Z", 0xFFE5665A),
            Piece("M25 46Q25 32 39 32H60Q86 32 86 58V66H70V62Q70 58 68 58V80Q68 90 58 90H35Q25 90 25 80Z", 0xFFB5C8D3),
            Piece("M61 58H68V80Q68 90 58 90H54Q61 88 61 80Z", 0xFF98AEBB),
            Piece("M68 64H88V71H68Z", 0xFF8FA5B3),
            Piece("M31 48Q32 39 40 38", 0xFFE3EDF2, 3.6f),
            Piece("M78 76C81 80 82.5 82.5 82.5 85A4.5 4.5 0 0 1 73.5 85C73.5 82.5 75 80 78 76Z", 0xFF5AB0E6),
            ),
            listOf(
            Piece("M29.5 61A4 2.5 0 1 1 37.5 61A4 2.5 0 1 1 29.5 61Z", 0xFFF2A07B, alpha = 0.75f),
            Piece("M60.5 61A4 2.5 0 1 1 68.5 61A4 2.5 0 1 1 60.5 61Z", 0xFFF2A07B, alpha = 0.75f),
            ),
            limb = 0xFF7D95A4, leftArm = 24f, rightArm = 74f, armY = 62f, leftEye = 41f, rightEye = 57f, eyeY = 52f, mouthY = 58f,
        )
    }
}
