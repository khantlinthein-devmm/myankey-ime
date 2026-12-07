using System.Text.RegularExpressions;

namespace MyanKey.Core;

public static partial class ZawgyiConverter
{
    [GeneratedRegex("[\\u1033\\u1034\\u1060-\\u1097]|(?:^|\\s)\\u1031[\\u1000-\\u1021]|[\\u107E-\\u1084]|\\u1039(?![\\u1000-\\u1021])")]
    private static partial Regex ZawgyiExclusiveRegex();

    public static bool IsLikelyZawgyi(string text)
    {
        return !string.IsNullOrWhiteSpace(text) && ZawgyiExclusiveRegex().IsMatch(text);
    }

    public static string Zg2Uni(string input)
    {
        if (string.IsNullOrEmpty(input)) return input;
        var output = input.Replace("\u200B", "");

        output = output
            .Replace("\u1039", "\uE001")
            .Replace("\u103A", "\uE002")
            .Replace("\u103B", "\uE003");
        output = Regex.Replace(output, "[\\u107E-\\u1084]", "\uE003");
        output = output
            .Replace("\u103C", "\uE004")
            .Replace("\u103D", "\uE005");

        var map = new (string From, string To)[]
        {
            ("\u106A", " \u1009"), ("\u106B", "\u100A"),
            ("\u106C", "\u100B\u1039\u100B"), ("\u106D", "\u100B\u1039\u100C"),
            ("\u106E", "\u100D\u1039\u100D"), ("\u106F", "\u100D\u1039\u100E"),
            ("\u1070", "\u100F\u1039\u100D"), ("\u1071", "\u1010\u1039\u1010"),
            ("\u1072", "\u1010\u1039\u1010"), ("\u1073", "\u1010\u1039\u1011"),
            ("\u1074", "\u1010\u1039\u1011"), ("\u1075", "\u1012\u1039\u1013"),
            ("\u1076", "\u1012\u1039\u1013"), ("\u1077", "\u1014\u1039\u1012"),
            ("\u1078", "\u1014\u1039\u1013"), ("\u1079", "\u1015\u1039\u1015"),
            ("\u107A", "\u1016\u1039\u1016"), ("\u107B", "\u1017\u1039\u1018"),
            ("\u107C", "\u1018\u1039\u1018"), ("\u107D", "\u103B"),
            ("\u1085", "\u101C\u1039\u101C"), ("\u1086", "\u103F"),
            ("\u1087", "\u103E"), ("\u1088", "\u103E\u102F"),
            ("\u1089", "\u103E\u1030"), ("\u108A", "\u103D\u103E"),
            ("\u108F", "\u1014"), ("\u1090", "\u101B"),
            ("\u1091", "\u100F\u1039\u100D"), ("\u1092", "\u100B\u1039\u100C"),
            ("\u1093", "\u101B\u103E"), ("\u1094", "\u1037"), ("\u1095", "\u1037"),
            ("\u1096", "\u1039\u1010\u103C"), ("\u1097", "\u100B\u1039\u100B"),
            ("\u104E", "\u104E\u1004\u103A\u1038"),
            ("\u1060", "\u1039\u1000"), ("\u1061", "\u1039\u1001"),
            ("\u1062", "\u1039\u1002"), ("\u1063", "\u1039\u1003"),
            ("\u1065", "\u1039\u1005"), ("\u1066", "\u1039\u1006"),
            ("\u1067", "\u1039\u1006"), ("\u1068", "\u1039\u1007"),
            ("\u1069", "\u1039\u1008"),
            ("\u1033", "\u102F"), ("\u1034", "\u1030")
        };

        foreach (var (from, to) in map)
        {
            output = output.Replace(from, to);
        }

        output = output
            .Replace("\uE001", "\u103A")
            .Replace("\uE002", "\u103B")
            .Replace("\uE003", "\u103C")
            .Replace("\uE004", "\u103D")
            .Replace("\uE005", "\u103E");

        output = output
            .Replace("\u1064", "\u1004\u103A\u1039")
            .Replace("\u108B", "\u1004\u103A\u1039\u102D")
            .Replace("\u108C", "\u1004\u103A\u1039\u102E")
            .Replace("\u108D", "\u1004\u103A\u1039\u1036")
            .Replace("\u108E", "\u102D\u1036");

        const string consonant = "[\u1000-\u1021\u1023-\u1027\u1029\u102A\u103F]";
        output = Regex.Replace(output, $"(\u1031)?(\u103C)?({consonant}(?:\u1039{consonant})?)", m =>
        {
            var e = m.Groups[1].Value;
            var y = m.Groups[2].Value;
            var b = m.Groups[3].Value;
            return (e.Length == 0 && y.Length == 0) ? b : b + y + e;
        });

        output = Regex.Replace(output, $"({consonant})([\u103B-\u103E]*)\u1004\u103A\u1039", "\u1004\u103A\u1039$1$2");

        output = output
            .Replace("\u1031\u103C", "\u103C\u1031")
            .Replace("\u1031\u103B", "\u103B\u1031")
            .Replace("\u1031\u103D", "\u103D\u1031")
            .Replace("\u1031\u103E", "\u103E\u1031")
            .Replace("\u103A\u1037", "\u1037\u103A")
            .Replace("\u1036\u102F", "\u102F\u1036")
            .Replace("\u1036\u102D", "\u102D\u1036");

        return output.Trim();
    }
}
