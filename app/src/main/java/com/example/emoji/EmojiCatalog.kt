package com.example.emoji

import androidx.compose.runtime.Immutable

@Immutable
data class EmojiEntry(
    val char: String,
    val keywords: String,
    val skinToneVariants: List<String> = emptyList()
)

enum class EmojiCategory(val labelBn: String, val iconEmoji: String) {
    RECENT("সাম্প্রতিক", "🕒"),
    SMILEYS("হাসি", "😀"),
    PEOPLE("মানুষ", "👋"),
    ANIMALS("প্রাণী", "🐶"),
    FOOD("খাবার", "🍛"),
    TRAVEL("ভ্রমণ", "✈️"),
    ACTIVITIES("খেলা", "⚽"),
    OBJECTS("বস্তু", "📱"),
    SYMBOLS("চিহ্ন", "❤️"),
    FLAGS("পতাকা", "🇧🇩")
}

/**
 * Pure Kotlin emoji catalog with English, Bangla, and Banglish search keywords,
 * plus skin-tone variants for people/hand gestures. Zero heavy bundled assets.
 */
object EmojiCatalog {

    private fun handVariants(base: String, t1: String, t2: String, t3: String, t4: String, t5: String) =
        listOf(base, t1, t2, t3, t4, t5)

    val byCategory: Map<EmojiCategory, List<EmojiEntry>> = linkedMapOf(
        EmojiCategory.SMILEYS to listOf(
            EmojiEntry("😀", "grin smile happy hashi হাসি খুশি আনন্দ"),
            EmojiEntry("😃", "smile happy joy hashi হাসি আনন্দ"),
            EmojiEntry("😄", "laugh smile happy hashi হাসি মজা"),
            EmojiEntry("😁", "grin teeth happy hashi হাসি"),
            EmojiEntry("😂", "laugh cry funny lol haha hashi হাসি কান্না মজা"),
            EmojiEntry("🤣", "rofl laugh funny haha মজা হাসি"),
            EmojiEntry("😊", "blush smile warm bhalo ভালো হাসি মিষ্টি"),
            EmojiEntry("😇", "angel innocent good ভালো"),
            EmojiEntry("🙂", "slight smile ok ঠিক আছে"),
            EmojiEntry("😉", "wink flirt চোখ মারা"),
            EmojiEntry("😌", "relieved calm peace শান্তি"),
            EmojiEntry("😍", "love heart eyes bhalobasha ভালোবাসা প্রেম"),
            EmojiEntry("🥰", "love hearts adore ভালোবাসা আদর"),
            EmojiEntry("😘", "kiss love চুমু ভালোবাসা"),
            EmojiEntry("😋", "yummy tasty food মজা খাবার সুস্বাদু"),
            EmojiEntry("😎", "cool sunglasses কুল"),
            EmojiEntry("🤩", "star wow excited অসাধারণ"),
            EmojiEntry("🥳", "party celebrate birthday উৎসব জন্মদিন"),
            EmojiEntry("🤔", "think hmm chinta চিন্তা ভাবনা"),
            EmojiEntry("🤨", "skeptical doubt সন্দেহ"),
            EmojiEntry("😐", "neutral meh সাধারণ"),
            EmojiEntry("🙄", "eyeroll annoyed বিরক্ত"),
            EmojiEntry("😴", "sleep tired ghum ঘুম ক্লান্ত"),
            EmojiEntry("😪", "sleepy tired ঘুম"),
            EmojiEntry("😢", "sad cry tear kanna কান্না দুঃখ"),
            EmojiEntry("😭", "cry sob sad kanna কান্না অনেক দুঃখ"),
            EmojiEntry("😔", "sad sorry mon kharap মন খারাপ"),
            EmojiEntry("😡", "angry mad raag রাগ"),
            EmojiEntry("🤬", "angry swear রাগ"),
            EmojiEntry("😱", "shock scared bhoy ভয়"),
            EmojiEntry("😳", "embarrassed blush লজ্জা"),
            EmojiEntry("🥺", "please puppy sad অনুরোধ"),
            EmojiEntry("🤗", "hug care জড়িয়ে"),
            EmojiEntry("🤭", "oops giggle লজ্জা হাসি"),
            EmojiEntry("🤐", "quiet secret চুপ"),
            EmojiEntry("🤒", "sick fever jor জ্বর অসুস্থ")
        ),
        EmojiCategory.PEOPLE to listOf(
            EmojiEntry("👋", "wave hello hi salam সালাম হ্যালো", handVariants("👋", "👋🏻", "👋🏼", "👋🏽", "👋🏾", "👋🏿")),
            EmojiEntry("👍", "thumbs up ok good yes bhalo ঠিক ভালো হ্যাঁ", handVariants("👍", "👍🏻", "👍🏼", "👍🏽", "👍🏾", "👍🏿")),
            EmojiEntry("👎", "thumbs down no bad na না খারাপ", handVariants("👎", "👎🏻", "👎🏼", "👎🏽", "👎🏾", "👎🏿")),
            EmojiEntry("👏", "clap applause bravo বাহবা তালি", handVariants("👏", "👏🏻", "👏🏼", "👏🏽", "👏🏾", "👏🏿")),
            EmojiEntry("🙏", "pray thanks please dhonnobad ধন্যবাদ দোয়া নমস্কার", handVariants("🙏", "🙏🏻", "🙏🏼", "🙏🏽", "🙏🏾", "🙏🏿")),
            EmojiEntry("🤝", "handshake deal agree চুক্তি বন্ধু", handVariants("🤝", "🤝🏻", "🤝🏼", "🤝🏽", "🤝🏾", "🤝🏿")),
            EmojiEntry("✌️", "peace victory joy জয় শান্তি", handVariants("✌️", "✌🏻", "✌🏼", "✌🏽", "✌🏾", "✌🏿")),
            EmojiEntry("🤞", "fingers crossed luck wish আশা দোয়া", handVariants("🤞", "🤞🏻", "🤞🏼", "🤞🏽", "🤞🏾", "🤞🏿")),
            EmojiEntry("👌", "ok nice fine দারুন ঠিক", handVariants("👌", "👌🏻", "👌🏼", "👌🏽", "👌🏾", "👌🏿")),
            EmojiEntry("🫶", "heart hands love ভালোবাসা", handVariants("🫶", "🫶🏻", "🫶🏼", "🫶🏽", "🫶🏾", "🫶🏿")),
            EmojiEntry("🙌", "hooray celebrate praise আলহামদুলিল্লাহ", handVariants("🙌", "🙌🏻", "🙌🏼", "🙌🏽", "🙌🏾", "🙌🏿")),
            EmojiEntry("💪", "strong power muscle শক্তি সাহস", handVariants("💪", "💪🏻", "💪🏼", "💪🏽", "💪🏾", "💪🏿")),
            EmojiEntry("🤲", "dua pray hands দোয়া প্রার্থনা", handVariants("🤲", "🤲🏻", "🤲🏼", "🤲🏽", "🤲🏾", "🤲🏿")),
            EmojiEntry("☝️", "one point up এক", handVariants("☝️", "☝🏻", "☝🏼", "☝🏽", "☝🏾", "☝🏿")),
            EmojiEntry("👉", "point right ডান", handVariants("👉", "👉🏻", "👉🏼", "👉🏽", "👉🏾", "👉🏿")),
            EmojiEntry("👈", "point left বাম", handVariants("👈", "👈🏻", "👈🏼", "👈🏽", "👈🏾", "👈🏿")),
            EmojiEntry("✍️", "write pen লেখা কলম", handVariants("✍️", "✍🏻", "✍🏼", "✍🏽", "✍🏾", "✍🏿")),
            EmojiEntry("🫂", "hug friend বন্ধু আলিঙ্গন")
        ),
        EmojiCategory.ANIMALS to listOf(
            EmojiEntry("🐶", "dog puppy kukur কুকুর"),
            EmojiEntry("🐱", "cat kitten biral বিড়াল"),
            EmojiEntry("🐯", "tiger bagh বাঘ বাংলা"),
            EmojiEntry("🦁", "lion singho সিংহ"),
            EmojiEntry("🐘", "elephant hati হাতি"),
            EmojiEntry("🐄", "cow goru গরু"),
            EmojiEntry("🐐", "goat chagol ছাগল"),
            EmojiEntry("🐓", "rooster murgi মুরগি"),
            EmojiEntry("🐦", "bird pakhi পাখি"),
            EmojiEntry("🦆", "duck hash হাঁস"),
            EmojiEntry("🐟", "fish mach মাছ"),
            EmojiEntry("🦋", "butterfly projapoti প্রজাপতি"),
            EmojiEntry("🐝", "bee moumachi মৌমাছি"),
            EmojiEntry("🌹", "rose golap ফুল গোলাপ"),
            EmojiEntry("🌸", "flower ful ফুল"),
            EmojiEntry("🌺", "hibiscus ful ফুল"),
            EmojiEntry("🌿", "leaf pata পাতা সবুজ"),
            EmojiEntry("🌳", "tree gach গাছ")
        ),
        EmojiCategory.FOOD to listOf(
            EmojiEntry("🍚", "rice bhat ভাত খাবার"),
            EmojiEntry("🍛", "curry biriyani khabar বিরিয়ানি তরকারি খাবার"),
            EmojiEntry("🍜", "noodles soup নুডুলস"),
            EmojiEntry("🍕", "pizza পিৎজা"),
            EmojiEntry("🍔", "burger বার্গার"),
            EmojiEntry("🍟", "fries ফ্রেঞ্চ ফ্রাই"),
            EmojiEntry("🥪", "sandwich স্যান্ডউইচ"),
            EmojiEntry("🥚", "egg dim ডিম"),
            EmojiEntry("🍗", "chicken mangsho মাংস মুরগি"),
            EmojiEntry("🥭", "mango aam আম ফল"),
            EmojiEntry("🍌", "banana kola কলা"),
            EmojiEntry("🍎", "apple apel আপেল"),
            EmojiEntry("🍉", "watermelon tormuj তরমুজ"),
            EmojiEntry("☕", "tea coffee cha চা কফি"),
            EmojiEntry("🍵", "tea cha green চা"),
            EmojiEntry("🥤", "drink juice শরবত পানি"),
            EmojiEntry("🍰", "cake birthday mishti কেক মিষ্টি"),
            EmojiEntry("🍫", "chocolate চকলেট")
        ),
        EmojiCategory.TRAVEL to listOf(
            EmojiEntry("🏠", "home bari house বাড়ি ঘর"),
            EmojiEntry("🏢", "office building অফিস"),
            EmojiEntry("🕌", "mosque masjid মসজিদ"),
            EmojiEntry("🏫", "school college স্কুল কলেজ"),
            EmojiEntry("🏥", "hospital doctor হাসপাতাল"),
            EmojiEntry("🚗", "car gari গাড়ি"),
            EmojiEntry("🚌", "bus বাস"),
            EmojiEntry("🚆", "train ট্রেন"),
            EmojiEntry("🏍️", "bike motorcycle বাইক"),
            EmojiEntry("🚲", "bicycle cycle সাইকেল"),
            EmojiEntry("🛺", "rickshaw cng auto রিকশা অটো"),
            EmojiEntry("✈️", "plane flight বিমান"),
            EmojiEntry("🚢", "boat launch ship নৌকা লঞ্চ"),
            EmojiEntry("🗺️", "map location মানচিত্র"),
            EmojiEntry("🌙", "moon chand চাঁদ ঈদ"),
            EmojiEntry("☀️", "sun roddur সূর্য সকাল"),
            EmojiEntry("🌧️", "rain brishti বৃষ্টি"),
            EmojiEntry("⛈️", "storm jhor ঝড়")
        ),
        EmojiCategory.ACTIVITIES to listOf(
            EmojiEntry("🏏", "cricket খেলা ক্রিকেট"),
            EmojiEntry("⚽", "football soccer ফুটবল খেলা"),
            EmojiEntry("🏸", "badminton ব্যাডমিন্টন"),
            EmojiEntry("🎮", "game gaming গেম"),
            EmojiEntry("🎵", "music gaan গান"),
            EmojiEntry("🎶", "music song গান"),
            EmojiEntry("🎬", "movie film cinema সিনেমা"),
            EmojiEntry("📸", "camera photo ছবি"),
            EmojiEntry("🎨", "art draw আঁকা"),
            EmojiEntry("🎉", "party congrats অভিনন্দন উৎসব"),
            EmojiEntry("🎊", "celebrate উৎসব"),
            EmojiEntry("🏆", "trophy win পুরস্কার জয়"),
            EmojiEntry("🥇", "gold first medal প্রথম"),
            EmojiEntry("🎁", "gift upohar উপহার"),
            EmojiEntry("🎈", "balloon বেলুন"),
            EmojiEntry("📚", "books study boi বই পড়া")
        ),
        EmojiCategory.OBJECTS to listOf(
            EmojiEntry("📱", "phone mobile মোবাইল ফোন"),
            EmojiEntry("💻", "laptop computer ল্যাপটপ কম্পিউটার"),
            EmojiEntry("⌨️", "keyboard কিবোর্ড"),
            EmojiEntry("🎙️", "mic microphone voice মাইক ভয়েস"),
            EmojiEntry("🎧", "headphone audio হেডফোন"),
            EmojiEntry("⏰", "alarm clock time সময় ঘড়ি"),
            EmojiEntry("📅", "calendar date তারিখ"),
            EmojiEntry("📝", "note write নোট লেখা"),
            EmojiEntry("📌", "pin important পিন"),
            EmojiEntry("🔒", "lock privacy safe নিরাপদ পাসওয়ার্ড"),
            EmojiEntry("🔑", "key password চাবি"),
            EmojiEntry("💡", "idea light আলো বুদ্ধি"),
            EmojiEntry("💵", "money taka টাকা"),
            EmojiEntry("📦", "package delivery পার্সেল"),
            EmojiEntry("🛒", "shopping বাজার"),
            EmojiEntry("✉️", "email message চিঠি মেসেজ")
        ),
        EmojiCategory.SYMBOLS to listOf(
            EmojiEntry("❤️", "red heart love bhalobasha ভালোবাসা লাল হৃদয়"),
            EmojiEntry("🧡", "orange heart love ভালোবাসা"),
            EmojiEntry("💛", "yellow heart love ভালোবাসা"),
            EmojiEntry("💚", "green heart love bangladesh সবুজ ভালোবাসা"),
            EmojiEntry("💙", "blue heart love নীল ভালোবাসা"),
            EmojiEntry("💜", "purple heart love ভালোবাসা"),
            EmojiEntry("🖤", "black heart love কালো ভালোবাসা"),
            EmojiEntry("🤍", "white heart love সাদা ভালোবাসা"),
            EmojiEntry("💔", "broken heart sad কষ্ট"),
            EmojiEntry("💖", "sparkling heart love ভালোবাসা"),
            EmojiEntry("✨", "sparkle shine নক্ষত্র ঝিলিক"),
            EmojiEntry("🔥", "fire lit agun আগুন"),
            EmojiEntry("💯", "100 perfect শতভাগ"),
            EmojiEntry("✅", "check done ok yes হ্যাঁ সম্পন্ন"),
            EmojiEntry("❌", "cross no wrong না ভুল"),
            EmojiEntry("⚠️", "warning alert সতর্কতা"),
            EmojiEntry("❓", "question prosno প্রশ্ন"),
            EmojiEntry("❗", "exclamation alert জরুরি")
        ),
        EmojiCategory.FLAGS to listOf(
            EmojiEntry("🇧🇩", "bangladesh bd bangla বাংলাদেশ পতাকা"),
            EmojiEntry("🇮🇳", "india ভারত"),
            EmojiEntry("🇵🇰", "pakistan পাকিস্তান"),
            EmojiEntry("🇸🇦", "saudi arabia সৌদি"),
            EmojiEntry("🇦🇪", "uae dubai দুবাই"),
            EmojiEntry("🇺🇸", "usa america আমেরিকা"),
            EmojiEntry("🇬🇧", "uk britain যুক্তরাজ্য"),
            EmojiEntry("🇨🇦", "canada কানাডা"),
            EmojiEntry("🇲🇾", "malaysia মালয়েশিয়া"),
            EmojiEntry("🇸🇬", "singapore সিঙ্গাপুর"),
            EmojiEntry("🇯🇵", "japan জাপান"),
            EmojiEntry("🇩🇪", "germany জার্মানি")
        )
    )

    val allEntries: List<EmojiEntry> = byCategory.values.flatten()

    fun search(query: String): List<EmojiEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return allEntries.filter { entry ->
            entry.char == q || entry.keywords.contains(q, ignoreCase = true)
        }
    }

    fun getEntriesForCategory(category: EmojiCategory, recentChars: List<String>): List<EmojiEntry> {
        if (category == EmojiCategory.RECENT) {
            if (recentChars.isEmpty()) {
                return listOf(
                    EmojiEntry("😀", "smile"), EmojiEntry("😂", "laugh"), EmojiEntry("❤️", "love"),
                    EmojiEntry("👍", "ok"), EmojiEntry("🙏", "thanks"), EmojiEntry("🇧🇩", "bd"),
                    EmojiEntry("🥰", "love"), EmojiEntry("😊", "smile"), EmojiEntry("🔥", "fire"),
                    EmojiEntry("✨", "sparkle"), EmojiEntry("👏", "clap"), EmojiEntry("😢", "sad")
                )
            }
            val map = allEntries.associateBy { it.char }
            return recentChars.map { ch -> map[ch] ?: EmojiEntry(ch, "") }
        }
        return byCategory[category].orEmpty()
    }
}
