namespace MyanKey.Core;

public static class DesktopKeyLayout
{
    public static readonly DesktopKeySpec[][] Rows =
    [
        // Row 0: Number Row (Full Desktop Keyboard)
        [
            new("VK_OEM_3", "`", "~", "ဎ", "ဦ", 1.0),
            new("D1", "1", "!", "၁", "ဍ", 1.0),
            new("D2", "2", "@", "၂", "ဎ", 1.0),
            new("D3", "3", "#", "၃", "ဋ", 1.0),
            new("D4", "4", "$", "၄", "ကျပ်", 1.0),
            new("D5", "5", "%", "၅", "ရာခိုင်နှုန်း", 1.0),
            new("D6", "6", "^", "၆", "၌", 1.0),
            new("D7", "7", "&", "၇", "၍", 1.0),
            new("D8", "8", "*", "၈", "၎", 1.0),
            new("D9", "9", "(", "၉", "(", 1.0),
            new("D0", "0", ")", "၀", ")", 1.0),
            new("VK_OEM_MINUS", "-", "_", "-", "_", 1.0),
            new("VK_OEM_PLUS", "=", "+", "=", "+", 1.0),
            new("VK_BACK", "⌫", "⌫", "⌫", "⌫", 1.8, IsModifier: true, DisplayEn: "Backspace")
        ],
        // Row 1: QWERTY Top
        [
            new("VK_TAB", "\t", "\t", "\t", "\t", 1.4, IsModifier: true, DisplayEn: "Tab"),
            new("Q", "q", "Q", "ဆ", "ဈ", 1.0),
            new("W", "w", "W", "တ", "ဝ", 1.0),
            new("E", "e", "E", "န", "ဣ", 1.0),
            new("R", "r", "R", "မ", "၎", 1.0),
            new("T", "t", "T", "အ", "ဤ", 1.0),
            new("Y", "y", "Y", "ပ", "၌", 1.0),
            new("U", "u", "U", "က", "ဥ", 1.0),
            new("I", "i", "I", "င", "၍", 1.0),
            new("O", "o", "O", "သ", "ဿ", 1.0),
            new("P", "p", "P", "စ", "ဏ", 1.0),
            new("VK_OEM_4", "[", "{", "ဟ", "ဧ", 1.0),
            new("VK_OEM_6", "]", "}", "ဩ", "ဪ", 1.0),
            new("VK_OEM_5", "\\", "|", "၏", "ဋ", 1.4)
        ],
        // Row 2: Home Row
        [
            new("VK_CAPITAL", "", "", "", "", 1.7, IsModifier: true, DisplayEn: "Caps"),
            new("A", "a", "A", "ေ", "ဗ", 1.0),
            new("S", "s", "S", "ျ", "ှ", 1.0),
            new("D", "d", "D", "ိ", "ီ", 1.0),
            new("F", "f", "F", "်", "္", 1.0),
            new("G", "g", "G", "ါ", "ွ", 1.0),
            new("H", "h", "H", "့", "ံ", 1.0),
            new("J", "j", "J", "ြ", "ဲ", 1.0),
            new("K", "k", "K", "ု", "ဒ", 1.0),
            new("L", "l", "L", "ူ", "ဓ", 1.0),
            new("VK_OEM_1", ";", ":", "း", "ဂ", 1.0),
            new("VK_OEM_7", "'", "\"", "'", "\"", 1.0),
            new("VK_RETURN", "\n", "\n", "\n", "\n", 2.1, IsModifier: true, DisplayEn: "Enter")
        ],
        // Row 3: Bottom Letters
        [
            new("VK_LSHIFT", "", "", "", "", 2.2, IsModifier: true, DisplayEn: "Shift"),
            new("Z", "z", "Z", "ဖ", "ဇ", 1.0),
            new("X", "x", "X", "ထ", "ဌ", 1.0),
            new("C", "c", "C", "ခ", "ဃ", 1.0),
            new("V", "v", "V", "လ", "ဠ", 1.0),
            new("B", "b", "B", "ဘ", "ဦ", 1.0),
            new("N", "n", "N", "ည", "ဉ", 1.0),
            new("M", "m", "M", "ာ", "ရ", 1.0),
            new("VK_OEM_COMMA", ",", "<", "၊", ",", 1.0),
            new("VK_OEM_PERIOD", ".", ">", "ယ", "၏", 1.0),
            new("VK_OEM_2", "/", "?", "။", "?", 1.0),
            new("VK_RSHIFT", "", "", "", "", 2.4, IsModifier: true, DisplayEn: "Shift")
        ]
    ];

    public static readonly Dictionary<string, DesktopKeySpec> ById = Rows
        .SelectMany(r => r)
        .ToDictionary(k => k.Id, k => k, StringComparer.OrdinalIgnoreCase);

    public static readonly string[] RareMyanmarChars =
    [
        "ဋ", "ဌ", "ဍ", "ဎ", "ဏ", "ဧ", "ဩ", "ဪ", "ဣ", "ဤ", "ဥ", "ဦ", "၌", "၍", "၎", "ဿ", "၏", "၊", "။", "္"
    ];
}
