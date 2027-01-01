package com.example.data

/**
 * Selects which emoji rendering style is active for text captions & the emoji picker.
 * Both modes coexist independently and preserve user selections across restarts.
 */
enum class EmojiStyleMode(val id: String, val label: String, val badge: String) {
    ANDROID("ANDROID", "Android", "NATIVE"),
    IOS_INSPIRED("IOS_INSPIRED", "iOS Style", "GLOSSY");

    companion object {
        fun fromId(id: String?): EmojiStyleMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ANDROID
    }
}

enum class IosEmojiVisualKind {
    // Faces
    FACE_SMILE, FACE_GRIN, FACE_LAUGH_TEARS, FACE_HEART_EYES, FACE_STAR_STRUCK,
    FACE_COOL, FACE_WINK, FACE_BLUSH, FACE_KISS, FACE_MIND_BLOWN,
    FACE_PARTY, FACE_THINKING, FACE_PLEAD, FACE_CRY, FACE_ANGRY,
    FACE_HALO, FACE_DEVIL, FACE_SLEEPY, FACE_SHOCKED, FACE_SALUTE,
    // Hearts
    HEART_SOLID, HEART_SPARKLING, HEART_TWO, HEART_FIRE, HEART_BROKEN, HEART_GROWING, HEART_RIBBON,
    // Hands
    HAND_THUMBS_UP, HAND_THUMBS_DOWN, HAND_WAVE, HAND_CLAP, HAND_PRAY,
    HAND_PEACE, HAND_OK, HAND_ROCK, HAND_FIST, HAND_HEART_HANDS,
    HAND_MUSCLE, HAND_POINT_RIGHT, HAND_POINT_UP, HAND_RAISED,
    // Animals
    ANIMAL_CAT, ANIMAL_DOG, ANIMAL_FOX, ANIMAL_LION, ANIMAL_PANDA,
    ANIMAL_BEAR, ANIMAL_BUTTERFLY, ANIMAL_BEE, ANIMAL_DOLPHIN, ANIMAL_PAW,
    ANIMAL_UNICORN, ANIMAL_OWL, ANIMAL_RABBIT, ANIMAL_EAGLE,
    // Nature
    NATURE_SUN, NATURE_CRESCENT, NATURE_FULL_MOON, NATURE_STAR, NATURE_CLOUD,
    NATURE_RAINBOW, NATURE_FIRE, NATURE_SNOWFLAKE, NATURE_ROSE, NATURE_TULIP,
    NATURE_BLOSSOM, NATURE_LEAF, NATURE_LIGHTNING, NATURE_WAVE,
    // Food
    FOOD_PIZZA, FOOD_BURGER, FOOD_COFFEE, FOOD_CAKE, FOOD_ICE_CREAM,
    FOOD_STRAWBERRY, FOOD_AVOCADO, FOOD_DONUT, FOOD_FRIES, FOOD_WATERMELON,
    FOOD_POPCORN, FOOD_GRAPES,
    // Objects
    OBJ_CLAPPER, OBJ_CAMERA, OBJ_MIC, OBJ_HEADPHONES, OBJ_CROWN,
    OBJ_DIAMOND, OBJ_GIFT, OBJ_BALLOON, OBJ_ROCKET, OBJ_TROPHY,
    OBJ_BELL, OBJ_MUSIC,
    // Symbols
    SYM_HUNDRED, SYM_CHECK, SYM_SPARKLES, SYM_GLOW_STAR, SYM_EXCLAMATION,
    SYM_QUESTION, SYM_INFINITY, SYM_WARNING, SYM_PEACE, SYM_PLUS,
    SYM_HEARTBEAT, SYM_PLAY
}

data class IosEmojiEntry(
    val id: String,
    val name: String,
    val shortcode: String,
    val category: String,
    val unicodeGlyph: String,
    val visualKind: IosEmojiVisualKind,
    val primaryColor: Int,
    val secondaryColor: Int,
    val accentColor: Int = 0xFFFFFFFF.toInt(),
    val tags: List<String> = emptyList()
) {
    fun inlineToken(): String = "[ios:$id]"
}

/**
 * Original, cohesive iOS-inspired glossy emoji catalog covering all major categories:
 * Faces, Hearts, Hands, Animals, Nature, Food, Objects, and Symbols.
 * Contains ZERO Apple proprietary artwork or extracted assets.
 */
object IosStyleEmojiCatalog {

    val categories: List<String> = listOf(
        "All", "Faces", "Hearts", "Hands", "Animals", "Nature", "Food", "Objects", "Symbols"
    )

    val entries: List<IosEmojiEntry> = listOf(
        // === FACES (20) ===
        face("smile", "Smile", "😊", IosEmojiVisualKind.FACE_SMILE, listOf("happy", "warm", "joy")),
        face("grin", "Grin", "😁", IosEmojiVisualKind.FACE_GRIN, listOf("big", "teeth", "cheer")),
        face("laugh_tears", "Laugh Tears", "😂", IosEmojiVisualKind.FACE_LAUGH_TEARS, listOf("funny", "lol", "cry")),
        face("heart_eyes", "Heart Eyes", "😍", IosEmojiVisualKind.FACE_HEART_EYES, listOf("love", "adore", "wow")),
        face("star_struck", "Star Struck", "🤩", IosEmojiVisualKind.FACE_STAR_STRUCK, listOf("amazing", "star", "fan")),
        face("cool", "Cool", "😎", IosEmojiVisualKind.FACE_COOL, listOf("sunglasses", "swag", "chill")),
        face("wink", "Wink", "😉", IosEmojiVisualKind.FACE_WINK, listOf("playful", "flirt")),
        face("blush", "Blush", "☺️", IosEmojiVisualKind.FACE_BLUSH, listOf("shy", "cute", "sweet")),
        face("kiss", "Kiss", "😘", IosEmojiVisualKind.FACE_KISS, listOf("love", "muah")),
        face("mind_blown", "Mind Blown", "🤯", IosEmojiVisualKind.FACE_MIND_BLOWN, listOf("shock", "explode", "epic")),
        face("party", "Party", "🥳", IosEmojiVisualKind.FACE_PARTY, listOf("celebrate", "birthday", "yay")),
        face("thinking", "Thinking", "🤔", IosEmojiVisualKind.FACE_THINKING, listOf("hmm", "wonder", "idea")),
        face("plead", "Pleading", "🥺", IosEmojiVisualKind.FACE_PLEAD, listOf("cute", "puppy", "please")),
        face("cry", "Sad Cry", "😭", IosEmojiVisualKind.FACE_CRY, listOf("sad", "tears", "sob")),
        face("angry", "Angry", "😡", IosEmojiVisualKind.FACE_ANGRY, listOf("mad", "rage", "red"), 0xFFFF6B57.toInt(), 0xFFD92D20.toInt(), 0xFF3E1010.toInt()),
        face("halo", "Angel", "😇", IosEmojiVisualKind.FACE_HALO, listOf("innocent", "pure", "bless")),
        face("devil", "Cheeky", "😈", IosEmojiVisualKind.FACE_DEVIL, listOf("mischief", "purple", "villain"), 0xFFC084FC.toInt(), 0xFF6D28D9.toInt(), 0xFF2E1065.toInt()),
        face("sleepy", "Sleepy", "😴", IosEmojiVisualKind.FACE_SLEEPY, listOf("sleep", "zzz", "tired")),
        face("shocked", "Shocked", "😱", IosEmojiVisualKind.FACE_SHOCKED, listOf("omg", "scream", "whoa"), 0xFFFDE047.toInt(), 0xFF60A5FA.toInt(), 0xFF1F2937.toInt()),
        face("salute", "Salute", "🫡", IosEmojiVisualKind.FACE_SALUTE, listOf("respect", "boss", "yes")),

        // === HEARTS (14) ===
        heart("heart_red", "Red Heart", "❤️", IosEmojiVisualKind.HEART_SOLID, 0xFFFF5C7A.toInt(), 0xFFD90429.toInt(), listOf("love", "red")),
        heart("heart_violet", "Violet Heart", "💜", IosEmojiVisualKind.HEART_SOLID, 0xFFC4B5FD.toInt(), 0xFF7C3AED.toInt(), listOf("purple", "violet", "midnight")),
        heart("heart_cyan", "Blue Heart", "💙", IosEmojiVisualKind.HEART_SOLID, 0xFF7DD3FC.toInt(), 0xFF0284C7.toInt(), listOf("blue", "cyan", "ice")),
        heart("heart_gold", "Gold Heart", "💛", IosEmojiVisualKind.HEART_SOLID, 0xFFFDE047.toInt(), 0xFFD97706.toInt(), listOf("yellow", "gold")),
        heart("heart_emerald", "Green Heart", "💚", IosEmojiVisualKind.HEART_SOLID, 0xFF6EE7B7.toInt(), 0xFF059669.toInt(), listOf("green", "emerald")),
        heart("heart_rose", "Pink Heart", "🩷", IosEmojiVisualKind.HEART_SOLID, 0xFFFDA4AF.toInt(), 0xFFE11D48.toInt(), listOf("pink", "rose", "soft")),
        heart("heart_black", "Black Heart", "🖤", IosEmojiVisualKind.HEART_SOLID, 0xFF475569.toInt(), 0xFF0F172A.toInt(), listOf("dark", "black", "mood")),
        heart("heart_white", "White Heart", "🤍", IosEmojiVisualKind.HEART_SOLID, 0xFFFFFFFF.toInt(), 0xFFCBD5E1.toInt(), listOf("white", "pure", "clean")),
        heart("heart_sparkle", "Sparkling", "💖", IosEmojiVisualKind.HEART_SPARKLING, 0xFFFF80B5.toInt(), 0xFFDB2777.toInt(), listOf("sparkle", "shine", "love")),
        heart("heart_two", "Two Hearts", "💕", IosEmojiVisualKind.HEART_TWO, 0xFFF9A8D4.toInt(), 0xFFEC4899.toInt(), listOf("couple", "sweet")),
        heart("heart_fire", "Fire Heart", "❤️‍🔥", IosEmojiVisualKind.HEART_FIRE, 0xFFFF6B6B.toInt(), 0xFFDC2626.toInt(), listOf("passion", "hot")),
        heart("heart_broken", "Broken", "💔", IosEmojiVisualKind.HEART_BROKEN, 0xFFFB7185.toInt(), 0xFFBE123C.toInt(), listOf("sad", "heartbreak")),
        heart("heart_grow", "Growing", "💗", IosEmojiVisualKind.HEART_GROWING, 0xFFF472B6.toInt(), 0xFFBE185D.toInt(), listOf("pulse", "glow")),
        heart("heart_ribbon", "Gift Heart", "💝", IosEmojiVisualKind.HEART_RIBBON, 0xFFFF6B9D.toInt(), 0xFFDB2777.toInt(), listOf("gift", "ribbon", "eid")),

        // === HANDS (14) ===
        hand("thumbs_up", "Thumbs Up", "👍", IosEmojiVisualKind.HAND_THUMBS_UP, listOf("like", "good", "approve")),
        hand("thumbs_down", "Thumbs Down", "👎", IosEmojiVisualKind.HAND_THUMBS_DOWN, listOf("nope", "bad")),
        hand("wave", "Wave", "👋", IosEmojiVisualKind.HAND_WAVE, listOf("hi", "hello", "bye")),
        hand("clap", "Clap", "👏", IosEmojiVisualKind.HAND_CLAP, listOf("applaud", "bravo", "hype")),
        hand("pray", "Pray / Thanks", "🙏", IosEmojiVisualKind.HAND_PRAY, listOf("dua", "please", "thank")),
        hand("peace", "Peace", "✌️", IosEmojiVisualKind.HAND_PEACE, listOf("victory", "vibe")),
        hand("ok_hand", "OK", "👌", IosEmojiVisualKind.HAND_OK, listOf("perfect", "nice")),
        hand("rock", "Rock On", "🤘", IosEmojiVisualKind.HAND_ROCK, listOf("music", "cool")),
        hand("fist", "Fist Bump", "👊", IosEmojiVisualKind.HAND_FIST, listOf("boom", "power")),
        hand("heart_hands", "Heart Hands", "🫶", IosEmojiVisualKind.HAND_HEART_HANDS, listOf("love", "support", "fans")),
        hand("muscle", "Strong", "💪", IosEmojiVisualKind.HAND_MUSCLE, listOf("gym", "flex", "strength")),
        hand("point_right", "Point Right", "👉", IosEmojiVisualKind.HAND_POINT_RIGHT, listOf("next", "look")),
        hand("point_up", "Point Up", "☝️", IosEmojiVisualKind.HAND_POINT_UP, listOf("first", "tip", "one")),
        hand("raised", "Celebrate", "🙌", IosEmojiVisualKind.HAND_RAISED, listOf("praise", "hooray")),

        // === ANIMALS (14) ===
        IosEmojiEntry("animal_cat", "Cat", "cat", "Animals", "🐱", IosEmojiVisualKind.ANIMAL_CAT, 0xFFFCD34D.toInt(), 0xFFD97706.toInt(), 0xFFFDE68A.toInt(), listOf("kitty", "cute", "pet")),
        IosEmojiEntry("animal_dog", "Dog", "dog", "Animals", "🐶", IosEmojiVisualKind.ANIMAL_DOG, 0xFFFDE68A.toInt(), 0xFFB45309.toInt(), 0xFF78350F.toInt(), listOf("puppy", "pet")),
        IosEmojiEntry("animal_fox", "Fox", "fox", "Animals", "🦊", IosEmojiVisualKind.ANIMAL_FOX, 0xFFFB923C.toInt(), 0xFFC2410C.toInt(), 0xFFFFF7ED.toInt(), listOf("wild", "orange")),
        IosEmojiEntry("animal_lion", "Lion", "lion", "Animals", "🦁", IosEmojiVisualKind.ANIMAL_LION, 0xFFFBBF24.toInt(), 0xFFB45309.toInt(), 0xFF78350F.toInt(), listOf("king", "brave")),
        IosEmojiEntry("animal_panda", "Panda", "panda", "Animals", "🐼", IosEmojiVisualKind.ANIMAL_PANDA, 0xFFF8FAFC.toInt(), 0xFFCBD5E1.toInt(), 0xFF1E293B.toInt(), listOf("cute", "bear")),
        IosEmojiEntry("animal_bear", "Bear", "bear", "Animals", "🐻", IosEmojiVisualKind.ANIMAL_BEAR, 0xFFB45309.toInt(), 0xFF78350F.toInt(), 0xFFFDE68A.toInt(), listOf("teddy", "soft")),
        IosEmojiEntry("animal_butterfly", "Butterfly", "butterfly", "Animals", "🦋", IosEmojiVisualKind.ANIMAL_BUTTERFLY, 0xFF38BDF8.toInt(), 0xFF6366F1.toInt(), 0xFFE0F2FE.toInt(), listOf("aesthetic", "wings")),
        IosEmojiEntry("animal_bee", "Honeybee", "bee", "Animals", "🐝", IosEmojiVisualKind.ANIMAL_BEE, 0xFFFDE047.toInt(), 0xFFEAB308.toInt(), 0xFF1E293B.toInt(), listOf("honey", "buzz")),
        IosEmojiEntry("animal_dolphin", "Dolphin", "dolphin", "Animals", "🐬", IosEmojiVisualKind.ANIMAL_DOLPHIN, 0xFF7DD3FC.toInt(), 0xFF0284C7.toInt(), 0xFFE0F2FE.toInt(), listOf("ocean", "sea")),
        IosEmojiEntry("animal_paw", "Paw Print", "paw", "Animals", "🐾", IosEmojiVisualKind.ANIMAL_PAW, 0xFF64748B.toInt(), 0xFF334155.toInt(), 0xFFFDA4AF.toInt(), listOf("pet", "track")),
        IosEmojiEntry("animal_unicorn", "Unicorn", "unicorn", "Animals", "🦄", IosEmojiVisualKind.ANIMAL_UNICORN, 0xFFF5F3FF.toInt(), 0xFFA78BFA.toInt(), 0xFFF472B6.toInt(), listOf("magic", "fantasy")),
        IosEmojiEntry("animal_owl", "Owl", "owl", "Animals", "🦉", IosEmojiVisualKind.ANIMAL_OWL, 0xFFA16207.toInt(), 0xFF713F12.toInt(), 0xFFFDE047.toInt(), listOf("night", "wise")),
        IosEmojiEntry("animal_rabbit", "Bunny", "bunny", "Animals", "🐰", IosEmojiVisualKind.ANIMAL_RABBIT, 0xFFF8FAFC.toInt(), 0xFFE2E8F0.toInt(), 0xFFFDA4AF.toInt(), listOf("rabbit", "cute")),
        IosEmojiEntry("animal_eagle", "Eagle", "eagle", "Animals", "🦅", IosEmojiVisualKind.ANIMAL_EAGLE, 0xFF92400E.toInt(), 0xFF451A03.toInt(), 0xFFF8FAFC.toInt(), listOf("fly", "strong")),

        // === NATURE (14) ===
        IosEmojiEntry("nature_sun", "Sun", "sun", "Nature", "☀️", IosEmojiVisualKind.NATURE_SUN, 0xFFFDE047.toInt(), 0xFFF97316.toInt(), 0xFFFFFBEB.toInt(), listOf("bright", "morning")),
        IosEmojiEntry("nature_crescent", "Crescent", "moon", "Nature", "🌙", IosEmojiVisualKind.NATURE_CRESCENT, 0xFFFDE68A.toInt(), 0xFFEAB308.toInt(), 0xFFFFFBEB.toInt(), listOf("eid", "night", "poetry")),
        IosEmojiEntry("nature_full_moon", "Full Moon", "full_moon", "Nature", "🌕", IosEmojiVisualKind.NATURE_FULL_MOON, 0xFFFEF08A.toInt(), 0xFFCA8A04.toInt(), 0xFFFEFCE8.toInt(), listOf("night", "sky")),
        IosEmojiEntry("nature_star", "Star", "star", "Nature", "⭐", IosEmojiVisualKind.NATURE_STAR, 0xFFFDE047.toInt(), 0xFFD97706.toInt(), 0xFFFFFBEB.toInt(), listOf("gold", "best")),
        IosEmojiEntry("nature_cloud", "Cloud", "cloud", "Nature", "☁️", IosEmojiVisualKind.NATURE_CLOUD, 0xFFF8FAFC.toInt(), 0xFFCBD5E1.toInt(), 0xFFE0F2FE.toInt(), listOf("sky", "soft")),
        IosEmojiEntry("nature_rainbow", "Rainbow", "rainbow", "Nature", "🌈", IosEmojiVisualKind.NATURE_RAINBOW, 0xFFFB7185.toInt(), 0xFF38BDF8.toInt(), 0xFFFDE047.toInt(), listOf("color", "happy")),
        IosEmojiEntry("nature_fire", "Fire", "fire", "Nature", "🔥", IosEmojiVisualKind.NATURE_FIRE, 0xFFFDE047.toInt(), 0xFFEF4444.toInt(), 0xFFF97316.toInt(), listOf("hot", "lit", "trending")),
        IosEmojiEntry("nature_snowflake", "Snowflake", "snow", "Nature", "❄️", IosEmojiVisualKind.NATURE_SNOWFLAKE, 0xFFE0F2FE.toInt(), 0xFF38BDF8.toInt(), 0xFFFFFFFF.toInt(), listOf("winter", "cold", "ice")),
        IosEmojiEntry("nature_rose", "Rose", "rose", "Nature", "🌹", IosEmojiVisualKind.NATURE_ROSE, 0xFFFB7185.toInt(), 0xFFBE123C.toInt(), 0xFF22C55E.toInt(), listOf("flower", "poetry", "urdu")),
        IosEmojiEntry("nature_tulip", "Tulip", "tulip", "Nature", "🌷", IosEmojiVisualKind.NATURE_TULIP, 0xFFF9A8D4.toInt(), 0xFFDB2777.toInt(), 0xFF22C55E.toInt(), listOf("wedding", "floral")),
        IosEmojiEntry("nature_blossom", "Blossom", "blossom", "Nature", "🌸", IosEmojiVisualKind.NATURE_BLOSSOM, 0xFFFBCFE8.toInt(), 0xFFEC4899.toInt(), 0xFFFDE047.toInt(), listOf("spring", "pink")),
        IosEmojiEntry("nature_leaf", "Leaf", "leaf", "Nature", "🍃", IosEmojiVisualKind.NATURE_LEAF, 0xFF86EFAC.toInt(), 0xFF16A34A.toInt(), 0xFFDCFCE7.toInt(), listOf("nature", "fresh")),
        IosEmojiEntry("nature_lightning", "Lightning", "bolt", "Nature", "⚡", IosEmojiVisualKind.NATURE_LIGHTNING, 0xFFFEF08A.toInt(), 0xFFF59E0B.toInt(), 0xFFFFFFFF.toInt(), listOf("fast", "energy", "flash")),
        IosEmojiEntry("nature_wave", "Wave", "ocean", "Nature", "🌊", IosEmojiVisualKind.NATURE_WAVE, 0xFF7DD3FC.toInt(), 0xFF0369A1.toInt(), 0xFFFFFFFF.toInt(), listOf("sea", "surf", "summer")),

        // === FOOD (12) ===
        IosEmojiEntry("food_pizza", "Pizza", "pizza", "Food", "🍕", IosEmojiVisualKind.FOOD_PIZZA, 0xFFFDE047.toInt(), 0xFFD97706.toInt(), 0xFFEF4444.toInt(), listOf("cheese", "snack")),
        IosEmojiEntry("food_burger", "Burger", "burger", "Food", "🍔", IosEmojiVisualKind.FOOD_BURGER, 0xFFF59E0B.toInt(), 0xFF92400E.toInt(), 0xFF22C55E.toInt(), listOf("fastfood", "yum")),
        IosEmojiEntry("food_coffee", "Coffee / Chai", "chai", "Food", "☕", IosEmojiVisualKind.FOOD_COFFEE, 0xFFF8FAFC.toInt(), 0xFF94A3B8.toInt(), 0xFF78350F.toInt(), listOf("tea", "cafe", "urdu")),
        IosEmojiEntry("food_cake", "Cake", "cake", "Food", "🎂", IosEmojiVisualKind.FOOD_CAKE, 0xFFFBCFE8.toInt(), 0xFFEC4899.toInt(), 0xFFFDE047.toInt(), listOf("birthday", "party")),
        IosEmojiEntry("food_ice_cream", "Ice Cream", "icecream", "Food", "🍦", IosEmojiVisualKind.FOOD_ICE_CREAM, 0xFFFDE68A.toInt(), 0xFFF472B6.toInt(), 0xFFD97706.toInt(), listOf("sweet", "summer")),
        IosEmojiEntry("food_strawberry", "Strawberry", "strawberry", "Food", "🍓", IosEmojiVisualKind.FOOD_STRAWBERRY, 0xFFFF5C7A.toInt(), 0xFFBE123C.toInt(), 0xFF22C55E.toInt(), listOf("berry", "fruit")),
        IosEmojiEntry("food_avocado", "Avocado", "avocado", "Food", "🥑", IosEmojiVisualKind.FOOD_AVOCADO, 0xFFBEF264.toInt(), 0xFF15803D.toInt(), 0xFF78350F.toInt(), listOf("healthy", "green")),
        IosEmojiEntry("food_donut", "Donut", "donut", "Food", "🍩", IosEmojiVisualKind.FOOD_DONUT, 0xFFF472B6.toInt(), 0xFFD97706.toInt(), 0xFFFDE047.toInt(), listOf("sweet", "dessert")),
        IosEmojiEntry("food_fries", "Fries", "fries", "Food", "🍟", IosEmojiVisualKind.FOOD_FRIES, 0xFFFDE047.toInt(), 0xFFDC2626.toInt(), 0xFFCA8A04.toInt(), listOf("snack", "crispy")),
        IosEmojiEntry("food_watermelon", "Watermelon", "watermelon", "Food", "🍉", IosEmojiVisualKind.FOOD_WATERMELON, 0xFFFB7185.toInt(), 0xFF16A34A.toInt(), 0xFF1E293B.toInt(), listOf("summer", "juicy")),
        IosEmojiEntry("food_popcorn", "Popcorn", "popcorn", "Food", "🍿", IosEmojiVisualKind.FOOD_POPCORN, 0xFFFEF08A.toInt(), 0xFFEF4444.toInt(), 0xFFFFFFFF.toInt(), listOf("movie", "cinema")),
        IosEmojiEntry("food_grapes", "Grapes", "grapes", "Food", "🍇", IosEmojiVisualKind.FOOD_GRAPES, 0xFFC084FC.toInt(), 0xFF6D28D9.toInt(), 0xFF22C55E.toInt(), listOf("fruit", "purple")),

        // === OBJECTS (12) ===
        IosEmojiEntry("obj_clapper", "Clapper", "clapper", "Objects", "🎬", IosEmojiVisualKind.OBJ_CLAPPER, 0xFF475569.toInt(), 0xFF0F172A.toInt(), 0xFFF8FAFC.toInt(), listOf("movie", "edit", "cut")),
        IosEmojiEntry("obj_camera", "Camera", "camera", "Objects", "🎥", IosEmojiVisualKind.OBJ_CAMERA, 0xFF64748B.toInt(), 0xFF1E293B.toInt(), 0xFF67DCEB.toInt(), listOf("film", "shoot", "video")),
        IosEmojiEntry("obj_mic", "Studio Mic", "mic", "Objects", "🎙️", IosEmojiVisualKind.OBJ_MIC, 0xFFE2E8F0.toInt(), 0xFF475569.toInt(), 0xFFA78BFA.toInt(), listOf("voice", "podcast")),
        IosEmojiEntry("obj_headphones", "Headphones", "headphones", "Objects", "🎧", IosEmojiVisualKind.OBJ_HEADPHONES, 0xFFA78BFA.toInt(), 0xFF4C1D95.toInt(), 0xFF67DCEB.toInt(), listOf("audio", "music")),
        IosEmojiEntry("obj_crown", "Crown", "crown", "Objects", "👑", IosEmojiVisualKind.OBJ_CROWN, 0xFFFDE047.toInt(), 0xFFB45309.toInt(), 0xFFFB7185.toInt(), listOf("king", "vip", "pro")),
        IosEmojiEntry("obj_diamond", "Diamond", "diamond", "Objects", "💎", IosEmojiVisualKind.OBJ_DIAMOND, 0xFFBAE6FD.toInt(), 0xFF0284C7.toInt(), 0xFFFFFFFF.toInt(), listOf("gem", "luxury")),
        IosEmojiEntry("obj_gift", "Gift Box", "gift", "Objects", "🎁", IosEmojiVisualKind.OBJ_GIFT, 0xFFFB7185.toInt(), 0xFFBE123C.toInt(), 0xFFFDE047.toInt(), listOf("present", "eid")),
        IosEmojiEntry("obj_balloon", "Balloon", "balloon", "Objects", "🎈", IosEmojiVisualKind.OBJ_BALLOON, 0xFFFF5C7A.toInt(), 0xFFBE123C.toInt(), 0xFFFFFFFF.toInt(), listOf("party", "birthday")),
        IosEmojiEntry("obj_rocket", "Rocket", "rocket", "Objects", "🚀", IosEmojiVisualKind.OBJ_ROCKET, 0xFFF8FAFC.toInt(), 0xFF94A3B8.toInt(), 0xFFEF4444.toInt(), listOf("viral", "boost", "launch")),
        IosEmojiEntry("obj_trophy", "Trophy", "trophy", "Objects", "🏆", IosEmojiVisualKind.OBJ_TROPHY, 0xFFFDE047.toInt(), 0xFFB45309.toInt(), 0xFFFFFBEB.toInt(), listOf("win", "award", "gold")),
        IosEmojiEntry("obj_bell", "Bell", "bell", "Objects", "🔔", IosEmojiVisualKind.OBJ_BELL, 0xFFFDE047.toInt(), 0xFFD97706.toInt(), 0xFF78350F.toInt(), listOf("subscribe", "alert")),
        IosEmojiEntry("obj_music", "Music Note", "music", "Objects", "🎵", IosEmojiVisualKind.OBJ_MUSIC, 0xFF67DCEB.toInt(), 0xFF7C3AED.toInt(), 0xFFFFFFFF.toInt(), listOf("song", "beat")),

        // === SYMBOLS (12) ===
        IosEmojiEntry("sym_hundred", "100", "hundred", "Symbols", "💯", IosEmojiVisualKind.SYM_HUNDRED, 0xFFFB7185.toInt(), 0xFFDC2626.toInt(), 0xFFFFFFFF.toInt(), listOf("perfect", "score")),
        IosEmojiEntry("sym_check", "Check", "check", "Symbols", "✅", IosEmojiVisualKind.SYM_CHECK, 0xFF6EE7B7.toInt(), 0xFF059669.toInt(), 0xFFFFFFFF.toInt(), listOf("done", "verified")),
        IosEmojiEntry("sym_sparkles", "Sparkles", "sparkles", "Symbols", "✨", IosEmojiVisualKind.SYM_SPARKLES, 0xFFFDE047.toInt(), 0xFFF59E0B.toInt(), 0xFFFFFFFF.toInt(), listOf("glow", "magic")),
        IosEmojiEntry("sym_glow_star", "Glow Star", "glow_star", "Symbols", "🌟", IosEmojiVisualKind.SYM_GLOW_STAR, 0xFFFEF08A.toInt(), 0xFFEAB308.toInt(), 0xFF67DCEB.toInt(), listOf("shine", "new")),
        IosEmojiEntry("sym_exclamation", "Alert", "exclamation", "Symbols", "❗", IosEmojiVisualKind.SYM_EXCLAMATION, 0xFFFF6B6B.toInt(), 0xFFB91C1C.toInt(), 0xFFFFFFFF.toInt(), listOf("important", "news")),
        IosEmojiEntry("sym_question", "Question", "question", "Symbols", "❓", IosEmojiVisualKind.SYM_QUESTION, 0xFFC4B5FD.toInt(), 0xFF6D28D9.toInt(), 0xFFFFFFFF.toInt(), listOf("ask", "why")),
        IosEmojiEntry("sym_infinity", "Infinity", "infinity", "Symbols", "♾️", IosEmojiVisualKind.SYM_INFINITY, 0xFF67DCEB.toInt(), 0xFF7C3AED.toInt(), 0xFFFFFFFF.toInt(), listOf("forever", "loop")),
        IosEmojiEntry("sym_warning", "Warning", "warning", "Symbols", "⚠️", IosEmojiVisualKind.SYM_WARNING, 0xFFFDE047.toInt(), 0xFFD97706.toInt(), 0xFF1E293B.toInt(), listOf("caution", "tip")),
        IosEmojiEntry("sym_peace", "Peace", "peace_sym", "Symbols", "☮️", IosEmojiVisualKind.SYM_PEACE, 0xFFA78BFA.toInt(), 0xFF5B21B6.toInt(), 0xFFFFFFFF.toInt(), listOf("calm", "love")),
        IosEmojiEntry("sym_plus", "Plus", "plus", "Symbols", "➕", IosEmojiVisualKind.SYM_PLUS, 0xFF38BDF8.toInt(), 0xFF0369A1.toInt(), 0xFFFFFFFF.toInt(), listOf("add", "new")),
        IosEmojiEntry("sym_heartbeat", "Pulse", "heartbeat", "Symbols", "💓", IosEmojiVisualKind.SYM_HEARTBEAT, 0xFFF472B6.toInt(), 0xFFBE185D.toInt(), 0xFFFFFFFF.toInt(), listOf("vibe", "beat")),
        IosEmojiEntry("sym_play", "Play", "play", "Symbols", "▶️", IosEmojiVisualKind.SYM_PLAY, 0xFFA78BFA.toInt(), 0xFF4F46E5.toInt(), 0xFFFFFFFF.toInt(), listOf("video", "start"))
    )

    private val byIdMap: Map<String, IosEmojiEntry> = entries.associateBy { it.id }
    private val byUnicodeMap: Map<String, IosEmojiEntry> = buildMap {
        this@IosStyleEmojiCatalog.entries.forEach { e ->
            put(e.unicodeGlyph, e)
            // Also index without variation selector U+FE0F so keyboard inputs always match
            val stripped = e.unicodeGlyph.replace("\uFE0F", "")
            if (stripped != e.unicodeGlyph) put(stripped, e)
        }
    }
    private val unicodeKeysDesc: List<String> = byUnicodeMap.keys.sortedByDescending { it.length }

    fun byId(id: String): IosEmojiEntry? = byIdMap[id]

    fun byUnicode(glyph: String): IosEmojiEntry? =
        byUnicodeMap[glyph] ?: byUnicodeMap[glyph.replace("\uFE0F", "")]

    fun search(query: String, category: String = "All"): List<IosEmojiEntry> {
        val q = query.trim().lowercase()
        return entries.filter { e ->
            val catOk = category == "All" || e.category.equals(category, ignoreCase = true)
            val qOk = q.isBlank() ||
                e.name.lowercase().contains(q) ||
                e.shortcode.lowercase().contains(q) ||
                e.category.lowercase().contains(q) ||
                e.tags.any { it.lowercase().contains(q) } ||
                e.unicodeGlyph == q
            catOk && qOk
        }
    }

    /**
     * Converts any matching Unicode emoji inside [text] into its `[ios:<id>]` token,
     * preserving non-matching characters and existing `[ce:...]` / `[ios:...]` tokens.
     */
    fun convertUnicodeToIosTokens(text: String): String {
        if (text.isEmpty()) return text
        val sb = StringBuilder(text.length + 16)
        var i = 0
        while (i < text.length) {
            var matched: Pair<String, IosEmojiEntry>? = null
            for (k in unicodeKeysDesc) {
                if (text.startsWith(k, startIndex = i)) {
                    val entry = byUnicodeMap[k]
                    if (entry != null) {
                        matched = k to entry
                        break
                    }
                }
            }
            if (matched != null) {
                sb.append(matched.second.inlineToken())
                i += matched.first.length
            } else {
                sb.append(text[i])
                i++
            }
        }
        return sb.toString()
    }

    /**
     * Converts `[ios:<id>]` tokens back into native Android Unicode glyphs without losing emoji positions.
     */
    fun convertIosTokensToUnicode(text: String): String {
        val regex = Regex("""\[ios:([a-zA-Z0-9_]+)\]""")
        return regex.replace(text) { m ->
            byId(m.groupValues[1])?.unicodeGlyph ?: m.value
        }
    }

    /**
     * Finds the first matching Unicode emoji at index [start] in [text].
     */
    fun matchUnicodeAt(text: String, start: Int): Pair<Int, IosEmojiEntry>? {
        for (k in unicodeKeysDesc) {
            if (text.startsWith(k, startIndex = start)) {
                val entry = byUnicodeMap[k] ?: continue
                return k.length to entry
            }
        }
        return null
    }

    private fun face(
        short: String,
        name: String,
        glyph: String,
        kind: IosEmojiVisualKind,
        tags: List<String>,
        primary: Int = 0xFFFFEA70.toInt(),
        secondary: Int = 0xFFF59E0B.toInt(),
        accent: Int = 0xFF451A03.toInt()
    ) = IosEmojiEntry(
        id = "face_$short",
        name = name,
        shortcode = short,
        category = "Faces",
        unicodeGlyph = glyph,
        visualKind = kind,
        primaryColor = primary,
        secondaryColor = secondary,
        accentColor = accent,
        tags = tags
    )

    private fun heart(
        id: String,
        name: String,
        glyph: String,
        kind: IosEmojiVisualKind,
        primary: Int,
        secondary: Int,
        tags: List<String>
    ) = IosEmojiEntry(
        id = id,
        name = name,
        shortcode = id,
        category = "Hearts",
        unicodeGlyph = glyph,
        visualKind = kind,
        primaryColor = primary,
        secondaryColor = secondary,
        accentColor = 0xFFFFFFFF.toInt(),
        tags = tags
    )

    private fun hand(
        short: String,
        name: String,
        glyph: String,
        kind: IosEmojiVisualKind,
        tags: List<String>
    ) = IosEmojiEntry(
        id = "hand_$short",
        name = name,
        shortcode = short,
        category = "Hands",
        unicodeGlyph = glyph,
        visualKind = kind,
        primaryColor = 0xFFFDE0A5.toInt(),
        secondaryColor = 0xFFE5A462.toInt(),
        accentColor = 0xFFB45309.toInt(),
        tags = tags
    )
}
