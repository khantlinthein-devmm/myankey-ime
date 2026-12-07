using System.Diagnostics;
using System.Runtime.InteropServices;
using System.Text;
using MyanKey.Core;
using MyanKey.Desktop.Win32;

namespace MyanKey.Desktop.Services;

public sealed class KeyboardHookService : IDisposable
{
    private readonly LearningStore _store;
    private IntPtr _hookId = IntPtr.Zero;
    private NativeMethods.LowLevelKeyboardProc? _proc;

    private readonly StringBuilder _composing = new();
    private readonly StringBuilder _myanmarTail = new();
    private string _lastCommittedWord = "";

    public KeyboardMode Mode { get; private set; } = KeyboardMode.Myanglish;
    public bool IsPaused { get; set; }

    public event Action<KeyboardMode>? ModeChanged;
    public event Action<string, List<PhoneticCandidate>>? CandidatesUpdated;
    public event Action<string>? KeyPressedVisual;
    public event Action? ZawgyiClipboardHotkey;

    public KeyboardHookService(LearningStore store)
    {
        _store = store;
    }

    public void Start()
    {
        if (_hookId != IntPtr.Zero) return;
        _proc = HookCallback;
        using var curProcess = Process.GetCurrentProcess();
        using var curModule = curProcess.MainModule;
        _hookId = NativeMethods.SetWindowsHookEx(
            NativeMethods.WH_KEYBOARD_LL,
            _proc,
            NativeMethods.GetModuleHandle(curModule?.ModuleName),
            0
        );
    }

    public void Stop()
    {
        if (_hookId != IntPtr.Zero)
        {
            NativeMethods.UnhookWindowsHookEx(_hookId);
            _hookId = IntPtr.Zero;
        }
    }

    public void SetMode(KeyboardMode mode)
    {
        CommitComposingIfNeeded(appendSpace: false);
        _myanmarTail.Clear();
        Mode = mode;
        ModeChanged?.Invoke(Mode);
        NotifyCandidates();
    }

    public void CycleMode()
    {
        var next = Mode switch
        {
            KeyboardMode.Myanglish => KeyboardMode.MyanmarUnicode,
            KeyboardMode.MyanmarUnicode => KeyboardMode.English,
            _ => KeyboardMode.Myanglish
        };
        SetMode(next);
    }

    public void CommitCandidateAt(int index, bool appendSpace = true)
    {
        if (_composing.Length == 0) return;
        var raw = _composing.ToString();
        var candidates = _store.GetRankedCandidates(raw, _lastCommittedWord);
        if (index < 0 || index >= candidates.Count) return;

        var chosen = candidates[index];
        var outText = appendSpace ? $"{chosen.Text} " : chosen.Text;
        _composing.Clear();
        NotifyCandidates();

        NativeMethods.SendUnicodeText(outText);
        _lastCommittedWord = chosen.Text.Trim();
        _store.RecordSelection("", chosen.Text, raw);
    }

    public void CancelComposing()
    {
        if (_composing.Length == 0) return;
        _composing.Clear();
        NotifyCandidates();
    }

    public void InjectTextDirectly(string text)
    {
        CommitComposingIfNeeded(appendSpace: false);
        if (Mode == KeyboardMode.MyanmarUnicode && _store.Data.AutoReorderMyanmar && text.Length == 1)
        {
            var edit = BurmeseUnicodeHelper.ComputeSmartInsert(_myanmarTail.ToString(), text);
            if (edit.DeleteBeforeCount > 0)
            {
                NativeMethods.SendBackspaces(edit.DeleteBeforeCount);
                var removeCount = Math.Min(edit.DeleteBeforeCount, _myanmarTail.Length);
                _myanmarTail.Remove(_myanmarTail.Length - removeCount, removeCount);
            }
            NativeMethods.SendUnicodeText(edit.InsertText);
            AppendMyanmarTail(edit.InsertText);
        }
        else
        {
            NativeMethods.SendUnicodeText(text);
        }
    }

    public void InjectVirtualKey(DesktopKeySpec key, bool isShift)
    {
        if (key.Id == "VK_BACK")
        {
            HandleBackspace();
            return;
        }
        if (key.Id == "VK_RETURN")
        {
            CommitComposingIfNeeded(appendSpace: false);
            _myanmarTail.Clear();
            NativeMethods.SendVirtualKey(NativeMethods.VK_RETURN);
            return;
        }
        if (key.Id == "VK_TAB")
        {
            CommitComposingIfNeeded(appendSpace: false);
            _myanmarTail.Clear();
            NativeMethods.SendVirtualKey(NativeMethods.VK_TAB);
            return;
        }

        if (Mode == KeyboardMode.Myanglish && !isShift && key.EnNormal.Length == 1 && char.IsLetter(key.EnNormal[0]))
        {
            _composing.Append(key.EnNormal);
            NotifyCandidates();
            return;
        }

        var output = Mode == KeyboardMode.MyanmarUnicode
            ? (isShift ? key.MyShift : key.MyNormal)
            : (isShift ? key.EnShift : key.EnNormal);

        if (!string.IsNullOrEmpty(output))
        {
            InjectTextDirectly(output);
        }
    }

    private IntPtr HookCallback(int nCode, IntPtr wParam, IntPtr lParam)
    {
        if (nCode >= 0)
        {
            var msg = wParam.ToInt32();
            var isKeyDown = msg == NativeMethods.WM_KEYDOWN || msg == NativeMethods.WM_SYSKEYDOWN;
            var hookStruct = Marshal.PtrToStructure<NativeMethods.KBDLLHOOKSTRUCT>(lParam);

            if ((hookStruct.flags & NativeMethods.LLKHF_INJECTED) != 0 ||
                hookStruct.dwExtraInfo == NativeMethods.MyanKeyExtraInfo)
            {
                return NativeMethods.CallNextHookEx(_hookId, nCode, wParam, lParam);
            }

            if (isKeyDown)
            {
                var vk = (int)hookStruct.vkCode;
                var ctrl = (NativeMethods.GetAsyncKeyState(NativeMethods.VK_CONTROL) & 0x8000) != 0;
                var alt = (NativeMethods.GetAsyncKeyState(NativeMethods.VK_MENU) & 0x8000) != 0;
                var win = (NativeMethods.GetAsyncKeyState(NativeMethods.VK_LWIN) & 0x8000) != 0 ||
                          (NativeMethods.GetAsyncKeyState(NativeMethods.VK_RWIN) & 0x8000) != 0;
                var shift = (NativeMethods.GetAsyncKeyState(NativeMethods.VK_SHIFT) & 0x8000) != 0;

                // Global hotkey: Ctrl + Space cycles Myanglish / Myanmar Unicode / English
                if (ctrl && !alt && !win && vk == NativeMethods.VK_SPACE)
                {
                    System.Windows.Application.Current?.Dispatcher.BeginInvoke(CycleMode);
                    return (IntPtr)1;
                }

                // Global hotkey: Ctrl + Shift + U converts Clipboard Zawgyi -> Unicode
                if (ctrl && shift && !alt && !win && vk == 'U')
                {
                    System.Windows.Application.Current?.Dispatcher.BeginInvoke(() => ZawgyiClipboardHotkey?.Invoke());
                    return (IntPtr)1;
                }

                var mappedId = VkToDesktopKeyId(vk);
                if (mappedId != null)
                {
                    System.Windows.Application.Current?.Dispatcher.BeginInvoke(() => KeyPressedVisual?.Invoke(mappedId));
                }

                if (IsPaused || ctrl || alt || win || Mode == KeyboardMode.English)
                {
                    if (vk is NativeMethods.VK_SPACE or NativeMethods.VK_RETURN)
                    {
                        _myanmarTail.Clear();
                    }
                    return NativeMethods.CallNextHookEx(_hookId, nCode, wParam, lParam);
                }

                if (Mode == KeyboardMode.Myanglish && HandleMyanglishKeyDown(vk, shift))
                {
                    return (IntPtr)1;
                }

                if (Mode == KeyboardMode.MyanmarUnicode && HandleMyanmarUnicodeKeyDown(vk, shift))
                {
                    return (IntPtr)1;
                }
            }
        }
        return NativeMethods.CallNextHookEx(_hookId, nCode, wParam, lParam);
    }

    private bool HandleMyanglishKeyDown(int vk, bool shift)
    {
        // A-Z
        if (vk is >= 'A' and <= 'Z')
        {
            var ch = (char)vk;
            var caps = (NativeMethods.GetKeyState(NativeMethods.VK_CAPITAL) & 1) != 0;
            var upper = shift ^ caps;
            _composing.Append(upper ? ch : char.ToLowerInvariant(ch));
            System.Windows.Application.Current?.Dispatcher.BeginInvoke(NotifyCandidates);
            return true;
        }

        if (_composing.Length == 0)
        {
            return false;
        }

        if (vk == NativeMethods.VK_BACK)
        {
            HandleBackspace();
            return true;
        }

        if (vk == NativeMethods.VK_SPACE)
        {
            System.Windows.Application.Current?.Dispatcher.BeginInvoke(() => CommitCandidateAt(0, appendSpace: true));
            return true;
        }

        if (vk == NativeMethods.VK_RETURN)
        {
            System.Windows.Application.Current?.Dispatcher.BeginInvoke(() =>
            {
                CommitCandidateAt(0, appendSpace: false);
            });
            return true;
        }

        if (vk == NativeMethods.VK_ESCAPE)
        {
            System.Windows.Application.Current?.Dispatcher.BeginInvoke(CancelComposing);
            return true;
        }

        // Number keys 1-7 pick candidate 1..7 directly
        if (!shift && vk is >= '1' and <= '7')
        {
            var idx = vk - '1';
            System.Windows.Application.Current?.Dispatcher.BeginInvoke(() => CommitCandidateAt(idx, appendSpace: true));
            return true;
        }

        // Any other printable punctuation commits #1 without trailing space and lets punctuation pass through
        if (vk is 0xBA or 0xBB or 0xBC or 0xBD or 0xBE or 0xBF or 0xC0 or 0xDB or 0xDC or 0xDD or 0xDE)
        {
            CommitComposingIfNeeded(appendSpace: false);
            return false;
        }

        return false;
    }

    private bool HandleMyanmarUnicodeKeyDown(int vk, bool shift)
    {
        if (vk == NativeMethods.VK_BACK)
        {
            if (_myanmarTail.Length > 0)
            {
                _myanmarTail.Remove(_myanmarTail.Length - 1, 1);
            }
            return false;
        }

        if (vk is NativeMethods.VK_SPACE or NativeMethods.VK_RETURN or NativeMethods.VK_TAB or NativeMethods.VK_ESCAPE)
        {
            _myanmarTail.Clear();
            return false;
        }

        var id = VkToDesktopKeyId(vk);
        if (id != null && DesktopKeyLayout.ById.TryGetValue(id, out var spec) && !spec.IsModifier)
        {
            var caps = (NativeMethods.GetKeyState(NativeMethods.VK_CAPITAL) & 1) != 0;
            var effectiveShift = shift ^ (vk is >= 'A' and <= 'Z' && caps);
            var ch = effectiveShift ? spec.MyShift : spec.MyNormal;
            if (!string.IsNullOrEmpty(ch))
            {
                if (_store.Data.AutoReorderMyanmar && ch.Length == 1)
                {
                    var edit = BurmeseUnicodeHelper.ComputeSmartInsert(_myanmarTail.ToString(), ch);
                    if (edit.DeleteBeforeCount > 0)
                    {
                        NativeMethods.SendBackspaces(edit.DeleteBeforeCount);
                        var rm = Math.Min(edit.DeleteBeforeCount, _myanmarTail.Length);
                        _myanmarTail.Remove(_myanmarTail.Length - rm, rm);
                    }
                    NativeMethods.SendUnicodeText(edit.InsertText);
                    AppendMyanmarTail(edit.InsertText);
                }
                else
                {
                    NativeMethods.SendUnicodeText(ch);
                    AppendMyanmarTail(ch);
                }
                return true;
            }
        }
        return false;
    }

    private void HandleBackspace()
    {
        if (_composing.Length > 0)
        {
            _composing.Remove(_composing.Length - 1, 1);
            System.Windows.Application.Current?.Dispatcher.BeginInvoke(NotifyCandidates);
        }
        else
        {
            if (_myanmarTail.Length > 0)
                _myanmarTail.Remove(_myanmarTail.Length - 1, 1);
            NativeMethods.SendVirtualKey(NativeMethods.VK_BACK);
        }
    }

    private void CommitComposingIfNeeded(bool appendSpace)
    {
        if (_composing.Length > 0)
        {
            CommitCandidateAt(0, appendSpace);
        }
    }

    private void AppendMyanmarTail(string text)
    {
        _myanmarTail.Append(text);
        if (_myanmarTail.Length > 12)
        {
            _myanmarTail.Remove(0, _myanmarTail.Length - 12);
        }
    }

    private void NotifyCandidates()
    {
        var raw = _composing.ToString();
        var list = raw.Length > 0 ? _store.GetRankedCandidates(raw, _lastCommittedWord) : [];
        CandidatesUpdated?.Invoke(raw, list);
    }

    private static string? VkToDesktopKeyId(int vk) => vk switch
    {
        >= 'A' and <= 'Z' => ((char)vk).ToString(),
        >= '0' and <= '9' => $"D{(char)vk}",
        0xC0 => "VK_OEM_3",
        0xBD => "VK_OEM_MINUS",
        0xBB => "VK_OEM_PLUS",
        0xDB => "VK_OEM_4",
        0xDD => "VK_OEM_6",
        0xDC => "VK_OEM_5",
        0xBA => "VK_OEM_1",
        0xDE => "VK_OEM_7",
        0xBC => "VK_OEM_COMMA",
        0xBE => "VK_OEM_PERIOD",
        0xBF => "VK_OEM_2",
        NativeMethods.VK_BACK => "VK_BACK",
        NativeMethods.VK_RETURN => "VK_RETURN",
        NativeMethods.VK_TAB => "VK_TAB",
        NativeMethods.VK_SPACE => "VK_SPACE",
        _ => null
    };

    public void Dispose()
    {
        Stop();
    }
}
