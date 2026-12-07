namespace MyanKey.Core;

public static class EmojiData
{
    public static readonly (string Name, string[] Emojis)[] Categories =
    [
        ("Smileys", ["😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣", "😊", "😇", "🙂", "😉", "😍", "🥰", "😘", "😋", "😜", "😎", "🥳", "🥺", "😢", "😭", "😤", "😴"]),
        ("Gestures", ["👍", "👎", "👌", "✌️", "🤞", "🫶", "🙏", "🤝", "👏", "🙌", "💪", "👋", "👀", "🫂"]),
        ("Hearts", ["❤️", "🩷", "🧡", "💛", "💚", "💙", "💜", "💔", "💕", "💖", "✨", "🔥", "💯", "🎉"]),
        ("Food", ["🍜", "🍚", "🍛", "🍲", "🥗", "🍗", "🍔", "🍕", "🍰", "☕", "🍵", "🧋", "🍉", "🥭"]),
        ("Objects", ["🇲🇲", "📱", "💻", "🎧", "📷", "🚗", "✈️", "🏠", "🏢", "⛅", "☀️", "🌙", "💰", "📌"])
    ];

    private static readonly Dictionary<string, string[]> ContextHints = new(StringComparer.OrdinalIgnoreCase)
    {
        ["ချစ်"] = ["❤️", "🥰"],
        ["ချစ်တယ်"] = ["❤️", "😘"],
        ["လွမ်း"] = ["🥺", "💔"],
        ["လွမ်းတယ်"] = ["🥺", "💕"],
        ["ကျေးဇူး"] = ["🙏", "😊"],
        ["ကျေးဇူးတင်ပါတယ်"] = ["🙏", "✨"],
        ["မင်္ဂလာပါ"] = ["🙏", "👋"],
        ["နေကောင်းလား"] = ["😊", "👋"],
        ["ပျော်တယ်"] = ["😄", "🎉"],
        ["အိပ်"] = ["😴", "🌙"],
        ["စား"] = ["🍜", "😋"],
        ["ဟုတ်ကဲ့"] = ["👌", "👍"],
        ["ကောင်းတယ်"] = ["👍", "✨"],
        ["hello"] = ["👋", "😊"],
        ["thanks"] = ["🙏", "😊"],
        ["love"] = ["❤️", "🥰"]
    };

    public static string[] SuggestForText(string input)
    {
        var clean = input.Trim();
        return ContextHints.TryGetValue(clean, out var emojis) ? emojis : [];
    }
}
