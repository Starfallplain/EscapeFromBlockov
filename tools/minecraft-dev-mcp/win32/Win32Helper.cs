using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Management;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using System.Web.Script.Serialization;

namespace EscapeFromBlockovMcp
{
    internal static class Program
    {
        // ------------------------------------------------------------------ Win32 declarations
        private delegate bool EnumWindowsProc(IntPtr hWnd, IntPtr lParam);

        [StructLayout(LayoutKind.Sequential)]
        private struct RECT
        {
            public int Left;
            public int Top;
            public int Right;
            public int Bottom;
        }

        [StructLayout(LayoutKind.Sequential)]
        private struct POINT
        {
            public int X;
            public int Y;
        }

        [StructLayout(LayoutKind.Sequential)]
        private struct MONITORINFO
        {
            public int cbSize;
            public RECT rcMonitor;
            public RECT rcWork;
            public uint dwFlags;
        }

        [DllImport("user32.dll")]
        private static extern bool EnumWindows(EnumWindowsProc lpEnumFunc, IntPtr lParam);

        [DllImport("user32.dll", CharSet = CharSet.Unicode)]
        private static extern int GetWindowText(IntPtr hWnd, StringBuilder lpString, int nMaxCount);

        [DllImport("user32.dll", CharSet = CharSet.Unicode)]
        private static extern int GetWindowTextLength(IntPtr hWnd);

        [DllImport("user32.dll", CharSet = CharSet.Unicode)]
        private static extern int GetClassName(IntPtr hWnd, StringBuilder lpClassName, int nMaxCount);

        [DllImport("user32.dll")]
        private static extern uint GetWindowThreadProcessId(IntPtr hWnd, out uint lpdwProcessId);

        [DllImport("user32.dll")]
        private static extern bool IsWindowVisible(IntPtr hWnd);

        [DllImport("user32.dll")]
        private static extern bool IsWindowEnabled(IntPtr hWnd);

        [DllImport("user32.dll", EntryPoint = "GetWindowLongPtrW")]
        private static extern IntPtr GetWindowLongPtr(IntPtr hWnd, int nIndex);

        [DllImport("user32.dll")]
        private static extern IntPtr GetParent(IntPtr hWnd);

        [DllImport("user32.dll")]
        private static extern IntPtr GetWindow(IntPtr hWnd, uint uCmd);

        [StructLayout(LayoutKind.Sequential)]
        private struct WINDOWPLACEMENT
        {
            public int length;
            public int flags;
            public int showCmd;
            public POINT ptMinPosition;
            public POINT ptMaxPosition;
            public RECT rcNormalPosition;
        }

        [DllImport("user32.dll")]
        private static extern bool GetWindowPlacement(IntPtr hWnd, ref WINDOWPLACEMENT lpwndpl);

        [DllImport("user32.dll")]
        private static extern bool IsWindow(IntPtr hWnd);

        [DllImport("user32.dll")]
        private static extern bool IsIconic(IntPtr hWnd);

        [DllImport("user32.dll")]
        private static extern bool IsZoomed(IntPtr hWnd);

        [DllImport("user32.dll")]
        private static extern bool GetWindowRect(IntPtr hWnd, out RECT lpRect);

        [DllImport("user32.dll")]
        private static extern bool GetClientRect(IntPtr hWnd, out RECT lpRect);

        [DllImport("user32.dll")]
        private static extern bool ClientToScreen(IntPtr hWnd, ref POINT lpPoint);

        [DllImport("dwmapi.dll")]
        private static extern int DwmGetWindowAttribute(IntPtr hwnd, int dwAttribute, out RECT pvAttribute, int cbAttribute);

        [DllImport("dwmapi.dll", EntryPoint = "DwmGetWindowAttribute")]
        private static extern int DwmGetWindowAttributeInt(IntPtr hwnd, int dwAttribute, out int pvAttribute, int cbAttribute);

        [DllImport("user32.dll")]
        private static extern bool ShowWindow(IntPtr hWnd, int nCmdShow);

        [DllImport("user32.dll")]
        private static extern bool SetForegroundWindow(IntPtr hWnd);

        [DllImport("user32.dll")]
        private static extern bool BringWindowToTop(IntPtr hWnd);

        [DllImport("user32.dll")]
        private static extern IntPtr SetFocus(IntPtr hWnd);

        [DllImport("user32.dll")]
        private static extern IntPtr GetForegroundWindow();

        [DllImport("user32.dll")]
        private static extern bool SetWindowPos(IntPtr hWnd, IntPtr hWndInsertAfter, int X, int Y, int cx, int cy, uint uFlags);

        [DllImport("user32.dll")]
        private static extern bool AttachThreadInput(uint idAttach, uint idAttachTo, bool fAttach);

        [DllImport("kernel32.dll")]
        private static extern uint GetCurrentThreadId();

        [DllImport("user32.dll")]
        private static extern int GetSystemMetrics(int nIndex);

        [DllImport("user32.dll")]
        private static extern IntPtr MonitorFromWindow(IntPtr hwnd, uint dwFlags);

        [DllImport("user32.dll", CharSet = CharSet.Auto)]
        private static extern bool GetMonitorInfo(IntPtr hMonitor, ref MONITORINFO lpmi);

        [DllImport("user32.dll")]
        private static extern uint GetDpiForWindow(IntPtr hwnd);

        [DllImport("user32.dll")]
        private static extern bool PrintWindow(IntPtr hwnd, IntPtr hdcBlt, uint nFlags);

        [DllImport("gdi32.dll")]
        private static extern IntPtr GetDC(IntPtr hWnd);

        [DllImport("gdi32.dll")]
        private static extern int ReleaseDC(IntPtr hWnd, IntPtr hDC);

        [DllImport("gdi32.dll")]
        private static extern int GetDeviceCaps(IntPtr hdc, int nIndex);

        [DllImport("user32.dll")]
        private static extern bool SetProcessDPIAware();

        [DllImport("user32.dll")]
        private static extern IntPtr SetProcessDpiAwarenessContext(IntPtr value);

        [StructLayout(LayoutKind.Sequential)]
        private struct MOUSEINPUT
        {
            public int dx;
            public int dy;
            public uint mouseData;
            public uint dwFlags;
            public uint time;
            public IntPtr dwExtraInfo;
        }

        [StructLayout(LayoutKind.Sequential)]
        private struct KEYBDINPUT
        {
            public ushort wVk;
            public ushort wScan;
            public uint dwFlags;
            public uint time;
            public IntPtr dwExtraInfo;
        }

        [StructLayout(LayoutKind.Explicit)]
        private struct INPUTUNION
        {
            [FieldOffset(0)]
            public MOUSEINPUT mi;
            [FieldOffset(0)]
            public KEYBDINPUT ki;
        }

        [StructLayout(LayoutKind.Sequential)]
        private struct INPUT
        {
            public uint type;
            public INPUTUNION u;
        }

        [DllImport("user32.dll", SetLastError = true)]
        private static extern uint SendInput(uint nInputs, INPUT[] pInputs, int cbSize);

        [DllImport("user32.dll")]
        private static extern uint MapVirtualKey(uint uCode, uint uMapType);

        [DllImport("user32.dll")]
        private static extern bool GetCursorPos(out POINT lpPoint);

        [DllImport("user32.dll")]
        private static extern bool SetCursorPos(int X, int Y);

        [DllImport("user32.dll", CharSet = CharSet.Unicode)]
        private static extern bool PostMessage(IntPtr hWnd, uint Msg, IntPtr wParam, IntPtr lParam);

        [DllImport("user32.dll")]
        private static extern bool ScreenToClient(IntPtr hWnd, ref POINT lpPoint);

        private const int SW_HIDE = 0;
        private const int SW_SHOWNORMAL = 1;
        private const int SW_SHOWNOACTIVATE = 4;
        private const int SW_SHOW = 5;
        private const int SW_RESTORE = 9;

        private const uint WM_KEYDOWN = 0x0100;
        private const uint WM_KEYUP = 0x0101;
        private const uint WM_MOUSEMOVE = 0x0200;
        private const uint WM_LBUTTONDOWN = 0x0201;
        private const uint WM_LBUTTONUP = 0x0202;
        private const uint WM_RBUTTONDOWN = 0x0204;
        private const uint WM_RBUTTONUP = 0x0205;
        private const uint WM_MBUTTONDOWN = 0x0207;
        private const uint WM_MBUTTONUP = 0x0208;
        private const int MK_LBUTTON = 0x0001;
        private const int MK_RBUTTON = 0x0002;
        private const int MK_MBUTTON = 0x0010;

        private const uint SWP_NOSIZE = 0x0001;
        private const uint SWP_NOMOVE = 0x0002;
        private const uint SWP_NOZORDER = 0x0004;
        private const uint SWP_NOACTIVATE = 0x0010;
        private const uint SWP_SHOWWINDOW = 0x0040;

        private static readonly IntPtr HWND_TOPMOST = new IntPtr(-1);
        private static readonly IntPtr HWND_NOTOPMOST = new IntPtr(-2);

        private const uint MONITOR_DEFAULTTONEAREST = 2;
        private const uint MONITOR_DEFAULTTOPRIMARY = 1;
        private const int DWMWA_EXTENDED_FRAME_BOUNDS = 9;

        private const int SM_CXSCREEN = 0;
        private const int SM_CYSCREEN = 1;
        private const int SM_XVIRTUALSCREEN = 76;
        private const int SM_YVIRTUALSCREEN = 77;
        private const int SM_CXVIRTUALSCREEN = 78;
        private const int SM_CYVIRTUALSCREEN = 79;
        private const int LOGPIXELSX = 88;

        private const uint INPUT_MOUSE = 0;
        private const uint INPUT_KEYBOARD = 1;
        private const uint KEYEVENTF_KEYUP = 0x0002;
        private const uint KEYEVENTF_EXTENDEDKEY = 0x0001;
        private const uint MOUSEEVENTF_MOVE = 0x0001;
        private const uint MOUSEEVENTF_LEFTDOWN = 0x0002;
        private const uint MOUSEEVENTF_LEFTUP = 0x0004;
        private const uint MOUSEEVENTF_RIGHTDOWN = 0x0008;
        private const uint MOUSEEVENTF_RIGHTUP = 0x0010;
        private const uint MOUSEEVENTF_MIDDLEDOWN = 0x0020;
        private const uint MOUSEEVENTF_MIDDLEUP = 0x0040;
        private const uint MOUSEEVENTF_ABSOLUTE = 0x8000;
        private const uint MOUSEEVENTF_VIRTUALDESK = 0x4000;

        // ------------------------------------------------------------------ model types
        private class ProcInfo
        {
            public int Pid;
            public int Ppid;
            public string Name = "";
            public string Cmd = "";
            public string Creation = "";
        }

        private class WinInfo
        {
            public IntPtr Hwnd;
            public uint Pid;
            public string Title = "";
            public string ClassName = "";
            public bool Visible;
            public bool Minimized;
            public bool Maximized;
        }

        private class TargetResult
        {
            public WinInfo Window;
            public bool ProcessExists;
            public string ErrorCode = "";
            public string Message = "";
            public List<Dictionary<string, object>> Candidates = new List<Dictionary<string, object>>();
        }

        // ------------------------------------------------------------------ entry point
        private static void Main(string[] args)
        {
            EnableDpiAwareness();
            JavaScriptSerializer serializer = new JavaScriptSerializer();
            serializer.MaxJsonLength = int.MaxValue;
            Dictionary<string, object> response;
            try
            {
                string input = ReadAllStdin();
                Dictionary<string, object> request = string.IsNullOrWhiteSpace(input)
                    ? new Dictionary<string, object>()
                    : serializer.Deserialize<Dictionary<string, object>>(input);
                if (request == null) request = new Dictionary<string, object>();
                string cmd = GetString(request, "cmd", "");
                switch (cmd)
                {
                    case "state": response = HandleState(request); break;
                    case "show_only": response = HandleShowOnly(request); break;
                    case "foreground": response = HandleForeground(request); break;
                    case "restore_foreground": response = HandleRestoreForeground(request); break;
                    case "restore_background": response = HandleRestoreBackground(request); break;
                    case "hide_window": response = HandleHideWindow(request); break;
                    case "window_debug": response = HandleWindowDebug(request); break;
                    case "focus": response = HandleFocus(request); break;
                    case "send_key": response = HandleSendKey(request); break;
                    case "send_mouse": response = HandleSendMouse(request); break;
                    case "screenshot": response = HandleScreenshot(request); break;
                    case "grid": response = HandleGrid(request); break;
                    case "crop": response = HandleCrop(request); break;
                    case "proc_tree": response = HandleProcTree(request); break;
                    case "proc_get": response = HandleProcGet(request); break;
                    case "kill_tree": response = HandleKillTree(request); break;
                    default:
                        response = Error("UNKNOWN_COMMAND", "Unknown helper command: " + cmd);
                        break;
                }
            }
            catch (Exception ex)
            {
                response = Error("HELPER_ERROR", ex.GetType().Name + ": " + ex.Message);
            }
            WriteAllStdout(serializer.Serialize(response));
        }

        private static void EnableDpiAwareness()
        {
            try
            {
                // DPI_AWARENESS_CONTEXT_PER_MONITOR_AWARE_V2
                if (SetProcessDpiAwarenessContext(new IntPtr(-4)) != IntPtr.Zero) return;
            }
            catch
            {
            }
            try
            {
                SetProcessDPIAware();
            }
            catch
            {
            }
        }

        private static string ReadAllStdin()
        {
            using (StreamReader reader = new StreamReader(Console.OpenStandardInput(), new UTF8Encoding(false)))
            {
                return reader.ReadToEnd();
            }
        }

        private static void WriteAllStdout(string text)
        {
            byte[] bytes = new UTF8Encoding(false).GetBytes(text + "\n");
            using (Stream stdout = Console.OpenStandardOutput())
            {
                stdout.Write(bytes, 0, bytes.Length);
                stdout.Flush();
            }
        }

        // ------------------------------------------------------------------ JSON helpers
        private static string GetString(Dictionary<string, object> dict, string key, string defaultValue)
        {
            object value;
            if (dict != null && dict.TryGetValue(key, out value) && value != null)
            {
                return Convert.ToString(value);
            }
            return defaultValue;
        }

        private static int GetInt(Dictionary<string, object> dict, string key, int defaultValue)
        {
            object value;
            if (dict != null && dict.TryGetValue(key, out value) && value != null)
            {
                try { return Convert.ToInt32(value); } catch { return defaultValue; }
            }
            return defaultValue;
        }

        private static double GetDouble(Dictionary<string, object> dict, string key, double defaultValue)
        {
            object value;
            if (dict != null && dict.TryGetValue(key, out value) && value != null)
            {
                try { return Convert.ToDouble(value); } catch { return defaultValue; }
            }
            return defaultValue;
        }

        private static bool GetBool(Dictionary<string, object> dict, string key, bool defaultValue)
        {
            object value;
            if (dict != null && dict.TryGetValue(key, out value) && value != null)
            {
                if (value is bool) return (bool)value;
                try { return Convert.ToBoolean(value); } catch { return defaultValue; }
            }
            return defaultValue;
        }

        private static Dictionary<string, object> GetDict(Dictionary<string, object> dict, string key)
        {
            object value;
            if (dict != null && dict.TryGetValue(key, out value) && value != null)
            {
                Dictionary<string, object> d = value as Dictionary<string, object>;
                if (d != null) return d;
            }
            return null;
        }

        private static List<string> GetStringList(Dictionary<string, object> dict, string key)
        {
            List<string> result = new List<string>();
            object value;
            if (dict != null && dict.TryGetValue(key, out value) && value != null)
            {
                string single = value as string;
                if (single != null)
                {
                    if (single.Length > 0) result.Add(single);
                }
                else
                {
                    // JavaScriptSerializer deserializes JSON arrays as ArrayList (not object[]).
                    System.Collections.IEnumerable enumerable = value as System.Collections.IEnumerable;
                    if (enumerable != null)
                    {
                        foreach (object o in enumerable) if (o != null) result.Add(Convert.ToString(o));
                    }
                    else
                    {
                        string s = Convert.ToString(value);
                        if (!string.IsNullOrEmpty(s)) result.Add(s);
                    }
                }
            }
            return result;
        }

        private static Dictionary<string, object> Error(string code, string message)
        {
            Dictionary<string, object> d = new Dictionary<string, object>();
            d["ok"] = false;
            d["error_code"] = code;
            d["message"] = message;
            return d;
        }

        // ------------------------------------------------------------------ process helpers
        private static List<ProcInfo> QueryProcesses()
        {
            List<ProcInfo> list = new List<ProcInfo>();
            try
            {
                using (ManagementObjectSearcher searcher = new ManagementObjectSearcher(
                    "SELECT ProcessId,ParentProcessId,Name,CommandLine,CreationDate FROM Win32_Process"))
                {
                    foreach (ManagementObject mo in searcher.Get())
                    {
                        try
                        {
                            ProcInfo p = new ProcInfo();
                            p.Pid = Convert.ToInt32(mo["ProcessId"]);
                            object ppid = mo["ParentProcessId"];
                            p.Ppid = ppid == null ? 0 : Convert.ToInt32(ppid);
                            object name = mo["Name"];
                            p.Name = name == null ? "" : Convert.ToString(name);
                            object cmd = mo["CommandLine"];
                            p.Cmd = cmd == null ? "" : Convert.ToString(cmd);
                            object creation = mo["CreationDate"];
                            p.Creation = creation == null ? "" : Convert.ToString(creation);
                            list.Add(p);
                        }
                        catch
                        {
                        }
                        finally
                        {
                            mo.Dispose();
                        }
                    }
                }
            }
            catch
            {
            }
            return list;
        }

        private static ProcInfo FindProc(List<ProcInfo> procs, int pid)
        {
            foreach (ProcInfo p in procs)
            {
                if (p.Pid == pid) return p;
            }
            return null;
        }

        private static bool ProcessExists(int pid)
        {
            if (pid <= 0) return false;
            try
            {
                using (Process p = Process.GetProcessById(pid))
                {
                    return !p.HasExited;
                }
            }
            catch
            {
                return false;
            }
        }

        private static string ProcessName(int pid)
        {
            try
            {
                using (Process p = Process.GetProcessById(pid))
                {
                    return p.ProcessName + ".exe";
                }
            }
            catch
            {
                return "";
            }
        }

        private static Dictionary<string, object> ProcToDict(ProcInfo p)
        {
            Dictionary<string, object> d = new Dictionary<string, object>();
            d["pid"] = p.Pid;
            d["ppid"] = p.Ppid;
            d["name"] = p.Name;
            d["command_line"] = p.Cmd;
            d["creation_date"] = p.Creation;
            return d;
        }

        private static Dictionary<string, object> HandleProcTree(Dictionary<string, object> req)
        {
            int rootPid = GetInt(req, "pid", 0);
            List<ProcInfo> procs = QueryProcesses();
            Dictionary<int, List<ProcInfo>> children = new Dictionary<int, List<ProcInfo>>();
            foreach (ProcInfo p in procs)
            {
                List<ProcInfo> list;
                if (!children.TryGetValue(p.Ppid, out list))
                {
                    list = new List<ProcInfo>();
                    children[p.Ppid] = list;
                }
                list.Add(p);
            }
            List<object> result = new List<object>();
            Queue<int> queue = new Queue<int>();
            HashSet<int> seen = new HashSet<int>();
            ProcInfo root = FindProc(procs, rootPid);
            if (root != null)
            {
                queue.Enqueue(rootPid);
                seen.Add(rootPid);
                result.Add(ProcToDict(root));
                while (queue.Count > 0)
                {
                    int current = queue.Dequeue();
                    List<ProcInfo> kids;
                    if (!children.TryGetValue(current, out kids)) continue;
                    foreach (ProcInfo kid in kids)
                    {
                        if (seen.Contains(kid.Pid)) continue;
                        seen.Add(kid.Pid);
                        queue.Enqueue(kid.Pid);
                        result.Add(ProcToDict(kid));
                    }
                }
            }
            Dictionary<string, object> res = new Dictionary<string, object>();
            res["ok"] = true;
            res["found"] = root != null;
            res["root_pid"] = rootPid;
            res["processes"] = result;
            res["all_processes_count"] = procs.Count;
            return res;
        }

        private static Dictionary<string, object> HandleProcGet(Dictionary<string, object> req)
        {
            int pid = GetInt(req, "pid", 0);
            List<ProcInfo> procs = QueryProcesses();
            ProcInfo p = FindProc(procs, pid);
            Dictionary<string, object> res = new Dictionary<string, object>();
            res["ok"] = true;
            res["found"] = p != null;
            if (p != null) res["process"] = ProcToDict(p);
            return res;
        }

        private static Dictionary<string, object> HandleKillTree(Dictionary<string, object> req)
        {
            int pid = GetInt(req, "pid", 0);
            string expectedCreation = GetString(req, "expected_creation_date", "");
            string expectedName = GetString(req, "expected_name", "");
            if (pid <= 0) return Error("BAD_REQUEST", "pid is required");
            List<ProcInfo> procs = QueryProcesses();
            ProcInfo root = FindProc(procs, pid);
            Dictionary<string, object> res = new Dictionary<string, object>();
            if (root == null)
            {
                res["ok"] = true;
                res["already_gone"] = true;
                res["killed"] = new List<object>();
                return res;
            }
            if (!string.IsNullOrEmpty(expectedCreation) && root.Creation != expectedCreation)
            {
                Dictionary<string, object> e = Error("PID_MISMATCH", "Process creation date does not match the recorded owned process; refusing to terminate.");
                e["actual"] = ProcToDict(root);
                e["expected_creation_date"] = expectedCreation;
                return e;
            }
            if (!string.IsNullOrEmpty(expectedName) && !string.Equals(root.Name, expectedName, StringComparison.OrdinalIgnoreCase))
            {
                Dictionary<string, object> e = Error("PID_MISMATCH", "Process name does not match the recorded owned process; refusing to terminate.");
                e["actual"] = ProcToDict(root);
                e["expected_name"] = expectedName;
                return e;
            }

            Dictionary<int, List<ProcInfo>> children = new Dictionary<int, List<ProcInfo>>();
            foreach (ProcInfo p in procs)
            {
                List<ProcInfo> list;
                if (!children.TryGetValue(p.Ppid, out list))
                {
                    list = new List<ProcInfo>();
                    children[p.Ppid] = list;
                }
                list.Add(p);
            }
            List<ProcInfo> ordered = new List<ProcInfo>();
            Queue<int> queue = new Queue<int>();
            HashSet<int> seen = new HashSet<int>();
            queue.Enqueue(root.Pid);
            seen.Add(root.Pid);
            while (queue.Count > 0)
            {
                int current = queue.Dequeue();
                ProcInfo cp = FindProc(procs, current);
                if (cp != null) ordered.Add(cp);
                List<ProcInfo> kids;
                if (!children.TryGetValue(current, out kids)) continue;
                foreach (ProcInfo kid in kids)
                {
                    if (seen.Contains(kid.Pid)) continue;
                    seen.Add(kid.Pid);
                    queue.Enqueue(kid.Pid);
                }
            }
            ordered.Reverse(); // children first, then root

            List<object> killed = new List<object>();
            foreach (ProcInfo p in ordered)
            {
                try
                {
                    using (Process proc = Process.GetProcessById(p.Pid))
                    {
                        if (!proc.HasExited)
                        {
                            proc.Kill();
                            Dictionary<string, object> k = new Dictionary<string, object>();
                            k["pid"] = p.Pid;
                            k["name"] = p.Name;
                            k["creation_date"] = p.Creation;
                            killed.Add(k);
                        }
                    }
                }
                catch
                {
                }
            }
            Thread.Sleep(300);
            List<object> remaining = new List<object>();
            foreach (ProcInfo p in ordered)
            {
                if (ProcessExists(p.Pid))
                {
                    ProcInfo now = FindProc(QueryProcesses(), p.Pid);
                    if (now != null && now.Creation == p.Creation)
                    {
                        remaining.Add(ProcToDict(now));
                    }
                }
            }
            res["ok"] = true;
            res["already_gone"] = false;
            res["root_pid"] = root.Pid;
            res["root_name"] = root.Name;
            res["killed"] = killed;
            res["remaining"] = remaining;
            return res;
        }

        // ------------------------------------------------------------------ window helpers
        private static string GetWindowTitle(IntPtr hwnd)
        {
            int len = GetWindowTextLength(hwnd);
            if (len <= 0) return "";
            StringBuilder sb = new StringBuilder(len + 2);
            GetWindowText(hwnd, sb, sb.Capacity);
            return sb.ToString();
        }

        private static string GetWindowClass(IntPtr hwnd)
        {
            StringBuilder sb = new StringBuilder(256);
            GetClassName(hwnd, sb, sb.Capacity);
            return sb.ToString();
        }

        private static List<WinInfo> EnumerateWindows()
        {
            List<WinInfo> windows = new List<WinInfo>();
            EnumWindows(delegate(IntPtr hWnd, IntPtr lParam)
            {
                if (!IsWindow(hWnd)) return true;
                string title = GetWindowTitle(hWnd);
                if (string.IsNullOrEmpty(title)) return true;
                uint pid;
                GetWindowThreadProcessId(hWnd, out pid);
                WinInfo info = new WinInfo();
                info.Hwnd = hWnd;
                info.Pid = pid;
                info.Title = title;
                info.ClassName = GetWindowClass(hWnd);
                info.Visible = IsWindowVisible(hWnd);
                info.Minimized = IsIconic(hWnd);
                info.Maximized = IsZoomed(hWnd);
                windows.Add(info);
                return true;
            }, IntPtr.Zero);
            return windows;
        }

        private static RECT GetRawWindowRect(IntPtr hwnd)
        {
            RECT r;
            if (!GetWindowRect(hwnd, out r)) { r.Left = 0; r.Top = 0; r.Right = 0; r.Bottom = 0; }
            return r;
        }

        private static RECT GetVisibleWindowRect(IntPtr hwnd, RECT raw)
        {
            RECT r;
            try
            {
                int hr = DwmGetWindowAttribute(hwnd, DWMWA_EXTENDED_FRAME_BOUNDS, out r, Marshal.SizeOf(typeof(RECT)));
                if (hr == 0 && r.Right > r.Left && r.Bottom > r.Top)
                {
                    return r;
                }
            }
            catch
            {
            }
            return raw;
        }

        private static RECT GetClientScreenRect(IntPtr hwnd)
        {
            RECT client;
            GetClientRect(hwnd, out client);
            POINT origin = new POINT();
            origin.X = 0;
            origin.Y = 0;
            ClientToScreen(hwnd, ref origin);
            RECT r;
            r.Left = origin.X;
            r.Top = origin.Y;
            r.Right = origin.X + (client.Right - client.Left);
            r.Bottom = origin.Y + (client.Bottom - client.Top);
            return r;
        }

        private static Dictionary<string, object> RectToDict(RECT r)
        {
            Dictionary<string, object> d = new Dictionary<string, object>();
            d["x"] = r.Left;
            d["y"] = r.Top;
            d["width"] = r.Right - r.Left;
            d["height"] = r.Bottom - r.Top;
            d["left"] = r.Left;
            d["top"] = r.Top;
            d["right"] = r.Right;
            d["bottom"] = r.Bottom;
            return d;
        }

        private static MONITORINFO GetMonitorInfoForWindow(IntPtr hwnd)
        {
            IntPtr mon = MonitorFromWindow(hwnd, MONITOR_DEFAULTTONEAREST);
            MONITORINFO mi = new MONITORINFO();
            mi.cbSize = Marshal.SizeOf(typeof(MONITORINFO));
            if (mon != IntPtr.Zero && GetMonitorInfo(mon, ref mi))
            {
                return mi;
            }
            mon = MonitorFromWindow(IntPtr.Zero, MONITOR_DEFAULTTOPRIMARY);
            mi = new MONITORINFO();
            mi.cbSize = Marshal.SizeOf(typeof(MONITORINFO));
            if (mon != IntPtr.Zero && GetMonitorInfo(mon, ref mi))
            {
                return mi;
            }
            mi.rcMonitor.Left = 0;
            mi.rcMonitor.Top = 0;
            mi.rcMonitor.Right = GetSystemMetrics(SM_CXSCREEN);
            mi.rcMonitor.Bottom = GetSystemMetrics(SM_CYSCREEN);
            mi.rcWork = mi.rcMonitor;
            return mi;
        }

        private static double GetDpiScale(IntPtr hwnd)
        {
            int dpi = 0;
            try
            {
                if (hwnd != IntPtr.Zero) dpi = (int)GetDpiForWindow(hwnd);
            }
            catch
            {
                dpi = 0;
            }
            if (dpi <= 0)
            {
                try
                {
                    IntPtr hdc = GetDC(IntPtr.Zero);
                    if (hdc != IntPtr.Zero)
                    {
                        dpi = GetDeviceCaps(hdc, LOGPIXELSX);
                        ReleaseDC(IntPtr.Zero, hdc);
                    }
                }
                catch
                {
                    dpi = 0;
                }
            }
            if (dpi <= 0) dpi = 96;
            return Math.Round(dpi / 96.0, 4);
        }

        private static Dictionary<string, object> BuildScreenInfo(IntPtr hwnd)
        {
            int primaryW = GetSystemMetrics(SM_CXSCREEN);
            int primaryH = GetSystemMetrics(SM_CYSCREEN);
            int vx = GetSystemMetrics(SM_XVIRTUALSCREEN);
            int vy = GetSystemMetrics(SM_YVIRTUALSCREEN);
            int vw = GetSystemMetrics(SM_CXVIRTUALSCREEN);
            int vh = GetSystemMetrics(SM_CYVIRTUALSCREEN);
            Dictionary<string, object> screen = new Dictionary<string, object>();
            screen["width"] = primaryW;
            screen["height"] = primaryH;
            Dictionary<string, object> virtualRect = new Dictionary<string, object>();
            virtualRect["x"] = vx;
            virtualRect["y"] = vy;
            virtualRect["width"] = vw;
            virtualRect["height"] = vh;
            screen["virtual_rect"] = virtualRect;
            screen["dpi_scale"] = GetDpiScale(hwnd);
            MONITORINFO mi = GetMonitorInfoForWindow(hwnd);
            screen["monitor_rect"] = RectToDict(mi.rcMonitor);
            screen["work_area"] = RectToDict(mi.rcWork);
            return screen;
        }

        private static RECT IntersectRect(RECT a, RECT b)
        {
            RECT r;
            r.Left = Math.Max(a.Left, b.Left);
            r.Top = Math.Max(a.Top, b.Top);
            r.Right = Math.Min(a.Right, b.Right);
            r.Bottom = Math.Min(a.Bottom, b.Bottom);
            if (r.Right < r.Left) r.Right = r.Left;
            if (r.Bottom < r.Top) r.Bottom = r.Top;
            return r;
        }

        private static Dictionary<string, object> BuildWindowInfo(WinInfo w)
        {
            RECT raw = GetRawWindowRect(w.Hwnd);
            RECT vis = GetVisibleWindowRect(w.Hwnd, raw);
            RECT client = GetClientScreenRect(w.Hwnd);
            int vx = GetSystemMetrics(SM_XVIRTUALSCREEN);
            int vy = GetSystemMetrics(SM_YVIRTUALSCREEN);
            int vw = GetSystemMetrics(SM_CXVIRTUALSCREEN);
            int vh = GetSystemMetrics(SM_CYVIRTUALSCREEN);
            RECT virtualScreen;
            virtualScreen.Left = vx;
            virtualScreen.Top = vy;
            virtualScreen.Right = vx + vw;
            virtualScreen.Bottom = vy + vh;
            RECT inter = IntersectRect(vis, virtualScreen);
            int onScreenW = inter.Right - inter.Left;
            int onScreenH = inter.Bottom - inter.Top;
            bool minimized = IsIconic(w.Hwnd);
            bool maximized = IsZoomed(w.Hwnd);
            bool offscreen = onScreenW <= 0 || onScreenH <= 0;
            bool partiallyOffscreen = offscreen || onScreenW < (vis.Right - vis.Left) || onScreenH < (vis.Bottom - vis.Top);

            Dictionary<string, object> d = new Dictionary<string, object>();
            d["hwnd"] = w.Hwnd.ToInt64();
            d["hwnd_hex"] = "0x" + w.Hwnd.ToInt64().ToString("X");
            d["pid"] = w.Pid;
            d["title"] = w.Title;
            d["class_name"] = w.ClassName;
            d["process_name"] = ProcessName((int)w.Pid);
            d["window_rect"] = RectToDict(vis);
            d["raw_window_rect"] = RectToDict(raw);
            d["client_rect"] = RectToDict(client);
            d["visible"] = IsWindowVisible(w.Hwnd);
            d["minimized"] = minimized;
            d["maximized"] = maximized;
            d["offscreen"] = offscreen;
            d["partially_offscreen"] = partiallyOffscreen;
            d["on_screen_width"] = onScreenW;
            d["on_screen_height"] = onScreenH;
            d["foreground"] = GetForegroundWindow() == w.Hwnd;
            d["dpi_scale"] = GetDpiScale(w.Hwnd);
            return d;
        }

        private static bool TitleMatches(string title, string titleContains)
        {
            if (string.IsNullOrEmpty(titleContains)) return true;
            if (string.IsNullOrEmpty(title)) return false;
            return title.IndexOf(titleContains, StringComparison.OrdinalIgnoreCase) >= 0;
        }

        private static TargetResult FindTarget(Dictionary<string, object> req)
        {
            int pid = GetInt(req, "pid", 0);
            string workspace = GetString(req, "workspace", "");
            string titleContains = GetString(req, "title_contains", "Minecraft");
            TargetResult result = new TargetResult();
            List<WinInfo> windows = EnumerateWindows();

            if (pid > 0)
            {
                result.ProcessExists = ProcessExists(pid);
                List<WinInfo> matches = new List<WinInfo>();
                foreach (WinInfo w in windows)
                {
                    if ((int)w.Pid == pid && TitleMatches(w.Title, titleContains)) matches.Add(w);
                }
                if (matches.Count == 0)
                {
                    // If a managed PID is given, also list windows of that PID to aid diagnosis.
                    List<WinInfo> own = new List<WinInfo>();
                    foreach (WinInfo w in windows) if ((int)w.Pid == pid) own.Add(w);
                    if (own.Count > 0 && string.IsNullOrEmpty(titleContains))
                    {
                        matches = own;
                    }
                    else
                    {
                        result.ErrorCode = result.ProcessExists ? "WINDOW_NOT_FOUND" : "PROCESS_NOT_RUNNING";
                        result.Message = result.ProcessExists
                            ? "Process " + pid + " exists but no matching Minecraft window was found (window may still be starting or minimized)."
                            : "Minecraft process " + pid + " is not running.";
                        foreach (WinInfo w in own)
                        {
                            Dictionary<string, object> c = new Dictionary<string, object>();
                            c["hwnd"] = w.Hwnd.ToInt64();
                            c["pid"] = w.Pid;
                            c["title"] = w.Title;
                            result.Candidates.Add(c);
                        }
                        return result;
                    }
                }
                result.Window = ChooseBest(matches);
                return result;
            }

            List<WinInfo> candidates = new List<WinInfo>();
            foreach (WinInfo w in windows)
            {
                if (TitleMatches(w.Title, titleContains)) candidates.Add(w);
            }

            if (!string.IsNullOrEmpty(workspace) && candidates.Count > 0)
            {
                string normalizedWorkspace = NormalizePathForMatch(workspace);
                List<ProcInfo> procs = QueryProcesses();
                Dictionary<int, ProcInfo> byPid = new Dictionary<int, ProcInfo>();
                foreach (ProcInfo p in procs) byPid[p.Pid] = p;
                List<WinInfo> matched = new List<WinInfo>();
                foreach (WinInfo w in candidates)
                {
                    ProcInfo p;
                    if (byPid.TryGetValue((int)w.Pid, out p))
                    {
                        string cmd = NormalizePathForMatch(p.Cmd);
                        if (cmd.IndexOf(normalizedWorkspace, StringComparison.OrdinalIgnoreCase) >= 0)
                        {
                            matched.Add(w);
                        }
                    }
                }
                candidates = matched;
            }

            if (candidates.Count == 0)
            {
                result.ProcessExists = false;
                result.ErrorCode = "WINDOW_NOT_FOUND";
                result.Message = "No top-level window with title containing '" + titleContains + "' was found"
                    + (string.IsNullOrEmpty(workspace) ? "." : " for workspace " + workspace + ".");
                return result;
            }
            if (candidates.Count > 1 && string.IsNullOrEmpty(workspace))
            {
                result.ErrorCode = "AMBIGUOUS_WINDOW";
                result.Message = "Multiple Minecraft windows were found and no managed PID/workspace was provided. Refusing to guess.";
                foreach (WinInfo w in candidates)
                {
                    Dictionary<string, object> c = new Dictionary<string, object>();
                    c["hwnd"] = w.Hwnd.ToInt64();
                    c["pid"] = w.Pid;
                    c["title"] = w.Title;
                    result.Candidates.Add(c);
                }
                return result;
            }
            result.Window = ChooseBest(candidates);
            result.ProcessExists = true;
            return result;
        }

        private static string NormalizePathForMatch(string s)
        {
            if (s == null) return "";
            return s.Replace('/', '\\').Replace("\\\\", "\\");
        }

        private static WinInfo ChooseBest(List<WinInfo> windows)
        {
            WinInfo best = windows[0];
            foreach (WinInfo w in windows)
            {
                if (w.Title.IndexOf("Minecraft", StringComparison.OrdinalIgnoreCase) >= 0) return w;
            }
            RECT br = GetVisibleWindowRect(best.Hwnd, GetRawWindowRect(best.Hwnd));
            long bestArea = (long)(br.Right - br.Left) * (br.Bottom - br.Top);
            foreach (WinInfo w in windows)
            {
                RECT r = GetVisibleWindowRect(w.Hwnd, GetRawWindowRect(w.Hwnd));
                long area = (long)(r.Right - r.Left) * (r.Bottom - r.Top);
                if (area > bestArea)
                {
                    best = w;
                    bestArea = area;
                }
            }
            return best;
        }

        private static bool RectFullyInside(RECT inner, RECT outer)
        {
            return inner.Left >= outer.Left && inner.Top >= outer.Top && inner.Right <= outer.Right && inner.Bottom <= outer.Bottom;
        }

        private static bool RectIntersects(RECT a, RECT b)
        {
            RECT i = IntersectRect(a, b);
            return (i.Right - i.Left) > 0 && (i.Bottom - i.Top) > 0;
        }

        private static void ActivateWindow(IntPtr hwnd)
        {
            IntPtr fg = GetForegroundWindow();
            uint dummy;
            uint fgThread = fg != IntPtr.Zero ? GetWindowThreadProcessId(fg, out dummy) : 0;
            uint curThread = GetCurrentThreadId();
            uint tgtThread = GetWindowThreadProcessId(hwnd, out dummy);
            bool attachFg = fgThread != 0 && fgThread != curThread && AttachThreadInput(curThread, fgThread, true);
            bool attachTgt = tgtThread != 0 && tgtThread != curThread && AttachThreadInput(curThread, tgtThread, true);
            try
            {
                BringWindowToTop(hwnd);
                SetForegroundWindow(hwnd);
                SetFocus(hwnd);
            }
            finally
            {
                if (attachTgt) AttachThreadInput(curThread, tgtThread, false);
                if (attachFg) AttachThreadInput(curThread, fgThread, false);
            }
            Thread.Sleep(120);
            if (GetForegroundWindow() != hwnd)
            {
                SetWindowPos(hwnd, HWND_TOPMOST, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_SHOWWINDOW);
                SetWindowPos(hwnd, HWND_NOTOPMOST, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE);
                if (!IsWindowVisible(hwnd)) ShowWindow(hwnd, SW_RESTORE);
                SetForegroundWindow(hwnd);
                SetFocus(hwnd);
                Thread.Sleep(150);
            }
        }

        private static bool EnsureVisibleAndForeground(IntPtr hwnd, List<string> actions, out bool moved, out bool restored)
        {
            moved = false;
            restored = false;
            if (IsIconic(hwnd))
            {
                ShowWindow(hwnd, SW_RESTORE);
                restored = true;
                actions.Add("restored_minimized");
                Thread.Sleep(150);
            }
            if (!IsWindowVisible(hwnd))
            {
                // Do not use SW_SHOW here: when the helper is launched with a hidden
                // STARTUPINFO, ShowWindow(SW_SHOW) can clear WS_VISIBLE on this GLFW window.
                // SW_RESTORE / SetWindowPos(SWP_SHOWWINDOW) reliably show it.
                ShowWindow(hwnd, SW_RESTORE);
                Thread.Sleep(80);
                if (!IsWindowVisible(hwnd))
                {
                    SetWindowPos(hwnd, IntPtr.Zero, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_NOZORDER | SWP_NOACTIVATE | SWP_SHOWWINDOW);
                    Thread.Sleep(80);
                }
                actions.Add("shown_hidden");
            }

            RECT raw = GetRawWindowRect(hwnd);
            RECT vis = GetVisibleWindowRect(hwnd, raw);
            MONITORINFO mi = GetMonitorInfoForWindow(hwnd);
            RECT work = mi.rcWork;
            if (!RectIntersects(vis, work))
            {
                IntPtr primaryMon = MonitorFromWindow(IntPtr.Zero, MONITOR_DEFAULTTOPRIMARY);
                MONITORINFO primary = new MONITORINFO();
                primary.cbSize = Marshal.SizeOf(typeof(MONITORINFO));
                if (primaryMon != IntPtr.Zero && GetMonitorInfo(primaryMon, ref primary))
                {
                    work = primary.rcWork;
                }
            }
            int visW = vis.Right - vis.Left;
            int visH = vis.Bottom - vis.Top;
            int workW = work.Right - work.Left;
            int workH = work.Bottom - work.Top;
            int newW = Math.Min(visW, workW);
            int newH = Math.Min(visH, workH);
            int newX = vis.Left;
            int newY = vis.Top;
            if (newX < work.Left) newX = work.Left;
            if (newY < work.Top) newY = work.Top;
            if (newX + newW > work.Right) newX = work.Right - newW;
            if (newY + newH > work.Bottom) newY = work.Bottom - newH;
            if (newX != vis.Left || newY != vis.Top || newW != visW || newH != visH || !RectFullyInside(vis, work))
            {
                int extraW = (raw.Right - raw.Left) - visW;
                int extraH = (raw.Bottom - raw.Top) - visH;
                int rawX = newX - (vis.Left - raw.Left);
                int rawY = newY - (vis.Top - raw.Top);
                int rawW = newW + extraW;
                int rawH = newH + extraH;
                SetWindowPos(hwnd, IntPtr.Zero, rawX, rawY, rawW, rawH, SWP_NOZORDER | SWP_NOACTIVATE);
                moved = true;
                actions.Add("moved_into_work_area");
                Thread.Sleep(100);
            }

            if (!IsWindowVisible(hwnd) || IsIconic(hwnd))
            {
                ShowWindow(hwnd, SW_RESTORE);
                Thread.Sleep(80);
            }
            if (!IsWindowVisible(hwnd))
            {
                SetWindowPos(hwnd, IntPtr.Zero, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_NOZORDER | SWP_NOACTIVATE | SWP_SHOWWINDOW);
                Thread.Sleep(80);
            }
            ActivateWindow(hwnd);
            bool focused = GetForegroundWindow() == hwnd;
            if (focused)
            {
                actions.Add("activated");
            }
            return focused;
        }

        private static Dictionary<string, object> BuildStateDict(TargetResult tr)
        {
            Dictionary<string, object> res = new Dictionary<string, object>();
            res["ok"] = tr.Window != null;
            res["window_found"] = tr.Window != null;
            res["process_exists"] = tr.ProcessExists;
            if (tr.Window != null)
            {
                res["window"] = BuildWindowInfo(tr.Window);
            }
            else
            {
                res["error_code"] = tr.ErrorCode;
                res["message"] = tr.Message;
                if (tr.Candidates.Count > 0) res["candidates"] = tr.Candidates;
            }
            IntPtr hwndForMetrics = tr.Window != null ? tr.Window.Hwnd : IntPtr.Zero;
            res["screen"] = BuildScreenInfo(hwndForMetrics);
            res["dpi_scale"] = GetDpiScale(hwndForMetrics);
            return res;
        }

        private static Dictionary<string, object> HandleState(Dictionary<string, object> req)
        {
            TargetResult tr = FindTarget(req);
            return BuildStateDict(tr);
        }

        private static Dictionary<string, object> HandleForeground(Dictionary<string, object> req)
        {
            IntPtr fg = GetForegroundWindow();
            uint pid = 0;
            if (fg != IntPtr.Zero) GetWindowThreadProcessId(fg, out pid);
            Dictionary<string, object> res = new Dictionary<string, object>();
            res["ok"] = true;
            res["hwnd"] = fg.ToInt64();
            res["title"] = fg != IntPtr.Zero ? GetWindowTitle(fg) : "";
            res["pid"] = pid;
            return res;
        }

        private static Dictionary<string, object> HandleRestoreForeground(Dictionary<string, object> req)
        {
            long targetLong = (long)GetDouble(req, "hwnd", 0);
            long avoidLong = (long)GetDouble(req, "avoid_hwnd", 0);
            IntPtr target = new IntPtr(targetLong);
            IntPtr avoid = new IntPtr(avoidLong);
            IntPtr current = GetForegroundWindow();
            Dictionary<string, object> res = new Dictionary<string, object>();
            res["ok"] = true;
            res["current_hwnd"] = current.ToInt64();
            res["target_hwnd"] = targetLong;
            res["avoid_hwnd"] = avoidLong;
            if (current != avoid)
            {
                res["restored"] = false;
                res["reason"] = "game_is_not_foreground";
                return res;
            }
            if (target == IntPtr.Zero || target == avoid || !IsWindow(target) || !IsWindowVisible(target))
            {
                res["restored"] = false;
                res["reason"] = "previous_foreground_unavailable";
                return res;
            }
            // Give focus back to the window that was foreground before the game started.
            SetForegroundWindow(target);
            Thread.Sleep(100);
            res["restored"] = GetForegroundWindow() == target;
            res["foreground_hwnd"] = GetForegroundWindow().ToInt64();
            return res;
        }

        private static void EnsureRestoredNoActivate(IntPtr hwnd)
        {
            if (IsIconic(hwnd) || !IsWindowVisible(hwnd))
            {
                ShowWindow(hwnd, SW_SHOWNOACTIVATE);
                Thread.Sleep(120);
            }
            if (!IsWindowVisible(hwnd))
            {
                SetWindowPos(hwnd, IntPtr.Zero, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_NOZORDER | SWP_NOACTIVATE | SWP_SHOWWINDOW);
                Thread.Sleep(120);
            }
        }

        private static Dictionary<string, object> HandleRestoreBackground(Dictionary<string, object> req)
        {
            TargetResult tr = FindTarget(req);
            if (tr.Window == null)
            {
                Dictionary<string, object> earlyState = BuildStateDict(tr);
                earlyState["ok"] = false;
                return earlyState;
            }
            bool wasIconic = IsIconic(tr.Window.Hwnd);
            bool wasVisible = IsWindowVisible(tr.Window.Hwnd);
            EnsureRestoredNoActivate(tr.Window.Hwnd);
            Dictionary<string, object> res = BuildStateDict(tr);
            res["was_iconic"] = wasIconic;
            res["was_visible"] = wasVisible;
            res["restored_background"] = true;
            return res;
        }

        private static Dictionary<string, object> HandleHideWindow(Dictionary<string, object> req)
        {
            TargetResult tr = FindTarget(req);
            if (tr.Window == null)
            {
                Dictionary<string, object> earlyState = BuildStateDict(tr);
                earlyState["ok"] = false;
                return earlyState;
            }
            ShowWindow(tr.Window.Hwnd, SW_HIDE);
            Thread.Sleep(50);
            Dictionary<string, object> res = BuildStateDict(tr);
            res["hidden"] = !IsWindowVisible(tr.Window.Hwnd);
            return res;
        }

        private static Dictionary<string, object> HandleWindowDebug(Dictionary<string, object> req)
        {
            TargetResult tr = FindTarget(req);
            if (tr.Window == null)
            {
                Dictionary<string, object> earlyState = BuildStateDict(tr);
                earlyState["ok"] = false;
                return earlyState;
            }
            IntPtr h = tr.Window.Hwnd;
            Dictionary<string, object> res = new Dictionary<string, object>();
            res["ok"] = true;
            res["hwnd"] = h.ToInt64();
            res["is_window"] = IsWindow(h);
            res["visible"] = IsWindowVisible(h);
            res["iconic"] = IsIconic(h);
            res["enabled"] = IsWindowEnabled(h);
            res["foreground"] = GetForegroundWindow() == h;
            res["style"] = "0x" + GetWindowLongPtr(h, -16).ToInt64().ToString("X");
            res["exstyle"] = "0x" + GetWindowLongPtr(h, -20).ToInt64().ToString("X");
            res["parent"] = GetParent(h).ToInt64();
            res["owner"] = GetWindow(h, 4).ToInt64(); // GW_OWNER
            WINDOWPLACEMENT wp = new WINDOWPLACEMENT();
            wp.length = Marshal.SizeOf(typeof(WINDOWPLACEMENT));
            GetWindowPlacement(h, ref wp);
            res["placement_show_cmd"] = wp.showCmd;
            res["placement_flags"] = wp.flags;
            int cloaked = -1;
            try
            {
                int hr = DwmGetWindowAttributeInt(h, 14, out cloaked, 4); // DWMWA_CLOAKED
                res["cloaked_hr"] = hr;
            }
            catch { }
            res["cloaked"] = cloaked;

            bool showRet = ShowWindow(h, SW_SHOW);
            int showErr = Marshal.GetLastWin32Error();
            Thread.Sleep(120);
            res["show_ret"] = showRet;
            res["show_err"] = showErr;
            res["visible_after_show"] = IsWindowVisible(h);
            res["style_after_show"] = "0x" + GetWindowLongPtr(h, -16).ToInt64().ToString("X");

            bool restoreRet = ShowWindow(h, SW_RESTORE);
            int restoreErr = Marshal.GetLastWin32Error();
            Thread.Sleep(120);
            res["restore_ret"] = restoreRet;
            res["restore_err"] = restoreErr;
            res["visible_after_restore"] = IsWindowVisible(h);
            res["iconic_after_restore"] = IsIconic(h);

            bool posRet = SetWindowPos(h, IntPtr.Zero, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_SHOWWINDOW | SWP_NOZORDER | SWP_NOACTIVATE);
            int posErr = Marshal.GetLastWin32Error();
            Thread.Sleep(120);
            res["setwindowpos_ret"] = posRet;
            res["setwindowpos_err"] = posErr;
            res["visible_after_setwindowpos"] = IsWindowVisible(h);
            res["style_after_setwindowpos"] = "0x" + GetWindowLongPtr(h, -16).ToInt64().ToString("X");
            res["foreground_after"] = GetForegroundWindow() == h;
            return res;
        }

        private static Dictionary<string, object> HandleShowOnly(Dictionary<string, object> req)
        {
            TargetResult tr = FindTarget(req);
            if (tr.Window == null)
            {
                Dictionary<string, object> earlyState = BuildStateDict(tr);
                earlyState["ok"] = false;
                return earlyState;
            }
            bool before = IsWindowVisible(tr.Window.Hwnd);
            ShowWindow(tr.Window.Hwnd, SW_RESTORE);
            Thread.Sleep(50);
            bool after = IsWindowVisible(tr.Window.Hwnd);
            Dictionary<string, object> res = BuildStateDict(tr);
            res["visible_before"] = before;
            res["visible_after"] = after;
            return res;
        }

        private static Dictionary<string, object> HandleFocus(Dictionary<string, object> req)
        {
            TargetResult tr = FindTarget(req);
            if (tr.Window == null)
            {
                Dictionary<string, object> earlyState = BuildStateDict(tr);
                earlyState["ok"] = false;
                return earlyState;
            }
            List<string> actions = new List<string>();
            bool moved;
            bool restored;
            bool focused = EnsureVisibleAndForeground(tr.Window.Hwnd, actions, out moved, out restored);
            TargetResult refreshed = new TargetResult();
            refreshed.Window = tr.Window;
            refreshed.ProcessExists = true;
            Dictionary<string, object> res = BuildStateDict(refreshed);
            res["moved"] = moved;
            res["restored"] = restored;
            res["focused"] = focused;
            res["actions"] = actions;
            if (!focused)
            {
                res["ok"] = false;
                res["error_code"] = "WINDOW_NOT_FOREGROUND";
                res["message"] = "Window was restored/moved, but Windows refused to bring it to the foreground.";
            }
            return res;
        }

        // ------------------------------------------------------------------ input helpers
        private static int ResolveVirtualKey(string name)
        {
            if (string.IsNullOrEmpty(name)) return -1;
            string k = name.Trim().ToUpperInvariant();
            if (k.Length == 1)
            {
                char c = k[0];
                if ((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) return (int)c;
            }
            if (k.StartsWith("VK_")) k = k.Substring(3);
            int fn;
            if (k.StartsWith("F") && int.TryParse(k.Substring(1), out fn) && fn >= 1 && fn <= 24) return 0x70 + fn - 1;
            switch (k)
            {
                case "ENTER": case "RETURN": return 0x0D;
                case "ESC": case "ESCAPE": return 0x1B;
                case "SPACE": case "SPACEBAR": return 0x20;
                case "TAB": return 0x09;
                case "BACKSPACE": case "BACK": return 0x08;
                case "SHIFT": return 0x10;
                case "CTRL": case "CONTROL": return 0x11;
                case "ALT": case "MENU": return 0x12;
                case "CAPSLOCK": case "CAPITAL": return 0x14;
                case "PAGEUP": case "PGUP": case "PRIOR": return 0x21;
                case "PAGEDOWN": case "PGDN": case "NEXT": return 0x22;
                case "END": return 0x23;
                case "HOME": return 0x24;
                case "LEFT": case "ARROWLEFT": return 0x25;
                case "UP": case "ARROWUP": return 0x26;
                case "RIGHT": case "ARROWRIGHT": return 0x27;
                case "DOWN": case "ARROWDOWN": return 0x28;
                case "INSERT": case "INS": return 0x2D;
                case "DELETE": case "DEL": return 0x2E;
                case "WIN": case "LWIN": case "META": return 0x5B;
                case "RWIN": return 0x5C;
                case "APPS": case "CONTEXTMENU": return 0x5D;
                case "NUMPAD0": return 0x60;
                case "NUMPAD1": return 0x61;
                case "NUMPAD2": return 0x62;
                case "NUMPAD3": return 0x63;
                case "NUMPAD4": return 0x64;
                case "NUMPAD5": return 0x65;
                case "NUMPAD6": return 0x66;
                case "NUMPAD7": return 0x67;
                case "NUMPAD8": return 0x68;
                case "NUMPAD9": return 0x69;
                case "MULTIPLY": return 0x6A;
                case "ADD": return 0x6B;
                case "SUBTRACT": return 0x6D;
                case "DECIMAL": return 0x6E;
                case "DIVIDE": return 0x6F;
                case "NUM_LOCK": case "NUMLOCK": return 0x90;
                case "SCROLL_LOCK": case "SCROLLLOCK": return 0x91;
                case "SEMICOLON": case ";": return 0xBA;
                case "EQUALS": case "=": return 0xBB;
                case "COMMA": case ",": return 0xBC;
                case "MINUS": case "-": return 0xBD;
                case "PERIOD": case ".": return 0xBE;
                case "SLASH": case "/": return 0xBF;
                case "GRAVE": case "`": return 0xC0;
                case "LBRACKET": case "[": return 0xDB;
                case "BACKSLASH": case "\\": return 0xDC;
                case "RBRACKET": case "]": return 0xDD;
                case "APOSTROPHE": case "'": return 0xDE;
                case "PRINTSCREEN": case "SNAPSHOT": return 0x2C;
                case "PAUSE": return 0x13;
            }
            return -1;
        }

        private static int ResolveModifier(string name)
        {
            string k = (name ?? "").Trim().ToUpperInvariant();
            switch (k)
            {
                case "CTRL": case "CONTROL": case "LCTRL": return 0x11;
                case "RCTRL": return 0xA3;
                case "SHIFT": case "LSHIFT": return 0x10;
                case "RSHIFT": return 0xA1;
                case "ALT": case "LALT": return 0x12;
                case "RALT": return 0xA5;
                case "WIN": case "META": case "CMD": case "LWIN": return 0x5B;
                case "RWIN": return 0x5C;
            }
            return -1;
        }

        private static bool IsExtendedKey(int vk)
        {
            if (vk >= 0x21 && vk <= 0x28) return true; // arrows / pgup / pgdn / end / home
            if (vk == 0x2D || vk == 0x2E || vk == 0x2C || vk == 0x90 || vk == 0x5B || vk == 0x5C || vk == 0x5D) return true;
            if (vk == 0xA3 || vk == 0xA5 || vk == 0x6F) return true;
            return false;
        }

        private static uint SendKeyEvent(int vk, bool keyUp)
        {
            INPUT input = new INPUT();
            input.type = INPUT_KEYBOARD;
            input.u.ki.wVk = (ushort)vk;
            input.u.ki.wScan = (ushort)MapVirtualKey((uint)vk, 0);
            uint flags = 0;
            if (keyUp) flags |= KEYEVENTF_KEYUP;
            if (IsExtendedKey(vk)) flags |= KEYEVENTF_EXTENDEDKEY;
            input.u.ki.dwFlags = flags;
            INPUT[] inputs = new INPUT[] { input };
            return SendInput(1, inputs, Marshal.SizeOf(typeof(INPUT)));
        }

        private static uint SendMouseEvent(uint flags, int dx, int dy, uint data)
        {
            INPUT input = new INPUT();
            input.type = INPUT_MOUSE;
            input.u.mi.dx = dx;
            input.u.mi.dy = dy;
            input.u.mi.mouseData = data;
            input.u.mi.dwFlags = flags;
            INPUT[] inputs = new INPUT[] { input };
            return SendInput(1, inputs, Marshal.SizeOf(typeof(INPUT)));
        }

        private static IntPtr MakeLParam(int low, int high)
        {
            return (IntPtr)((high << 16) | (low & 0xFFFF));
        }

        private static IntPtr KeyLParam(int vk, bool keyUp)
        {
            uint scan = MapVirtualKey((uint)vk, 0);
            uint lp = 1u | (scan << 16);
            if (IsExtendedKey(vk)) lp |= 1u << 24;
            if (keyUp) lp |= (1u << 30) | (1u << 31);
            return (IntPtr)(long)lp;
        }

        private static bool PostKeyMessage(IntPtr hwnd, int vk, bool keyUp)
        {
            return PostMessage(hwnd, keyUp ? WM_KEYUP : WM_KEYDOWN, (IntPtr)vk, KeyLParam(vk, keyUp));
        }

        private static Dictionary<string, object> HandleSendKey(Dictionary<string, object> req)
        {
            TargetResult tr = FindTarget(req);
            if (tr.Window == null)
            {
                Dictionary<string, object> earlyState = BuildStateDict(tr);
                earlyState["ok"] = false;
                return earlyState;
            }
            string keyName = GetString(req, "key", "");
            int vk = ResolveVirtualKey(keyName);
            if (vk < 0)
            {
                Dictionary<string, object> e = Error("UNKNOWN_KEY", "Unknown key name: " + keyName);
                e["state"] = BuildStateDict(tr);
                return e;
            }
            string action = GetString(req, "action", "press").ToLowerInvariant();
            if (action != "press" && action != "down" && action != "up")
            {
                return Error("BAD_REQUEST", "action must be one of: press, down, up");
            }
            List<int> modifierVks = new List<int>();
            foreach (string mod in GetStringList(req, "modifiers"))
            {
                int mvk = ResolveModifier(mod);
                if (mvk < 0)
                {
                    return Error("UNKNOWN_MODIFIER", "Unknown modifier: " + mod);
                }
                modifierVks.Add(mvk);
            }
            int holdMs = Math.Max(0, Math.Min(10000, GetInt(req, "hold_ms", 60)));
            int waitMs = Math.Max(0, Math.Min(120000, GetInt(req, "wait_ms", 0)));

            if (GetBool(req, "background", false))
            {
                // Background mode: post keyboard messages directly to the window without
                // activating it, so the user's foreground application is not disturbed.
                IntPtr hwnd = tr.Window.Hwnd;
                EnsureRestoredNoActivate(hwnd);
                int postCount = 0;
                bool postOk = true;
                if (action == "press")
                {
                    foreach (int m in modifierVks) { if (PostKeyMessage(hwnd, m, false)) postCount++; else postOk = false; }
                    Thread.Sleep(20);
                    if (PostKeyMessage(hwnd, vk, false)) postCount++; else postOk = false;
                    Thread.Sleep(holdMs);
                    if (PostKeyMessage(hwnd, vk, true)) postCount++; else postOk = false;
                    foreach (int m in modifierVks) { Thread.Sleep(15); if (PostKeyMessage(hwnd, m, true)) postCount++; else postOk = false; }
                }
                else if (action == "down")
                {
                    foreach (int m in modifierVks) { if (PostKeyMessage(hwnd, m, false)) postCount++; else postOk = false; }
                    Thread.Sleep(20);
                    if (PostKeyMessage(hwnd, vk, false)) postCount++; else postOk = false;
                }
                else
                {
                    if (PostKeyMessage(hwnd, vk, true)) postCount++; else postOk = false;
                    foreach (int m in modifierVks) { Thread.Sleep(15); if (PostKeyMessage(hwnd, m, true)) postCount++; else postOk = false; }
                }
                if (waitMs > 0) Thread.Sleep(waitMs);
                Dictionary<string, object> bres = BuildStateDict(tr);
                bres["ok"] = postOk;
                bres["sent"] = postOk;
                bres["background"] = true;
                bres["key"] = keyName;
                bres["vk"] = vk;
                bres["action"] = action;
                bres["modifiers"] = GetStringList(req, "modifiers");
                bres["post_message_count"] = postCount;
                bres["focused"] = GetForegroundWindow() == hwnd;
                if (!postOk)
                {
                    bres["error_code"] = "POST_MESSAGE_FAILED";
                    bres["message"] = "PostMessage failed while sending background keyboard input.";
                }
                return bres;
            }

            List<string> actions = new List<string>();
            bool moved;
            bool restored;
            bool focused = EnsureVisibleAndForeground(tr.Window.Hwnd, actions, out moved, out restored);
            if (!focused)
            {
                Dictionary<string, object> e = BuildStateDict(tr);
                e["ok"] = false;
                e["error_code"] = "WINDOW_NOT_FOREGROUND";
                e["message"] = "Minecraft window could not be activated; no keyboard input was sent.";
                return e;
            }

            bool focusedBefore = GetForegroundWindow() == tr.Window.Hwnd;
            if (!focusedBefore)
            {
                ActivateWindow(tr.Window.Hwnd);
                focusedBefore = GetForegroundWindow() == tr.Window.Hwnd;
            }
            if (!focusedBefore)
            {
                Dictionary<string, object> e = BuildStateDict(tr);
                e["ok"] = false;
                e["error_code"] = "WINDOW_NOT_FOREGROUND";
                e["message"] = "Minecraft window lost foreground right before keyboard input; no keyboard input was sent.";
                return e;
            }

            uint sentCount = 0;
            if (action == "press")
            {
                foreach (int m in modifierVks) sentCount += SendKeyEvent(m, false);
                Thread.Sleep(20);
                sentCount += SendKeyEvent(vk, false);
                Thread.Sleep(holdMs);
                sentCount += SendKeyEvent(vk, true);
                foreach (int m in modifierVks) { Thread.Sleep(15); sentCount += SendKeyEvent(m, true); }
            }
            else if (action == "down")
            {
                foreach (int m in modifierVks) sentCount += SendKeyEvent(m, false);
                Thread.Sleep(20);
                sentCount += SendKeyEvent(vk, false);
            }
            else
            {
                sentCount += SendKeyEvent(vk, true);
                foreach (int m in modifierVks) { Thread.Sleep(15); sentCount += SendKeyEvent(m, true); }
            }
            if (waitMs > 0) Thread.Sleep(waitMs);

            Dictionary<string, object> res = BuildStateDict(tr);
            res["ok"] = true;
            res["sent"] = true;
            res["key"] = keyName;
            res["vk"] = vk;
            res["action"] = action;
            res["modifiers"] = GetStringList(req, "modifiers");
            res["actions"] = actions;
            res["focused_before_send"] = focusedBefore;
            res["focused"] = GetForegroundWindow() == tr.Window.Hwnd;
            res["send_input_count"] = sentCount;
            return res;
        }

        private static Dictionary<string, object> HandleSendMouse(Dictionary<string, object> req)
        {
            TargetResult tr = FindTarget(req);
            if (tr.Window == null)
            {
                Dictionary<string, object> earlyState = BuildStateDict(tr);
                earlyState["ok"] = false;
                return earlyState;
            }
            int x = GetInt(req, "x", 0);
            int y = GetInt(req, "y", 0);
            string space = GetString(req, "space", "client").ToLowerInvariant();
            string button = GetString(req, "button", "left").ToLowerInvariant();
            string action = GetString(req, "action", "click").ToLowerInvariant();
            if (button == "none" && action != "move") button = "left";
            if (action != "move" && action != "click" && action != "down" && action != "up")
            {
                return Error("BAD_REQUEST", "action must be one of: move, click, down, up");
            }
            if (action != "move" && button != "left" && button != "right" && button != "middle")
            {
                return Error("BAD_REQUEST", "button must be one of: left, right, middle, none");
            }
            int holdMs = Math.Max(0, Math.Min(10000, GetInt(req, "hold_ms", 50)));
            int waitMs = Math.Max(0, Math.Min(120000, GetInt(req, "wait_ms", 0)));

            if (GetBool(req, "background", false))
            {
                // Background mode: post mouse messages to the client area without activating
                // the window, so the user's foreground application is not disturbed.
                IntPtr hwnd = tr.Window.Hwnd;
                EnsureRestoredNoActivate(hwnd);
                RECT bRaw = GetRawWindowRect(hwnd);
                RECT bVis = GetVisibleWindowRect(hwnd, bRaw);
                RECT bClient = GetClientScreenRect(hwnd);
                int cw = bClient.Right - bClient.Left;
                int ch = bClient.Bottom - bClient.Top;
                int clientX;
                int clientY;
                if (space == "client")
                {
                    clientX = x;
                    clientY = y;
                }
                else if (space == "window")
                {
                    int w = bVis.Right - bVis.Left;
                    int h = bVis.Bottom - bVis.Top;
                    if (x < 0 || y < 0 || x >= w || y >= h)
                    {
                        return Error("COORDINATES_OUT_OF_BOUNDS", "Window coordinates (" + x + "," + y + ") are outside window size " + w + "x" + h + ".");
                    }
                    POINT pt;
                    pt.X = bVis.Left + x;
                    pt.Y = bVis.Top + y;
                    ScreenToClient(hwnd, ref pt);
                    clientX = pt.X;
                    clientY = pt.Y;
                }
                else if (space == "screen")
                {
                    if (x < bVis.Left || x >= bVis.Right || y < bVis.Top || y >= bVis.Bottom)
                    {
                        return Error("COORDINATES_OUT_OF_BOUNDS", "Screen coordinates are outside the Minecraft window; refusing to click other windows.");
                    }
                    POINT pt;
                    pt.X = x;
                    pt.Y = y;
                    ScreenToClient(hwnd, ref pt);
                    clientX = pt.X;
                    clientY = pt.Y;
                }
                else
                {
                    return Error("BAD_REQUEST", "space must be one of: window, client, screen");
                }
                if (clientX < 0 || clientY < 0 || clientX >= cw || clientY >= ch)
                {
                    return Error("COORDINATES_OUT_OF_BOUNDS", "Background mouse input must target the Minecraft client area; resolved client point (" + clientX + "," + clientY + ") is outside " + cw + "x" + ch + ".");
                }
                IntPtr lp = MakeLParam(clientX, clientY);
                int postCount = 0;
                bool postOk = true;
                if (PostMessage(hwnd, WM_MOUSEMOVE, IntPtr.Zero, lp)) postCount++; else postOk = false;
                Thread.Sleep(60);
                uint downMsg = 0;
                uint upMsg = 0;
                int downWParam = 0;
                if (button == "left") { downMsg = WM_LBUTTONDOWN; upMsg = WM_LBUTTONUP; downWParam = MK_LBUTTON; }
                else if (button == "right") { downMsg = WM_RBUTTONDOWN; upMsg = WM_RBUTTONUP; downWParam = MK_RBUTTON; }
                else if (button == "middle") { downMsg = WM_MBUTTONDOWN; upMsg = WM_MBUTTONUP; downWParam = MK_MBUTTON; }
                if (action == "click")
                {
                    if (downMsg != 0)
                    {
                        if (PostMessage(hwnd, downMsg, (IntPtr)downWParam, lp)) postCount++; else postOk = false;
                        Thread.Sleep(holdMs);
                        if (PostMessage(hwnd, upMsg, IntPtr.Zero, lp)) postCount++; else postOk = false;
                    }
                }
                else if (action == "down")
                {
                    if (downMsg != 0) { if (PostMessage(hwnd, downMsg, (IntPtr)downWParam, lp)) postCount++; else postOk = false; }
                }
                else if (action == "up")
                {
                    if (upMsg != 0) { if (PostMessage(hwnd, upMsg, IntPtr.Zero, lp)) postCount++; else postOk = false; }
                }
                if (waitMs > 0) Thread.Sleep(waitMs);
                Dictionary<string, object> bres = BuildStateDict(tr);
                bres["ok"] = postOk;
                bres["sent"] = postOk;
                bres["background"] = true;
                bres["action"] = action;
                bres["button"] = button;
                bres["space"] = space;
                bres["input"] = new Dictionary<string, object> { { "x", x }, { "y", y } };
                bres["client_point"] = new Dictionary<string, object> { { "x", clientX }, { "y", clientY } };
                bres["post_message_count"] = postCount;
                bres["focused"] = GetForegroundWindow() == hwnd;
                if (!postOk)
                {
                    bres["error_code"] = "POST_MESSAGE_FAILED";
                    bres["message"] = "PostMessage failed while sending background mouse input.";
                }
                return bres;
            }

            List<string> actions = new List<string>();
            bool movedWindow;
            bool restored;
            bool focused = EnsureVisibleAndForeground(tr.Window.Hwnd, actions, out movedWindow, out restored);
            if (!focused)
            {
                Dictionary<string, object> e = BuildStateDict(tr);
                e["ok"] = false;
                e["error_code"] = "WINDOW_NOT_FOREGROUND";
                e["message"] = "Minecraft window could not be activated; no mouse input was sent.";
                return e;
            }

            RECT raw = GetRawWindowRect(tr.Window.Hwnd);
            RECT vis = GetVisibleWindowRect(tr.Window.Hwnd, raw);
            RECT client = GetClientScreenRect(tr.Window.Hwnd);
            int screenX;
            int screenY;
            if (space == "screen")
            {
                screenX = x;
                screenY = y;
                if (screenX < vis.Left || screenX >= vis.Right || screenY < vis.Top || screenY >= vis.Bottom)
                {
                    return Error("COORDINATES_OUT_OF_BOUNDS", "Screen coordinates are outside the Minecraft window; refusing to click other windows.");
                }
            }
            else if (space == "window")
            {
                int w = vis.Right - vis.Left;
                int h = vis.Bottom - vis.Top;
                if (x < 0 || y < 0 || x >= w || y >= h)
                {
                    return Error("COORDINATES_OUT_OF_BOUNDS", "Window coordinates (" + x + "," + y + ") are outside window size " + w + "x" + h + ".");
                }
                screenX = vis.Left + x;
                screenY = vis.Top + y;
            }
            else if (space == "client")
            {
                int w = client.Right - client.Left;
                int h = client.Bottom - client.Top;
                if (x < 0 || y < 0 || x >= w || y >= h)
                {
                    return Error("COORDINATES_OUT_OF_BOUNDS", "Client coordinates (" + x + "," + y + ") are outside client size " + w + "x" + h + ".");
                }
                screenX = client.Left + x;
                screenY = client.Top + y;
            }
            else
            {
                return Error("BAD_REQUEST", "space must be one of: window, client, screen");
            }

            int vx = GetSystemMetrics(SM_XVIRTUALSCREEN);
            int vy = GetSystemMetrics(SM_YVIRTUALSCREEN);
            int vw = GetSystemMetrics(SM_CXVIRTUALSCREEN);
            int vh = GetSystemMetrics(SM_CYVIRTUALSCREEN);
            double normX = vw > 1 ? (double)(screenX - vx) * 65535.0 / (double)(vw - 1) : 0.0;
            double normY = vh > 1 ? (double)(screenY - vy) * 65535.0 / (double)(vh - 1) : 0.0;
            int dx = (int)Math.Round(normX);
            int dy = (int)Math.Round(normY);

            bool focusedBefore = GetForegroundWindow() == tr.Window.Hwnd;
            if (!focusedBefore)
            {
                ActivateWindow(tr.Window.Hwnd);
                focusedBefore = GetForegroundWindow() == tr.Window.Hwnd;
            }
            if (!focusedBefore)
            {
                Dictionary<string, object> e = BuildStateDict(tr);
                e["ok"] = false;
                e["error_code"] = "WINDOW_NOT_FOREGROUND";
                e["message"] = "Minecraft window lost foreground right before mouse input; no mouse input was sent.";
                return e;
            }

            uint moveCount = SendMouseEvent(MOUSEEVENTF_MOVE | MOUSEEVENTF_ABSOLUTE | MOUSEEVENTF_VIRTUALDESK, dx, dy, 0);
            Thread.Sleep(60);
            POINT cursorAfterMove;
            GetCursorPos(out cursorAfterMove);
            if (Math.Abs(cursorAfterMove.X - screenX) > 2 || Math.Abs(cursorAfterMove.Y - screenY) > 2)
            {
                // Some environments ignore absolute SendInput moves; SetCursorPos is an equivalent
                // cursor move and still delivers normal mouse messages to the target window.
                SetCursorPos(screenX, screenY);
                Thread.Sleep(40);
                GetCursorPos(out cursorAfterMove);
            }

            uint downFlag = 0;
            uint upFlag = 0;
            if (button == "left") { downFlag = MOUSEEVENTF_LEFTDOWN; upFlag = MOUSEEVENTF_LEFTUP; }
            else if (button == "right") { downFlag = MOUSEEVENTF_RIGHTDOWN; upFlag = MOUSEEVENTF_RIGHTUP; }
            else if (button == "middle") { downFlag = MOUSEEVENTF_MIDDLEDOWN; upFlag = MOUSEEVENTF_MIDDLEUP; }

            uint downCount = 0;
            uint upCount = 0;
            if (action == "click")
            {
                downCount = SendMouseEvent(downFlag, 0, 0, 0);
                Thread.Sleep(holdMs);
                upCount = SendMouseEvent(upFlag, 0, 0, 0);
            }
            else if (action == "down")
            {
                downCount = SendMouseEvent(downFlag, 0, 0, 0);
            }
            else if (action == "up")
            {
                upCount = SendMouseEvent(upFlag, 0, 0, 0);
            }
            if (waitMs > 0) Thread.Sleep(waitMs);

            Dictionary<string, object> res = BuildStateDict(tr);
            res["ok"] = true;
            res["sent"] = true;
            res["action"] = action;
            res["button"] = button;
            res["space"] = space;
            res["input"] = new Dictionary<string, object> { { "x", x }, { "y", y } };
            res["screen_point"] = new Dictionary<string, object> { { "x", screenX }, { "y", screenY } };
            res["window_rect"] = RectToDict(vis);
            res["client_rect"] = RectToDict(client);
            res["actions"] = actions;
            res["focused_before_send"] = focusedBefore;
            res["focused"] = GetForegroundWindow() == tr.Window.Hwnd;
            res["send_input_counts"] = new Dictionary<string, object> { { "move", moveCount }, { "down", downCount }, { "up", upCount } };
            res["cursor_pos"] = new Dictionary<string, object> { { "x", cursorAfterMove.X }, { "y", cursorAfterMove.Y } };
            return res;
        }

        // ------------------------------------------------------------------ capture helpers
        private static bool HasNonUniformContent(Bitmap bmp)
        {
            int distinct = 0;
            int[] seen = new int[16];
            int stepX = Math.Max(1, bmp.Width / 16);
            int stepY = Math.Max(1, bmp.Height / 16);
            for (int y = stepY / 2; y < bmp.Height; y += stepY)
            {
                for (int x = stepX / 2; x < bmp.Width; x += stepX)
                {
                    Color c = bmp.GetPixel(x, y);
                    int rgb = (c.R << 16) | (c.G << 8) | c.B;
                    bool found = false;
                    for (int i = 0; i < distinct && i < seen.Length; i++)
                    {
                        if (seen[i] == rgb) { found = true; break; }
                    }
                    if (!found)
                    {
                        if (distinct < seen.Length) seen[distinct] = rgb;
                        distinct++;
                        if (distinct >= 4) return true;
                    }
                }
            }
            return false;
        }

        private static bool IsWindowVisibleOnScreen(IntPtr hwnd, RECT vis)
        {
            if (!IsWindowVisible(hwnd) || IsIconic(hwnd)) return false;
            if (vis.Right - vis.Left < 2 || vis.Bottom - vis.Top < 2) return false;
            int vx = GetSystemMetrics(SM_XVIRTUALSCREEN);
            int vy = GetSystemMetrics(SM_YVIRTUALSCREEN);
            int vw = GetSystemMetrics(SM_CXVIRTUALSCREEN);
            int vh = GetSystemMetrics(SM_CYVIRTUALSCREEN);
            RECT vs;
            vs.Left = vx;
            vs.Top = vy;
            vs.Right = vx + vw;
            vs.Bottom = vy + vh;
            RECT inter = IntersectRect(vis, vs);
            return (inter.Right - inter.Left) > 0 && (inter.Bottom - inter.Top) > 0;
        }

        // Captures only the given region of the target window. Tries PrintWindow(PW_RENDERFULLCONTENT)
        // first so occluding windows are never captured; falls back to CopyFromScreen of the window
        // region only when the window is verified visible and foreground.
        private static Bitmap CaptureRegion(IntPtr hwnd, RECT raw, RECT region, bool allowScreenFallback, out string method)
        {
            int w = region.Right - region.Left;
            int h = region.Bottom - region.Top;
            if (w <= 0 || h <= 0) throw new InvalidOperationException("Capture rectangle is empty: " + w + "x" + h);
            int rw = raw.Right - raw.Left;
            int rh = raw.Bottom - raw.Top;
            int offX = region.Left - raw.Left;
            int offY = region.Top - raw.Top;
            if (rw >= w && rh >= h && offX >= 0 && offY >= 0 && offX + w <= rw && offY + h <= rh)
            {
                try
                {
                    using (Bitmap full = new Bitmap(rw, rh, PixelFormat.Format32bppArgb))
                    {
                        bool printed = false;
                        using (Graphics g = Graphics.FromImage(full))
                        {
                            IntPtr hdc = g.GetHdc();
                            try { printed = PrintWindow(hwnd, hdc, 2); }
                            finally { g.ReleaseHdc(hdc); }
                        }
                        if (printed && HasNonUniformContent(full))
                        {
                            method = "print_window";
                            return full.Clone(new Rectangle(offX, offY, w, h), PixelFormat.Format32bppArgb);
                        }
                    }
                }
                catch
                {
                }
            }
            if (!allowScreenFallback)
            {
                throw new InvalidOperationException("PrintWindow could not capture the Minecraft window in background mode (window may not have rendered yet).");
            }
            Bitmap bmp = new Bitmap(w, h, PixelFormat.Format32bppArgb);
            using (Graphics g = Graphics.FromImage(bmp))
            {
                g.CopyFromScreen(region.Left, region.Top, 0, 0, new Size(w, h), CopyPixelOperation.SourceCopy);
            }
            method = "copy_from_screen";
            return bmp;
        }

        private static Dictionary<string, object> HandleScreenshot(Dictionary<string, object> req)
        {
            TargetResult tr = FindTarget(req);
            if (tr.Window == null)
            {
                Dictionary<string, object> res = BuildStateDict(tr);
                res["ok"] = false;
                return res;
            }
            string outputPath = GetString(req, "output_path", "");
            if (string.IsNullOrEmpty(outputPath)) return Error("BAD_REQUEST", "output_path is required");
            bool overwrite = GetBool(req, "overwrite", false);
            outputPath = Path.GetFullPath(outputPath);
            if (File.Exists(outputPath) && !overwrite)
            {
                Dictionary<string, object> e = Error("FILE_EXISTS", "Screenshot file already exists and overwrite=false: " + outputPath);
                e["state"] = BuildStateDict(tr);
                return e;
            }

            bool background = GetBool(req, "background", false);
            List<string> actions = new List<string>();
            if (!background)
            {
                bool moved;
                bool restored;
                bool focused = EnsureVisibleAndForeground(tr.Window.Hwnd, actions, out moved, out restored);
                if (!focused)
                {
                    Dictionary<string, object> e = BuildStateDict(tr);
                    e["ok"] = false;
                    e["error_code"] = "WINDOW_NOT_FOREGROUND";
                    e["message"] = "Minecraft window could not be activated; refusing to capture the desktop or other windows.";
                    return e;
                }
            }
            if (background) EnsureRestoredNoActivate(tr.Window.Hwnd);
            Thread.Sleep(120);
            RECT raw = GetRawWindowRect(tr.Window.Hwnd);
            RECT vis = GetVisibleWindowRect(tr.Window.Hwnd, raw);
            if (!background && !IsWindowVisibleOnScreen(tr.Window.Hwnd, vis))
            {
                Dictionary<string, object> e = Error("WINDOW_NOT_VISIBLE", "Minecraft window is hidden, minimized, or off-screen; refusing to capture the desktop or other windows.");
                e["state"] = BuildStateDict(tr);
                return e;
            }
            try
            {
                string captureMethod;
                using (Bitmap bmp = CaptureRegion(tr.Window.Hwnd, raw, vis, !background, out captureMethod))
                {
                    Bitmap output = bmp;
                    Dictionary<string, object> crop = GetDict(req, "crop");
                    if (crop != null)
                    {
                        int cx = GetInt(crop, "x", 0);
                        int cy = GetInt(crop, "y", 0);
                        int cw = GetInt(crop, "width", 0);
                        int ch = GetInt(crop, "height", 0);
                        if (cw <= 0 || ch <= 0 || cx < 0 || cy < 0 || cx + cw > bmp.Width || cy + ch > bmp.Height)
                        {
                            return Error("CROP_OUT_OF_BOUNDS", "Crop rectangle is outside the captured image " + bmp.Width + "x" + bmp.Height + ".");
                        }
                        output = bmp.Clone(new Rectangle(cx, cy, cw, ch), bmp.PixelFormat);
                    }
                    try
                    {
                        string dir = Path.GetDirectoryName(outputPath);
                        if (!string.IsNullOrEmpty(dir)) Directory.CreateDirectory(dir);
                        output.Save(outputPath, ImageFormat.Png);
                        FileInfo fi = new FileInfo(outputPath);
                        Dictionary<string, object> res = BuildStateDict(tr);
                        res["ok"] = true;
                        res["path"] = outputPath;
                        res["width"] = output.Width;
                        res["height"] = output.Height;
                        res["size_bytes"] = fi.Length;
                        res["captured_rect"] = RectToDict(vis);
                        res["capture_method"] = captureMethod;
                        res["background"] = background;
                        res["actions"] = actions;
                        res["focused"] = GetForegroundWindow() == tr.Window.Hwnd;
                        return res;
                    }
                    finally
                    {
                        if (!object.ReferenceEquals(output, bmp)) output.Dispose();
                    }
                }
            }
            catch (Exception ex)
            {
                Dictionary<string, object> e = Error("WINDOW_CAPTURE_FAILED", "Failed to capture Minecraft window: " + ex.Message);
                e["state"] = BuildStateDict(tr);
                return e;
            }
        }

        private static Dictionary<string, object> HandleGrid(Dictionary<string, object> req)
        {
            TargetResult tr = FindTarget(req);
            if (tr.Window == null)
            {
                Dictionary<string, object> res = BuildStateDict(tr);
                res["ok"] = false;
                return res;
            }
            bool background = GetBool(req, "background", false);
            if (!background && GetForegroundWindow() != tr.Window.Hwnd)
            {
                Dictionary<string, object> e = BuildStateDict(tr);
                e["ok"] = false;
                e["error_code"] = "WINDOW_NOT_FOREGROUND";
                e["message"] = "Minecraft window is not in the foreground; refusing to sample the screen.";
                return e;
            }
            int cols = Math.Max(4, Math.Min(64, GetInt(req, "cols", 32)));
            int rows = Math.Max(4, Math.Min(64, GetInt(req, "rows", 18)));
            if (background) EnsureRestoredNoActivate(tr.Window.Hwnd);
            RECT raw = GetRawWindowRect(tr.Window.Hwnd);
            RECT vis = GetVisibleWindowRect(tr.Window.Hwnd, raw);
            RECT client = GetClientScreenRect(tr.Window.Hwnd);
            if (!background && !IsWindowVisibleOnScreen(tr.Window.Hwnd, vis))
            {
                Dictionary<string, object> e = BuildStateDict(tr);
                e["ok"] = false;
                e["error_code"] = "WINDOW_NOT_VISIBLE";
                e["message"] = "Minecraft window is hidden, minimized, or off-screen; refusing to sample the screen.";
                return e;
            }
            if (client.Right - client.Left < 2 || client.Bottom - client.Top < 2)
            {
                return Error("WINDOW_CAPTURE_FAILED", "Minecraft client rectangle is empty.");
            }
            try
            {
                string captureMethod;
                using (Bitmap bmp = CaptureRegion(tr.Window.Hwnd, raw, client, !background, out captureMethod))
                {
                    int[] cells = new int[cols * rows];
                    double brightnessSum = 0.0;
                    int samples = 0;
                    for (int row = 0; row < rows; row++)
                    {
                        int y0 = row * bmp.Height / rows;
                        int y1 = Math.Max(y0 + 1, (row + 1) * bmp.Height / rows);
                        for (int col = 0; col < cols; col++)
                        {
                            int x0 = col * bmp.Width / cols;
                            int x1 = Math.Max(x0 + 1, (col + 1) * bmp.Width / cols);
                            long sr = 0, sg = 0, sb = 0;
                            int count = 0;
                            int stepX = Math.Max(1, (x1 - x0) / 3);
                            int stepY = Math.Max(1, (y1 - y0) / 3);
                            for (int py = y0; py < y1; py += stepY)
                            {
                                for (int px = x0; px < x1; px += stepX)
                                {
                                    Color c = bmp.GetPixel(px, py);
                                    sr += c.R; sg += c.G; sb += c.B;
                                    count++;
                                }
                            }
                            int ar = (int)(sr / Math.Max(1, count));
                            int ag = (int)(sg / Math.Max(1, count));
                            int ab = (int)(sb / Math.Max(1, count));
                            cells[row * cols + col] = (ar << 16) | (ag << 8) | ab;
                            brightnessSum += (ar + ag + ab) / 3.0;
                            samples++;
                        }
                    }
                    Dictionary<string, object> res = BuildStateDict(tr);
                    res["ok"] = true;
                    res["cols"] = cols;
                    res["rows"] = rows;
                    res["cells"] = cells;
                    res["avg_brightness"] = Math.Round(brightnessSum / Math.Max(1, samples), 3);
                    res["client_rect"] = RectToDict(client);
                    res["capture_method"] = captureMethod;
                    res["background"] = background;
                    return res;
                }
            }
            catch (Exception ex)
            {
                Dictionary<string, object> e = Error("WINDOW_CAPTURE_FAILED", "Failed to sample Minecraft window: " + ex.Message);
                e["state"] = BuildStateDict(tr);
                return e;
            }
        }

        private static Dictionary<string, object> HandleCrop(Dictionary<string, object> req)
        {
            string inputPath = GetString(req, "input_path", "");
            string outputPath = GetString(req, "output_path", "");
            if (string.IsNullOrEmpty(inputPath) || string.IsNullOrEmpty(outputPath))
            {
                return Error("BAD_REQUEST", "input_path and output_path are required");
            }
            inputPath = Path.GetFullPath(inputPath);
            outputPath = Path.GetFullPath(outputPath);
            bool overwrite = GetBool(req, "overwrite", false);
            if (!File.Exists(inputPath)) return Error("FILE_NOT_FOUND", "Input image not found: " + inputPath);
            if (File.Exists(outputPath) && !overwrite) return Error("FILE_EXISTS", "Output image already exists and overwrite=false: " + outputPath);
            Dictionary<string, object> crop = GetDict(req, "crop");
            if (crop == null) return Error("BAD_REQUEST", "crop is required");
            try
            {
                using (Bitmap src = new Bitmap(inputPath))
                {
                    int cx = GetInt(crop, "x", 0);
                    int cy = GetInt(crop, "y", 0);
                    int cw = GetInt(crop, "width", 0);
                    int ch = GetInt(crop, "height", 0);
                    if (cw <= 0 || ch <= 0 || cx < 0 || cy < 0 || cx + cw > src.Width || cy + ch > src.Height)
                    {
                        return Error("CROP_OUT_OF_BOUNDS", "Crop rectangle is outside image size " + src.Width + "x" + src.Height + ".");
                    }
                    using (Bitmap dst = src.Clone(new Rectangle(cx, cy, cw, ch), src.PixelFormat))
                    {
                        string dir = Path.GetDirectoryName(outputPath);
                        if (!string.IsNullOrEmpty(dir)) Directory.CreateDirectory(dir);
                        dst.Save(outputPath, ImageFormat.Png);
                        FileInfo fi = new FileInfo(outputPath);
                        Dictionary<string, object> res = new Dictionary<string, object>();
                        res["ok"] = true;
                        res["path"] = outputPath;
                        res["width"] = dst.Width;
                        res["height"] = dst.Height;
                        res["size_bytes"] = fi.Length;
                        return res;
                    }
                }
            }
            catch (Exception ex)
            {
                return Error("CROP_FAILED", "Failed to crop image: " + ex.Message);
            }
        }
    }
}
