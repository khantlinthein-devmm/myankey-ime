using System.Text.RegularExpressions;

namespace MyanKey.Core;

public static partial class BurmeseUnicodeHelper
{
    private static bool IsConsonant(char c) => (c >= '\u1000' && c <= '\u1021') || c == '\u103F';

    [GeneratedRegex("(?:^|[^\\u1000-\\u1021\\u103F])(\\u1031\\u103C?|\\u103C\\u1031?)$")]
    private static partial Regex VisualPrefixRegex();

    public static UnicodeEditResult ComputeSmartInsert(string beforeCursor, string newChar)
    {
        if (newChar.Length != 1) return new UnicodeEditResult(0, newChar);
        var ch = newChar[0];

        if (IsConsonant(ch) && beforeCursor.Length > 0)
        {
            var match = VisualPrefixRegex().Match(beforeCursor);
            if (match.Success)
            {
                var prefix = match.Groups[1].Value;
                var hasE = prefix.Contains('\u1031');
                var hasYaYit = prefix.Contains('\u103C');
                var reordered = ch.ToString() + (hasYaYit ? "\u103C" : "") + (hasE ? "\u1031" : "");
                return new UnicodeEditResult(prefix.Length, reordered);
            }
        }

        if (beforeCursor.Length > 0)
        {
            var last = beforeCursor[^1];
            if (ch >= '\u103B' && ch <= '\u103E' && last == '\u1031')
            {
                return new UnicodeEditResult(1, $"{ch}\u1031");
            }
            if ((ch == '\u102D' || ch == '\u102F' || ch == '\u1030') && last == '\u1036')
            {
                return new UnicodeEditResult(1, $"{ch}\u1036");
            }
            if (ch == '\u1037' && last == '\u1038')
            {
                return new UnicodeEditResult(1, "\u1037\u1038");
            }
        }

        return new UnicodeEditResult(0, newChar);
    }
}
