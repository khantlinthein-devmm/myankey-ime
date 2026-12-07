namespace MyanKey.Core;

public enum KeyboardMode
{
    Myanglish,
    MyanmarUnicode,
    English
}

public sealed record PhoneticCandidate(string Text, string Note, int Score);

public sealed record UnicodeEditResult(int DeleteBeforeCount, string InsertText);

public sealed record DesktopKeySpec(
    string Id,
    string EnNormal,
    string EnShift,
    string MyNormal,
    string MyShift,
    double WidthWeight = 1.0,
    bool IsModifier = false,
    string? DisplayEn = null
);
