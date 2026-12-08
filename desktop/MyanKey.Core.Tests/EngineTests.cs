using MyanKey.Core;
using Xunit;

namespace MyanKey.Core.Tests;

public class EngineTests
{
    [Fact]
    public void ExactDictionaryMatchesTop()
    {
        var res = MyanglishTransliterator.Transliterate("mingalaba");
        Assert.Equal("မင်္ဂလာပါ", res.FirstOrDefault()?.Text);
    }

    [Fact]
    public void AliasesUseTheSamePreferredSpellingAndMeaning()
    {
        var greeting = MyanglishTransliterator.Transliterate("mingalabar").First();
        var entry = MyanglishTransliterator.GetDictionaryEntry(greeting.Text);
        Assert.Equal(new MyanglishTransliterator.DictionaryEntry("mingalaba", "Hello / Greetings"), entry);
    }

    [Fact]
    public void AmbiguousInputKeepsMeaningsForEachBurmeseCandidate()
    {
        var entries = MyanglishTransliterator.Transliterate("kyaung").ToDictionary(
            c => c.Text, c => MyanglishTransliterator.GetDictionaryEntry(c.Text)?.EnglishMeaning);
        Assert.Equal("School / Monastery", entries["ကျောင်း"]);
        Assert.Equal("Cat", entries["ကြောင်"]);
        Assert.Equal("Because of", entries["ကြောင့်"]);
    }

    [Fact]
    public void HybridMultiSyllableWorks()
    {
        var kaung = MyanglishTransliterator.Transliterate("kaungtalnaw");
        Assert.Contains(kaung, c => c.Text == "ကောင်းတယ်နော်");

        var thwar = MyanglishTransliterator.Transliterate("thwarmal");
        Assert.Contains(thwar, c => c.Text == "သွားမယ်");
    }

    [Fact]
    public void FuzzyTypoFindsCloseMatch()
    {
        var res = MyanglishTransliterator.Transliterate("minglaba");
        Assert.Contains(res, c => c.Text == "မင်္ဂလာပါ");
    }

    [Fact]
    public void KeepEnglishPreserved()
    {
        var res = MyanglishTransliterator.Transliterate("Yangon");
        Assert.Contains(res, c => c.Text == "Yangon" && c.Note == "Keep English");
    }

    [Fact]
    public void BurmeseUnicodeAutoReorders()
    {
        var edit = BurmeseUnicodeHelper.ComputeSmartInsert("\u1031", "က");
        Assert.Equal(1, edit.DeleteBeforeCount);
        Assert.Equal("ကေ", edit.InsertText);
    }

    [Fact]
    public void ZawgyiDetectionAndConversionWork()
    {
        Assert.False(ZawgyiConverter.IsLikelyZawgyi("မင်္ဂလာပါ နေကောင်းလား"));
        Assert.True(ZawgyiConverter.IsLikelyZawgyi("\u1031\u1014\u1031\u1000\u102C\u1004\u1039\u1038"));
        Assert.Equal("နေ", ZawgyiConverter.Zg2Uni("\u1031\u1014"));
    }

    [Fact]
    public void LearningStorePersistsAndRanksMappingsAndShortcuts()
    {
        var tempFile = Path.Combine(Path.GetTempPath(), $"myankey_test_{Guid.NewGuid()}.json");
        try
        {
            var store = new LearningStore(tempFile);
            store.SaveShortcut("kpay", "09123456789");
            store.RecordSelection("", "ကောင်းလား", "kgl");

            var shortcutHits = store.GetRankedCandidates("kpay", "");
            Assert.Equal("09123456789", shortcutHits.First().Text);

            var reload = new LearningStore(tempFile);
            var mappingHits = reload.GetRankedCandidates("kgl", "");
            Assert.Equal("ကောင်းလား", mappingHits.First().Text);
        }
        finally
        {
            if (File.Exists(tempFile)) File.Delete(tempFile);
        }
    }
}
