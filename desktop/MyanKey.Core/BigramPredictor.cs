namespace MyanKey.Core;

public static class BigramPredictor
{
    private static readonly Dictionary<string, string[]> BurmeseBigrams = new()
    {
        ["မင်္ဂလာပါ"] = ["နေကောင်းလား", "ခင်ဗျာ", "ရှင်", "ဘာကူညီပေးရမလဲ"],
        ["နေ"] = ["ကောင်းလား", "ကောင်းပါတယ်", "ကောင်းတယ်", "မကောင်းဘူး"],
        ["နေကောင်းလား"] = ["ကောင်းပါတယ်", "ဟုတ်ကဲ့", "အေးဆေးပါပဲ", "မင်းရော"],
        ["ကျေးဇူး"] = ["တင်ပါတယ်", "ပါ", "အများကြီးတင်ပါတယ်"],
        ["ကျေးဇူးတင်ပါတယ်"] = ["ရပါတယ်", "ကိစ္စမရှိပါဘူး", "ဟုတ်ကဲ့"],
        ["ဟုတ်ကဲ့"] = ["ပါ", "ခင်ဗျာ", "ရှင်", "ရပါတယ်", "နားလည်ပါတယ်"],
        ["ဘာ"] = ["လုပ်နေလဲ", "ဖြစ်လို့လဲ", "စားမလဲ"],
        ["ဘယ်"] = ["သွားမလို့လဲ", "မှာလဲ", "သူလဲ", "လိုလဲ"],
        ["စား"] = ["ပြီးပြီလား", "ပြီးပြီ", "ချင်တယ်", "မယ်"],
        ["သွား"] = ["မယ်", "တော့မယ်", "ချင်တယ်", "ပြီးပြီ"],
        ["အခု"] = ["ဘယ်မှာလဲ", "လာနေပြီ", "လုပ်နေတယ်", "အားလား"],
        ["ဒီနေ့"] = ["အားလား", "အလုပ်ရှိတယ်", "ရာသီဥတုကောင်းတယ်"],
        ["မနက်ဖြန်"] = ["တွေ့မယ်", "အားလား", "သွားမယ်", "လာမယ်"]
    };

    private static readonly Dictionary<string, string[]> EnglishBigrams = new()
    {
        ["hello"] = ["how", "there", "friend"],
        ["how"] = ["are", "is", "about"],
        ["thank"] = ["you", "so"],
        ["good"] = ["morning", "evening", "luck"],
        ["see"] = ["you", "soon", "tomorrow"]
    };

    private static bool IsBurmeseWord(string word) => word.Any(c => c >= '\u1000' && c <= '\u109F');

    public static List<string> PredictNext(
        string prevWord,
        KeyboardMode mode,
        IReadOnlyDictionary<string, Dictionary<string, int>> learnedBigrams,
        IReadOnlyDictionary<string, int> learnedUnigrams)
    {
        var outList = new List<string>();
        var seen = new HashSet<string>();
        void Add(string w)
        {
            if (seen.Add(w)) outList.Add(w);
        }

        var cleanPrev = prevWord.Trim();
        if (mode == KeyboardMode.English)
        {
            if (learnedBigrams.TryGetValue(cleanPrev, out var eb))
            {
                foreach (var kv in eb.Where(x => !IsBurmeseWord(x.Key)).OrderByDescending(x => x.Value).Take(3))
                    Add(kv.Key);
            }
            if (EnglishBigrams.TryGetValue(cleanPrev.ToLowerInvariant(), out var staticEn))
            {
                foreach (var w in staticEn) Add(w);
            }
            foreach (var kv in learnedUnigrams.Where(x => !IsBurmeseWord(x.Key)).OrderByDescending(x => x.Value).Take(2))
                Add(kv.Key);
            foreach (var w in new[] { "Hello", "Thank you", "Yangon", "Myanmar" }) Add(w);
            return outList.Take(6).ToList();
        }

        if (cleanPrev.Length > 0)
        {
            if (learnedBigrams.TryGetValue(cleanPrev, out var mb))
            {
                foreach (var kv in mb.Where(x => IsBurmeseWord(x.Key)).OrderByDescending(x => x.Value).Take(4))
                    Add(kv.Key);
            }
            if (BurmeseBigrams.TryGetValue(cleanPrev, out var staticMy))
            {
                foreach (var w in staticMy) Add(w);
            }
        }

        foreach (var kv in learnedUnigrams.Where(x => IsBurmeseWord(x.Key)).OrderByDescending(x => x.Value).Take(3))
            Add(kv.Key);

        foreach (var w in new[] { "မင်္ဂလာပါ", "နေကောင်းလား", "ကျေးဇူးတင်ပါတယ်", "ဟုတ်ကဲ့", "မြန်မာ" })
            Add(w);

        return outList.Take(6).ToList();
    }
}
