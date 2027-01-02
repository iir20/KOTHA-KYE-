package com.example.text

import com.example.data.db.DictionaryWord

/**
 * Gboard-style 3-slot suggestion model:
 * - Slot 1: typed / original word (tap to keep as-is)
 * - Slot 2: best conversion or correction (highlighted when auto-apply on Space is confident)
 * - Slot 3: alternative spelling / conjunct / next-word prediction
 */
data class SuggestionItem(
    val text: String,
    val isPrimary: Boolean = false,
    val isOriginal: Boolean = false,
    val confidence: Float = 0f
)

data class SuggestionBarResult(
    val items: List<SuggestionItem>,
    val autoAcceptCandidate: String? = null,
    val autoAcceptConfidence: Float = 0f
) {
    val plainTexts: List<String> get() = items.map { it.text }
}

/**
 * Fast, 100% offline, deterministic Avro-inspired Banglish → Bangla transliteration engine,
 * common Bangla dictionary with bigram next-word prediction, and English QWERTY helper.
 *
 * Preserves intentional English words, URLs, emails, usernames, hashtags, and code strings.
 */
object BanglishTransliterator {

    // Intentional English / technical words that should NOT be force-converted in mixed Banglish sentences
    val intentionalEnglishWords: Set<String> = setOf(
        "office", "meeting", "class", "college", "school", "university", "exam", "note", "notes",
        "facebook", "whatsapp", "messenger", "youtube", "google", "chrome", "android", "phone",
        "mobile", "laptop", "computer", "internet", "wifi", "email", "mail", "message", "msg",
        "video", "audio", "call", "chat", "group", "post", "comment", "like", "share", "link",
        "app", "update", "download", "upload", "file", "pdf", "photo", "camera", "password",
        "login", "ok", "okay", "bye", "hi", "hello", "hey", "thanks", "thank", "sorry", "please",
        "yes", "sir", "boss", "team", "project", "report", "online", "offline", "time", "today",
        "tomorrow", "bank", "card", "cash", "order", "delivery", "home", "bus", "train", "ticket",
        "doctor", "hospital", "medicine", "game", "cricket", "football", "music", "movie", "song",
        "cafe", "coffee", "restaurant", "burger", "pizza", "nothing", "kothakey", "gboard"
    )

    // Curated everyday Banglish lexicon with primary + variant spellings (150+ entries)
    val lexicon: Map<String, List<String>> = linkedMapOf(
        // Pronouns & people
        "ami" to listOf("আমি", "আমিও"),
        "amio" to listOf("আমিও"),
        "amra" to listOf("আমরা"),
        "amar" to listOf("আমার"),
        "amader" to listOf("আমাদের"),
        "amake" to listOf("আমাকে"),
        "tumi" to listOf("তুমি", "তুমিও"),
        "tumio" to listOf("তুমিও"),
        "tomra" to listOf("তোমরা"),
        "tomar" to listOf("তোমার"),
        "tomader" to listOf("তোমাদের"),
        "tomake" to listOf("তোমাকে"),
        "tui" to listOf("তুই"),
        "tor" to listOf("তোর"),
        "toke" to listOf("তোকে"),
        "apni" to listOf("আপনি"),
        "apnar" to listOf("আপনার"),
        "apnake" to listOf("আপনাকে"),
        "apnara" to listOf("আপনারা"),
        "she" to listOf("সে"),
        "se" to listOf("সে"),
        "tar" to listOf("তার"),
        "take" to listOf("তাকে"),
        "tara" to listOf("তারা"),
        "tader" to listOf("তাদের"),
        "ei" to listOf("এই"),
        "oi" to listOf("ওই"),
        "eta" to listOf("এটা"),
        "ota" to listOf("ওটা"),
        "ke" to listOf("কে"),
        "kar" to listOf("কার"),
        "kake" to listOf("কাকে"),
        "keu" to listOf("কেউ"),
        "shob" to listOf("সব"),
        "sob" to listOf("সব"),
        "shobai" to listOf("সবাই"),
        "sobai" to listOf("সবাই"),
        "bondhu" to listOf("বন্ধু"),
        "bhai" to listOf("ভাই"),
        "vai" to listOf("ভাই"),
        "apu" to listOf("আপু"),
        "baba" to listOf("বাবা"),
        "ma" to listOf("মা"),
        "maa" to listOf("মা"),
        "bon" to listOf("বোন"),
        "mama" to listOf("মামা"),
        "kaka" to listOf("কাকা"),
        "dada" to listOf("দাদা"),
        "didi" to listOf("দিদি"),

        // Greetings & common expressions
        "kemon" to listOf("কেমন"),
        "acho" to listOf("আছো", "আছ"),
        "achho" to listOf("আছো"),
        "achen" to listOf("আছেন"),
        "achhen" to listOf("আছেন"),
        "achi" to listOf("আছি"),
        "achhi" to listOf("আছি"),
        "ashi" to listOf("আসি"),
        "valo" to listOf("ভালো", "ভাল"),
        "bhalo" to listOf("ভালো", "ভাল"),
        "falo" to listOf("ভালো"),
        "bhalobashi" to listOf("ভালোবাসি"),
        "valobashi" to listOf("ভালোবাসি"),
        "bhalobasha" to listOf("ভালোবাসা"),
        "valobasha" to listOf("ভালোবাসা"),
        "khub" to listOf("খুব"),
        "khoob" to listOf("খুব"),
        "onek" to listOf("অনেক"),
        "dhonnobad" to listOf("ধন্যবাদ"),
        "dhonyobad" to listOf("ধন্যবাদ"),
        "shukriya" to listOf("শুকরিয়া"),
        "assalamu" to listOf("আসসালামু"),
        "alaikum" to listOf("আলাইকুম"),
        "salam" to listOf("সালাম"),
        "nomoskar" to listOf("নমস্কার"),
        "shubho" to listOf("শুভ"),
        "shuvo" to listOf("শুভ"),
        "suvo" to listOf("শুভ"),
        "shokal" to listOf("সকাল"),
        "sokal" to listOf("সকাল"),
        "sokale" to listOf("সকালে"),
        "bikal" to listOf("বিকাল"),
        "raat" to listOf("রাত"),
        "rat" to listOf("রাত"),
        "rate" to listOf("রাতে"),
        "dupur" to listOf("দুপুর"),
        "bangla" to listOf("বাংলা"),
        "bangladesh" to listOf("বাংলাদেশ"),
        "dhaka" to listOf("ঢাকা"),
        "savar" to listOf("সাভার"),
        "ashulia" to listOf("আশুলিয়া"),
        "jamgora" to listOf("জামগড়া"),
        "chittagong" to listOf("চট্টগ্রাম"),
        "sylhet" to listOf("সিলেট"),
        "rajshahi" to listOf("রাজশাহী"),
        "khulna" to listOf("খুলনা"),

        // Verbs (present, continuous, future, past)
        "jacchi" to listOf("যাচ্ছি"),
        "jachhi" to listOf("যাচ্ছি"),
        "jachi" to listOf("যাচ্ছি"),
        "zacchi" to listOf("যাচ্ছি"),
        "jabo" to listOf("যাবো", "যাব"),
        "zabo" to listOf("যাবো", "যাব"),
        "jao" to listOf("যাও"),
        "jay" to listOf("যায়"),
        "jai" to listOf("যাই"),
        "gechi" to listOf("গেছি"),
        "giyechi" to listOf("গিয়েছি"),
        "hocche" to listOf("হচ্ছে"),
        "hoche" to listOf("হচ্ছে"),
        "hochhe" to listOf("হচ্ছে"),
        "hoy" to listOf("হয়"),
        "hoi" to listOf("হই"),
        "hobe" to listOf("হবে"),
        "hobena" to listOf("হবে না"),
        "hoyeche" to listOf("হয়েছে"),
        "hoyechhe" to listOf("হয়েছে"),
        "holo" to listOf("হলো", "হল"),
        "korchi" to listOf("করছি"),
        "korchhi" to listOf("করছি"),
        "korcho" to listOf("করছো"),
        "korchen" to listOf("করছেন"),
        "korbo" to listOf("করবো", "করব"),
        "korechi" to listOf("করেছি"),
        "koro" to listOf("করো", "কর"),
        "kore" to listOf("করে"),
        "korte" to listOf("করতে"),
        "korben" to listOf("করবেন"),
        "bolchi" to listOf("বলছি"),
        "bolcho" to listOf("বলছো"),
        "bolbo" to listOf("বলবো"),
        "bolo" to listOf("বলো", "বল"),
        "bole" to listOf("বলে"),
        "bolte" to listOf("বলতে"),
        "aschi" to listOf("আসছি"),
        "asbo" to listOf("আসবো"),
        "aso" to listOf("আসো"),
        "asho" to listOf("আসো"),
        "esho" to listOf("এসো"),
        "asche" to listOf("আসছে"),
        "khabo" to listOf("খাবো"),
        "khechi" to listOf("খেয়েছি"),
        "kheyechi" to listOf("খেয়েছি"),
        "khacchi" to listOf("খাচ্ছি"),
        "khao" to listOf("খাও"),
        "khete" to listOf("খেতে"),
        "dekhi" to listOf("দেখি"),
        "dekhchi" to listOf("দেখছি"),
        "dekhbo" to listOf("দেখবো"),
        "dekho" to listOf("দেখো"),
        "dekhe" to listOf("দেখে"),
        "dekhechi" to listOf("দেখেছি"),
        "parchi" to listOf("পারছি"),
        "parbo" to listOf("পারবো"),
        "parbona" to listOf("পারবো না"),
        "paro" to listOf("পারো"),
        "pari" to listOf("পারি"),
        "pare" to listOf("পারে"),
        "bujhi" to listOf("বুঝি"),
        "bujhchi" to listOf("বুঝছি"),
        "bujhlam" to listOf("বুঝলাম"),
        "bujlam" to listOf("বুঝলাম"),
        "bujhte" to listOf("বুঝতে"),
        "bujhechi" to listOf("বুঝেছি"),
        "jani" to listOf("জানি"),
        "jano" to listOf("জানো"),
        "janina" to listOf("জানি না"),
        "chai" to listOf("চাই"),
        "chao" to listOf("চাও"),
        "lagbe" to listOf("লাগবে"),
        "lagche" to listOf("লাগছে"),
        "lage" to listOf("লাগে"),
        "dorkar" to listOf("দরকার"),
        "pabo" to listOf("পাবো"),
        "dibo" to listOf("দিবো", "দেব"),
        "dao" to listOf("দাও"),
        "nao" to listOf("নাও"),
        "nibo" to listOf("নিবো"),
        "sunchi" to listOf("শুনছি"),
        "shunchi" to listOf("শুনছি"),
        "shuno" to listOf("শোনো"),
        "suno" to listOf("শোনো"),
        "likhchi" to listOf("লিখছি"),
        "likho" to listOf("লিখো"),
        "thik" to listOf("ঠিক"),
        "ache" to listOf("আছে"),
        "achhe" to listOf("আছে"),
        "chilo" to listOf("ছিলো", "ছিল"),
        "chhilo" to listOf("ছিলো", "ছিল"),
        "nei" to listOf("নেই"),
        "nai" to listOf("নাই"),
        "thako" to listOf("থাকো"),
        "thakbo" to listOf("থাকবো"),
        "thaki" to listOf("থাকি"),

        // Time, questions, connectors, particles
        "ekhon" to listOf("এখন"),
        "ekhoni" to listOf("এখনই"),
        "ekhono" to listOf("এখনো"),
        "aj" to listOf("আজ"),
        "ajke" to listOf("আজকে"),
        "kal" to listOf("কাল"),
        "kalke" to listOf("কালকে"),
        "gotokal" to listOf("গতকাল"),
        "agamikal" to listOf("আগামীকাল"),
        "pore" to listOf("পরে"),
        "age" to listOf("আগে"),
        "kotha" to listOf("কথা"),
        "kothay" to listOf("কোথায়"),
        "kothai" to listOf("কোথায়"),
        "ki" to listOf("কি", "কী"),
        "kii" to listOf("কী"),
        "keno" to listOf("কেন"),
        "kobe" to listOf("কবে"),
        "kokhon" to listOf("কখন"),
        "koto" to listOf("কত"),
        "kivabe" to listOf("কিভাবে"),
        "kibhabe" to listOf("কীভাবে"),
        "tai" to listOf("তাই"),
        "tobe" to listOf("তবে"),
        "kintu" to listOf("কিন্তু"),
        "ar" to listOf("আর"),
        "ebong" to listOf("এবং"),
        "ba" to listOf("বা"),
        "jodi" to listOf("যদি"),
        "karon" to listOf("কারণ"),
        "mane" to listOf("মানে"),
        "shudhu" to listOf("শুধু"),
        "sudhu" to listOf("শুধু"),
        "ekta" to listOf("একটা"),
        "ekdom" to listOf("একদম"),
        "ekhanei" to listOf("এখানেই"),
        "ekhane" to listOf("এখানে"),
        "okhane" to listOf("ওখানে"),
        "shekhane" to listOf("সেখানে"),
        "shathe" to listOf("সাথে"),
        "sathe" to listOf("সাথে"),
        "jonno" to listOf("জন্য"),
        "jonyo" to listOf("জন্য"),
        "theke" to listOf("থেকে"),
        "niye" to listOf("নিয়ে"),
        "diye" to listOf("দিয়ে"),
        "moddhe" to listOf("মধ্যে"),
        "upore" to listOf("উপরে"),
        "niche" to listOf("নিচে"),
        "na" to listOf("না"),
        "ha" to listOf("হ্যাঁ"),
        "haa" to listOf("হ্যাঁ"),
        "haan" to listOf("হ্যাঁ"),
        "hyan" to listOf("হ্যাঁ"),
        "accha" to listOf("আচ্ছা"),
        "achha" to listOf("আচ্ছা"),
        "assa" to listOf("আচ্ছা"),
        "besh" to listOf("বেশ"),
        "sundor" to listOf("সুন্দর"),
        "shundor" to listOf("সুন্দর"),
        "kharap" to listOf("খারাপ"),
        "boro" to listOf("বড়"),
        "choto" to listOf("ছোট"),
        "chhoto" to listOf("ছোট"),
        "notun" to listOf("নতুন"),
        "purono" to listOf("পুরোনো"),
        "sohoj" to listOf("সহজ"),
        "kothin" to listOf("কঠিন"),
        "taratari" to listOf("তাড়াতাড়ি"),
        "bistarito" to listOf("বিস্তারিত"),
        "khoma" to listOf("ক্ষমা"),
        "gyan" to listOf("জ্ঞান"),
        "biggan" to listOf("বিজ্ঞান"),
        "bhabna" to listOf("ভাবনা"),
        "vabna" to listOf("ভাবনা"),
        "khabar" to listOf("খাবার"),
        "pani" to listOf("পানি"),
        "cha" to listOf("চা"),
        "bari" to listOf("বাড়ি"),
        "basha" to listOf("বাসা"),
        "basa" to listOf("বাসা"),
        "bashay" to listOf("বাসায়"),
        "basay" to listOf("বাসায়"),
        "bashai" to listOf("বাসায়"),
        "ofise" to listOf("অফিসে"),
        "offise" to listOf("অফিসে"),
        "e" to listOf("এ"),
        "ghor" to listOf("ঘর"),
        "bazar" to listOf("বাজার"),
        "rasta" to listOf("রাস্তা"),
        "gari" to listOf("গাড়ি"),
        "somoy" to listOf("সময়"),
        "shomoy" to listOf("সময়"),
        "din" to listOf("দিন"),
        "kaaj" to listOf("কাজ"),
        "kaj" to listOf("কাজ"),
        "taka" to listOf("টাকা"),
        "shukh" to listOf("সুখ"),
        "dukkho" to listOf("দুঃখ"),
        "kosto" to listOf("কষ্ট"),
        "mon" to listOf("মন"),
        "prem" to listOf("প্রেম"),
        "shaanti" to listOf("শান্তি"),
        "shanti" to listOf("শান্তি"),
        "bissas" to listOf("বিশ্বাস"),
        "bishwas" to listOf("বিশ্বাস"),
        "asha" to listOf("আশা"),
        "swapno" to listOf("স্বপ্ন"),
        "shopno" to listOf("স্বপ্ন"),
        "ratul" to listOf("রাতুল"),
        // Mixed English words map back to English primary, Bangla secondary
        "office" to listOf("office", "অফিস"),
        "meeting" to listOf("meeting", "মিটিং"),
        "class" to listOf("class", "ক্লাস"),
        "whatsapp" to listOf("WhatsApp", "হোয়াটসঅ্যাপ"),
        "facebook" to listOf("Facebook", "ফেসবুক"),
        "messenger" to listOf("Messenger", "মেসেঞ্জার"),
        "youtube" to listOf("YouTube", "ইউটিউব"),
        "google" to listOf("Google", "গুগল")
    )

    // Everyday Bangla vocabulary for Bangla-mode prefix & conjunct suggestions
    val commonBanglaWords: List<String> = listOf(
        "আমি", "আমরা", "আমার", "আমাদের", "আমাকে", "তুমি", "তোমার", "তোমাকে", "আপনি", "আপনার",
        "আপনাকে", "সে", "তার", "তারা", "তাদের", "কেমন", "আছো", "আছেন", "আছি", "আছে", "আসি",
        "ভালো", "খুব", "অনেক", "ধন্যবাদ", "সালাম", "আসসালামু", "আলাইকুম", "শুভ", "সকাল", "রাত",
        "যাচ্ছি", "যাবো", "যাও", "যাই", "গিয়েছি", "হচ্ছে", "হবে", "হয়েছে", "হলো", "করছি", "করবো",
        "করেছি", "করো", "করে", "করতে", "বলছি", "বলবো", "বলো", "বলে", "আসছি", "আসবো", "আসো",
        "খাবো", "খেয়েছি", "খাচ্ছি", "দেখছি", "দেখবো", "দেখি", "পারছি", "পারবো", "বুঝি", "বুঝতে",
        "জানি", "চাই", "লাগবে", "লাগছে", "ঠিক", "নেই", "নাই", "ছিলো", "থাকো", "থাকবো", "এখন",
        "আজ", "আজকে", "কাল", "কালকে", "গতকাল", "আগামীকাল", "পরে", "আগে", "কথা", "কোথায়", "কেন",
        "কবে", "কখন", "কিভাবে", "কীভাবে", "তাই", "তবে", "কিন্তু", "এবং", "যদি", "কারণ", "শুধু",
        "একটা", "একদম", "এখানে", "ওখানে", "সেখানে", "সাথে", "জন্য", "থেকে", "নিয়ে", "দিয়ে",
        "মধ্যে", "হ্যাঁ", "আচ্ছা", "সুন্দর", "খারাপ", "নতুন", "সহজ", "কঠিন", "তাড়াতাড়ি", "সময়",
        "কাজ", "টাকা", "খাবার", "পানি", "বাড়ি", "বাজার", "গাড়ি", "বন্ধু", "ভাই", "আপু", "বাবা",
        "মা", "বোন", "বাংলা", "বাংলাদেশ", "ঢাকা", "সাভার", "আশুলিয়া", "জামগড়া", "চট্টগ্রাম",
        // Common conjunct showcase words
        "ক্ষমা", "ক্ষেত্রে", "ক্ষণ", "অক্ষর", "শিক্ষা", "পরীক্ষা", "জ্ঞান", "বিজ্ঞান", "সঞ্চয়",
        "পঞ্চম", "অঞ্চল", "অস্ত্র", "বস্ত্র", "রাস্তা", "তর্ক", "কার্য", "সূর্য", "ধৈর্য", "সতর্ক",
        "স্বপ্ন", "বিশ্বাস", "শ্রেষ্ঠ", "শ্রদ্ধা", "প্রশ্ন", "উত্তর", "মিত্র", "দুঃখ", "কষ্ট",
        "শান্তি", "ভালোবাসা", "পছন্দ", "সন্দেহ", "সন্তান", "সুস্থ", "ব্যবস্থা", "সমস্যা", "অবস্থা",
        "চট্টগ্রাম", "ড়", "ঢ়", "য়", "হঠাৎ", "উৎসব", "সৎ", "ভবিষ্যৎ"
    )

    // Simple deterministic next-word bigram predictions for Bangla
    val banglaBigrams: Map<String, List<String>> = mapOf(
        "আমি" to listOf("ভালো", "বাসায়", "যাচ্ছি", "এখন", "করছি"),
        "তুমি" to listOf("কেমন", "কোথায়", "কি", "কখন", "ভালো"),
        "আপনি" to listOf("কেমন", "কোথায়", "কি", "কখন", "বলুন"),
        "কেমন" to listOf("আছো", "আছেন", "লাগছে", "হয়েছে"),
        "ভালো" to listOf("আছি", "লাগছে", "থাকো", "হয়েছে", "মানুষ"),
        "খুব" to listOf("ভালো", "সুন্দর", "খারাপ", "দরকার", "খুশি"),
        "অনেক" to listOf("ধন্যবাদ", "ভালো", "কাজ", "সময়", "মানুষ"),
        "আসসালামু" to listOf("আলাইকুম"),
        "শুভ" to listOf("সকাল", "রাত", "সন্ধ্যা", "দিন", "জন্মদিন"),
        "আজকে" to listOf("আমি", "খুব", "বৃষ্টি", "অনেক", "কাজ"),
        "কালকে" to listOf("আমি", "সকালে", "যাবো", "দেখা", "অফিস"),
        "এখন" to listOf("যাবো", "আমি", "কোথায়", "কি", "ব্যস্ত"),
        "পারবো" to listOf("না", "ইনশাআল্লাহ", "আমি", "করতে"),
        "বাসায়" to listOf("আছি", "যাবো", "গিয়েছি", "থাকবো"),
        "অফিসে" to listOf("মিটিং", "আছি", "যাবো", "কাজ"),
        "মিটিং" to listOf("আছে", "শেষ", "হচ্ছে", "শুরু"),
        "বুঝলাম" to listOf("ভাই", "ঠিক", "ধন্যবাদ", "এখন"),
        "তোমার" to listOf("নাম", "সাথে", "কথা", "বাসা", "জন্য"),
        "আমার" to listOf("সাথে", "মন", "কাজ", "নাম", "বন্ধু"),
        "ধন্যবাদ" to listOf("ভাই", "আপু", "বন্ধু", "তোমাকে", "আপনাকে")
    )

    // Common English words + contractions + bigrams
    val commonEnglishWords: List<String> = listOf(
        "the", "and", "you", "that", "for", "with", "have", "this", "from", "they", "would",
        "there", "their", "what", "about", "which", "when", "make", "like", "time", "just",
        "know", "take", "people", "into", "your", "good", "some", "could", "them", "other",
        "than", "then", "now", "look", "only", "come", "its", "over", "think", "also", "back",
        "after", "use", "two", "how", "our", "work", "first", "well", "way", "even", "new",
        "want", "because", "any", "these", "give", "day", "most", "hello", "thanks", "please",
        "sorry", "okay", "great", "awesome", "tomorrow", "today", "meeting", "office", "message",
        "phone", "calling", "coming", "going", "ready", "friend", "happy", "birthday", "morning",
        "night", "good", "really", "actually", "definitely", "probably", "understand", "remember"
    )

    val englishContractions: Map<String, String> = mapOf(
        "im" to "I'm",
        "dont" to "don't",
        "cant" to "can't",
        "wont" to "won't",
        "didnt" to "didn't",
        "doesnt" to "doesn't",
        "isnt" to "isn't",
        "arent" to "aren't",
        "wasnt" to "wasn't",
        "youre" to "you're",
        "theyre" to "they're",
        "were" to "we're",
        "ive" to "I've",
        "ill" to "I'll",
        "id" to "I'd",
        "thats" to "that's",
        "whats" to "what's",
        "lets" to "let's",
        "couldnt" to "couldn't",
        "shouldnt" to "shouldn't",
        "wouldnt" to "wouldn't"
    )

    val englishBigrams: Map<String, List<String>> = mapOf(
        "i" to listOf("am", "will", "have", "think", "can"),
        "how" to listOf("are", "is", "about", "do"),
        "are" to listOf("you", "we", "they"),
        "thank" to listOf("you", "god"),
        "good" to listOf("morning", "night", "idea", "luck"),
        "see" to listOf("you", "tomorrow", "soon"),
        "i'm" to listOf("going", "coming", "sorry", "fine", "good")
    )

    /** Returns true if token looks like a URL, email, @username, #tag, number, or code token. */
    fun shouldPreserveRaw(token: String): Boolean {
        if (token.isEmpty()) return false
        val lower = token.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("www.")) return true
        if (token.contains('@') || token.contains('_') || token.contains('/') || token.contains('\\')) return true
        if (token.startsWith("#") || token.contains(".com") || token.contains(".org") || token.contains(".net") || token.contains(".bd")) return true
        if (token.all { it.isDigit() || it == '.' || it == ',' }) return true
        if (token.any { it.isDigit() } && token.any { it.isLetter() }) return true
        // CamelCase code identifiers (e.g. myFunction)
        if (token.length > 2 && token[0].isLowerCase() && token.drop(1).any { it.isUpperCase() }) return true
        return false
    }

    /**
     * Rule-based phonetic Roman Banglish → Bangla transliterator.
     * Supports digraphs, vowel signs vs independent vowels, inherent 'o', and common conjuncts.
     */
    fun transliterate(input: String): String {
        val raw = input.trim()
        if (raw.isEmpty() || shouldPreserveRaw(raw)) return raw
        val lower = raw.lowercase()
        lexicon[lower]?.firstOrNull()?.let { return it }

        val sb = StringBuilder()
        var i = 0
        val len = lower.length
        var prevWasConsonant = false

        while (i < len) {
            val rem = len - i
            val c1 = lower[i]

            // Handle punctuation / non-letters directly
            if (!c1.isLetter()) {
                sb.append(c1)
                prevWasConsonant = false
                i++
                continue
            }

            // 1. Check 4-char & 3-char phonetic sequences first
            val s3 = if (rem >= 3) lower.substring(i, i + 3) else ""
            val s2 = if (rem >= 2) lower.substring(i, i + 2) else ""

            val special3: String? = when (s3) {
                "ksh" -> "ক্ষ"
                "kkh" -> "ক্ষ"
                "chh" -> "ছ"
                "cch" -> "চ্ছ"
                "jng" -> "জ্ঞ"
                "nch" -> "ঞ্চ"
                "str" -> "স্ত্র"
                "rri" -> if (prevWasConsonant) "ৃ" else "ঋ"
                else -> null
            }
            if (special3 != null) {
                val isVowel = s3 == "rri"
                sb.append(special3)
                prevWasConsonant = !isVowel
                i += 3
                continue
            }

            // 2. Check 2-char digraph vowels
            val vowel2: String? = when (s2) {
                "aa" -> if (prevWasConsonant) "া" else "আ"
                "ee", "ii" -> if (prevWasConsonant) "ী" else "ঈ"
                "oo" -> if (prevWasConsonant) "ূ" else "ঊ"
                "ou" -> if (prevWasConsonant) "ৌ" else "ঔ"
                "oi" -> if (prevWasConsonant) "ৈ" else "ঐ"
                "ri" -> if (prevWasConsonant) "ৃ" else "ঋ"
                else -> null
            }
            if (vowel2 != null) {
                sb.append(vowel2)
                prevWasConsonant = false
                i += 2
                continue
            }

            // 3. Check 2-char digraph consonants
            val cons2: String? = when (s2) {
                "kh" -> "খ"
                "gh" -> "ঘ"
                "ng" -> "ং"
                "ch" -> "চ"
                "jh" -> "ঝ"
                "th" -> "থ"
                "dh" -> "ধ"
                "ph" -> "ফ"
                "bh" -> "ভ"
                "sh" -> "শ"
                "rk" -> "র্ক"
                "ry" -> "র্য"
                "gg" -> "জ্ঞ"
                "gn" -> "জ্ঞ"
                "nt" -> "ন্ত"
                "nd" -> "ন্দ"
                "st" -> "স্ত"
                "pr" -> "প্র"
                "tr" -> "ত্র"
                "kr" -> "ক্র"
                "br" -> "ব্র"
                else -> null
            }
            if (cons2 != null) {
                sb.append(cons2)
                prevWasConsonant = s2 != "ng"
                i += 2
                continue
            }

            // 4. Single vowels
            val singleVowel: String? = when (c1) {
                'a' -> if (prevWasConsonant) "া" else "আ"
                'i' -> if (prevWasConsonant) "ি" else "ই"
                'u' -> if (prevWasConsonant) "ু" else "উ"
                'e' -> if (prevWasConsonant) "ে" else "এ"
                'o' -> if (prevWasConsonant) {
                    // Inherent 'o' inside word drops matra unless at word end (e.g. acho -> আছো, koro -> করো)
                    if (i == len - 1) "ো" else ""
                } else "অ"
                else -> null
            }
            if (singleVowel != null) {
                sb.append(singleVowel)
                prevWasConsonant = false
                i++
                continue
            }

            // 5. Single consonants
            val singleCons = when (c1) {
                'k', 'c', 'q' -> "ক"
                'g' -> "গ"
                'j', 'z' -> "জ"
                't' -> "ত"
                'd' -> "দ"
                'n' -> "ন"
                'p' -> "প"
                'f' -> "ফ"
                'b' -> "ব"
                'v' -> "ভ"
                'm' -> "ম"
                'y' -> if (prevWasConsonant && i < len - 1) "্য" else "য়"
                'r' -> "র"
                'l' -> "ল"
                's' -> "স"
                'h' -> "হ"
                'w' -> "ও"
                'x' -> "ক্স"
                else -> c1.toString()
            }
            sb.append(singleCons)
            prevWasConsonant = c1 != 'w'
            i++
        }
        return sb.toString()
    }

    /**
     * Generates a Gboard-style 3-slot suggestion bar for Bangla, Banglish, or English.
     */
    fun buildSuggestionBar(
        currentWord: String,
        previousWord: String,
        mode: SuggestionLanguageMode,
        dictionaryWords: List<DictionaryWord>,
        userPreferredConversions: Map<String, String> = emptyMap(),
        autoConvertBanglish: Boolean = true
    ): SuggestionBarResult {
        val query = currentWord.trim()
        val prevClean = previousWord.trim().trimEnd('।', '.', ',', '?', '!')

        // Empty current word → show next-word predictions + frequent dictionary words
        if (query.isEmpty()) {
            val nextWords = when (mode) {
                SuggestionLanguageMode.ENGLISH -> englishBigrams[prevClean.lowercase()].orEmpty()
                SuggestionLanguageMode.BANGLA, SuggestionLanguageMode.BANGLISH ->
                    banglaBigrams[prevClean].orEmpty()
            }
            val merged = (nextWords + dictionaryWords.take(3).map { it.word }).distinct().take(3)
            val fallback = if (merged.isEmpty()) {
                if (mode == SuggestionLanguageMode.ENGLISH) listOf("I", "the", "hello")
                else listOf("আমি", "কেমন", "ভালো")
            } else merged
            return SuggestionBarResult(
                items = fallback.mapIndexed { idx, w -> SuggestionItem(w, isPrimary = idx == 0) }
            )
        }

        val lower = query.lowercase()

        // URL / email / @username / code: never force-convert
        if (shouldPreserveRaw(query)) {
            return SuggestionBarResult(
                items = listOf(SuggestionItem(query, isOriginal = true, isPrimary = true))
            )
        }

        return when (mode) {
            SuggestionLanguageMode.BANGLISH -> buildBanglishSuggestions(
                query, lower, dictionaryWords, userPreferredConversions, autoConvertBanglish
            )

            SuggestionLanguageMode.BANGLA -> buildBanglaSuggestions(
                query, dictionaryWords
            )

            SuggestionLanguageMode.ENGLISH -> buildEnglishSuggestions(
                query, lower, dictionaryWords
            )
        }
    }

    private fun buildBanglishSuggestions(
        query: String,
        lower: String,
        dictionaryWords: List<DictionaryWord>,
        userPreferred: Map<String, String>,
        autoConvertBanglish: Boolean
    ): SuggestionBarResult {
        val dictExact = dictionaryWords.firstOrNull { it.shortcut.equals(lower, ignoreCase = true) }?.word
        val userPref = userPreferred[lower]
        val lexiconMatches = lexicon[lower].orEmpty()
        val isIntentionalEn = lower in intentionalEnglishWords
        val phonetic = transliterate(query)

        val primary = when {
            userPref != null -> userPref
            dictExact != null -> dictExact
            isIntentionalEn -> lexiconMatches.firstOrNull() ?: query
            lexiconMatches.isNotEmpty() -> lexiconMatches.first()
            else -> phonetic
        }

        val confidence = when {
            isIntentionalEn -> 0f // never auto-replace intentional English words
            userPref != null -> 0.96f
            dictExact != null -> 0.95f
            lexiconMatches.isNotEmpty() -> 0.92f
            query.length >= 2 && phonetic != query -> 0.78f
            else -> 0.40f
        }

        // Alt spelling / prefix match for Slot 3
        val altCandidates = mutableListOf<String>()
        if (lexiconMatches.size > 1) altCandidates.addAll(lexiconMatches.drop(1))
        if (phonetic != primary && phonetic != query) altCandidates.add(phonetic)
        if (isIntentionalEn && lexiconMatches.size >= 2) altCandidates.add(lexiconMatches[1])
        dictionaryWords
            .filter { it.shortcut.isNotBlank() && it.shortcut.startsWith(lower) && it.word != primary }
            .forEach { altCandidates.add(it.word) }
        lexicon
            .filterKeys { it != lower && it.startsWith(lower) }
            .values
            .flatten()
            .filter { it != primary && it != query }
            .take(3)
            .forEach { altCandidates.add(it) }

        val third = altCandidates.distinct().firstOrNull()

        val slots = buildList {
            // Slot 1: Original typed Roman word (tap to keep English/Banglish!)
            add(SuggestionItem(query, isOriginal = true, isPrimary = isIntentionalEn))
            // Slot 2: Best Bangla conversion (highlighted when confident auto-accept is ready)
            if (primary != query) {
                add(SuggestionItem(primary, isPrimary = !isIntentionalEn, confidence = confidence))
            }
            // Slot 3: Alternate spelling / prefix completion
            if (third != null && third != query && third != primary) {
                add(SuggestionItem(third))
            }
        }

        val autoAccept = if (autoConvertBanglish && !isIntentionalEn && primary != query && confidence >= 0.85f) {
            primary
        } else null

        return SuggestionBarResult(
            items = slots.take(3),
            autoAcceptCandidate = autoAccept,
            autoAcceptConfidence = if (autoAccept != null) confidence else 0f
        )
    }

    private fun buildBanglaSuggestions(
        query: String,
        dictionaryWords: List<DictionaryWord>
    ): SuggestionBarResult {
        val dictMatches = dictionaryWords
            .filter { it.word.startsWith(query) && it.word != query }
            .map { it.word }
        val commonMatches = commonBanglaWords
            .filter { it.startsWith(query) && it != query }

        val suggestions = (dictMatches + commonMatches).distinct()
        val slots = buildList {
            add(SuggestionItem(query, isOriginal = true))
            suggestions.take(2).forEachIndexed { idx, w ->
                add(SuggestionItem(w, isPrimary = idx == 0, confidence = if (idx == 0) 0.72f else 0.5f))
            }
        }
        return SuggestionBarResult(items = slots.take(3))
    }

    private fun buildEnglishSuggestions(
        query: String,
        lower: String,
        dictionaryWords: List<DictionaryWord>
    ): SuggestionBarResult {
        val contraction = englishContractions[lower]
        val dictMatch = dictionaryWords
            .filter { it.word.startsWith(query, ignoreCase = true) && !it.word.equals(query, ignoreCase = true) }
            .map { it.word }
        val prefixMatches = commonEnglishWords
            .filter { it.startsWith(lower) && it != lower }

        val bestCorrection = contraction ?: prefixMatches.firstOrNull()
        val autoConfidence = if (contraction != null && contraction != query) 0.94f else 0f
        val alt = (dictMatch + prefixMatches.drop(if (contraction != null) 0 else 1))
            .distinct()
            .firstOrNull { !it.equals(query, ignoreCase = true) && it != bestCorrection }

        val slots = buildList {
            add(SuggestionItem(query, isOriginal = true, isPrimary = bestCorrection == null))
            if (bestCorrection != null && bestCorrection != query) {
                add(SuggestionItem(bestCorrection, isPrimary = true, confidence = autoConfidence))
            }
            if (alt != null) add(SuggestionItem(alt))
        }

        return SuggestionBarResult(
            items = slots.take(3),
            autoAcceptCandidate = if (autoConfidence >= 0.85f) contraction else null,
            autoAcceptConfidence = autoConfidence
        )
    }

    /** Convert a whole mixed Banglish sentence (e.g. "ami kal office jabo") while preserving intentional English. */
    fun transliterateMixedSentence(sentence: String): String {
        val rawTokens = sentence.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val result = mutableListOf<String>()
        var i = 0
        while (i < rawTokens.size) {
            val token = rawTokens[i]
            val lower = token.lowercase()
            // Natural locative suffix: "office e" -> "অফিসে", "basha e" -> "বাসায়"
            if (i + 1 < rawTokens.size && rawTokens[i + 1].equals("e", ignoreCase = true)) {
                when (lower) {
                    "office" -> { result.add("অফিসে"); i += 2; continue }
                    "class" -> { result.add("ক্লাসে"); i += 2; continue }
                    "basha", "basa" -> { result.add("বাসায়"); i += 2; continue }
                    "bazar" -> { result.add("বাজারে"); i += 2; continue }
                    "ghor" -> { result.add("ঘরে"); i += 2; continue }
                }
            }
            val mapped = when {
                shouldPreserveRaw(token) -> token
                lower == "meeting" && i > 0 && (result.lastOrNull() == "অফিসে" || rawTokens.any { it.equals("ache", true) }) -> "মিটিং"
                lower in intentionalEnglishWords -> token
                lexicon.containsKey(lower) -> lexicon[lower]!!.first()
                else -> transliterate(token)
            }
            result.add(mapped)
            i++
        }
        return result.joinToString(" ").trim()
    }
}

enum class SuggestionLanguageMode {
    BANGLA, BANGLISH, ENGLISH
}
