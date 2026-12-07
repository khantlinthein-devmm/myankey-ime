using System.Text.Json;
using System.Text.RegularExpressions;

namespace MyanKey.Core;

public sealed class LearningDataModel
{
    public Dictionary<string, int> Unigrams { get; set; } = new();
    public Dictionary<string, Dictionary<string, int>> Bigrams { get; set; } = new();
    public Dictionary<string, Dictionary<string, int>> Mappings { get; set; } = new();
    public Dictionary<string, string> Shortcuts { get; set; } = new();
    public string Theme { get; set; } = "light";
    public bool AutoReorderMyanmar { get; set; } = true;
    public bool AutoCapEnglish { get; set; } = true;
    public bool ShowFloatingPopup { get; set; } = true;
}

public sealed class LearningStore
{
    private readonly string _filePath;
    private readonly object _lock = new();
    public LearningDataModel Data { get; private set; } = new();

    public LearningStore(string? filePath = null)
    {
        if (!string.IsNullOrWhiteSpace(filePath))
        {
            _filePath = filePath;
        }
        else
        {
            var dir = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData),
                "MyanKeyDesktop"
            );
            Directory.CreateDirectory(dir);
            _filePath = Path.Combine(dir, "learning.json");
        }
        Load();
    }

    public void Load()
    {
        lock (_lock)
        {
            try
            {
                if (File.Exists(_filePath))
                {
                    var json = File.ReadAllText(_filePath);
                    var loaded = JsonSerializer.Deserialize<LearningDataModel>(json);
                    if (loaded != null) Data = loaded;
                }
            }
            catch
            {
                Data = new LearningDataModel();
            }
        }
    }

    public void Save()
    {
        lock (_lock)
        {
            try
            {
                var dir = Path.GetDirectoryName(_filePath);
                if (!string.IsNullOrEmpty(dir)) Directory.CreateDirectory(dir);
                var json = JsonSerializer.Serialize(Data, new JsonSerializerOptions { WriteIndented = true });
                File.WriteAllText(_filePath, json);
            }
            catch
            {
            }
        }
    }

    public void RecordSelection(string prevWord, string chosenWord, string rawInput = "")
    {
        var cleanChosen = chosenWord.Trim();
        if (cleanChosen.Length == 0) return;

        lock (_lock)
        {
            Data.Unigrams[cleanChosen] = Data.Unigrams.GetValueOrDefault(cleanChosen) + 1;

            var cleanPrev = prevWord.Trim();
            if (cleanPrev.Length > 0 && cleanPrev != cleanChosen)
            {
                if (!Data.Bigrams.TryGetValue(cleanPrev, out var bMap))
                {
                    bMap = new Dictionary<string, int>();
                    Data.Bigrams[cleanPrev] = bMap;
                }
                bMap[cleanChosen] = bMap.GetValueOrDefault(cleanChosen) + 1;
            }

            var cleanRoman = Regex.Replace(rawInput.Trim().ToLowerInvariant(), "[^a-z]", "");
            if (cleanRoman.Length > 0 && cleanChosen.Any(c => c >= '\u1000' && c <= '\u109F'))
            {
                if (!Data.Mappings.TryGetValue(cleanRoman, out var mMap))
                {
                    mMap = new Dictionary<string, int>();
                    Data.Mappings[cleanRoman] = mMap;
                }
                mMap[cleanChosen] = mMap.GetValueOrDefault(cleanChosen) + 1;
            }
        }
        Save();
    }

    public List<PhoneticCandidate> GetRankedCandidates(string raw, string prevWord)
    {
        var baseList = MyanglishTransliterator.Transliterate(raw);
        var cleanRoman = Regex.Replace(raw.Trim().ToLowerInvariant(), "[^a-z]", "");
        var merged = new Dictionary<string, PhoneticCandidate>();

        lock (_lock)
        {
            if (Data.Shortcuts.TryGetValue(raw.Trim().ToLowerInvariant(), out var exp))
            {
                merged[exp] = new PhoneticCandidate(exp, "Shortcut", 150);
            }

            Data.Bigrams.TryGetValue(prevWord, out var bMap);
            Data.Mappings.TryGetValue(cleanRoman, out var mMap);

            foreach (var cand in baseList)
            {
                var uBoost = Math.Min(24, Data.Unigrams.GetValueOrDefault(cand.Text) * 3);
                var bBoost = Math.Min(20, (bMap?.GetValueOrDefault(cand.Text) ?? 0) * 5);
                var mBoost = Math.Min(60, (mMap?.GetValueOrDefault(cand.Text) ?? 0) * 20);
                merged[cand.Text] = cand with { Score = cand.Score + uBoost + bBoost + mBoost };
            }

            if (mMap != null)
            {
                foreach (var (myText, count) in mMap)
                {
                    if (!merged.ContainsKey(myText))
                    {
                        merged[myText] = new PhoneticCandidate(myText, "Learned", 92 + Math.Min(60, count * 20));
                    }
                }
            }
        }

        var keepEnglish = merged.Values.FirstOrDefault(c => c.Note == "Keep English");
        var ranked = merged.Values
            .Where(c => c.Note != "Keep English")
            .OrderByDescending(c => c.Score)
            .Take(6)
            .ToList();
        if (keepEnglish != null) ranked.Add(keepEnglish);
        return ranked;
    }

    public void SaveShortcut(string key, string value)
    {
        var k = key.Trim().ToLowerInvariant();
        var v = value.Trim();
        if (k.Length == 0 || v.Length == 0) return;
        lock (_lock) Data.Shortcuts[k] = v;
        Save();
    }

    public void RemoveShortcut(string key)
    {
        lock (_lock) Data.Shortcuts.Remove(key.Trim().ToLowerInvariant());
        Save();
    }

    public void ClearLearned()
    {
        lock (_lock)
        {
            Data.Unigrams.Clear();
            Data.Bigrams.Clear();
            Data.Mappings.Clear();
        }
        Save();
    }
}
