using System.ComponentModel;
using System.Diagnostics;
using System.Globalization;

namespace Atril.App.Platform;

internal static class Firewall
{
    public const string RuleName = "AtrilTablet";

    public static bool RuleExists() => Run("netsh", $"advfirewall firewall show rule name={RuleName}") == 0;

    public static bool CreateRule(int port) => Elevated("netsh", AddArguments(port)) && RuleExists();

    public static bool RecreateRule(int port) =>
        Elevated("cmd.exe", $"/c netsh advfirewall firewall delete rule name={RuleName} & netsh {AddArguments(port)}") && RuleExists();

    private static string AddArguments(int port)
    {
        var program = Environment.ProcessPath ?? Path.Combine(AppContext.BaseDirectory, "Atril.exe");
        return string.Create(
            CultureInfo.InvariantCulture,
            $"advfirewall firewall add rule name={RuleName} dir=in action=allow program=\"{program}\" protocol=TCP localport={port} profile=private");
    }

    private static int Run(string file, string arguments)
    {
        var info = new ProcessStartInfo(file, arguments)
        {
            UseShellExecute = false,
            CreateNoWindow = true,
            RedirectStandardOutput = true,
            RedirectStandardError = true,
        };
        try
        {
            using var process = Process.Start(info);
            if (process is null)
            {
                return -1;
            }

            process.StandardOutput.ReadToEnd();
            process.StandardError.ReadToEnd();
            process.WaitForExit();
            return process.ExitCode;
        }
        catch (Win32Exception)
        {
            return -1;
        }
    }

    private static bool Elevated(string file, string arguments)
    {
        var info = new ProcessStartInfo(file, arguments)
        {
            UseShellExecute = true,
            Verb = "runas",
            WindowStyle = ProcessWindowStyle.Hidden,
        };
        try
        {
            using var process = Process.Start(info);
            if (process is null)
            {
                return false;
            }

            process.WaitForExit();
            return process.ExitCode == 0;
        }
        catch (Win32Exception)
        {
            return false;
        }
    }
}
