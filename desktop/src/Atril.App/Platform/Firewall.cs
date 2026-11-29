using System.ComponentModel;
using System.Diagnostics;
using System.Globalization;

namespace Atril.App.Platform;

internal static class Firewall
{
    public const string RuleName = "AtrilTablet";

    private static readonly string Netsh = Path.Combine(Environment.SystemDirectory, "netsh.exe");
    private static readonly string Shell = Path.Combine(Environment.SystemDirectory, "cmd.exe");

    public static bool RuleExists() => Run(Netsh, $"advfirewall firewall show rule name={RuleName}") == 0;

    public static bool CreateRule(int port) => Elevated(Netsh, AddArguments(port)) && RuleExists();

    public static bool RecreateRule(int port) =>
        Elevated(
            Shell,
            $@"/c %SystemRoot%\System32\netsh.exe advfirewall firewall delete rule name={RuleName} & %SystemRoot%\System32\netsh.exe {AddArguments(port)}")
        && RuleExists();

    private static string AddArguments(int port)
    {
        var program = Environment.ProcessPath ?? Path.Combine(AppContext.BaseDirectory, "Atril.exe");
        return string.Create(
            CultureInfo.InvariantCulture,
            $"advfirewall firewall add rule name={RuleName} dir=in action=allow program=\"{program}\" protocol=TCP localport={port} remoteip=localsubnet profile=private");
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
