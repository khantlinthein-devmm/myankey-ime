using System.Windows;
using System.Windows.Controls;
using System.Windows.Interop;
using System.Windows.Media;
using MyanKey.Core;
using MyanKey.Desktop.Win32;
using MediaColor = System.Windows.Media.Color;

namespace MyanKey.Desktop.UI;

public partial class CandidatePopupWindow : Window
{
    public event Action<int>? CandidateClicked;

    public CandidatePopupWindow()
    {
        InitializeComponent();
        SourceInitialized += (_, _) =>
        {
            var hwnd = new WindowInteropHelper(this).Handle;
            NativeMethods.MakeWindowNoActivate(hwnd);
        };
    }

    public void UpdateCandidates(string raw, List<PhoneticCandidate> candidates)
    {
        if (string.IsNullOrEmpty(raw) || candidates.Count == 0)
        {
            Hide();
            return;
        }

        TxtComposing.Text = raw;
        CandidatePanel.Children.Clear();

        for (var i = 0; i < candidates.Count && i < 7; i++)
        {
            var idx = i;
            var cand = candidates[i];
            var isFirst = i == 0;
            var entry = MyanglishTransliterator.GetDictionaryEntry(cand.Text);
            var label = cand.Note switch
            {
                "Keep English" => $"{i + 1}. EN: {cand.Text}",
                _ when entry is not null => $"{i + 1}. {cand.Text} · {entry.EnglishMeaning}\n{entry.Spelling}",
                _ => $"{i + 1}. {cand.Text}"
            };

            var chip = new Border
            {
                Background = new SolidColorBrush(isFirst ? MediaColor.FromRgb(0x00, 0x66, 0xFF) : MediaColor.FromRgb(0xED, 0xF3, 0xFA)),
                CornerRadius = new CornerRadius(7),
                Padding = new Thickness(9, 4, 9, 4),
                Margin = new Thickness(0, 2, 6, 2),
                Cursor = System.Windows.Input.Cursors.Hand,
                Child = new TextBlock
                {
                    Text = label,
                    FontSize = 13.5,
                    FontWeight = isFirst ? FontWeights.SemiBold : FontWeights.Normal,
                    Foreground = new SolidColorBrush(isFirst ? Colors.White : MediaColor.FromRgb(0x0B, 0x1F, 0x3A))
                }
            };
            chip.MouseLeftButtonUp += (_, _) => CandidateClicked?.Invoke(idx);
            CandidatePanel.Children.Add(chip);
        }

        if (NativeMethods.TryGetCaretScreenPosition(out var sx, out var sy))
        {
            var workArea = SystemParameters.WorkArea;
            var dpi = VisualTreeHelper.GetDpi(this);
            var dipX = sx / dpi.DpiScaleX;
            var dipY = sy / dpi.DpiScaleY;
            Left = Math.Min(Math.Max(workArea.Left + 8, dipX), workArea.Right - 420);
            Top = dipY + 120 > workArea.Bottom ? dipY - 110 : dipY;
        }

        if (!IsVisible)
        {
            Show();
        }
    }
}
