using System.ComponentModel;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using MyanKey.Core;
using MyanKey.Desktop.Services;
using MediaColor = System.Windows.Media.Color;
using WpfButton = System.Windows.Controls.Button;

namespace MyanKey.Desktop.UI;

public partial class MainWindow : Window
{
    private readonly KeyboardHookService _hook;
    private readonly LearningStore _store;
    private readonly DesktopKeyboardWindow _desktopKeyboard;
    private bool _isSyncing;
    public bool AllowClose { get; set; }

    public MainWindow(KeyboardHookService hook, LearningStore store, DesktopKeyboardWindow desktopKeyboard)
    {
        _hook = hook;
        _store = store;
        _desktopKeyboard = desktopKeyboard;
        InitializeComponent();

        ChkAutoReorder.IsChecked = _store.Data.AutoReorderMyanmar;
        SyncMode(_hook.Mode);
        RenderShortcuts();
    }

    public void SyncMode(KeyboardMode mode)
    {
        _isSyncing = true;
        RbMyanglish.IsChecked = mode == KeyboardMode.Myanglish;
        RbMyanmar.IsChecked = mode == KeyboardMode.MyanmarUnicode;
        RbEnglish.IsChecked = mode == KeyboardMode.English;
        _isSyncing = false;
    }

    protected override void OnClosing(CancelEventArgs e)
    {
        if (!AllowClose)
        {
            e.Cancel = true;
            Hide();
            return;
        }
        base.OnClosing(e);
    }

    private void ModeRadio_Checked(object sender, RoutedEventArgs e)
    {
        if (_isSyncing) return;
        if (RbMyanglish.IsChecked == true) _hook.SetMode(KeyboardMode.Myanglish);
        else if (RbMyanmar.IsChecked == true) _hook.SetMode(KeyboardMode.MyanmarUnicode);
        else if (RbEnglish.IsChecked == true) _hook.SetMode(KeyboardMode.English);
    }

    private void BtnToggleKeyboard_Click(object sender, RoutedEventArgs e)
    {
        if (_desktopKeyboard.IsVisible) _desktopKeyboard.Hide();
        else _desktopKeyboard.Show();
    }

    private void BtnPause_Click(object sender, RoutedEventArgs e)
    {
        _hook.IsPaused = !_hook.IsPaused;
        BtnPause.Content = _hook.IsPaused ? "Resume Hook" : "Pause Hook";
    }

    private void ChkAutoReorder_Changed(object sender, RoutedEventArgs e)
    {
        _store.Data.AutoReorderMyanmar = ChkAutoReorder.IsChecked == true;
        _store.Save();
    }

    private void BtnAddShortcut_Click(object sender, RoutedEventArgs e)
    {
        var k = TxtShortcutKey.Text.Trim();
        var v = TxtShortcutVal.Text.Trim();
        if (k.Length == 0 || v.Length == 0) return;

        _store.SaveShortcut(k, v);
        TxtShortcutKey.Text = "";
        TxtShortcutVal.Text = "";
        RenderShortcuts();
    }

    private void RenderShortcuts()
    {
        ShortcutListPanel.Children.Clear();
        if (_store.Data.Shortcuts.Count == 0)
        {
            ShortcutListPanel.Children.Add(new TextBlock
            {
                Text = "No custom shortcuts yet.",
                Foreground = new SolidColorBrush(MediaColor.FromRgb(0x64, 0x74, 0x8B)),
                FontSize = 12
            });
            return;
        }

        foreach (var (k, v) in _store.Data.Shortcuts.OrderBy(x => x.Key))
        {
            var grid = new Grid { Margin = new Thickness(0, 3, 0, 3) };
            grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
            grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });

            var tb = new TextBlock
            {
                Text = $"{k}  →  {v}",
                FontSize = 13,
                Foreground = new SolidColorBrush(MediaColor.FromRgb(0x0B, 0x1F, 0x3A)),
                VerticalAlignment = VerticalAlignment.Center
            };
            var del = new WpfButton
            {
                Content = "Delete",
                Padding = new Thickness(8, 2, 8, 2),
                FontSize = 11.5,
                Background = System.Windows.Media.Brushes.Transparent,
                Foreground = new SolidColorBrush(MediaColor.FromRgb(0xDC, 0x26, 0x26)),
                BorderThickness = new Thickness(0)
            };
            var keyCopy = k;
            del.Click += (_, _) =>
            {
                _store.RemoveShortcut(keyCopy);
                RenderShortcuts();
            };

            Grid.SetColumn(tb, 0);
            Grid.SetColumn(del, 1);
            grid.Children.Add(tb);
            grid.Children.Add(del);
            ShortcutListPanel.Children.Add(grid);
        }
    }

    private void BtnConvertBox_Click(object sender, RoutedEventArgs e)
    {
        TxtTestBox.Text = ZawgyiConverter.Zg2Uni(TxtTestBox.Text);
    }

    private void BtnClearLearned_Click(object sender, RoutedEventArgs e)
    {
        _store.ClearLearned();
        System.Windows.MessageBox.Show("Learned words cleared.", "MyanKey Desktop", MessageBoxButton.OK, MessageBoxImage.Information);
    }
}
