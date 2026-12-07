using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Interop;
using System.Windows.Media;
using System.Windows.Threading;
using MyanKey.Core;
using MyanKey.Desktop.Services;
using MyanKey.Desktop.Win32;
using MediaColor = System.Windows.Media.Color;
using WpfButton = System.Windows.Controls.Button;
using WpfOrientation = System.Windows.Controls.Orientation;

namespace MyanKey.Desktop.UI;

public partial class DesktopKeyboardWindow : Window
{
    private readonly KeyboardHookService _hook;
    private readonly Dictionary<string, Border> _keyBorders = new(StringComparer.OrdinalIgnoreCase);
    private readonly Dictionary<string, (TextBlock Primary, TextBlock Secondary)> _keyLabels = new(StringComparer.OrdinalIgnoreCase);
    private bool _isShiftActive;
    private bool _showingRare;
    private bool _showingEmoji;

    public event Action? OpenSettingsRequested;
    public event Action? ConvertClipboardRequested;

    public DesktopKeyboardWindow(KeyboardHookService hook)
    {
        _hook = hook;
        InitializeComponent();

        SourceInitialized += (_, _) =>
        {
            var hwnd = new WindowInteropHelper(this).Handle;
            NativeMethods.MakeWindowNoActivate(hwnd);
        };

        var workArea = SystemParameters.WorkArea;
        Left = (workArea.Width - Width) / 2;
        Top = workArea.Bottom - 340;

        BuildDesktopRows();
        RefreshMode(_hook.Mode);
    }

    public void RefreshMode(KeyboardMode mode)
    {
        BtnModeCycle.Content = mode switch
        {
            KeyboardMode.Myanglish => "MYANGLISH",
            KeyboardMode.MyanmarUnicode => "MY (UNICODE)",
            _ => "ENGLISH"
        };
        BtnSpaceBottom.Content = mode switch
        {
            KeyboardMode.Myanglish => "Myanglish (Space)",
            KeyboardMode.MyanmarUnicode => "မြန်မာ (Unicode)",
            _ => "English"
        };
        RefreshKeyLegends(mode);
    }

    public void FlashKey(string keyId)
    {
        if (!_keyBorders.TryGetValue(keyId, out var border)) return;
        var orig = border.Background;
        border.Background = new SolidColorBrush(MediaColor.FromRgb(0x00, 0x66, 0xFF));
        var timer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(130) };
        timer.Tick += (_, _) =>
        {
            timer.Stop();
            border.Background = orig;
        };
        timer.Start();
    }

    private void BuildDesktopRows()
    {
        RowsContainer.Children.Clear();
        _keyBorders.Clear();
        _keyLabels.Clear();

        foreach (var rowSpecs in DesktopKeyLayout.Rows)
        {
            var rowGrid = new Grid
            {
                Height = 48,
                Margin = new Thickness(0, 2, 0, 2)
            };

            for (var c = 0; c < rowSpecs.Length; c++)
            {
                rowGrid.ColumnDefinitions.Add(new ColumnDefinition
                {
                    Width = new GridLength(rowSpecs[c].WidthWeight, GridUnitType.Star)
                });
            }

            for (var c = 0; c < rowSpecs.Length; c++)
            {
                var spec = rowSpecs[c];
                var primaryTb = new TextBlock
                {
                    FontSize = spec.IsModifier ? 12 : 14.5,
                    FontWeight = FontWeights.SemiBold,
                    Foreground = new SolidColorBrush(MediaColor.FromRgb(0x0B, 0x1F, 0x3A)),
                    HorizontalAlignment = System.Windows.HorizontalAlignment.Center,
                    VerticalAlignment = VerticalAlignment.Center
                };
                var secondaryTb = new TextBlock
                {
                    FontSize = 10,
                    Foreground = new SolidColorBrush(MediaColor.FromRgb(0x00, 0x66, 0xFF)),
                    HorizontalAlignment = System.Windows.HorizontalAlignment.Right,
                    VerticalAlignment = VerticalAlignment.Top,
                    Margin = new Thickness(0, 1, 4, 0)
                };

                var innerGrid = new Grid();
                innerGrid.Children.Add(secondaryTb);
                innerGrid.Children.Add(primaryTb);

                var card = new Border
                {
                    Background = new SolidColorBrush(spec.IsModifier
                        ? MediaColor.FromRgb(0xD7, 0xE4, 0xF5)
                        : MediaColor.FromRgb(0xFF, 0xFF, 0xFF)),
                    BorderBrush = new SolidColorBrush(MediaColor.FromRgb(0xB6, 0xC7, 0xDC)),
                    BorderThickness = new Thickness(1),
                    CornerRadius = new CornerRadius(6),
                    Margin = new Thickness(2),
                    Cursor = System.Windows.Input.Cursors.Hand,
                    Child = innerGrid
                };

                card.MouseLeftButtonUp += (_, _) => OnKeyClicked(spec);
                Grid.SetColumn(card, c);
                rowGrid.Children.Add(card);

                _keyBorders[spec.Id] = card;
                _keyLabels[spec.Id] = (primaryTb, secondaryTb);
            }

            RowsContainer.Children.Add(rowGrid);
        }
    }

    private void RefreshKeyLegends(KeyboardMode mode)
    {
        foreach (var (id, spec) in DesktopKeyLayout.ById)
        {
            if (!_keyLabels.TryGetValue(id, out var labels)) continue;
            if (spec.IsModifier)
            {
                labels.Primary.Text = spec.DisplayEn ?? spec.EnNormal;
                labels.Secondary.Text = "";
                continue;
            }

            if (mode == KeyboardMode.MyanmarUnicode)
            {
                labels.Primary.Text = _isShiftActive ? spec.MyShift : spec.MyNormal;
                labels.Secondary.Text = _isShiftActive ? spec.MyNormal : spec.MyShift;
            }
            else
            {
                labels.Primary.Text = _isShiftActive ? spec.EnShift : spec.EnNormal;
                labels.Secondary.Text = _isShiftActive ? spec.MyShift : spec.MyNormal;
            }
        }

        if (_keyBorders.TryGetValue("VK_LSHIFT", out var lShift))
            lShift.Background = new SolidColorBrush(_isShiftActive ? MediaColor.FromRgb(0x00, 0x66, 0xFF) : MediaColor.FromRgb(0xD7, 0xE4, 0xF5));
        if (_keyBorders.TryGetValue("VK_RSHIFT", out var rShift))
            rShift.Background = new SolidColorBrush(_isShiftActive ? MediaColor.FromRgb(0x00, 0x66, 0xFF) : MediaColor.FromRgb(0xD7, 0xE4, 0xF5));
    }

    private void OnKeyClicked(DesktopKeySpec spec)
    {
        if (spec.Id is "VK_LSHIFT" or "VK_RSHIFT" or "VK_CAPITAL")
        {
            _isShiftActive = !_isShiftActive;
            RefreshKeyLegends(_hook.Mode);
            return;
        }

        _hook.InjectVirtualKey(spec, _isShiftActive);
        if (_isShiftActive)
        {
            _isShiftActive = false;
            RefreshKeyLegends(_hook.Mode);
        }
    }

    private void Header_MouseLeftButtonDown(object sender, MouseButtonEventArgs e)
    {
        if (e.ButtonState == MouseButtonState.Pressed)
        {
            DragMove();
        }
    }

    private void BtnModeCycle_Click(object sender, RoutedEventArgs e) => _hook.CycleMode();

    private void BtnTabRare_Click(object sender, RoutedEventArgs e)
    {
        _showingRare = !_showingRare;
        _showingEmoji = false;
        RenderQuickStrip();
    }

    private void BtnTabEmoji_Click(object sender, RoutedEventArgs e)
    {
        _showingEmoji = !_showingEmoji;
        _showingRare = false;
        RenderQuickStrip();
    }

    private void RenderQuickStrip()
    {
        QuickStripPanel.Children.Clear();
        if (!_showingRare && !_showingEmoji)
        {
            QuickStripBorder.Visibility = Visibility.Collapsed;
            return;
        }

        QuickStripBorder.Visibility = Visibility.Visible;
        var items = _showingRare
            ? DesktopKeyLayout.RareMyanmarChars
            : EmojiData.Categories.SelectMany(c => c.Emojis).Take(32).ToArray();

        foreach (var item in items)
        {
            var btn = new WpfButton
            {
                Content = item,
                MinWidth = 34,
                Height = 30,
                Margin = new Thickness(2),
                Padding = new Thickness(6, 2, 6, 2),
                FontSize = 15,
                Background = new SolidColorBrush(MediaColor.FromRgb(0xED, 0xF3, 0xFA)),
                Foreground = new SolidColorBrush(MediaColor.FromRgb(0x0B, 0x1F, 0x3A)),
                BorderThickness = new Thickness(0),
                Cursor = System.Windows.Input.Cursors.Hand
            };
            var textToInsert = item;
            btn.Click += (_, _) => _hook.InjectTextDirectly(textToInsert);
            QuickStripPanel.Children.Add(btn);
        }
    }

    private void BtnZawgyiClip_Click(object sender, RoutedEventArgs e) => ConvertClipboardRequested?.Invoke();
    private void BtnSettings_Click(object sender, RoutedEventArgs e) => OpenSettingsRequested?.Invoke();
    private void BtnClose_Click(object sender, RoutedEventArgs e) => Hide();
    private void BtnCommaBottom_Click(object sender, RoutedEventArgs e) =>
        _hook.InjectTextDirectly(_hook.Mode == KeyboardMode.English ? "," : "၊");
    private void BtnSpaceBottom_Click(object sender, RoutedEventArgs e) =>
        _hook.InjectVirtualKey(new DesktopKeySpec("VK_SPACE", " ", " ", " ", " "), false);
    private void BtnPeriodBottom_Click(object sender, RoutedEventArgs e) =>
        _hook.InjectTextDirectly(_hook.Mode == KeyboardMode.English ? "." : "။");
    private void BtnEnterBottom_Click(object sender, RoutedEventArgs e) =>
        _hook.InjectVirtualKey(DesktopKeyLayout.ById["VK_RETURN"], false);
}
