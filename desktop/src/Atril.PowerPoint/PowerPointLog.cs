using Microsoft.Extensions.Logging;

namespace Atril.PowerPoint;

internal static partial class PowerPointLog
{
    [LoggerMessage(EventId = 200, Level = LogLevel.Information, Message = "Attached to PowerPoint {Version}")]
    public static partial void Attached(ILogger logger, string version);

    [LoggerMessage(EventId = 201, Level = LogLevel.Warning, Message = "POWERPNT.EXE is running but is not in the running object table (not focused yet, or running as administrator)")]
    public static partial void RunningButNotAttachable(ILogger logger);

    [LoggerMessage(EventId = 202, Level = LogLevel.Information, Message = "Released PowerPoint: {Reason}")]
    public static partial void Detached(ILogger logger, string reason);

    [LoggerMessage(EventId = 203, Level = LogLevel.Information, Message = "Loaded presentation {PresentationId} '{Title}' with {SlideCount} slides in {ElapsedMs} ms")]
    public static partial void PresentationLoaded(ILogger logger, string presentationId, string title, int slideCount, long elapsedMs);

    [LoggerMessage(EventId = 204, Level = LogLevel.Information, Message = "Show {Status} at slide {Index} (position {Position} of {Total}); read in {ElapsedMs} ms")]
    public static partial void ShowChanged(ILogger logger, Atril.Core.Protocol.ShowStatus status, int index, int? position, int total, long elapsedMs);

    [LoggerMessage(EventId = 205, Level = LogLevel.Information, Message = "Exported slide {Index} of {PresentationId} in {ElapsedMs} ms (show open: {ShowOpen})")]
    public static partial void Exported(ILogger logger, int index, string presentationId, long elapsedMs, bool showOpen);

    [LoggerMessage(EventId = 206, Level = LogLevel.Warning, Message = "Export of slide {Index} failed (attempt {Attempt})")]
    public static partial void ExportFailed(ILogger logger, int index, int attempt, Exception exception);

    [LoggerMessage(EventId = 207, Level = LogLevel.Information, Message = "All {SlideCount} images of {PresentationId} are ready")]
    public static partial void ImagesReady(ILogger logger, int slideCount, string presentationId);

    [LoggerMessage(EventId = 208, Level = LogLevel.Warning, Message = "PowerPoint is busy (HRESULT 0x{HResult:X8}); keeping the last state")]
    public static partial void Busy(ILogger logger, int hresult);

    [LoggerMessage(EventId = 209, Level = LogLevel.Warning, Message = "COM call failed with HRESULT 0x{HResult:X8}; keeping the last state")]
    public static partial void TransientFailure(ILogger logger, int hresult, Exception exception);

    [LoggerMessage(EventId = 210, Level = LogLevel.Error, Message = "PowerPoint actor step failed; it keeps running")]
    public static partial void ActorStepFailed(ILogger logger, Exception exception);

    [LoggerMessage(EventId = 211, Level = LogLevel.Information, Message = "Click progress is not available in this PowerPoint; reporting no clicks")]
    public static partial void ClicksUnsupported(ILogger logger);

    [LoggerMessage(EventId = 212, Level = LogLevel.Information, Message = "Regenerating images of {PresentationId}")]
    public static partial void Regenerating(ILogger logger, string presentationId);

    [LoggerMessage(EventId = 213, Level = LogLevel.Information, Message = "Listening to PowerPoint slide show events")]
    public static partial void EventsSubscribed(ILogger logger);

    [LoggerMessage(EventId = 214, Level = LogLevel.Warning, Message = "PowerPoint slide show events are not available (HRESULT 0x{HResult:X8}); reconciliation still triggers captures")]
    public static partial void EventsUnavailable(ILogger logger, int hResult);
}
