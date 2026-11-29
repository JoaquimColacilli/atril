using Microsoft.Win32;

namespace Atril.App.Platform;

internal static class AutoStart
{
    private const string RunKey = @"Software\Microsoft\Windows\CurrentVersion\Run";
    private const string ValueName = "Atril";

    public static bool IsEnabled()
    {
        using var key = Registry.CurrentUser.OpenSubKey(RunKey);
        return key?.GetValue(ValueName) is string;
    }

    public static void Enable()
    {
        using var key = Registry.CurrentUser.CreateSubKey(RunKey);
        key.SetValue(ValueName, $"\"{StableExecutable()}\" --minimized");
    }

    public static void Disable()
    {
        using var key = Registry.CurrentUser.OpenSubKey(RunKey, writable: true);
        key?.DeleteValue(ValueName, throwOnMissingValue: false);
    }

    public static string StableExecutable()
    {
        var executable = Environment.ProcessPath ?? Path.Combine(AppContext.BaseDirectory, "Atril.exe");
        var directory = Path.GetDirectoryName(executable);
        if (directory is not null && string.Equals(Path.GetFileName(directory), "current", StringComparison.OrdinalIgnoreCase))
        {
            var root = Path.GetDirectoryName(directory);
            var stub = root is null ? null : Path.Combine(root, Path.GetFileName(executable));
            if (stub is not null && File.Exists(stub))
            {
                return stub;
            }
        }

        return executable;
    }
}
