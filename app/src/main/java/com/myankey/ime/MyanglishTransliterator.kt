package com.myankey.ime

data class PhoneticCandidate(
    val text: String,
    val note: String,
    val score: Int
)

object MyanglishTransliterator {

    private val tallAaConsonants = setOf('ခ', 'ဂ', 'င', 'ဒ', 'ပ', 'ဝ')

    private fun aaSign(base: String, hasMedial: Boolean): String {
        if (!hasMedial && base.length == 1 && tallAaConsonants.contains(base[0])) {
            return "ါ"
        }
        return "ာ"
    }

    private val phraseDictionary: Map<String, List<Pair<String, String>>> = mapOf(
        "sarpeep" to listOf("စားပြီပြီ" to "Already ate"),
        "sarpayi" to listOf("စားပြီးပြီ" to "Already ate (sample)"),
        "mingalaba" to listOf("မင်္ဂလာပါ" to "Hello / Greetings"),
        "mingalarpar" to listOf("မင်္ဂလာပါ" to "Hello / Greetings"),
        "mingalarba" to listOf("မင်္ဂလာပါ" to "Hello / Greetings"),
        "mingalabar" to listOf("မင်္ဂလာပါ" to "Hello / Greetings"),
        "mglp" to listOf("မင်္ဂလာပါ" to "Shorthand for Mingalaba"),
        "nay" to listOf("နေ" to "Stay / Sun / Live", "နေ့" to "Day", "နယ်" to "Border / Region"),
        "ne" to listOf("နေ" to "Stay / Sun", "နဲ့" to "With / And", "နည်း" to "Method / Few"),
        "kaung" to listOf("ကောင်း" to "Good", "ကောင်" to "Being / Body"),
        "kaungs" to listOf("ကောင်း" to "Good"),
        "kg" to listOf("ကောင်း" to "Chat shorthand: Good"),
        "kgtl" to listOf("ကောင်းတယ်" to "Chat shorthand: It is good"),
        "kgdl" to listOf("ကောင်းတယ်" to "Chat shorthand: It is good"),
        "kglar" to listOf("ကောင်းလား" to "Is it good?"),
        "kaunglar" to listOf("ကောင်းလား" to "Is it good?"),
        "kaungtal" to listOf("ကောင်းတယ်" to "It is good"),
        "kaungdeh" to listOf("ကောင်းတယ်" to "It is good"),
        "lar" to listOf("လား" to "Question particle", "လာ" to "Come"),
        "la" to listOf("လာ" to "Come", "လား" to "Question particle", "လ" to "Month / Moon"),
        "tal" to listOf("တယ်" to "Verb ending"),
        "tay" to listOf("တယ်" to "Verb ending", "သေ" to "Die"),
        "deh" to listOf("တယ်" to "Colloquial verb ending"),
        "te" to listOf("တယ်" to "Verb ending", "တဲ" to "Hut / Tent"),
        "tl" to listOf("တယ်" to "Chat shorthand: တယ်"),
        "dl" to listOf("တယ်" to "Chat shorthand: တယ်"),
        "kyay" to listOf("ကျေး" to "Gratitude / Parrot", "ကြယ်" to "Star"),
        "kye" to listOf("ကျေး" to "Gratitude", "ကြည့်" to "Look"),
        "zu" to listOf("ဇူး" to "Thanks", "စု" to "Collect / Group"),
        "kyayzu" to listOf("ကျေးဇူး" to "Thank you"),
        "kyayzutin" to listOf("ကျေးဇူးတင်" to "Thankful"),
        "kyayzutinpartal" to listOf("ကျေးဇူးတင်ပါတယ်" to "Thank you very much"),
        "kyayzutinbatal" to listOf("ကျေးဇူးတင်ပါတယ်" to "Thank you very much"),
        "kzp" to listOf("ကျေးဇူးပါ" to "Chat shorthand: Thanks"),
        "tin" to listOf("တင်" to "Put on / Offer", "တင်း" to "Tight / Basket"),
        "par" to listOf("ပါ" to "Polite particle", "ပါး" to "Cheek / Thin"),
        "pr" to listOf("ပါ" to "Chat shorthand: Polite particle"),
        "ba" to listOf("ပါ" to "Polite particle", "ဘာ" to "What", "ဗ" to "Consonant Ba"),
        "bar" to listOf("ဘာ" to "What", "ပါ" to "Polite particle"),
        "bhar" to listOf("ဘာ" to "What"),
        "hote" to listOf("ဟုတ်" to "Yes / True"),
        "hotekae" to listOf("ဟုတ်ကဲ့" to "Yes (polite)"),
        "hoteke" to listOf("ဟုတ်ကဲ့" to "Yes (polite)"),
        "hk" to listOf("ဟုတ်ကဲ့" to "Chat shorthand: Yes"),
        "mahotebu" to listOf("မဟုတ်ဘူး" to "No / Not true"),
        "taungpan" to listOf("တောင်းပန်" to "Sorry / Apologize"),
        "sori" to listOf("ဆောရီး" to "Sorry (loanword)"),
        "sorry" to listOf("ဆောရီး" to "Sorry (loanword)"),
        "ok" to listOf("အိုကေ" to "Okay"),
        "oke" to listOf("အိုကေ" to "Okay"),
        "bya" to listOf("ဗျာ" to "Polite response (male)"),
        "byar" to listOf("ဗျာ" to "Polite response (male)"),
        "shin" to listOf("ရှင်" to "Polite response (female) / Alive", "ရှင်း" to "Clear / Explain"),
        "khinbya" to listOf("ခင်ဗျာ" to "Sir / Polite address (male)"),
        "nga" to listOf("ငါ" to "I / Me (informal)", "ငါး" to "Five / Fish"),
        "kyundaw" to listOf("ကျွန်တော်" to "I / Me (male polite)"),
        "kyuntaw" to listOf("ကျွန်တော်" to "I / Me (male polite)"),
        "kyuntor" to listOf("ကျွန်တော်" to "I / Me (male polite)"),
        "kyunma" to listOf("ကျွန်မ" to "I / Me (female polite)"),
        "kyunmar" to listOf("ကျွန်မ" to "I / Me (female polite)"),
        "kyn" to listOf("ကျွန်တော်" to "Shorthand: I (male)"),
        "min" to listOf("မင်း" to "You / King"),
        "nin" to listOf("နင်" to "You (informal)"),
        "khinbyar" to listOf("ခင်ဗျား" to "You (polite)"),
        "thu" to listOf("သူ" to "He / She / Person"),
        "thutoh" to listOf("သူတို့" to "They"),
        "ngatoh" to listOf("ငါတို့" to "We"),
        "kyundawtot" to listOf("ကျွန်တော်တို့" to "We (polite)"),
        "lu" to listOf("လူ" to "Person / Human"),
        "lutway" to listOf("လူတွေ" to "People"),
        "ko" to listOf("ကို" to "Older brother / Object marker", "ကိုယ်" to "Self / Body"),
        "koko" to listOf("ကိုကို" to "Older brother"),
        "mama" to listOf("မမ" to "Older sister"),
        "nyee" to listOf("ညီ" to "Younger brother"),
        "nyima" to listOf("ညီမ" to "Younger sister"),
        "phayphay" to listOf("ဖေဖေ" to "Father"),
        "maymay" to listOf("မေမေ" to "Mother"),
        "thangaychin" to listOf("သူငယ်ချင်း" to "Friend"),
        "thangachin" to listOf("သူငယ်ချင်း" to "Friend"),
        "sayar" to listOf("ဆရာ" to "Teacher"),
        "saya" to listOf("ဆရာ" to "Teacher"),
        "sayama" to listOf("ဆရာမ" to "Female teacher"),
        "chitthu" to listOf("ချစ်သူ" to "Partner / Sweetheart"),
        "kyaungthar" to listOf("ကျောင်းသား" to "Student (male)"),
        "kyaungthu" to listOf("ကျောင်းသူ" to "Student (female)"),
        "kalay" to listOf("ကလေး" to "Child / Kid"),
        "lugyi" to listOf("လူကြီး" to "Adult / Elder"),
        "mitharsu" to listOf("မိသားစု" to "Family"),
        "ka" to listOf("က" to "Subject / From marker", "ကား" to "Car"),
        "ga" to listOf("က" to "Subject / From marker"),
        "hma" to listOf("မှာ" to "At / In / Order"),
        "mha" to listOf("မှာ" to "At / In / Order"),
        "mhr" to listOf("မှာ" to "Chat shorthand: At / In"),
        "hmar" to listOf("မှာ" to "At / In", "မှား" to "Wrong"),
        "nae" to listOf("နဲ့" to "With / And / Don’t", "နဲ" to "Little"),
        "nk" to listOf("နဲ့" to "Chat shorthand: With / And"),
        "nhai" to listOf("နဲ့" to "With / And"),
        "lo" to listOf("လို" to "Want / Like", "လို့" to "Because / That"),
        "loh" to listOf("လို့" to "Because / Quoted", "လို" to "Want / Need"),
        "loe" to listOf("လို့" to "Because / That", "လို" to "Like / Want"),
        "phoe" to listOf("ဖို့" to "For / In order to"),
        "pho" to listOf("ဖို့" to "For / In order to"),
        "bo" to listOf("ဖို့" to "For (colloquial)", "ဗိုလ်" to "Officer / Leader"),
        "ma" to listOf("မ" to "Negation / Female prefix", "မှာ" to "At / Order"),
        "bu" to listOf("ဘူး" to "Negative ending / Bottle"),
        "boo" to listOf("ဘူး" to "Negative ending"),
        "buu" to listOf("ဘူး" to "Negative ending"),
        "pyi" to listOf("ပြီး" to "Finish / And then", "ပြည်" to "Country"),
        "pi" to listOf("ပြီ" to "Already (verb marker)", "ပီ" to "Distinct"),
        "pyiby" to listOf("ပြီးပြီ" to "Already finished"),
        "pyipi" to listOf("ပြီးပြီ" to "Already finished"),
        "thay" to listOf("သေး" to "Still / Yet", "သေ" to "Die"),
        "they" to listOf("သေး" to "Still / Yet"),
        "paw" to listOf("ပေါ့" to "Of course / Emphatic", "ပေါ်" to "On / Appear"),
        "naw" to listOf("နော်" to "Right? / Softener"),
        "nor" to listOf("နော်" to "Right? / Softener"),
        "nawl" to listOf("နော်" to "Right?"),
        "lay" to listOf("လေ" to "Particle / Wind", "လေး" to "Four / Little / Heavy"),
        "le" to listOf("လဲ" to "Question word / Also", "လေ" to "Wind / Particle"),
        "lae" to listOf("လဲ" to "Question word / Also", "လည်း" to "Also"),
        "bal" to listOf("ဘယ်" to "Which / Where / Left"),
        "balthu" to listOf("ဘယ်သူ" to "Who"),
        "balmhar" to listOf("ဘယ်မှာ" to "Where"),
        "balma" to listOf("ဘယ်မှာ" to "Where"),
        "baloh" to listOf("ဘယ်လို" to "How"),
        "ballo" to listOf("ဘယ်လို" to "How"),
        "balauk" to listOf("ဘယ်လောက်" to "How much / How many"),
        "baltot" to listOf("ဘယ်တော့" to "When"),
        "bhaloh" to listOf("ဘာလို့" to "Why"),
        "barlo" to listOf("ဘာလို့" to "Why"),
        "barlote" to listOf("ဘာလုပ်" to "Doing what"),
        "paymae" to listOf("ပေမယ့်" to "Although / But"),
        "dakepaymae" to listOf("ဒါပေမယ့်" to "However / But"),
        "darpaymae" to listOf("ဒါပေမယ့်" to "However / But"),
        "dar" to listOf("ဒါ" to "This", "ဓား" to "Knife"),
        "da" to listOf("ဒါ" to "This", "ဒ" to "Consonant Da"),
        "aydar" to listOf("အဲဒါ" to "That"),
        "aedar" to listOf("အဲဒါ" to "That"),
        "di" to listOf("ဒီ" to "This"),
        "ho" to listOf("ဟို" to "That"),
        "tway" to listOf("တွေ" to "Plural marker", "တွေ့" to "Meet / Find"),
        "twae" to listOf("တွေ့" to "Meet / Find", "တွေ" to "Plural marker"),
        "kwa" to listOf("ကွာ" to "Casual exclamation"),
        "kwar" to listOf("ကွာ" to "Casual exclamation"),
        "chit" to listOf("ချစ်" to "Love", "ချိတ်" to "Hook"),
        "chittay" to listOf("ချစ်တယ်" to "Love you / Love it"),
        "chittal" to listOf("ချစ်တယ်" to "Love you / Love it"),
        "lote" to listOf("လုပ်" to "Do / Work", "လွတ်" to "Free"),
        "loke" to listOf("လုပ်" to "Do / Work"),
        "thwar" to listOf("သွား" to "Go / Tooth"),
        "thwa" to listOf("သွား" to "Go"),
        "twr" to listOf("သွား" to "Chat shorthand: Go"),
        "sar" to listOf("စား" to "Eat", "စာ" to "Letter / Text"),
        "sa" to listOf("စ" to "Start", "စာ" to "Writing", "စား" to "Eat", "ဆ" to "Salt"),
        "thauk" to listOf("သောက်" to "Drink"),
        "aite" to listOf("အိပ်" to "Sleep"),
        "eik" to listOf("အိပ်" to "Sleep"),
        "pyaw" to listOf("ပြော" to "Speak / Say", "ပျော်" to "Happy"),
        "pyw" to listOf("ပြော" to "Chat shorthand: Speak"),
        "pyan" to listOf("ပြန်" to "Return / Reply", "ပျံ" to "Fly"),
        "aye" to listOf("အေး" to "Cool / Okay"),
        "ayesay" to listOf("အေးဆေး" to "Chill / Relaxed"),
        "kya" to listOf("ကျ" to "Fall / Drop", "ကြ" to "Plural / Hear", "ကြာ" to "Long (time)"),
        "kyar" to listOf("ကြာ" to "Long time / Lotus", "ကျား" to "Tiger"),
        "ya" to listOf("ရ" to "Get / Can", "ရာ" to "Hundred / Place"),
        "yatal" to listOf("ရတယ်" to "It is fine / Available"),
        "yadeh" to listOf("ရတယ်" to "It is fine / Available"),
        "shi" to listOf("ရှိ" to "Have / Exist"),
        "shital" to listOf("ရှိတယ်" to "There is / Have"),
        "mashi" to listOf("မရှိ" to "Do not have"),
        "mshi" to listOf("မရှိ" to "Chat shorthand: Do not have"),
        "thi" to listOf("သိ" to "Know", "သည်" to "Subject marker", "သီး" to "Fruit"),
        "thital" to listOf("သိတယ်" to "I know"),
        "mathibu" to listOf("မသိဘူး" to "Do not know"),
        "naing" to listOf("နိုင်" to "Can / Win / Country"),
        "chin" to listOf("ချင်" to "Want to", "ချင်း" to "Chin / Ginger"),
        "tat" to listOf("တတ်" to "Know how to / Able"),
        "myin" to listOf("မြင်" to "See", "မြင့်" to "High"),
        "kyei" to listOf("ကြည့်" to "Look / Watch"),
        "kyi" to listOf("ကြီး" to "Big", "ကြည့်" to "Look", "ကြည်" to "Clear"),
        "ngay" to listOf("ငယ်" to "Small / Young"),
        "thit" to listOf("သစ်" to "New / Tree"),
        "haung" to listOf("ဟောင်း" to "Old"),
        "phat" to listOf("ဖတ်" to "Read"),
        "yei" to listOf("ရေး" to "Write"),
        "yay" to listOf("ရေ" to "Water", "ရေး" to "Write"),
        "phyit" to listOf("ဖြစ်" to "Become / Happen"),
        "pyit" to listOf("ဖြစ်" to "Become / Happen", "ပစ်" to "Throw"),
        "wel" to listOf("ဝယ်" to "Buy"),
        "wai" to listOf("ဝေး" to "Far", "ဝယ်" to "Buy"),
        "yaung" to listOf("ရောင်း" to "Sell", "ရောင်" to "Color"),
        "pay" to listOf("ပေး" to "Give"),
        "yu" to listOf("ယူ" to "Take"),
        "htine" to listOf("ထိုင်" to "Sit"),
        "htain" to listOf("ထိုင်" to "Sit"),
        "yat" to listOf("ရပ်" to "Stand / Stop"),
        "nar" to listOf("နား" to "Rest / Ear", "နာ" to "Hurt / Pain"),
        "nartal" to listOf("နားလည်" to "Understand"),
        "narlay" to listOf("နားလည်" to "Understand"),
        "lwan" to listOf("လွမ်း" to "Miss someone"),
        "thadiya" to listOf("သတိရ" to "Miss / Remember"),
        "pyawshwin" to listOf("ပျော်ရွှင်" to "Happy / Joyful"),
        "kyanmar" to listOf("ကျန်းမာ" to "Healthy"),
        "aungmyin" to listOf("အောင်မြင်" to "Successful"),
        "hman" to listOf("မှန်" to "Correct / Mirror"),
        "hmantal" to listOf("မှန်တယ်" to "That is right"),
        "sate" to listOf("စိတ်" to "Mind / Heart"),
        "myan" to listOf("မြန်" to "Fast / Quick"),
        "myanmyan" to listOf("မြန်မြန်" to "Quickly"),
        "hnay" to listOf("နှေး" to "Slow"),
        "lwae" to listOf("လွယ်" to "Easy"),
        "khet" to listOf("ခက်" to "Difficult"),
        "hla" to listOf("လှ" to "Pretty / Beautiful"),
        "hlatal" to listOf("လှတယ်" to "Beautiful"),
        "saung" to listOf("စောင့်" to "Wait"),
        "khoe" to listOf("ခေါ်" to "Call"),
        "khaw" to listOf("ခေါ်" to "Call"),
        "phwint" to listOf("ဖွင့်" to "Open"),
        "peik" to listOf("ပိတ်" to "Close"),
        "pate" to listOf("ပိတ်" to "Close"),
        "akhu" to listOf("အခု" to "Now"),
        "ahku" to listOf("အခု" to "Now"),
        "achein" to listOf("အချိန်" to "Time"),
        "manet" to listOf("မနက်" to "Morning"),
        "nayle" to listOf("နေ့လယ်" to "Noon / Afternoon"),
        "nyanay" to listOf("ညနေ" to "Evening"),
        "nya" to listOf("ည" to "Night"),
        "dinae" to listOf("ဒီနေ့" to "Today"),
        "dine" to listOf("ဒီနေ့" to "Today"),
        "manaephan" to listOf("မနက်ဖြန်" to "Tomorrow"),
        "manayka" to listOf("မနေ့က" to "Yesterday"),
        "nauk" to listOf("နောက်" to "Next / Behind"),
        "ayin" to listOf("အရင်" to "Before / First"),
        "tit" to listOf("တစ်" to "One (1)"),
        "hnit" to listOf("နှစ်" to "Two (2) / Year"),
        "thone" to listOf("သုံး" to "Three (3) / Use"),
        "ngar" to listOf("ငါး" to "Five (5) / Fish"),
        "chauk" to listOf("ခြောက်" to "Six (6) / Dry"),
        "khun" to listOf("ခုနစ်" to "Seven (7)"),
        "shit" to listOf("ရှစ်" to "Eight (8)"),
        "koe" to listOf("ကိုး" to "Nine (9)"),
        "se" to listOf("ဆယ်" to "Ten (10)"),
        "yar" to listOf("ရာ" to "Hundred"),
        "htaung" to listOf("ထောင်" to "Thousand"),
        "thaung" to listOf("သောင်း" to "Ten thousand"),
        "thein" to listOf("သိန်း" to "Hundred thousand (Lakh)"),
        "myanmar" to listOf("မြန်မာ" to "Myanmar"),
        "myanma" to listOf("မြန်မာ" to "Myanmar"),
        "bamar" to listOf("ဗမာ" to "Burmese"),
        "bama" to listOf("ဗမာ" to "Burmese"),
        "yangon" to listOf("ရန်ကုန်" to "Yangon"),
        "ygn" to listOf("ရန်ကုန်" to "Yangon (abbreviated)"),
        "mandalay" to listOf("မန္တလေး" to "Mandalay"),
        "mdy" to listOf("မန္တလေး" to "Mandalay (abbreviated)"),
        "naypyitaw" to listOf("နေပြည်တော်" to "Naypyidaw"),
        "bagan" to listOf("ပုဂံ" to "Bagan"),
        "taunggyi" to listOf("တောင်ကြီး" to "Taunggyi"),
        "mawlamyine" to listOf("မော်လမြိုင်" to "Mawlamyine"),
        "ain" to listOf("အိမ်" to "House / Home"),
        "eain" to listOf("အိမ်" to "House / Home"),
        "kyaung" to listOf("ကျောင်း" to "School / Monastery", "ကြောင်" to "Cat"),
        "alote" to listOf("အလုပ်" to "Work / Job"),
        "yone" to listOf("ရုံး" to "Office", "ယုံ" to "Trust"),
        "htamin" to listOf("ထမင်း" to "Rice / Meal"),
        "hin" to listOf("ဟင်း" to "Curry / Dish"),
        "lahpet" to listOf("လက်ဖက်" to "Tea leaf"),
        "mohinga" to listOf("မုန့်ဟင်းခါး" to "Mohinga"),
        "kauksway" to listOf("ခေါက်ဆွဲ" to "Noodles"),
        "coffee" to listOf("ကော်ဖီ" to "Coffee"),
        "phone" to listOf("ဖုန်း" to "Phone"),
        "paya" to listOf("ဘုရား" to "Pagoda / Buddha"),
        "phaya" to listOf("ဘုရား" to "Pagoda / Buddha"),
        "kyaw" to listOf("ကျော်" to "Cross / Famous", "ကြော်" to "Fry"),
        "taung" to listOf("တောင်" to "Mountain / South", "တောင်း" to "Ask / Request"),
        "aung" to listOf("အောင်" to "Succeed / So that")
    )

    private val mergedDictionary: Map<String, List<Pair<String, String>>> by lazy {
        val merged = LinkedHashMap<String, List<Pair<String, String>>>(phraseDictionary.size + MyanglishLexicon.extraPhrases.size)
        for ((k, v) in phraseDictionary) {
            merged[k] = v
        }
        for ((k, v) in MyanglishLexicon.extraPhrases) {
            val existing = merged[k]
            merged[k] = if (existing == null) v else (existing + v).distinctBy { it.first }
        }
        merged
    }

    private val prefixCompletions by lazy {
        val prefixes = mutableMapOf<String, MutableList<Pair<String, String>>>()
        // Stable sorting preserves dictionary order for equally long completions.
        for ((spelling, words) in mergedDictionary.entries.sortedBy { it.key.length }) {
            for (length in 2 until spelling.length) {
                val matches = prefixes.getOrPut(spelling.substring(0, length)) { mutableListOf() }
                if (matches.size < 4) matches.add(spelling to words.first().first)
            }
        }
        prefixes
    }

    private val nonRomanLetters = Regex("[^a-z]")

    internal fun normalize(raw: String): String = raw.trim().lowercase().replace(nonRomanLetters, "")

    data class DictionaryEntry(val spelling: String, val englishMeaning: String)

    private val entriesByBurmese: Map<String, DictionaryEntry> by lazy {
        val entries = LinkedHashMap<String, DictionaryEntry>()
        // The first dictionary spelling is the preferred one. Later aliases remain valid inputs.
        for ((spelling, candidates) in mergedDictionary) {
            for ((text, meaning) in candidates) {
                entries.putIfAbsent(text, DictionaryEntry(spelling, meaning))
            }
        }
        entries
    }

    fun dictionaryEntry(text: String): DictionaryEntry? = entriesByBurmese[text]

    private data class InitialRule(
        val roman: String,
        val consonants: List<String>,
        val hasMedial: Boolean
    )

    private val initialRules = listOf(
        InitialRule("khy", listOf("ချ"), true),
        InitialRule("khr", listOf("ခြ"), true),
        InitialRule("khw", listOf("ခွ"), true),
        InitialRule("kyw", listOf("ကျွ", "ကြွ"), true),
        InitialRule("pyw", listOf("ပျွ", "ပြွ"), true),
        InitialRule("myw", listOf("မြွ", "မျွ"), true),
        InitialRule("chw", listOf("ချွ", "ခြွ"), true),
        InitialRule("htw", listOf("ထွ"), true),
        InitialRule("phr", listOf("ဖြ"), true),
        InitialRule("phy", listOf("ဖျ"), true),
        InitialRule("phw", listOf("ဖွ"), true),
        InitialRule("thw", listOf("သွ"), true),
        InitialRule("shw", listOf("ရွှ"), true),
        InitialRule("ky", listOf("ကျ", "ကြ"), true),
        InitialRule("kr", listOf("ကြ"), true),
        InitialRule("kw", listOf("ကွ"), true),
        InitialRule("kh", listOf("ခ"), false),
        InitialRule("hk", listOf("ခ"), false),
        InitialRule("ch", listOf("ချ", "ခြ"), true),
        InitialRule("gy", listOf("ဂျ", "ကြ"), true),
        InitialRule("ng", listOf("င"), false),
        InitialRule("ny", listOf("ည", "ဉ"), false),
        InitialRule("hs", listOf("ဆ"), false),
        InitialRule("ht", listOf("ထ"), false),
        InitialRule("hp", listOf("ဖ"), false),
        InitialRule("th", listOf("သ"), false),
        InitialRule("hn", listOf("နှ"), true),
        InitialRule("nh", listOf("နှ", "န"), true),
        InitialRule("hm", listOf("မှ"), true),
        InitialRule("mh", listOf("မှ", "မ"), true),
        InitialRule("hl", listOf("လှ"), true),
        InitialRule("lh", listOf("လှ", "လ"), true),
        InitialRule("hw", listOf("ဝှ"), true),
        InitialRule("bh", listOf("ဘ"), false),
        InitialRule("dh", listOf("ဓ", "ဒ"), false),
        InitialRule("gh", listOf("ဂ"), false),
        InitialRule("zh", listOf("ဇ"), false),
        InitialRule("py", listOf("ပျ", "ပြ"), true),
        InitialRule("pr", listOf("ပြ"), true),
        InitialRule("pw", listOf("ပွ"), true),
        InitialRule("ph", listOf("ဖ"), false),
        InitialRule("my", listOf("မျ", "မြ"), true),
        InitialRule("mr", listOf("မြ"), true),
        InitialRule("mw", listOf("မွ"), true),
        InitialRule("tw", listOf("တွ"), true),
        InitialRule("dw", listOf("ဒွ"), true),
        InitialRule("nw", listOf("နွ"), true),
        InitialRule("bw", listOf("ဗွ", "ဘွ"), true),
        InitialRule("yw", listOf("ရွ", "ယွ"), true),
        InitialRule("rw", listOf("ရွ"), true),
        InitialRule("lw", listOf("လွ"), true),
        InitialRule("sw", listOf("စွ", "ဆွ"), true),
        InitialRule("zw", listOf("ဇွ"), true),
        InitialRule("sh", listOf("ရှ"), true),
        InitialRule("k", listOf("က"), false),
        InitialRule("g", listOf("ဂ"), false),
        InitialRule("c", listOf("စ"), false),
        InitialRule("s", listOf("စ", "ဆ"), false),
        InitialRule("z", listOf("ဇ"), false),
        InitialRule("j", listOf("ဂျ", "ဇ"), true),
        InitialRule("t", listOf("တ"), false),
        InitialRule("d", listOf("ဒ"), false),
        InitialRule("n", listOf("န"), false),
        InitialRule("p", listOf("ပ"), false),
        InitialRule("b", listOf("ဗ", "ဘ"), false),
        InitialRule("m", listOf("မ"), false),
        InitialRule("y", listOf("ယ", "ရ"), false),
        InitialRule("r", listOf("ရ"), false),
        InitialRule("l", listOf("လ"), false),
        InitialRule("w", listOf("ဝ"), false),
        InitialRule("h", listOf("ဟ"), false)
    )

    fun transliterate(raw: String): List<PhoneticCandidate> {
        val clean = normalize(raw)
        if (clean.isEmpty()) return emptyList()

        val results = linkedMapOf<String, PhoneticCandidate>()
        fun add(text: String, note: String, score: Int) {
            if (text.isNotEmpty() && !results.containsKey(text)) {
                results[text] = PhoneticCandidate(text, note, score)
            }
        }

        val exactDict = mergedDictionary[clean]
        exactDict?.forEachIndexed { index, pair ->
            add(pair.first, pair.second, 100 - index * 5)
        }

        val singleSyllable = parseSyllable(clean)
        singleSyllable.forEachIndexed { index, text ->
            add(text, "Phonetic rule", 88 - index * 3)
        }

        if (clean.length >= 3) {
            parseHybridMultiSyllable(clean).forEachIndexed { index, scoredText ->
                add(scoredText.first, "Compound", scoredText.second - index * 2)
            }
        }

        if (clean.length >= 2) {
            prefixCompletions[clean].orEmpty().forEachIndexed { index, (spelling, text) ->
                add(text, "Prediction ($spelling)", 68 - index * 3)
            }
        }

        // 1-edit typo tolerance for longer words when no exact dictionary hit exists
        if (exactDict == null && clean.length >= 4) {
            mergedDictionary.entries
                .asSequence()
                .filter { kotlin.math.abs(it.key.length - clean.length) <= 1 && isOneEditAway(clean, it.key) }
                .take(2)
                .forEachIndexed { index, entry ->
                    add(entry.value.first().first, "Did you mean ${entry.key}?", 86 - index * 4)
                }
        }

        val burmeseCandidates = results.values
            .sortedByDescending { it.score }
            .take(6)
            .toMutableList()
        if (burmeseCandidates.none { it.text == raw }) {
            burmeseCandidates.add(PhoneticCandidate(raw, "Keep English", 10))
        }
        return burmeseCandidates
    }

    private fun parseHybridMultiSyllable(token: String): List<Pair<String, Int>> {
        val n = token.length
        // Each state stores list of (text, score, chunkCount)
        val dp = arrayOfNulls<List<Triple<String, Int, Int>>>(n + 1)
        dp[0] = listOf(Triple("", 0, 0))

        for (i in 0 until n) {
            val prefixes = dp[i] ?: continue
            val maxLen = minOf(12, n - i)
            for (len in 1..maxLen) {
                if (i == 0 && len == n) continue // handled directly by exactDict / singleSyllable
                val sub = token.substring(i, i + len)
                if (len == 1 && sub[0] !in "aeiou") continue

                val options = mutableListOf<Pair<String, Int>>()
                val dictHits = mergedDictionary[sub]
                if (dictHits != null) {
                    dictHits.take(2).forEachIndexed { idx, pair ->
                        options.add(pair.first to (len * len * 2 + 12 - idx * 4))
                    }
                }
                if (len <= 7) {
                    val sylHits = parseSyllable(sub)
                    sylHits.take(2).forEachIndexed { idx, s ->
                        if (options.none { it.first == s }) {
                            val penalty = if (len <= 2) -10 else 0
                            options.add(s to (len * len + penalty - idx * 3))
                        }
                    }
                }

                if (options.isNotEmpty()) {
                    val merged = mutableListOf<Triple<String, Int, Int>>()
                    for ((pText, pScore, pCount) in prefixes.take(4)) {
                        if (pCount >= 4) continue
                        for ((oText, oScore) in options) {
                            merged.add(Triple(pText + oText, pScore + oScore - 6, pCount + 1))
                        }
                    }
                    if (merged.isNotEmpty()) {
                        val existing = dp[i + len].orEmpty()
                        dp[i + len] = (existing + merged)
                            .sortedByDescending { it.second }
                            .distinctBy { it.first }
                            .take(6)
                    }
                }
            }
        }

        return dp[n].orEmpty()
            .filter { it.third >= 2 }
            .sortedByDescending { it.second }
            .mapIndexed { idx, item -> item.first to (82 - idx * 3).coerceAtLeast(60) }
    }

    private fun isOneEditAway(a: String, b: String): Boolean {
        val la = a.length
        val lb = b.length
        if (kotlin.math.abs(la - lb) > 1) return false
        var i = 0
        var j = 0
        var diffs = 0
        while (i < la && j < lb) {
            if (a[i] == b[j]) {
                i++
                j++
            } else {
                diffs++
                if (diffs > 1) return false
                // Check adjacent transposition only when lengths are equal
                if (la == lb && i + 1 < la && j + 1 < lb && a[i] == b[j + 1] && a[i + 1] == b[j]) {
                    i += 2
                    j += 2
                    continue
                }
                if (la > lb) {
                    i++
                } else if (lb > la) {
                    j++
                } else {
                    i++
                    j++
                }
            }
        }
        if (i < la || j < lb) diffs++
        return diffs <= 1
    }

    private fun parseSyllable(token: String): List<String> {
        val initial = initialRules.firstOrNull { token.startsWith(it.roman) }
        val rest: String
        val bases: List<String>
        val hasMedial: Boolean

        if (initial != null) {
            rest = token.removePrefix(initial.roman)
            bases = initial.consonants
            hasMedial = initial.hasMedial
        } else if (token.firstOrNull() in listOf('a', 'e', 'i', 'o', 'u')) {
            rest = token
            bases = listOf("အ")
            hasMedial = false
        } else {
            return emptyList()
        }

        if (rest.isEmpty()) {
            return bases.flatMap { listOf(it, "${it}်") }
        }

        val out = mutableListOf<String>()
        for (c in bases) {
            val aa = aaSign(c, hasMedial)
            when (rest) {
                "a", "ar", "ah" -> out.addAll(listOf(c, "$c$aa", "$c${aa}း"))
                "i", "ee" -> out.addAll(listOf("${c}ိ", "${c}ီ", "${c}ီး"))
                "u", "oo", "uu" -> {
                    if (c == "အ") {
                        out.addAll(listOf("ဦ", "ဦး", "ဥ", "${c}ု", "${c}ူ", "${c}ူး"))
                    } else {
                        out.addAll(listOf("${c}ု", "${c}ူ", "${c}ူး"))
                    }
                }
                "e", "ay", "ei" -> {
                    if (c == "အ") {
                        out.addAll(listOf("အေ", "အေး", "ဧ", "အယ်"))
                    } else {
                        out.addAll(listOf("${c}ေ", "${c}ေး", "${c}ယ်"))
                    }
                }
                "al", "el" -> out.add("${c}ယ်")
                "ae", "eh" -> out.addAll(listOf("${c}ဲ", "${c}ဲ့", "${c}ယ်"))
                "ai", "ine" -> out.addAll(listOf("${c}ိုင်", "${c}ိုင်း", "${c}ဲ"))
                "o", "oh", "oe" -> out.addAll(listOf("${c}ို", "${c}ိုး", "${c}ို့"))
                "aw", "or", "awl" -> out.addAll(listOf("${c}ေ$aa", "${c}ေ${aa}်", "${c}ေ${aa}့"))
                "aung" -> out.addAll(listOf("${c}ေ${aa}င်", "${c}ေ${aa}င်း"))
                "aing" -> out.addAll(listOf("${c}ိုင်", "${c}ိုင်း"))
                "auk" -> out.add("${c}ေ${aa}က်")
                "aik", "ik" -> out.addAll(listOf("${c}ိုက်", "${c}ိတ်"))
                "ak", "et" -> out.addAll(listOf("${c}က်", "${c}တ်"))
                "ate", "eik", "aite" -> out.addAll(listOf("${c}ိတ်", "${c}ိပ်"))
                "an", "am" -> out.addAll(listOf("${c}န်", "${c}န်း", "${c}မ်", "${c}မ်း", "${c}ံ"))
                "in" -> out.addAll(listOf("${c}င်", "${c}င်း", "${c}ိန်", "${c}ဉ်"))
                "on", "one", "un" -> out.addAll(listOf("${c}ုန်", "${c}ုံး", "${c}ုံ", "${c}ွန်"))
                "at", "ap" -> out.addAll(listOf("${c}တ်", "${c}ပ်"))
                "it" -> out.addAll(listOf("${c}စ်", "${c}ိတ်"))
                "out", "ote", "oke" -> out.addAll(listOf("${c}ုတ်", "${c}ုပ်"))
            }
        }
        return out.distinct()
    }
}
