package com.myankey.ime

object EmojiData {

    data class EmojiCategory(
        val id: String,
        val label: String,
        val emojis: List<String>
    )

    val categories: List<EmojiCategory> = listOf(
        EmojiCategory(
            id = "smileys",
            label = "😀",
            emojis = listOf(
                "😀", "😃", "😄", "😁", "😆", "😅", "😂",
                "🤣", "😊", "😇", "🙂", "🙃", "😉", "😌",
                "😍", "🥰", "😘", "😗", "😋", "😛", "😜",
                "🤪", "🤨", "🧐", "🤓", "😎", "🥳", "🤩",
                "🥺", "😢", "😭", "😤", "😠", "😡", "🤯",
                "😳", "🥵", "🥶", "😱", "😨", "😰", "😴"
            )
        ),
        EmojiCategory(
            id = "gestures",
            label = "🙏",
            emojis = listOf(
                "👍", "👎", "👌", "✌️", "🤞", "🤟", "🤘",
                "🤙", "👏", "🙌", "🫶", "🙏", "🤝", "💪",
                "👋", "🤚", "✋", "🖐️", "☝️", "👆", "👇",
                "👈", "👉", "👀", "🫂", "💃", "🕺", "🙋"
            )
        ),
        EmojiCategory(
            id = "hearts",
            label = "❤️",
            emojis = listOf(
                "❤️", "🩷", "🧡", "💛", "💚", "💙", "💜",
                "🖤", "🤍", "💔", "❤️‍🔥", "💕", "💞", "💓",
                "💗", "💖", "💘", "💝", "✨", "🌟", "🔥",
                "💯", "🎉", "🎊", "💐", "🌹", "🌸", "🌺"
            )
        ),
        EmojiCategory(
            id = "food",
            label = "🍜",
            emojis = listOf(
                "🍜", "🍚", "🍛", "🍲", "🥗", "🍗", "🍔",
                "🍕", "🌮", "🥟", "🍣", "🍤", "🍰", "🧁",
                "🍩", "🍪", "🍫", "☕", "🍵", "🧋", "🍺",
                "🥤", "🍉", "🥭", "🍌", "🍓", "🍇", "🥥"
            )
        ),
        EmojiCategory(
            id = "objects",
            label = "✨",
            emojis = listOf(
                "🇲🇲", "📱", "💻", "🎧", "📷", "🎮", "🚗",
                "✈️", "🏠", "🏢", "🏥", "🏫", "⛅", "🌧️",
                "☀️", "🌙", "⭐", "🌈", "⚡", "⏰", "📅",
                "💰", "💳", "📌", "📝", "✅", "❌", "⚠️"
            )
        )
    )

    private val contextEmojiHints: Map<String, List<String>> = mapOf(
        "ချစ်" to listOf("❤️", "🥰"),
        "ချစ်တယ်" to listOf("❤️", "😘"),
        "လွမ်း" to listOf("🥺", "💔"),
        "လွမ်းတယ်" to listOf("🥺", "💕"),
        "ကျေးဇူး" to listOf("🙏", "😊"),
        "ကျေးဇူးတင်ပါတယ်" to listOf("🙏", "✨"),
        "ကျေးဇူးပါ" to listOf("🙏", "😊"),
        "မင်္ဂလာပါ" to listOf("🙏", "👋"),
        "နေကောင်းလား" to listOf("😊", "👋"),
        "ပျော်" to listOf("🥳", "😄"),
        "ပျော်တယ်" to listOf("😄", "🎉"),
        "ရယ်" to listOf("😂", "🤣"),
        "ဟားဟား" to listOf("😂", "🤣"),
        "အိပ်" to listOf("😴", "🌙"),
        "အိပ်တော့မယ်" to listOf("😴", "🌙"),
        "မနက်ဖြန်" to listOf("📅", "☀️"),
        "စား" to listOf("🍜", "😋"),
        "စားပြီးပြီ" to listOf("😋", "👍"),
        "ဗိုက်ဆာတယ်" to listOf("🍜", "🤤"),
        "ကော်ဖီ" to listOf("☕", "😌"),
        "လက်ဖက်ရည်" to listOf("🍵", "😋"),
        "ဟုတ်ကဲ့" to listOf("👌", "👍"),
        "ကောင်းတယ်" to listOf("👍", "✨"),
        "ရပါတယ်" to listOf("👌", "😊"),
        "ဖုန်း" to listOf("📱", "📞"),
        "ပိုက်ဆံ" to listOf("💰", "💳"),
        "မြန်မာ" to listOf("🇲🇲", "✨"),
        "hello" to listOf("👋", "😊"),
        "thanks" to listOf("🙏", "😊"),
        "thank" to listOf("🙏", "❤️"),
        "love" to listOf("❤️", "🥰"),
        "good" to listOf("👍", "✨"),
        "haha" to listOf("😂", "🤣"),
        "ok" to listOf("👌", "👍")
    )

    fun suggestForText(wordOrInput: String): List<String> {
        val clean = wordOrInput.trim().lowercase()
        if (clean.isEmpty()) return emptyList()
        return contextEmojiHints[clean] ?: emptyList()
    }
}
