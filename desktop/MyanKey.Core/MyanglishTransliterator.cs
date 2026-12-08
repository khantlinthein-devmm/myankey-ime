using System.Text.RegularExpressions;

namespace MyanKey.Core;

public static partial class MyanglishTransliterator
{
    private static readonly HashSet<char> TallAaConsonants = ['ခ', 'ဂ', 'င', 'ဒ', 'ပ', 'ဝ'];

    private static string AaSign(string baseChar, bool hasMedial)
    {
        if (!hasMedial && baseChar.Length == 1 && TallAaConsonants.Contains(baseChar[0]))
        {
            return "ါ";
        }
        return "ာ";
    }

    private sealed record InitialRule(string Roman, string[] Consonants, bool HasMedial);

    private static readonly InitialRule[] InitialRules =
    [
        new("khy", ["ချ"], true),
        new("khr", ["ခြ"], true),
        new("khw", ["ခွ"], true),
        new("kyw", ["ကျွ", "ကြွ"], true),
        new("pyw", ["ပျွ", "ပြွ"], true),
        new("myw", ["မြွ", "မျွ"], true),
        new("chw", ["ချွ", "ခြွ"], true),
        new("htw", ["ထွ"], true),
        new("phr", ["ဖြ"], true),
        new("phy", ["ဖျ"], true),
        new("phw", ["ဖွ"], true),
        new("thw", ["သွ"], true),
        new("shw", ["ရွှ"], true),
        new("ky", ["ကျ", "ကြ"], true),
        new("kr", ["ကြ"], true),
        new("kw", ["ကွ"], true),
        new("kh", ["ခ"], false),
        new("hk", ["ခ"], false),
        new("ch", ["ချ", "ခြ"], true),
        new("gy", ["ဂျ", "ကြ"], true),
        new("ng", ["င"], false),
        new("ny", ["ည", "ဉ"], false),
        new("hs", ["ဆ"], false),
        new("ht", ["ထ"], false),
        new("hp", ["ဖ"], false),
        new("th", ["သ"], false),
        new("hn", ["နှ"], true),
        new("nh", ["နှ", "န"], true),
        new("hm", ["မှ"], true),
        new("mh", ["မှ", "မ"], true),
        new("hl", ["လှ"], true),
        new("lh", ["လှ", "လ"], true),
        new("hw", ["ဝှ"], true),
        new("bh", ["ဘ"], false),
        new("dh", ["ဓ", "ဒ"], false),
        new("gh", ["ဂ"], false),
        new("zh", ["ဇ"], false),
        new("py", ["ပျ", "ပြ"], true),
        new("pr", ["ပြ"], true),
        new("pw", ["ပွ"], true),
        new("ph", ["ဖ"], false),
        new("my", ["မျ", "မြ"], true),
        new("mr", ["မြ"], true),
        new("mw", ["မွ"], true),
        new("tw", ["တွ"], true),
        new("dw", ["ဒွ"], true),
        new("nw", ["နွ"], true),
        new("bw", ["ဗွ", "ဘွ"], true),
        new("yw", ["ရွ", "ယွ"], true),
        new("rw", ["ရွ"], true),
        new("lw", ["လွ"], true),
        new("sw", ["စွ", "ဆွ"], true),
        new("zw", ["ဇွ"], true),
        new("sh", ["ရှ"], true),
        new("k", ["က"], false),
        new("g", ["ဂ"], false),
        new("c", ["စ"], false),
        new("s", ["စ", "ဆ"], false),
        new("z", ["ဇ"], false),
        new("j", ["ဂျ", "ဇ"], true),
        new("t", ["တ"], false),
        new("d", ["ဒ"], false),
        new("n", ["န"], false),
        new("p", ["ပ"], false),
        new("b", ["ဗ", "ဘ"], false),
        new("m", ["မ"], false),
        new("y", ["ယ", "ရ"], false),
        new("r", ["ရ"], false),
        new("l", ["လ"], false),
        new("w", ["ဝ"], false),
        new("h", ["ဟ"], false)
    ];

    public sealed record DictionaryEntry(string Spelling, string EnglishMeaning);

    private static readonly Lazy<Dictionary<string, DictionaryEntry>> EntriesByBurmese = new(() =>
    {
        var entries = new Dictionary<string, DictionaryEntry>(StringComparer.Ordinal);
        // The first dictionary spelling is the preferred one. Later aliases remain valid inputs.
        foreach (var (spelling, candidates) in MyanglishLexicon.Phrases)
        {
            foreach (var (text, meaning) in candidates)
            {
                entries.TryAdd(text, new DictionaryEntry(spelling, meaning));
            }
        }
        return entries;
    });

    public static DictionaryEntry? GetDictionaryEntry(string text) =>
        EntriesByBurmese.Value.GetValueOrDefault(text);

    [GeneratedRegex("[^a-z]")]
    private static partial Regex NonLowerAsciiRegex();

    public static List<PhoneticCandidate> Transliterate(string raw)
    {
        var clean = NonLowerAsciiRegex().Replace(raw.Trim().ToLowerInvariant(), "");
        if (clean.Length == 0) return [];

        var results = new Dictionary<string, PhoneticCandidate>();
        void Add(string text, string note, int score)
        {
            if (text.Length > 0 && !results.ContainsKey(text))
            {
                results[text] = new PhoneticCandidate(text, note, score);
            }
        }

        if (MyanglishLexicon.Phrases.TryGetValue(clean, out var exactDict))
        {
            for (var i = 0; i < exactDict.Length; i++)
            {
                Add(exactDict[i].Text, exactDict[i].Note, 100 - i * 5);
            }
        }

        var singleSyllable = ParseSyllable(clean);
        for (var i = 0; i < singleSyllable.Count; i++)
        {
            Add(singleSyllable[i], "Phonetic rule", 88 - i * 3);
        }

        if (clean.Length >= 3)
        {
            var compound = ParseHybridMultiSyllable(clean);
            for (var i = 0; i < compound.Count; i++)
            {
                Add(compound[i].Text, "Compound", compound[i].Score - i * 2);
            }
        }

        if (clean.Length >= 2)
        {
            var predictions = MyanglishLexicon.Phrases
                .Where(e => e.Key.StartsWith(clean, StringComparison.Ordinal) && e.Key != clean)
                .OrderBy(e => e.Key.Length)
                .Take(4)
                .ToList();
            for (var i = 0; i < predictions.Count; i++)
            {
                Add(predictions[i].Value[0].Text, $"Prediction ({predictions[i].Key})", 68 - i * 3);
            }
        }

        if (exactDict == null && clean.Length >= 4)
        {
            var fuzzy = MyanglishLexicon.Phrases
                .Where(e => Math.Abs(e.Key.Length - clean.Length) <= 1 && IsOneEditAway(clean, e.Key))
                .Take(2)
                .ToList();
            for (var i = 0; i < fuzzy.Count; i++)
            {
                Add(fuzzy[i].Value[0].Text, $"Did you mean {fuzzy[i].Key}?", 86 - i * 4);
            }
        }

        var burmese = results.Values
            .OrderByDescending(c => c.Score)
            .Take(6)
            .ToList();
        if (burmese.All(c => c.Text != raw))
        {
            burmese.Add(new PhoneticCandidate(raw, "Keep English", 10));
        }
        return burmese;
    }

    private static List<(string Text, int Score)> ParseHybridMultiSyllable(string token)
    {
        var n = token.Length;
        var dp = new List<(string Text, int Score, int Count)>?[n + 1];
        dp[0] = [("", 0, 0)];

        for (var i = 0; i < n; i++)
        {
            var prefixes = dp[i];
            if (prefixes == null) continue;
            var maxLen = Math.Min(12, n - i);
            for (var len = 1; len <= maxLen; len++)
            {
                if (i == 0 && len == n) continue;
                var sub = token.Substring(i, len);
                if (len == 1 && !"aeiou".Contains(sub[0])) continue;

                var options = new List<(string Text, int Score)>();
                if (MyanglishLexicon.Phrases.TryGetValue(sub, out var dictHits))
                {
                    for (var idx = 0; idx < Math.Min(2, dictHits.Length); idx++)
                    {
                        options.Add((dictHits[idx].Text, len * len * 2 + 12 - idx * 4));
                    }
                }
                if (len <= 7)
                {
                    var sylHits = ParseSyllable(sub);
                    for (var idx = 0; idx < Math.Min(2, sylHits.Count); idx++)
                    {
                        var s = sylHits[idx];
                        if (options.All(o => o.Text != s))
                        {
                            var penalty = len <= 2 ? -10 : 0;
                            options.Add((s, len * len + penalty - idx * 3));
                        }
                    }
                }

                if (options.Count > 0)
                {
                    var merged = new List<(string Text, int Score, int Count)>();
                    foreach (var (pText, pScore, pCount) in prefixes.Take(4))
                    {
                        if (pCount >= 4) continue;
                        foreach (var (oText, oScore) in options)
                        {
                            merged.Add((pText + oText, pScore + oScore - 6, pCount + 1));
                        }
                    }
                    if (merged.Count > 0)
                    {
                        var combined = (dp[i + len] ?? []).Concat(merged)
                            .OrderByDescending(x => x.Score)
                            .DistinctBy(x => x.Text)
                            .Take(6)
                            .ToList();
                        dp[i + len] = combined;
                    }
                }
            }
        }

        return (dp[n] ?? [])
            .Where(x => x.Count >= 2)
            .OrderByDescending(x => x.Score)
            .Select((item, idx) => (item.Text, Math.Max(60, 82 - idx * 3)))
            .ToList();
    }

    private static bool IsOneEditAway(string a, string b)
    {
        var la = a.Length;
        var lb = b.Length;
        if (Math.Abs(la - lb) > 1) return false;
        int i = 0, j = 0, diffs = 0;
        while (i < la && j < lb)
        {
            if (a[i] == b[j])
            {
                i++;
                j++;
            }
            else
            {
                diffs++;
                if (diffs > 1) return false;
                if (la == lb && i + 1 < la && j + 1 < lb && a[i] == b[j + 1] && a[i + 1] == b[j])
                {
                    i += 2;
                    j += 2;
                    continue;
                }
                if (la > lb) i++;
                else if (lb > la) j++;
                else { i++; j++; }
            }
        }
        if (i < la || j < lb) diffs++;
        return diffs <= 1;
    }

    private static List<string> ParseSyllable(string token)
    {
        var initial = InitialRules.FirstOrDefault(r => token.StartsWith(r.Roman, StringComparison.Ordinal));
        string rest;
        string[] bases;
        bool hasMedial;

        if (initial != null)
        {
            rest = token[initial.Roman.Length..];
            bases = initial.Consonants;
            hasMedial = initial.HasMedial;
        }
        else if (token.Length > 0 && "aeiou".Contains(token[0]))
        {
            rest = token;
            bases = ["အ"];
            hasMedial = false;
        }
        else
        {
            return [];
        }

        if (rest.Length == 0)
        {
            return bases.SelectMany(b => new[] { b, $"{b}်" }).ToList();
        }

        var outList = new List<string>();
        foreach (var c in bases)
        {
            var aa = AaSign(c, hasMedial);
            switch (rest)
            {
                case "a" or "ar" or "ah":
                    outList.AddRange([c, $"{c}{aa}", $"{c}{aa}း"]);
                    break;
                case "i" or "ee":
                    outList.AddRange([$"{c}ိ", $"{c}ီ", $"{c}ီး"]);
                    break;
                case "u" or "oo" or "uu":
                    if (c == "အ")
                        outList.AddRange(["ဦ", "ဦး", "ဥ", $"{c}ု", $"{c}ူ", $"{c}ူး"]);
                    else
                        outList.AddRange([$"{c}ု", $"{c}ူ", $"{c}ူး"]);
                    break;
                case "e" or "ay" or "ei":
                    if (c == "အ")
                        outList.AddRange(["အေ", "အေး", "ဧ", "အယ်"]);
                    else
                        outList.AddRange([$"{c}ေ", $"{c}ေး", $"{c}ယ်"]);
                    break;
                case "al" or "el":
                    outList.Add($"{c}ယ်");
                    break;
                case "ae" or "eh":
                    outList.AddRange([$"{c}ဲ", $"{c}ဲ့", $"{c}ယ်"]);
                    break;
                case "ai" or "ine":
                    outList.AddRange([$"{c}ိုင်", $"{c}ိုင်း", $"{c}ဲ"]);
                    break;
                case "o" or "oh" or "oe":
                    outList.AddRange([$"{c}ို", $"{c}ိုး", $"{c}ို့"]);
                    break;
                case "aw" or "or" or "awl":
                    outList.AddRange([$"{c}ေ{aa}", $"{c}ေ{aa}်", $"{c}ေ{aa}့"]);
                    break;
                case "aung":
                    outList.AddRange([$"{c}ေ{aa}င်", $"{c}ေ{aa}င်း"]);
                    break;
                case "aing":
                    outList.AddRange([$"{c}ိုင်", $"{c}ိုင်း"]);
                    break;
                case "auk":
                    outList.Add($"{c}ေ{aa}က်");
                    break;
                case "aik" or "ik":
                    outList.AddRange([$"{c}ိုက်", $"{c}ိတ်"]);
                    break;
                case "ak" or "et":
                    outList.AddRange([$"{c}က်", $"{c}တ်"]);
                    break;
                case "ate" or "eik" or "aite":
                    outList.AddRange([$"{c}ိတ်", $"{c}ိပ်"]);
                    break;
                case "an" or "am":
                    outList.AddRange([$"{c}န်", $"{c}န်း", $"{c}မ်", $"{c}မ်း", $"{c}ံ"]);
                    break;
                case "in":
                    outList.AddRange([$"{c}င်", $"{c}င်း", $"{c}ိန်", $"{c}ဉ်"]);
                    break;
                case "on" or "one" or "un":
                    outList.AddRange([$"{c}ုန်", $"{c}ုံး", $"{c}ုံ", $"{c}ွန်"]);
                    break;
                case "at" or "ap":
                    outList.AddRange([$"{c}တ်", $"{c}ပ်"]);
                    break;
                case "it":
                    outList.AddRange([$"{c}စ်", $"{c}ိတ်"]);
                    break;
                case "out" or "ote" or "oke":
                    outList.AddRange([$"{c}ုတ်", $"{c}ုပ်"]);
                    break;
            }
        }
        return outList.Distinct().ToList();
    }
}
