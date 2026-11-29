using System.Diagnostics;
using Atril.Core.Storage;
using Microsoft.Extensions.Logging;
using Velopack;

namespace Atril.App;

internal static class Program
{
    [STAThread]
    private static int Main(string[] args)
    {
        VelopackApp.Build().Run();
        var options = LaunchOptions.Parse(args);
        ApplicationConfiguration.Initialize();

        using var serilog = (Serilog.Core.Logger)AppLogging.Create();
        using var loggers = AppLogging.Factory(serilog);
        var logger = loggers.CreateLogger("Atril");
        Guard(logger);
        var version = HostVersion.Of(typeof(Program).Assembly);
        var windows = Environment.OSVersion.Version.ToString();
        var arguments = string.Join(' ', args);
        ProgramLog.Starting(logger, version, windows, Environment.Is64BitProcess ? 64 : 32, arguments);

        if (options.SelfTest)
        {
            return SelfTestMode.Run(serilog);
        }

        using var mutex = new Mutex(initiallyOwned: true, SingleInstance.MutexName, out var created);
        if (!created)
        {
            ProgramLog.AlreadyRunning(logger);
            return 0;
        }

        using var process = Process.GetCurrentProcess();
        process.PriorityClass = ProcessPriorityClass.BelowNormal;

        var host = AtrilHost.Create(options, serilog, loggers);
        host.StartAsync().GetAwaiter().GetResult();
        using (var tray = new TrayContext(host))
        {
            Application.Run(tray);
        }

        host.DisposeAsync().AsTask().GetAwaiter().GetResult();
        ProgramLog.Stopped(logger);
        return 0;
    }

    private static void Guard(ILogger logger)
    {
        AppDomain.CurrentDomain.UnhandledException += (_, eventArgs) => ProgramLog.Unhandled(logger, eventArgs.ExceptionObject as Exception);
        Application.ThreadException += (_, eventArgs) => ProgramLog.Unhandled(logger, eventArgs.Exception);
        TaskScheduler.UnobservedTaskException += (_, eventArgs) =>
        {
            ProgramLog.Unhandled(logger, eventArgs.Exception);
            eventArgs.SetObserved();
        };
    }
}

internal static partial class ProgramLog
{
    [LoggerMessage(EventId = 1, Level = LogLevel.Information, Message = "Atril {Version} starting on Windows {WindowsVersion} ({Bits}-bit process) with arguments '{Arguments}'")]
    public static partial void Starting(ILogger logger, string version, string windowsVersion, int bits, string arguments);

    [LoggerMessage(EventId = 2, Level = LogLevel.Information, Message = "Another Atril instance is running; exiting")]
    public static partial void AlreadyRunning(ILogger logger);

    [LoggerMessage(EventId = 3, Level = LogLevel.Information, Message = "Atril stopped")]
    public static partial void Stopped(ILogger logger);

    [LoggerMessage(EventId = 4, Level = LogLevel.Critical, Message = "Unhandled exception")]
    public static partial void Unhandled(ILogger logger, Exception? exception);
}
